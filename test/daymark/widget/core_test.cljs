(ns daymark.widget.core-test
  "Fixture comparisons for the widget decision core.

  The same JSON fixtures are consumed by the on-device Rhino tests and by the
  Phase 0 parity captures, so a failure here means a visible widget difference."
  (:require [cljs.test :refer [deftest is testing]]
            [clojure.string :as string]
            [daymark.widget.core :as widget]))

(def ^:private snapshot
  {:unit "celsius" :placeName "London" :fetchedAt 1797171172062
   :condition "Overcast" :aqiLabel "Good"
   :temperatureC 9.8 :feelsLikeC 6.9 :humidity 71
   :windKmh 11.9 :windDirectionDegrees 268 :rainProbability 0
   :rainfallMm 0 :uvIndex 0.1 :aqi 29 :pressureHpa 1019.3
   :visibilityKm 13.08 :weatherCode 3
   :sunrise "2026-12-13T07:57" :sunset "2026-12-13T15:51"
   :hourly [{:time "2026-12-13T14:00" :temperatureC 9.8 :precipitationProbability 0}
            {:time "2026-12-13T15:00" :temperatureC 9.5 :precipitationProbability 0}
            {:time "2026-12-13T16:00" :temperatureC 9.1 :precipitationProbability 0}
            {:time "2026-12-13T17:00" :temperatureC 8.6 :precipitationProbability 0}]})

(def ^:private now 1797171172062)

(defn- render [opts]
  (let [input {:now now
               :options opts
               :stats (string/join "," widget/default-stats)
               :weather snapshot}]
    (widget/render-model {:weather (:weather input)
                          :options (:options input)
                          :stats (:stats input)
                          :now (:now input)})))

(deftest capacity-tiers
  (testing "released v2.5 capacity rules"
    (is (= 2 (widget/capacity 176 124)))
    (is (= 6 (widget/capacity 176 223)))
    (is (= 6 (widget/capacity 368 124)))
    (is (= 6 (widget/capacity 368 194)))
    (is (= 8 (widget/capacity 368 330)))
    (is (= 12 (widget/capacity 368 462)))
    (is (= 6 (widget/capacity 734 262)))))

(deftest compact-widget
  (let [m (render {:width 176 :height 124})]
    (is (= 2 (:capacity m)))
    (is (true? (:compact m)))
    (is (true? (:narrow m)))
    (is (= 8 (:paddingDp m)))
    (is (= 30 (:tempSizeSp m)))
    (is (= "London" (get-in m [:place :text])))
    (is (false? (get-in m [:condition :visible])))
    (is (= "10°" (get-in m [:temp :text])))
    (is (= ["widget_stat_feels_like" "widget_stat_humidity"]
           (map :labelKey (filter :visible (:stats m)))))
    (is (= ["7°" "71%"] (map :value (filter :visible (:stats m)))))
    (is (false? (get-in m [:hourly :visible])))
    (is (false? (get-in m [:footer :visible])))
    (is (false? (get-in m [:status :visible])))))

(deftest wide-widget
  (let [m (render {:width 368 :height 194})]
    (is (= 6 (:capacity m)))
    (is (false? (:compact m)))
    (is (= 14 (:paddingDp m)))
    (is (= 38 (:tempSizeSp m)))
    (is (true? (get-in m [:condition :visible])))
    (is (= "Overcast" (get-in m [:condition :text])))
    (is (= ["7°" "71%" "12 km/h W" "0%" "0.1" "07:57 / 15:51"]
           (map :value (filter :visible (:stats m)))))
    (is (true? (get-in m [:status :visible])))
    (is (= "widget_status_updated" (get-in m [:status :key])))
    (is (= "14:12" (get-in m [:status :arg])))
    (is (false? (get-in m [:hourly :visible])))
    (is (false? (get-in m [:footer :visible])))))

(deftest large-widget-reveals-hourly
  (let [m (render {:width 368 :height 400})]
    (is (= 12 (:capacity m)))
    (is (true? (get-in m [:hourly :visible])))
    (is (= ["14:00" "15:00" "16:00" "17:00"]
           (map :time (get-in m [:hourly :slots]))))
    (is (true? (get-in m [:footer :visible])))))

(deftest stale-and-missing
  (testing "stale is always visible, even compact and narrow"
    (let [stale (assoc snapshot :fetchedAt (- now (* 4 60 60 1000)))
          m (widget/render-model {:weather stale
                                  :options {:width 176 :height 124}
                                  :stats nil :now now})]
      (is (= "widget_status_stale" (get-in m [:status :key])))
      (is (= "10:12" (get-in m [:status :arg])))
      (is (true? (get-in m [:status :visible])))))
  (testing "missing snapshot"
    (let [m (widget/render-model {:weather nil
                                  :options {:width 368 :height 194}
                                  :stats nil :now now})]
      (is (= "widget_status_missing" (get-in m [:status :key])))
      (is (true? (get-in m [:place :isDefault])))
      (is (false? (get-in m [:current :visible])))
      (is (every? (comp not :visible) (:stats m))))))

(deftest formatting-rules
  (is (= "10°" (widget/temperature 9.8 "celsius")))
  (is (= "50°" (widget/temperature 10 "fahrenheit")))
  (is (= "—" (widget/temperature nil "celsius")))
  (is (= "12 km/h W" (widget/wind 11.9 268 "celsius")))
  (is (= "7 mph W" (widget/wind 11.9 268 "fahrenheit")))
  (is (= "0.0 mm" (widget/rainfall 0)))
  (is (= "0.1" (widget/uv 0.1)))
  (is (= "29 Good" (widget/aqi 29 "Good")))
  (is (= "75 Moderate" (widget/aqi 75 nil)))
  (is (= "1019 hPa" (widget/pressure 1019.3)))
  (is (= "13 km" (widget/visibility 13.08)))
  (is (= "8.4 km" (widget/visibility 8.44)))
  (is (= "07:57 / 15:51" (widget/sun "2026-12-13T07:57" "2026-12-13T15:51")))
  (is (= "Overcast" (widget/condition-text "Overcast" 3)))
  (is (= "Rain" (widget/condition-text nil 63)))
  (is (= "Weather unavailable" (widget/condition-text nil nil))))

(deftest statistic-selection-is-honoured
  (testing "order comes from the saved selection"
    (let [m (widget/render-model {:weather snapshot
                                  :options {:width 368 :height 194}
                                  :stats "uv_index,temperature,pressure"
                                  :now now})]
      (is (= ["widget_stat_uv" "widget_stat_pressure"]
             (map :labelKey (filter :visible (:stats m)))))
      (is (= ["0.1" "1019 hPa"] (map :value (filter :visible (:stats m)))))))
  (testing "unknown tokens are dropped and blanks fall back to defaults"
    (is (= widget/default-stats (widget/parse-stats "")))
    (is (= ["uv_index"] (widget/parse-stats "uv_index,nope")))
    (is (= ["uv_index" "wind"] (widget/parse-stats "uv_index,wind,uv_index")))))

(deftest json-entry-point-uses-no-intl
  (let [out (widget/render (js/JSON.stringify
                            (clj->js {:now now
                                      :options {:width 176 :height 124}
                                      :stats "temperature,feels_like"
                                      :weather snapshot})))
        parsed (js->clj (js/JSON.parse out) :keywordize-keys true)]
    (is (= 2 (get parsed :capacity)))
    (is (= "10°" (get-in parsed [:temp :text])))
    (is (= "widget_status_updated" (get-in parsed [:status :key])))))

(deftest corrupt-input-falls-back-to-the-missing-model
  (let [out (widget/render "{not json")
        parsed (js->clj (js/JSON.parse out) :keywordize-keys true)]
    (is (= "widget_status_missing" (get-in parsed [:status :key])))
    (is (= 12 (get parsed :capacity)))
    (is (false? (get parsed :compact)))))

(deftest version-comes-from-the-shared-version
  (is (= "3.0.0" widget/version)))
