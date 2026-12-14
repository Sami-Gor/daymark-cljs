(ns daymark.voice.widget
  "Coordinate-free snapshot for the Android home-screen widget.

   The snapshot is the only weather state the widget stores. `build-widget-snapshot`
   is the slim v3.0 contract: a fixed set of seven display strings.
   `build-rich-widget-snapshot` is the same seven strings plus the coordinate-free
   statistics and hourly slots `daymark.widget.core` renders, so a fresh install
   lights up every widget size without the v2.5 fallback.

   `:lat`, `:lon`, `:latitude`, and `:longitude` are never copied, including
   when they arrive on the forecast or beside it. Nothing coordinate-derived is
   derived either: only the forecast's own readings leave this namespace."
  (:require [cljs.spec.alpha :as s]
            [daymark.i18n.core :as i18n]
            [daymark.weather.domain :as domain]))

(def snapshot-keys
  "Fields the Android widget is allowed to store, in wire order."
  [:placeLabel :tempFormatted :conditionLabel :dayCue :updatedAtIso :unit :locale])

(def rich-snapshot-keys
  "The rich v3.0 payload, in wire order.

   The first seven entries are exactly `snapshot-keys`, so a rich snapshot is a
   strict superset of the slim one and older readers keep working. `:hourly` is a
   vector of `{:time :temperatureC :precipitationProbability}`. Numbers are raw
   (unrounded, unformatted) so `daymark.widget.core` owns display formatting."
  (into snapshot-keys
        [:temperatureC :feelsLikeC :humidity :windKmh :windDirectionDegrees
         :rainProbability :rainfallMm :uvIndex :aqi :aqiLabel :pressureHpa
         :visibilityKm :weatherCode :sunrise :sunset :hourly]))

(def forbidden-keys
  "Keys that must not appear on a widget snapshot, whatever the caller passed."
  #{:lat :lon :latitude :longitude})

(defn- as-name
  "Widget wire value for a locale or unit. Non-names fall back so an arbitrary
   input map still produces a snapshot."
  [value fallback]
  (cond
    (keyword? value) (name value)
    (symbol? value) (name value)
    (string? value) value
    :else fallback))

(defn build-widget-snapshot
  "Only the fields the widget is allowed to store.

   `input` may be any map. Missing forecast data becomes empty strings and
   the neutral day cue. Keys other than the seven in `snapshot-keys` are
   dropped, and `forbidden-keys` are never copied from the input or the
   forecast. The function does not throw."
  [input]
  (let [input (if (map? input) input {})
        forecast (let [forecast (:forecast input)]
                   (when (map? forecast) forecast))
        current (let [current (:current forecast)]
                  (when (map? current) current))
        locale (:locale input)
        unit (:unit input)
        cue (try
              (domain/day-cue forecast)
              (catch :default _
                {:label-key :day-cue.cloud}))
        label-key (or (:label-key cue) :day-cue.cloud)]
    (select-keys
     {:placeLabel (let [label (:place-label input)]
                    (if (string? label) label ""))
      :tempFormatted (or (try
                           (domain/display-temp (:temperature current) unit)
                           (catch :default _ nil))
                         "—")
      :conditionLabel (or (try
                            (i18n/t locale (or (domain/condition-key (:weather-code current))
                                               :conditions.changeable))
                            (catch :default _ nil))
                          "")
      :dayCue (or (try
                    (i18n/t locale label-key)
                    (catch :default _ nil))
                  "")
      :updatedAtIso (let [updated (:updated-at input)]
                      (if (string? updated) updated ""))
      :unit (as-name unit "c")
      :locale (as-name locale "en")}
     snapshot-keys)))

(s/fdef build-widget-snapshot
  :args (s/cat :input any?)
  :ret (s/and map?
              #(= snapshot-keys (vec (keys %)))
              #(not-any? forbidden-keys (keys %))))

;; ---------------------------------------------------------------------------
;; Rich snapshot — the slim contract plus the statistics the widget renders.
;; ---------------------------------------------------------------------------

(def ^:private max-hourly-slots 8)

(defn- finite-number
  "A finite JavaScript number, or nil. Keeps non-numbers out of the payload."
  [value]
  (when (and (number? value) (js/Number.isFinite value))
    value))

(defn- first-finite
  "The first finite number in `values`, or nil."
  [values]
  (some finite-number values))

(defn- forecast-of [input]
  (let [forecast (:forecast input)]
    (when (map? forecast) forecast)))

(defn- map-only [value]
  (when (map? value) value))

(defn- vector-only [value]
  (if (vector? value) value []))

(defn- aqi-label
  "English band for a US AQI reading. Mirrors `daymark.widget.core`'s bands so
   the widget shows the same words whether the label is stored or derived."
  [value]
  (when (finite-number value)
    (cond
      (<= value 50) "Good"
      (<= value 100) "Moderate"
      (<= value 150) "Sensitive"
      (<= value 200) "Unhealthy"
      (<= value 300) "Very unhealthy"
      :else "Hazardous")))

(defn- hourly-slots
  "Upcoming hourly readings in the widget's slot shape.

   Only `:time`, `:temperatureC`, and `:precipitationProbability` survive, so
   nothing else on the provider's hourly rows can reach the widget. Rows are
   kept from the current forecast hour onwards when that hour is known."
  [current hourly]
  (let [rows (filter #(and (map? %) (string? (:time %))) hourly)
        now (:time current)
        rows (if (string? now)
               (let [upcoming (filter #(>= (compare (:time %) now) 0) rows)]
                 (if (seq upcoming) upcoming rows))
               rows)]
    (vec (take max-hourly-slots
               (map (fn [hour]
                      {:time (:time hour)
                       :temperatureC (finite-number (:temperature hour))
                       :precipitationProbability
                       (finite-number (:precipitation-probability hour))})
                    rows)))))

(defn build-rich-widget-snapshot
  "The slim snapshot plus coordinate-free statistics and hourly slots.

   Takes the same `input` map as `build-widget-snapshot` — `:place-label`,
   `:forecast`, `:locale`, `:unit`, `:updated-at` — and adds the readings
   `daymark.widget.core` formats. Reading types are preserved: numbers stay
   numbers and `:hourly` stays a vector, so the Android side must store the
   payload as JSON rather than as flat strings.

   Unavailable readings are `nil` rather than invented, and the slim fields are
   produced by `build-widget-snapshot` itself so they never drift. Coordinates
   and any coordinate-derived value are never read, copied, or computed."
  [input]
  (let [input (if (map? input) input {})
        forecast (forecast-of input)
        current (map-only (:current forecast))
        hourly (vector-only (:hourly forecast))
        daily (vector-only (:daily forecast))
        day (map-only (first daily))
        air (map-only (:air forecast))
        slim (build-widget-snapshot input)
        code (or (finite-number (:weather-code current))
                 (first-finite (map :weather-code hourly))
                 (finite-number (:weather-code day)))
        aqi-value (finite-number (:us-aqi air))
        locale (:locale input)
        rich (assoc slim
            :conditionLabel (or (try
                                  (i18n/t locale (or (domain/condition-key code)
                                                     :conditions.changeable))
                                  (catch :default _ nil))
                                (:conditionLabel slim))
            :temperatureC (finite-number (:temperature current))
            :feelsLikeC (finite-number (:feels-like current))
            :humidity (finite-number (:humidity current))
            :windKmh (or (finite-number (:wind-speed current))
                         (first-finite (map :wind-speed hourly)))
            :windDirectionDegrees (finite-number (:wind-direction current))
            :rainProbability (or (finite-number (:precipitation-probability current))
                                 (first-finite (map :precipitation-probability hourly))
                                 (finite-number (:precipitation-probability day)))
            :rainfallMm (or (finite-number (:precipitation current))
                            (first-finite (map :precipitation hourly)))
            :uvIndex (or (finite-number (:uv-index current))
                         (first-finite (map :uv-index hourly)))
            :aqi aqi-value
            :aqiLabel (aqi-label aqi-value)
            ;; The decoded forecast has no pressure or visibility reading yet;
            ;; the keys stay for forward compatibility and degrade to an em dash.
            :pressureHpa (finite-number (:pressure-hpa current))
            :visibilityKm (finite-number (:visibility-km current))
            :weatherCode code
            :sunrise (let [value (:sunrise day)] (when (string? value) value))
            :sunset (let [value (:sunset day)] (when (string? value) value))
            :hourly (hourly-slots current hourly))]
    ;; `array-map` keeps `rich-snapshot-keys` as the wire order; a hash map
    ;; would reorder twenty-odd keys unpredictably.
    (apply array-map
           (mapcat (fn [key] [key (get rich key)]) rich-snapshot-keys))))

(s/fdef build-rich-widget-snapshot
  :args (s/cat :input any?)
  :ret (s/and map?
              #(= rich-snapshot-keys (vec (keys %)))
              #(not-any? forbidden-keys (keys %))
              #(every? string? (map (fn [k] (get % k)) snapshot-keys))))
