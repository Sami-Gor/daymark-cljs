(ns daymark.widget.core-test
  "Fixture comparisons for the widget decision core.

  The same JSON fixtures are consumed by the on-device Rhino tests and by the
  Phase 0 parity captures, so a failure here means a visible widget difference."
  (:require [cljs.test :refer [deftest is testing]]
            [clojure.string :as string]
            [daymark.voice.widget :as voice-widget]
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

(deftest capacity-tier-boundaries
  (testing "the compact tier ends at 220 dp on either axis"
    (is (= 2 (widget/capacity 219 219)))
    (is (= 6 (widget/capacity 220 219)))
    (is (= 6 (widget/capacity 219 220))))
  (testing "the medium tier ends at 340 dp wide and 300 dp tall"
    (is (= 6 (widget/capacity 339 500)))
    (is (= 6 (widget/capacity 368 299)))
    (is (= 8 (widget/capacity 368 300)))
    (is (= 8 (widget/capacity 340 379)))
    (is (= 12 (widget/capacity 340 380)))
    (is (= 12 (widget/capacity 340 500))))
  (testing "degenerate sizes fall through to the largest tier"
    (is (= 12 (widget/capacity 0 0)))
    (is (= 12 (widget/capacity nil nil)))
    (is (= 12 (widget/capacity -10 -10)))
    (is (= 6 (widget/capacity 0 200)))))

(deftest narrow-and-footer-thresholds
  (testing "299 dp wide is narrow and hides the footer and updated status"
    (let [m (render {:width 299 :height 400})]
      (is (= 6 (:capacity m)))
      (is (true? (:narrow m)))
      (is (false? (:compact m)))
      (is (= 14 (:paddingDp m)))
      (is (= 38 (:tempSizeSp m)))
      (is (false? (get-in m [:footer :visible])))
      (is (false? (get-in m [:status :visible])))))
  (testing "300 dp wide is no longer narrow"
    (let [m (render {:width 300 :height 300})]
      (is (= 6 (:capacity m)))
      (is (false? (:narrow m)))
      (is (true? (get-in m [:footer :visible])))
      (is (true? (get-in m [:status :visible])))))
  (testing "299 dp tall hides hourly and the footer but keeps status"
    (let [m (render {:width 368 :height 299})]
      (is (= 6 (:capacity m)))
      (is (false? (get-in m [:hourly :visible])))
      (is (false? (get-in m [:footer :visible])))
      (is (true? (get-in m [:status :visible])))))
  (testing "stale status stays visible on a narrow widget"
    (let [m (widget/render-model {:weather (assoc snapshot :fetchedAt (- now (* 4 60 60 1000)))
                           :options {:width 299 :height 400}
                           :stats nil
                           :now now})]
      (is (= "widget_status_stale" (get-in m [:status :key])))
      (is (true? (get-in m [:status :visible]))))))

(deftest hourly-thresholds
  (testing "hourly appears exactly at 300 dp tall"
    (let [m (render {:width 368 :height 300})]
      (is (= 8 (:capacity m)))
      (is (true? (get-in m [:hourly :visible])))
      (is (= {:time "14:00" :temp "10°" :rain "0%"}
             (first (get-in m [:hourly :slots]))))
      (is (= "widget_next_hours" (get-in m [:hourly :captionKey])))))
  (testing "a zero height is treated as unbounded, not short"
    (let [m (render {:width 400 :height 0})]
      (is (= 12 (:capacity m)))
      (is (true? (get-in m [:hourly :visible])))
      (is (true? (get-in m [:footer :visible])))))
  (testing "stats rows fill two per row up to the capacity"
    (let [m (render {:width 368 :height 300})]
      (is (= [true true true false false false] (mapv :visible (:rows m))))
      (is (= 6 (count (filter :visible (:stats m))))))))

(deftest freshness-boundaries-around-three-hours
  (let [threshold (* 3 60 60 1000)
        at (fn [age]
             (widget/render-model {:weather (assoc snapshot :fetchedAt (- now age))
                            :options {:width 368 :height 194}
                            :stats nil
                            :now now}))]
    (testing "just under and exactly at three hours are still fresh"
      (is (= "widget_status_updated" (get-in (at (dec threshold)) [:status :key])))
      (is (= "widget_status_updated" (get-in (at threshold) [:status :key]))))
    (testing "one millisecond past three hours is stale and visible"
      (let [m (at (inc threshold))]
        (is (= "widget_status_stale" (get-in m [:status :key])))
        (is (true? (get-in m [:status :visible])))))
    (testing "a future fetch time is fresh, not stale"
      (is (= "widget_status_updated" (get-in (at -60000) [:status :key])))))
  (testing "zero, negative, and absent fetch times are missing"
    (doseq [fetched [0 -1 nil]]
      (let [m (widget/render-model {:weather (assoc snapshot :fetchedAt fetched)
                             :options {:width 368 :height 194}
                             :stats nil
                             :now now})]
        (is (= "widget_status_missing" (get-in m [:status :key])) (str "fetchedAt " fetched))
        (is (nil? (get-in m [:status :arg])))
        (is (true? (get-in m [:status :visible])))))))

(defn- rendered [input-json]
  (js->clj (js/JSON.parse (widget/render input-json)) :keywordize-keys true))

(deftest malformed-json-variants-fall-back-to-the-missing-model
  (testing "unparseable input"
    (doseq [input ["{not json" "" nil]]
      (let [m (rendered input)]
        (is (= "widget_status_missing" (get-in m [:status :key])) (str "input " (pr-str input)))
        (is (= 12 (:capacity m)))
        (is (false? (:compact m)))
        (is (true? (get-in m [:place :isDefault])))
        (is (false? (get-in m [:current :visible]))))))
  (testing "valid JSON that is not the expected object"
    (doseq [input ["42" "[]" "\"text\"" "null"]]
      (let [m (rendered input)]
        (is (= "widget_status_missing" (get-in m [:status :key])) (str "input " input))
        (is (= 12 (:capacity m)))
        (is (false? (get-in m [:current :visible]))))))
  (testing "an object without a weather key keeps the requested layout"
    (let [m (rendered (js/JSON.stringify
                       (clj->js {:now now
                                 :options {:width 176 :height 124}
                                 :stats "temperature"})))]
      (is (= "widget_status_missing" (get-in m [:status :key])))
      (is (= 2 (:capacity m)))
      (is (true? (:compact m)))
      (is (true? (get-in m [:status :visible])))))
  (testing "a non-map weather value still reports missing"
    (let [m (rendered "{\"weather\": 7}")]
      (is (= "widget_status_missing" (get-in m [:status :key])))
      (is (= "" (get-in m [:place :text])))
      (is (= "—" (get-in m [:temp :text])))
      (is (= "Weather unavailable" (get-in m [:condition :text]))))))

(deftest temperature-unit-edge-cases
  (testing "nil, NaN, and infinities render an em dash"
    (is (= "—" (widget/temperature nil "celsius")))
    (is (= "—" (widget/temperature js/NaN "celsius")))
    (is (= "—" (widget/temperature js/Infinity "fahrenheit")))
    (is (= "—" (widget/temperature js/-Infinity "celsius"))))
  (testing "celsius rounding, negatives, and half values"
    (is (= "0°" (widget/temperature -0.4 "celsius")))
    (is (= "-9°" (widget/temperature -9.5 "celsius")))
    (is (= "-40°" (widget/temperature -40 "celsius")))
    (is (= "10°" (widget/temperature 9.5 "celsius"))))
  (testing "fahrenheit conversion at fixed points"
    (is (= "32°" (widget/temperature 0 "fahrenheit")))
    (is (= "212°" (widget/temperature 100 "fahrenheit")))
    (is (= "-40°" (widget/temperature -40 "fahrenheit")))
    (is (= "34°" (widget/temperature 1 "fahrenheit"))))
  (testing "an unknown or absent unit is treated as celsius"
    (is (= "-9°" (widget/temperature -9.5 "kelvin")))
    (is (= "-9°" (widget/temperature -9.5 nil)))))

(deftest formatting-non-finite-and-negative-values
  (is (= "—" (widget/percent js/NaN)))
  (is (= "-5%" (widget/percent -5.4)))
  (is (= "—" (widget/wind nil 180 "celsius")))
  (is (= "12 km/h" (widget/wind 11.9 nil "celsius")))
  (is (= "7 mph" (widget/wind 11.9 nil "fahrenheit")))
  (is (= "5 km/h N" (widget/wind 5 359 "celsius")))
  (is (= "5 km/h NE" (widget/wind 5 22.5 "celsius")))
  (is (= "5 km/h W" (widget/wind 5 -90 "celsius")))
  (is (= "—" (widget/rainfall js/NaN)))
  (is (= "-0.4 mm" (widget/rainfall -0.4)))
  (is (= "—" (widget/uv nil)))
  (is (= "—" (widget/visibility js/Infinity)))
  (is (= "0.0 km" (widget/visibility 0)))
  (is (= "10.0 km" (widget/visibility 9.99)))
  (is (= "10 km" (widget/visibility 10)))
  (is (= "—" (widget/pressure nil)))
  (is (= "1020 hPa" (widget/pressure 1019.5)))
  (is (= "—" (widget/aqi nil "Good")))
  (is (= "51 Moderate" (widget/aqi 51 nil)))
  (is (= "45 Good" (widget/aqi 45 "   ")))
  (is (= "—" (widget/sun nil nil)))
  (is (= "07:57 / —" (widget/sun "2026-12-13T07:57" nil)))
  (is (= "— / 15:51" (widget/sun nil "2026-12-13T15:51")))
  (is (= "—" (widget/sun "nope" "nope")))
  (is (= "Clear" (widget/condition-text nil 0)))
  (is (= "Weather" (widget/condition-text nil 1234)))
  (is (= "Overcast" (widget/condition-text "  Overcast  " 0))))

(deftest version-comes-from-the-shared-version
  (is (= "3.0.0" widget/version)))

;; ---------------------------------------------------------------------------
;; Rich v3.0 snapshots — the same view model as the v2.5 weather map
;; ---------------------------------------------------------------------------

(def ^:private rich-forecast
  "The `snapshot` fixture above, expressed as the decoder's forecast shape."
  {:latitude 51.5074
   :longitude -0.1278
   :current {:time "2026-12-13T14:00"
             :temperature 9.8
             :feels-like 6.9
             :humidity 71
             :weather-code 3
             :uv-index 0.1
             :wind-speed 11.9
             :wind-direction 268
             :precipitation 0}
   :hourly [{:time "2026-12-13T14:00" :temperature 9.8 :precipitation-probability 0}
            {:time "2026-12-13T15:00" :temperature 9.5 :precipitation-probability 0}
            {:time "2026-12-13T16:00" :temperature 9.1 :precipitation-probability 0}
            {:time "2026-12-13T17:00" :temperature 8.6 :precipitation-probability 0}]
   :daily [{:date "2026-12-13" :weather-code 3 :temp-max 10.4 :temp-min 4.1
            :sunrise "2026-12-13T07:57" :sunset "2026-12-13T15:51"}]
   :air {:us-aqi 29}})

(defn- rich-snapshot []
  (voice-widget/build-rich-widget-snapshot
   {:place-label "London"
    :forecast rich-forecast
    :locale :en
    :unit :c
    :updated-at (.toISOString (js/Date. now))}))

(defn- render-rich [opts]
  (widget/render-model {:weather (rich-snapshot)
                        :options opts
                        :stats (string/join "," widget/default-stats)
                        :now now}))

(deftest rich-snapshot-matches-the-v25-view-model
  (testing "compact"
    (let [legacy (render {:width 176 :height 124})
          rich (render-rich {:width 176 :height 124})]
      (is (= (:capacity legacy) (:capacity rich)))
      (is (= (get-in legacy [:temp :text]) (get-in rich [:temp :text])))
      (is (= (get-in legacy [:place :text]) (get-in rich [:place :text])))
      (is (= (map (juxt :labelKey :value) (filter :visible (:stats legacy)))
             (map (juxt :labelKey :value) (filter :visible (:stats rich)))))))
  (testing "medium"
    (let [legacy (render {:width 368 :height 194})
          rich (render-rich {:width 368 :height 194})]
      (is (= (get-in legacy [:condition :text]) (get-in rich [:condition :text])))
      (is (= ["widget_stat_feels_like" "widget_stat_humidity" "widget_stat_wind"
              "widget_stat_rain" "widget_stat_uv" "widget_stat_sun"]
             (map :labelKey (filter :visible (:stats rich)))))
      (is (= ["7°" "71%" "12 km/h W" "0%" "0.1" "07:57 / 15:51"]
             (map :value (filter :visible (:stats rich)))))
      (is (= (get-in legacy [:status :key]) (get-in rich [:status :key])))
      (is (= (get-in legacy [:status :arg]) (get-in rich [:status :arg])))
      (is (false? (get-in rich [:hourly :visible])))))
  (testing "large"
    (let [legacy (render {:width 368 :height 400})
          rich (render-rich {:width 368 :height 400})]
      (is (= 12 (:capacity rich)))
      (is (true? (get-in rich [:hourly :visible])))
      (is (= (map (juxt :time :temp :rain) (get-in legacy [:hourly :slots]))
             (map (juxt :time :temp :rain) (get-in rich [:hourly :slots]))))
      (is (= ["14:00" "15:00" "16:00" "17:00"]
             (map :time (get-in rich [:hourly :slots]))))
      (is (= (get-in legacy [:footer :visible]) (get-in rich [:footer :visible]))))))

(deftest rich-snapshot-honours-the-stat-selection
  (let [rich (widget/render-model {:weather (rich-snapshot)
                                   :options {:width 368 :height 194}
                                   :stats "uv_index,pressure,air_quality"
                                   :now now})]
    (is (= ["widget_stat_uv" "widget_stat_pressure" "widget_stat_air"]
           (map :labelKey (filter :visible (:stats rich)))))
    (is (= ["0.1" "—" "29 Good"]
           (map :value (filter :visible (:stats rich))))
        "pressure is not in the forecast payload, so it degrades to an em dash")))

(deftest rich-snapshot-single-stray-field-stays-slim
  (testing "a slim snapshot with one legacy reading keeps the minimal model"
    (let [stray (assoc (voice-widget/build-widget-snapshot
                        {:place-label "London"
                         :forecast nil
                         :locale :en
                         :unit :c
                         :updated-at (.toISOString (js/Date. now))})
                       :temperatureC 9.8)
          m (widget/render-model {:weather stray
                                  :options {:width 368 :height 194}
                                  :stats "feels_like,humidity"
                                  :now now})]
      (is (= "—" (get-in m [:temp :text]))
          "the stray reading is not adopted by the slim rendering path")
      (is (every? (comp not :visible) (:stats m))))))

(deftest rich-snapshot-json-entry-point-keeps-types
  (let [out (widget/render (js/JSON.stringify
                            (clj->js {:now now
                                      :options {:width 368 :height 400}
                                      :stats (string/join "," widget/default-stats)
                                      :weather (rich-snapshot)})))
        parsed (js->clj (js/JSON.parse out) :keywordize-keys true)]
    (is (= 12 (get parsed :capacity)))
    (is (= "10°" (get-in parsed [:temp :text])))
    (is (= "widget_status_updated" (get-in parsed [:status :key])))
    (is (true? (get-in parsed [:hourly :visible])))
    (is (= ["14:00" "15:00" "16:00" "17:00"]
           (map :time (get-in parsed [:hourly :slots]))))
    (is (not (re-find #"(?i)latitude|longitude" out)))))
