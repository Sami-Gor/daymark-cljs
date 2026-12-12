(ns daymark.weather.domain-test
  (:require [cljs.test :refer [deftest is]]
            [daymark.weather.domain :as domain]))

(def ^:private calm
  {:current {:time "2026-06-21T12:00"
             :temperature 18
             :feels-like 17
             :humidity 40
             :dew-point 4
             :weather-code 1
             :uv-index 6
             :precipitation 0
             :cloud-cover 10}
   :hourly (mapv (fn [hour temp pop uv code]
                   {:time (str "2026-06-21T" (if (< hour 10) (str "0" hour) hour) ":00")
                    :temperature temp
                    :precipitation-probability pop
                    :precipitation 0
                    :uv-index uv
                    :weather-code code
                    :wind-speed 10
                    :wind-gusts 14
                    :snowfall 0})
                 [12 13 14 15 16]
                 [18 19 21 20 18]
                 [0 5 10 0 0]
                 [6 7 5 3 2]
                 [1 1 1 1 2])
   :daily [{:date "2026-06-21" :weather-code 1 :temp-max 22 :temp-min 12
            :uv-max 7 :precipitation-probability 10 :precipitation-sum 0
            :wind-gusts 20
            :sunrise "2026-06-21T05:00" :sunset "2026-06-21T21:00"}
           {:date "2026-06-22" :weather-code 3 :temp-max 19 :temp-min 11 :uv-max 4}
           {:date "2026-06-23" :weather-code 61 :temp-max 16 :temp-min 10 :uv-max 2}]
   :air {:us-aqi 42 :pm25 8 :pm10 14 :ozone 60 :nitrogen-dioxide 12}})

(deftest day-cue-and-hours
  (is (= :sun (:cue (domain/day-cue calm))))
  (let [trend (domain/hour-trend calm)]
    (is (= 5 (count (:hours trend))))
    (is (= 2 (:peak-index trend)))
    (is (= 21 (:temperature (nth (:hours trend) 2)))))
  (is (= 3 (count (domain/outlook calm))))
  (is (= :outlook.today (:label-key (first (domain/outlook calm))))))

(deftest uv-sun-air-and-dew
  (let [uv (domain/uv-report calm)]
    (is (= :high (:level uv)))
    (is (= :window (:status (:protection uv)))))
  (let [sun (domain/sun-path calm)]
    (is (= 960 (:daylight-minutes sun)))
    (is (= 0.4375 (:progress sun))))
  (is (= :air.good (:label-key (domain/air-summary calm))))
  (is (= :dew.dry (:label-key (domain/dew-comfort calm))))
  (is (= "64°" (domain/display-temp 18 :f)))
  (is (= "2°" (domain/display-delta 1.2 :f))))

(deftest severe-risks-are-forecast-indicators
  (is (empty? (domain/severe-risks calm :c)))
  (let [storm (update calm :hourly
                      (fn [hours]
                        (mapv #(assoc % :wind-gusts 80 :precipitation 9 :weather-code 99) hours)))
        risks (domain/severe-risks storm :c)]
    (is (seq risks))
    (is (every? #(and (= :forecast-risk (:type %))
                      (false? (:official? %))
                      (= :risks.disclaimer (:disclaimer-key %)))
                risks))
    (is (some #(= :wind (:hazard %)) risks))
    (is (some #(= :thunderstorm (:hazard %)) risks))))

(deftest rain-cue-when-the-day-is-wet
  (let [wet (update calm :hourly
                    (fn [hours]
                      (mapv #(assoc % :precipitation-probability 90 :weather-code 61 :uv-index 0) hours)))]
    (is (= :rain (:cue (domain/day-cue wet))))))
