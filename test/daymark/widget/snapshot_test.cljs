(ns daymark.widget.snapshot-test
  "v3.0 widget snapshots versus the older v2.5 decoded forecast map.

  `daymark.widget.core/render-model` accepts both shapes, slim and rich. These
  tests pin the adaptation fields, the freshness boundary on `:updatedAtIso`,
  the rich payload contract, and the fact that coordinates never survive the
  trip to the widget view model."
  (:require [cljs.test :refer [deftest is testing]]
            [clojure.string :as str]
            [daymark.voice.widget :as voice-widget]
            [daymark.widget.core :as widget]))

(def ^:private updated-iso "2026-12-12T12:00:00.000Z")
(def ^:private updated-ms 1797076800000)
(def ^:private stale-after-ms (* 3 60 60 1000))

(def ^:private snapshot
  {:placeLabel "  London  "
   :tempFormatted "8°"
   :conditionLabel "Overcast"
   :dayCue "Wet"
   :updatedAtIso updated-iso
   :unit "c"
   :locale "en"
   ;; A stale v2.5 field must not override `:tempFormatted`.
   :temperatureC 99})

(defn- model
  ([weather opts]
   (model weather opts updated-ms))
  ([weather opts now]
   (widget/render-model {:weather weather
                         :options opts
                         :stats "temperature,feels_like,wind"
                         :now now})))

(defn- parsed [input-json]
  (js->clj (js/JSON.parse input-json) :keywordize-keys true))

(def ^:private forecast
  {:latitude 51.5074
   :longitude -0.1278
   :current {:temperature 8 :feels-like 6 :weather-code 3 :uv-index 1}
   :hourly [{:time "2026-12-12T12:00" :temperature 8 :precipitation-probability 80
             :precipitation 1 :uv-index 1 :weather-code 61 :wind-speed 10 :wind-gusts 20 :snowfall 0}]
   :daily [{:date "2026-12-12" :weather-code 61 :temp-max 9 :temp-min 4}]})

;; ---------------------------------------------------------------------------
;; Rich snapshot fixtures
;; ---------------------------------------------------------------------------

(def ^:private rich-forecast
  "A coordinate-free forecast roughly mirroring the v2.5 parity fixture."
  {:latitude 51.5074
   :longitude -0.1278
   :current {:time "2026-12-12T12:00"
             :temperature 8
             :feels-like 6.2
             :humidity 71
             :weather-code 3
             :uv-index 0.4
             :wind-speed 11.9
             :wind-direction 268
             :precipitation 0.4}
   :hourly [{:time "2026-12-12T12:00" :temperature 8 :precipitation-probability 80
             :precipitation 0.4 :uv-index 0.4 :weather-code 61 :wind-speed 11.9}
            {:time "2026-12-12T13:00" :temperature 8.4 :precipitation-probability 65
             :precipitation 0.2 :uv-index 0.5 :weather-code 61}
            {:time "2026-12-12T14:00" :temperature 9.1 :precipitation-probability 40
             :precipitation 0 :uv-index 0.6 :weather-code 3}
            {:time "2026-12-12T15:00" :temperature 9.6 :precipitation-probability 20
             :precipitation 0 :uv-index 0.5 :weather-code 3}
            {:time "2026-12-12T16:00" :temperature 9.2 :precipitation-probability 10
             :precipitation 0 :uv-index 0.2 :weather-code 2}]
   :daily [{:date "2026-12-12" :weather-code 61 :temp-max 10 :temp-min 4
            :sunrise "2026-12-12T07:57" :sunset "2026-12-12T15:51"}
           {:date "2026-12-13" :weather-code 3 :temp-max 11 :temp-min 5}]
   :air {:us-aqi 29 :pm25 5.2 :pm10 9.1}})

(defn- rich-snapshot
  ([]
   (rich-snapshot {}))
  ([overrides]
   (voice-widget/build-rich-widget-snapshot
    (merge {:place-label "London"
            :forecast rich-forecast
            :locale :en
            :unit :c
            :updated-at updated-iso}
           overrides))))

;; ---------------------------------------------------------------------------
;; Slim v3.0 snapshots — unchanged behaviour
;; ---------------------------------------------------------------------------

(deftest v3-snapshot-adapts-place-condition-and-temperature
  (let [m (model snapshot {:width 368 :height 194})]
    (testing "place label is trimmed and preferred over a v2.5 place name"
      (is (= "London" (get-in m [:place :text])))
      (is (false? (get-in m [:place :isDefault]))))
    (testing "formatted temperature is passed through, not recomputed"
      (is (= "8°" (get-in m [:temp :text]))))
    (testing "condition label is mapped onto the condition row"
      (is (= "Overcast" (get-in m [:condition :text])))
      (is (true? (get-in m [:condition :visible]))))
    (testing "the snapshot only exposes the temperature statistic"
      (is (true? (get-in m [:current :visible])))
      (is (every? (comp not :visible) (:stats m)))
      (is (every? (comp not :visible) (:rows m))))
    (testing "day cue is not part of the view model"
      (is (not (contains? m :dayCue))))
    (testing "fresh ISO timestamp is reported as an update"
      (is (= "widget_status_updated" (get-in m [:status :key])))
      (is (true? (get-in m [:status :visible]))))))

(deftest v25-map-path-ignores-snapshot-only-fields
  (let [map-weather {:placeName "London"
                     :temperatureC 9.8
                     :tempFormatted "99°"
                     :condition "Overcast"
                     :fetchedAt updated-ms
                     :unit "celsius"}
        m (model map-weather {:width 368 :height 194})]
    (is (= "10°" (get-in m [:temp :text])))
    (is (= "London" (get-in m [:place :text])))
    (is (= 6 (:capacity m)))
    (is (seq (filter :visible (:stats m))))))

(deftest v3-snapshot-unit-tags
  (testing "fahrenheit and celsius tags ride along without reformatting"
    (doseq [unit ["f" "c"]]
      (let [m (model (assoc snapshot :unit unit :tempFormatted "46°")
                     {:width 368 :height 194})]
        (is (= "46°" (get-in m [:temp :text])) (str "unit " unit))
        (is (= 6 (:capacity m))))))
  (testing "a snapshot without a formatted temperature degrades to an em dash"
    (let [m (model (dissoc snapshot :tempFormatted) {:width 368 :height 194})]
      (is (= "—" (get-in m [:temp :text])))
      (is (true? (get-in m [:current :visible]))))))

(deftest v3-snapshot-freshness-boundaries
  (let [at (fn [now] (model snapshot {:width 368 :height 194} now))]
    (is (= "widget_status_updated"
           (get-in (at (+ updated-ms (dec stale-after-ms))) [:status :key])))
    (is (= "widget_status_updated"
           (get-in (at (+ updated-ms stale-after-ms)) [:status :key])))
    (is (= "widget_status_stale"
           (get-in (at (+ updated-ms (inc stale-after-ms))) [:status :key])))
    (is (= "widget_status_updated"
           (get-in (at (- updated-ms 60000)) [:status :key]))))
  (testing "an absent or unparseable ISO timestamp is missing"
    (doseq [iso [nil "" "not-a-date"]]
      (let [m (model (assoc snapshot :updatedAtIso iso) {:width 368 :height 194})]
        (is (= "widget_status_missing" (get-in m [:status :key])) (str "iso " (pr-str iso)))
        (is (true? (get-in m [:status :visible])))))))

(deftest v3-snapshot-missing-values-degrade-safely
  (testing "blank place falls back to the default label"
    (doseq [label [nil "" "   "]]
      (let [m (model (assoc snapshot :placeLabel label) {:width 368 :height 194})]
        (is (= "" (get-in m [:place :text])) (str "label " (pr-str label)))
        (is (true? (get-in m [:place :isDefault]))))))
  (testing "blank condition falls back to the weather-code text"
    (let [m (model (assoc snapshot :conditionLabel "   ") {:width 368 :height 194})]
      (is (= "Weather unavailable" (get-in m [:condition :text])))))
  (testing "a snapshot with only a place label still renders"
    (let [m (model {:placeLabel "Nowhere"} {:width 176 :height 124})]
      (is (= "Nowhere" (get-in m [:place :text])))
      (is (= "—" (get-in m [:temp :text])))
      (is (= 2 (:capacity m)))
      (is (true? (:compact m)))
      (is (false? (get-in m [:condition :visible]))))))

(deftest built-snapshot-is-accepted-directly-by-render-model
  (let [snap (voice-widget/build-widget-snapshot
              {:place-label "London"
               :forecast forecast
               :locale :fr
               :unit :c
               :updated-at updated-iso})
        now (.parse js/Date (:updatedAtIso snap))
        m (widget/render-model {:weather snap
                                :options {:width 368 :height 194}
                                :stats "uv_index,pressure"
                                :now now})]
    (is (= voice-widget/snapshot-keys (vec (keys snap))))
    (is (= "London" (get-in m [:place :text])))
    (is (= (:tempFormatted snap) (get-in m [:temp :text])))
    (is (= (:conditionLabel snap) (get-in m [:condition :text])))
    (is (= "widget_status_updated" (get-in m [:status :key])))
    (is (every? (comp not :visible) (:stats m)))))

;; ---------------------------------------------------------------------------
;; Rich v3.0 snapshot — payload contract
;; ---------------------------------------------------------------------------

(deftest rich-snapshot-keys-are-a-superset-of-the-slim-contract
  (is (= 7 (count voice-widget/snapshot-keys))
      "the slim wire contract stays seven strings")
  (is (= voice-widget/snapshot-keys
         (vec (take 7 voice-widget/rich-snapshot-keys)))
      "the rich payload starts with the slim keys in the same order")
  (is (< 7 (count voice-widget/rich-snapshot-keys)))
  (is (not= voice-widget/snapshot-keys voice-widget/rich-snapshot-keys)
      "the rich key list must not replace or mutate the slim one"))

(deftest rich-snapshot-contract
  (let [snap (rich-snapshot)]
    (testing "wire order and completeness"
      (is (= voice-widget/rich-snapshot-keys (vec (keys snap)))))
    (testing "the seven slim fields stay display strings"
      (doseq [key voice-widget/snapshot-keys]
        (is (string? (get snap key)) (str key " must stay a string"))))
    (testing "readings keep their numeric type"
      (doseq [key [:temperatureC :feelsLikeC :humidity :windKmh
                   :windDirectionDegrees :rainProbability :rainfallMm
                   :uvIndex :aqi]]
        (is (number? (get snap key)) (str key " must stay a number"))))
    (testing "the aqi band is carried as words, the way core expects"
      (is (= "Good" (:aqiLabel snap))))
    (testing "sun times stay API strings so core owns the clock formatting"
      (is (= "2026-12-12T07:57" (:sunrise snap)))
      (is (= "2026-12-12T15:51" (:sunset snap)))
      (is (= 3 (:weatherCode snap))))
    (testing "hourly stays a vector of three-field slots"
      (is (vector? (:hourly snap)))
      (is (= 5 (count (:hourly snap))))
      (is (= ["2026-12-12T12:00" "2026-12-12T13:00" "2026-12-12T14:00"
              "2026-12-12T15:00" "2026-12-12T16:00"]
             (map :time (:hourly snap))))
      (is (= [8 8.4 9.1 9.6 9.2] (map :temperatureC (:hourly snap))))
      (is (= [80 65 40 20 10] (map :precipitationProbability (:hourly snap))))
      (is (every? #(= #{:time :temperatureC :precipitationProbability}
                      (set (keys %)))
                  (:hourly snap))))
    (testing "readings the forecast does not carry stay nil, not invented"
      (is (nil? (:pressureHpa snap)))
      (is (nil? (:visibilityKm snap))))
    (testing "no forbidden key survives"
      (is (not-any? voice-widget/forbidden-keys (keys snap))))))

(deftest rich-snapshot-degrades-on-missing-input
  (let [snap (rich-snapshot {:forecast nil :updated-at nil})]
    (is (= voice-widget/rich-snapshot-keys (vec (keys snap))))
    (is (= "—" (:tempFormatted snap)))
    (is (= "" (:updatedAtIso snap)))
    (is (= "c" (:unit snap)))
    (is (= [] (:hourly snap)))
    (doseq [key [:temperatureC :feelsLikeC :humidity :windKmh :rainProbability
                 :rainfallMm :uvIndex :aqi :pressureHpa :visibilityKm
                 :weatherCode :sunrise :sunset]]
      (is (nil? (get snap key)) (str key " must be nil without a forecast"))))
  (testing "a non-map input still produces the fixed key set"
    (let [snap (voice-widget/build-rich-widget-snapshot "nonsense")]
      (is (= voice-widget/rich-snapshot-keys (vec (keys snap))))
      (is (every? string? (map #(get snap %) voice-widget/snapshot-keys))))))

(deftest rich-snapshot-hourly-window-is-bounded
  (let [many (vec (for [hour (range 20)]
                    {:time (str "2026-12-12T" (if (< hour 10) "0" "") hour ":00")
                     :temperature 8 :precipitation-probability 10}))
        snap (rich-snapshot {:forecast (assoc rich-forecast :hourly many)})]
    (is (= 8 (count (:hourly snap))))
    (is (= "2026-12-12T12:00" (:time (first (:hourly snap))))
        "the window starts at the current forecast hour")))

(deftest rich-snapshot-unit-tags-hand-the-raw-reading-over
  (let [snap (rich-snapshot {:unit :f})]
    (is (= "f" (:unit snap)))
    (is (= 8 (:temperatureC snap)) "celsius is stored raw, never converted")
    (is (= "46°" (:tempFormatted snap)))
    (let [m (model snap {:width 368 :height 194})]
      (is (= "46°" (get-in m [:temp :text]))))))

;; ---------------------------------------------------------------------------
;; Rich v3.0 snapshot — rendering at each size
;; ---------------------------------------------------------------------------

(deftest rich-snapshot-renders-statistics-at-medium-size
  (let [snap (rich-snapshot)
        now (.parse js/Date (:updatedAtIso snap))
        m (widget/render-model {:weather snap
                                :options {:width 368 :height 194}
                                :stats nil
                                :now now})]
    (testing "the slim fields still drive place, temperature, and condition"
      (is (= "London" (get-in m [:place :text])))
      (is (= "8°" (get-in m [:temp :text])))
      (is (= "Overcast" (get-in m [:condition :text]))))
    (testing "the default statistics render from the snapshot readings"
      (is (= ["widget_stat_feels_like" "widget_stat_humidity" "widget_stat_wind"
              "widget_stat_rain" "widget_stat_uv" "widget_stat_sun"]
             (map :labelKey (filter :visible (:stats m)))))
      (is (= ["6°" "71%" "12 km/h W" "80%" "0.4" "07:57 / 15:51"]
             (map :value (filter :visible (:stats m))))))
    (testing "a medium widget still hides hourly and the footer"
      (is (= 6 (:capacity m)))
      (is (false? (get-in m [:hourly :visible])))
      (is (false? (get-in m [:footer :visible]))))
    (testing "freshness comes from the ISO stamp"
      (is (= "widget_status_updated" (get-in m [:status :key])))
      (is (true? (get-in m [:status :visible]))))))

(deftest rich-snapshot-renders-hourly-at-large-size
  (let [snap (rich-snapshot)
        now (.parse js/Date (:updatedAtIso snap))
        large (widget/render-model {:weather snap
                                    :options {:width 368 :height 462}
                                    :stats "temperature,feels_like,hourly"
                                    :now now})
        medium (widget/render-model {:weather snap
                                     :options {:width 368 :height 194}
                                     :stats "temperature,feels_like,hourly"
                                     :now now})]
    (testing "the large tier shows four upcoming hours"
      (is (= 12 (:capacity large)))
      (is (true? (get-in large [:hourly :visible])))
      (is (= ["12:00" "13:00" "14:00" "15:00"]
             (map :time (get-in large [:hourly :slots]))))
      (is (= ["8°" "8°" "9°" "10°"] (map :temp (get-in large [:hourly :slots]))))
      (is (= ["80%" "65%" "40%" "20%"]
             (map :rain (get-in large [:hourly :slots]))))
      (is (= "widget_next_hours" (get-in large [:hourly :captionKey])))
      (is (true? (get-in large [:footer :visible]))))
    (testing "the height threshold, not only the capacity, gates hourly"
      (is (= 6 (:capacity medium)))
      (is (false? (get-in medium [:hourly :visible]))))))

(deftest rich-snapshot-renders-air-and-second-tier-statistics
  (let [snap (rich-snapshot)
        now (.parse js/Date (:updatedAtIso snap))
        m (widget/render-model {:weather snap
                                :options {:width 368 :height 462}
                                :stats "temperature,air_quality,pressure,visibility,rainfall,humidity,wind,uv_index"
                                :now now})]
    (is (= ["widget_stat_air" "widget_stat_pressure" "widget_stat_visibility"
            "widget_stat_rainfall" "widget_stat_humidity" "widget_stat_wind"
            "widget_stat_uv"]
           (map :labelKey (filter :visible (:stats m)))))
    (testing "air quality uses the carried band, pressure and visibility degrade"
      (is (= ["29 Good" "—" "—" "0.4 mm" "71%" "12 km/h W" "0.4"]
             (map :value (filter :visible (:stats m))))))))

(deftest rich-snapshot-compact-size
  (let [snap (rich-snapshot)
        now (.parse js/Date (:updatedAtIso snap))
        m (widget/render-model {:weather snap
                                :options {:width 176 :height 124}
                                :stats nil
                                :now now})]
    (is (= 2 (:capacity m)))
    (is (true? (:compact m)))
    (is (= ["widget_stat_feels_like" "widget_stat_humidity"]
           (map :labelKey (filter :visible (:stats m)))))
    (is (= ["6°" "71%"] (map :value (filter :visible (:stats m)))))
    (is (false? (get-in m [:condition :visible])))
    (is (false? (get-in m [:hourly :visible])))
    (is (false? (get-in m [:status :visible])))))

(deftest slim-snapshot-still-renders-the-minimal-model
  (let [slim (voice-widget/build-widget-snapshot
              {:place-label "London"
               :forecast rich-forecast
               :locale :en
               :unit :c
               :updated-at updated-iso})
        now (.parse js/Date (:updatedAtIso slim))
        m (widget/render-model {:weather slim
                                :options {:width 368 :height 462}
                                :stats "feels_like,humidity,wind,hourly"
                                :now now})]
    (is (= voice-widget/snapshot-keys (vec (keys slim))))
    (is (= "8°" (get-in m [:temp :text])))
    (is (true? (get-in m [:current :visible])))
    (is (every? (comp not :visible) (:stats m))
        "a slim snapshot ignores the saved stat selection")
    (is (every? (comp not :visible) (:rows m)))
    (is (false? (get-in m [:hourly :visible])))
    (is (= [] (get-in m [:hourly :slots])))))

(deftest legacy-v25-map-still-renders-unchanged
  (let [map-weather {:placeName "London"
                     :condition "Overcast"
                     :fetchedAt updated-ms
                     :unit "celsius"
                     :temperatureC 8
                     :feelsLikeC 6.2
                     :humidity 71
                     :windKmh 11.9
                     :windDirectionDegrees 268
                     :rainProbability 80
                     :rainfallMm 0.4
                     :uvIndex 0.4
                     :aqi 29
                     :aqiLabel "Good"
                     :weatherCode 3
                     :sunrise "2026-12-12T07:57"
                     :sunset "2026-12-12T15:51"
                     :hourly [{:time "2026-12-12T12:00" :temperatureC 8
                               :precipitationProbability 80}
                              {:time "2026-12-12T13:00" :temperatureC 8.4
                               :precipitationProbability 65}
                              {:time "2026-12-12T14:00" :temperatureC 9.1
                               :precipitationProbability 40}
                              {:time "2026-12-12T15:00" :temperatureC 9.6
                               :precipitationProbability 20}]}
        rich (rich-snapshot)
        now (.parse js/Date (:updatedAtIso rich))
        render (fn [weather]
                 (widget/render-model {:weather weather
                                       :options {:width 368 :height 462}
                                       :stats nil
                                       :now now}))
        legacy (render map-weather)
        enriched (render rich)]
    (testing "the v2.5 map keeps its own formatting path"
      (is (= "8°" (get-in legacy [:temp :text])))
      (is (= "London" (get-in legacy [:place :text]))))
    (testing "a rich snapshot renders exactly like the legacy map"
      (doseq [path [[:place :text] [:temp :text] [:condition :text]
                    [:status :key] [:status :arg] [:capacity]
                    [:hourly :visible] [:footer :visible]]]
        (is (= (get-in legacy path) (get-in enriched path)) (pr-str path)))
      (is (= (map (juxt :labelKey :value) (filter :visible (:stats legacy)))
             (map (juxt :labelKey :value) (filter :visible (:stats enriched)))))
      (is (= (map (juxt :time :temp :rain) (get-in legacy [:hourly :slots]))
             (map (juxt :time :temp :rain) (get-in enriched [:hourly :slots])))))))

;; ---------------------------------------------------------------------------
;; Coordinates never travel
;; ---------------------------------------------------------------------------

(def ^:private sentinel-lat 51.5074357)
(def ^:private sentinel-lon -0.1278123)
(def ^:private sentinel "COORD-LEAK-9f3a")

(def ^:private sentinel-forecast
  (-> rich-forecast
      (assoc :latitude sentinel-lat
             :longitude sentinel-lon
             :lat sentinel-lat
             :lon sentinel-lon
             :coordinate-label sentinel
             :place-name sentinel
             :timezone "Europe/London")
      (assoc-in [:current :latitude] sentinel-lat)
      (assoc-in [:current :longitude] sentinel-lon)
      (assoc-in [:daily 0 :latitude] sentinel-lat)
      (update :hourly
              (fn [hours]
                (mapv #(assoc % :latitude sentinel-lat :longitude sentinel-lon) hours)))
      (assoc :air {:us-aqi 29 :latitude sentinel-lat :longitude sentinel-lon})))

(deftest rich-snapshot-keeps-coordinates-out-of-keys-and-values
  (let [snap (voice-widget/build-rich-widget-snapshot
              {:place-label "London"
               :forecast sentinel-forecast
               :locale :en
               :unit :c
               :updated-at updated-iso
               :latitude sentinel-lat
               :longitude sentinel-lon
               :lat sentinel-lat
               :lon sentinel-lon})
        rendered (pr-str snap)
        keys-as-text (str/join " " (map name (keys snap)))]
    (testing "the key set is exactly the coordinate-free payload"
      (is (= voice-widget/rich-snapshot-keys (vec (keys snap))))
      (is (not-any? voice-widget/forbidden-keys (keys snap)))
      (is (not (re-find #"(?i)lat|lon" keys-as-text))))
    (testing "no coordinate value is echoed, anywhere"
      (is (not (str/includes? rendered (str sentinel-lat))))
      (is (not (str/includes? rendered (str sentinel-lon))))
      (is (not (str/includes? rendered sentinel)))
      (is (not (str/includes? rendered "Europe/London")))
      (is (not (re-find #"(?i)latitude|longitude" rendered))))
    (testing "hourly slots carry only time and the two readings"
      (is (seq (:hourly snap)))
      (is (every? #(= #{:time :temperatureC :precipitationProbability}
                      (set (keys %)))
                  (:hourly snap))))))

(deftest rich-snapshot-render-output-has-no-coordinates
  (let [snap (voice-widget/build-rich-widget-snapshot
              {:place-label "London"
               :forecast sentinel-forecast
               :locale :en
               :unit :c
               :updated-at updated-iso})
        now (.parse js/Date (:updatedAtIso snap))
        out (widget/render
             (js/JSON.stringify
              (clj->js {:now now
                        :options {:width 368 :height 462}
                        :stats ""
                        :weather snap})))
        m (parsed out)]
    (is (= "London" (get-in m [:place :text])))
    (is (= "8°" (get-in m [:temp :text])))
    (is (true? (get-in m [:hourly :visible])))
    (is (not (str/includes? out (str sentinel-lat))))
    (is (not (str/includes? out (str sentinel-lon))))
    (is (not (str/includes? out sentinel)))
    (is (not (re-find #"(?i)latitude|longitude|\blat\b|\blon\b" out)))))

(deftest rich-snapshot-json-round-trip
  (let [snap (rich-snapshot)
        round-tripped (parsed (js/JSON.stringify (clj->js snap)))]
    (is (= (set (keys snap)) (set (keys round-tripped))))
    (is (= (count snap) (count round-tripped)))
    (is (= (:temperatureC snap) (:temperatureC round-tripped)))
    (is (= (:hourly snap) (:hourly round-tripped)))
    (testing "the decoded snapshot still renders as rich"
      (let [now (.parse js/Date (:updatedAtIso round-tripped))
            m (widget/render-model {:weather round-tripped
                                    :options {:width 368 :height 194}
                                    :stats nil
                                    :now now})]
        (is (= ["6°" "71%" "12 km/h W" "80%" "0.4" "07:57 / 15:51"]
               (map :value (filter :visible (:stats m)))))
        (is (false? (get-in m [:hourly :visible])))))))

(deftest rich-snapshot-with-null-readings-still-renders
  (let [snap (parsed (js/JSON.stringify
                      (clj->js (rich-snapshot {:forecast nil
                                               :updated-at nil}))))
        now updated-ms
        m (widget/render-model {:weather snap
                                :options {:width 368 :height 194}
                                :stats "feels_like,humidity,wind,air_quality"
                                :now now})]
    (is (= "—" (get-in m [:temp :text])))
    (is (= ["—" "—" "—" "—"] (map :value (filter :visible (:stats m)))))
    (is (= "widget_status_missing" (get-in m [:status :key])))
    (is (false? (get-in m [:hourly :visible])))))
