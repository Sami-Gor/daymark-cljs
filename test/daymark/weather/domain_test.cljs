(ns daymark.weather.domain-test
  (:require [cljs.test :refer [deftest is testing]]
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

;; ---------------------------------------------------------------------------
;; Edge cases around the thresholds above
;; ---------------------------------------------------------------------------

(deftest uv-tier-boundaries
  (doseq [[value level] [[nil :unavailable]
                         [js/NaN :unavailable]
                         [0 :low]
                         [2.99 :low]
                         [3 :moderate]
                         [5.99 :moderate]
                         [6 :high]
                         [7.99 :high]
                         [8 :very-high]
                         [10.99 :very-high]
                         [11 :extreme]
                         [50 :extreme]]]
    (is (= level (:level (domain/uv-tier value))) (str "uv " value))))

(deftest uv-report-without-hourly-or-daily-data
  (let [report (domain/uv-report {:current {} :hourly [] :daily []})]
    (is (= :unavailable (:level report)))
    (is (nil? (:peak report)))
    (is (nil? (:peak-time report)))
    (is (empty? (:strip report)))
    (is (empty? (:hours report)))
    (is (empty? (:days report)))
    (is (= {:status :unavailable} (:protection report))))
  (testing "a current reading alone still sets the tier"
    (let [report (domain/uv-report {:current {:uv-index 0}})]
      (is (= :low (:level report)))
      (is (= 0 (:current report)))
      (is (= {:status :unavailable} (:protection report))))))

(deftest uv-report-peak-daylight-strip-and-protection-window
  (let [bundle {:current {:time "2026-06-21T12:00" :uv-index 5}
                :hourly [{:time "2026-06-21T12:00" :uv-index 5}
                         {:time "2026-06-21T13:00" :uv-index 7}
                         {:time "2026-06-21T14:00" :uv-index 2}
                         {:time "2026-06-21T15:00" :uv-index 0}]
                :daily [{:date "2026-06-21" :uv-max 7
                         :sunrise "2026-06-21T13:00" :sunset "2026-06-21T14:00"}]}
        report (domain/uv-report bundle)]
    (is (= :moderate (:level report)))
    (is (= 7 (:peak report)))
    (is (= "2026-06-21T13:00" (:peak-time report)))
    (is (= ["2026-06-21T13:00" "2026-06-21T14:00"]
           (mapv :time (:strip report))))
    (is (= {:status :window
            :start "2026-06-21T12:00"
            :end "2026-06-21T14:00"
            :peak 7}
           (:protection report)))
    (is (= [{:date "2026-06-21" :uv-max 7 :label-key :outlook.today}]
           (:days report)))
    (testing "the leading current hour is dropped from the strip list"
      (is (= ["2026-06-21T13:00" "2026-06-21T14:00" "2026-06-21T15:00"]
             (mapv :time (:hours report)))))))

(deftest dew-point-boundaries
  (let [label (fn [dew]
                (:label-key (domain/dew-comfort {:current {:dew-point dew :humidity 55}})))]
    (is (= :dew.unavailable (label nil)))
    (is (= :dew.unavailable (label js/NaN)))
    (is (= :dew.dry (label -5)))
    (is (= :dew.dry (label 4.99)))
    (is (= :dew.comfortable (label 5)))
    (is (= :dew.comfortable (label 12.99)))
    (is (= :dew.slightly-humid (label 13)))
    (is (= :dew.slightly-humid (label 15.99)))
    (is (= :dew.humid (label 16)))
    (is (= :dew.humid (label 18.99)))
    (is (= :dew.very-humid (label 19)))
    (is (= :dew.very-humid (label 21)))
    (is (= :dew.muggy (label 21.01))))
  (testing "readings are passed through, even without a current block"
    (is (= {:dew-point 12 :humidity 80 :label-key :dew.comfortable}
           (domain/dew-comfort {:current {:dew-point 12 :humidity 80}})))
    (is (= {:dew-point nil :humidity nil :label-key :dew.unavailable}
           (domain/dew-comfort {})))))

(defn- rain-rows [pops]
  (mapv (fn [hour pop]
          {:time (str "2026-06-21T" hour ":00")
           :precipitation-probability pop})
        ["12" "13" "14" "15"]
        pops))

(deftest rain-timeline-edge-cases
  (is (= {:hours [] :peak nil} (domain/rain-timeline {})))
  (testing "all-zero or missing precipitation arrays"
    (is (= 0 (:peak (domain/rain-timeline {:hourly (rain-rows [0 0 0 0])}))))
    (is (nil? (:peak (domain/rain-timeline
                      {:hourly (mapv #(select-keys % [:time]) (rain-rows [1 2 3 4]))}))))
    (is (= 30 (:peak (domain/rain-timeline
                      {:hourly (rain-rows [nil 30 nil 5])})))))
  (testing "peak is the maximum ahead of the current hour"
    (let [timeline (domain/rain-timeline
                    {:current {:time "2026-06-21T14:00"}
                     :hourly (rain-rows [1 2 30 40])})]
      (is (= 40 (:peak timeline)))
      (is (= 2 (count (:hours timeline))))))
  (testing "a peak of 100 is kept and a peak of 0 is not dropped"
    (is (= 100 (:peak (domain/rain-timeline {:hourly (rain-rows [0 100 0 0])}))))))

(defn- risk-hour []
  {:time "2026-06-21T12:00" :temperature 18 :precipitation 0 :uv-index 6
   :weather-code 1 :wind-speed 10 :wind-gusts 14 :snowfall 0})

(defn- risk-day []
  {:date "2026-06-21" :weather-code 1 :temp-max 22 :temp-min 12})

(defn- risk-bundle
  ([hour] (risk-bundle hour (risk-day)))
  ([hour day]
   {:current {:time "2026-06-21T12:00" :temperature 18 :humidity 40 :dew-point 4
              :precipitation 0 :weather-code 1 :uv-index 6 :wind-speed 10 :wind-gusts 14}
    :hourly [hour]
    :daily [day]}))

(defn- risk-for [risks hazard]
  (first (filter #(= hazard (:hazard %)) risks)))

(deftest severe-wind-thresholds
  (doseq [[speed expected] [[39.9 nil] [40 :moderate] [59.9 :moderate]
                            [60 :high] [79.9 :high] [80 :severe]]]
    (let [risks (domain/severe-risks
                 (risk-bundle (assoc (risk-hour) :wind-speed speed :wind-gusts 14)) :c)]
      (is (= expected (some-> (risk-for risks :wind) :severity)) (str "speed " speed))))
  (doseq [[gust expected] [[54.9 nil] [55 :moderate] [74.9 :moderate]
                           [75 :high] [99.9 :high] [100 :severe]]]
    (let [risks (domain/severe-risks
                 (risk-bundle (assoc (risk-hour) :wind-speed 10 :wind-gusts gust)) :c)]
      (is (= expected (some-> (risk-for risks :wind) :severity)) (str "gust " gust))))
  (testing "the stronger of speed and gust wins"
    (let [risk (risk-for (domain/severe-risks
                          (risk-bundle (assoc (risk-hour) :wind-speed 60 :wind-gusts 55)) :c) :wind)]
      (is (= :high (:severity risk)))))
  (testing "the wind params carry the strongest gust run"
    (let [bundle {:current {:time "2026-06-21T12:00"}
                  :hourly [{:time "2026-06-21T12:00" :wind-speed 10 :wind-gusts 20}
                           {:time "2026-06-21T13:00" :wind-speed 65 :wind-gusts 90}
                           {:time "2026-06-21T14:00" :wind-speed 62 :wind-gusts 95}
                           {:time "2026-06-21T15:00" :wind-speed 12 :wind-gusts 20}]}
          risk (risk-for (domain/severe-risks bundle :c) :wind)]
      (is (= :high (:severity risk)))
      (is (= {:start "2026-06-21T13:00" :end "2026-06-21T14:00" :gusts "95 km/h"}
             (:params risk))))))

(deftest severe-rain-and-snow-thresholds
  (doseq [[mm expected title] [[3.9 nil nil]
                               [4 :moderate :risks.rain.title]
                               [8 :high :risks.rain.title]
                               [15 :severe :risks.rain.severe-title]]]
    (let [risk (risk-for (domain/severe-risks
                          (risk-bundle (assoc (risk-hour) :precipitation mm)) :c) :rain)]
      (is (= expected (:severity risk)) (str "mm " mm))
      (when risk
        (is (= title (:title-key risk)))
        (is (= (.toFixed mm 1) (get-in risk [:params :rate]))))))
  (doseq [[cm expected] [[0.9 nil] [1 :moderate] [3 :high] [6 :severe]]]
    (let [risk (risk-for (domain/severe-risks
                          (risk-bundle (assoc (risk-hour) :snowfall cm)) :c) :snow)]
      (is (= expected (:severity risk)) (str "cm " cm))
      (when risk
        (is (= (.toFixed cm 1) (get-in risk [:params :rate])))))))

(deftest severe-heat-and-cold-thresholds
  (doseq [[max-temp expected] [[29.9 nil] [30 :moderate] [34.9 :moderate]
                               [35 :high] [39.9 :high] [40 :severe]]]
    (let [risk (risk-for (domain/severe-risks
                          (risk-bundle (risk-hour) (assoc (risk-day) :temp-max max-temp)) :c) :heat)]
      (is (= expected (:severity risk)) (str "max " max-temp))))
  (doseq [[min-temp expected] [[-9.9 nil] [-10 :moderate] [-17.9 :moderate]
                               [-18 :high] [-24.9 :high] [-25 :severe]]]
    (let [risk (risk-for (domain/severe-risks
                          (risk-bundle (risk-hour) (assoc (risk-day) :temp-min min-temp)) :c) :cold)]
      (is (= expected (:severity risk)) (str "min " min-temp))))
  (testing "unit conversion applies to heat and cold readings"
    (let [heat (risk-for (domain/severe-risks
                          (risk-bundle (risk-hour) (assoc (risk-day) :temp-max 40)) :f) :heat)
          cold (risk-for (domain/severe-risks
                          (risk-bundle (risk-hour) (assoc (risk-day) :temp-min -25)) :f) :cold)]
      (is (= "104°" (get-in heat [:params :value])))
      (is (= "-13°" (get-in cold [:params :value]))))
    (let [risk (risk-for (domain/severe-risks
                          (risk-bundle (assoc (risk-hour) :wind-speed 10 :wind-gusts 80)) :f) :wind)]
      (is (= "50 mph" (get-in risk [:params :gusts]))))))

(deftest severe-thunder-tiers
  (is (nil? (risk-for (domain/severe-risks
                       (risk-bundle (assoc (risk-hour) :weather-code 61)) :c) :thunderstorm)))
  (doseq [[code expected title] [[95 :moderate :risks.thunder.title]
                                 [96 :high :risks.thunder.severe-title]
                                 [99 :high :risks.thunder.severe-title]]]
    (let [risk (risk-for (domain/severe-risks
                          (risk-bundle (assoc (risk-hour) :weather-code code)) :c) :thunderstorm)]
      (is (= expected (:severity risk)) (str "code " code))
      (is (= title (:title-key risk)))
      (is (= {:start "2026-06-21T12:00"} (:params risk))))))

(deftest severe-risks-empty-forecasts
  (is (empty? (domain/severe-risks {} :c)))
  (is (empty? (domain/severe-risks {:current {} :hourly [] :daily []} :c)))
  (is (empty? (domain/severe-risks {:current {:time "2026-06-21T12:00"} :hourly []} :c))))

(deftest severe-risks-are-ordered-by-hazard
  (let [risks (domain/severe-risks
               (risk-bundle (assoc (risk-hour)
                                   :wind-speed 80 :wind-gusts 100
                                   :precipitation 15 :snowfall 6 :weather-code 99)
                            (assoc (risk-day) :temp-max 40 :temp-min -25))
               :c)]
    (is (= [:wind :thunderstorm :rain :snow :heat :cold] (mapv :hazard risks)))
    (is (= [:severe :high :severe :severe :severe :severe] (mapv :severity risks)))))

(deftest regional-comparison-edges
  (testing "an absent regional block has nothing to compare"
    (is (nil? (domain/regional-comparison calm :c))))
  (let [with-regional (fn [temp]
                        (assoc calm :regional {:temperature temp
                                               :precipitation 1
                                               :cell-latitude 0 :cell-longitude 0
                                               :model-latitude 0 :model-longitude 0}))]
    (testing "the half-degree dead band"
      (is (= :same (:relation (domain/regional-comparison (with-regional 18.49) :c))))
      (is (= :warmer (:relation (domain/regional-comparison (with-regional 18.5) :c))))
      (is (= :cooler (:relation (domain/regional-comparison (with-regional 17.5) :c))))
      (is (= :same (:relation (domain/regional-comparison (with-regional 17.51) :c)))))
    (testing "delta stays in celsius while the reading follows the unit"
      (let [result (domain/regional-comparison (with-regional 19) :f)]
        (is (= 1 (:delta result)))
        (is (= "66°" (:shown result)))))
    (testing "rainfall delta and grid distance"
      (let [result (domain/regional-comparison
                    (assoc calm :regional {:temperature 18 :precipitation 2.5
                                           :cell-latitude 0 :cell-longitude 0
                                           :model-latitude 0 :model-longitude 1}) :c)]
        (is (= {:primary 0 :model 2.5 :delta 2.5} (:rainfall result)))
        (is (= "111.2" (:grid-distance result)))
        (is (= :same (:relation result))))))
  (testing "missing primary temperature still shows the other reading"
    (let [result (domain/regional-comparison
                  (assoc calm :current {:precipitation 0}
                         :regional {:temperature 21 :precipitation 0}) :c)]
      (is (nil? (:primary result)))
      (is (nil? (:delta result)))
      (is (= :same (:relation result)))
      (is (= "21°" (:shown result)))))
  (testing "non-finite regional temperature is not compared"
    (let [result (domain/regional-comparison (assoc calm :regional {:temperature js/NaN}) :c)]
      (is (nil? (:delta result)))
      (is (nil? (:shown result)))
      (is (= :same (:relation result)))
      (is (= {:primary 0 :model nil :delta nil} (:rainfall result)))
      (is (nil? (:grid-distance result)))))
  (testing "an empty regional map is still compared"
    (let [result (domain/regional-comparison (assoc calm :regional {}) :c)]
      (is (= 18 (:primary result)))
      (is (nil? (:shown result)))
      (is (= :same (:relation result)))
      (is (= {:primary 0 :model nil :delta nil} (:rainfall result))))))
