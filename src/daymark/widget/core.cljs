(ns daymark.widget.core
  "Daymark Android widget decision core.

  Pure, side-effect free: JSON snapshot + widget options + statistic selection in,
  widget view model out. No DOM, no Intl, no Date formatting APIs beyond the
  epoch accessor trio, so the module runs unchanged on Rhino inside the widget
  receiver and on the JVM/node test runner."
  (:require [clojure.string :as string]
            [daymark.version]))

;; ---------------------------------------------------------------------------
;; Formatting primitives — mirrors the released v2.5 WidgetFormatter.
;; ---------------------------------------------------------------------------

(def ^:private stale-after-ms (* 3 60 60 1000))

(defn- finite? [x]
  (and (number? x) (js/isFinite x)))

(defn- round [x] (.round js/Math x))

(defn- pad2 [n]
  (if (< n 10) (str "0" n) (str n)))

(defn clock-time
  "HH:mm from epoch milliseconds, in the device default time zone.
  Uses only Date getters — deliberately not Intl or toLocaleTimeString."
  [epoch-ms]
  (when (and (finite? epoch-ms) (pos? epoch-ms))
    (let [d (js/Date. epoch-ms)]
      (str (pad2 (.getHours d)) ":" (pad2 (.getMinutes d))))))

(defn- clock-from-api [api-time]
  (when (and (string? api-time) (>= (count api-time) 16))
    (let [sep (.indexOf api-time "T")]
      (when (and (not= sep -1) (>= (count api-time) (+ sep 6)))
        (subs api-time (inc sep) (+ sep 6))))))

(defn fahrenheit? [unit] (= "fahrenheit" unit))

(defn temperature [celsius unit]
  (if-not (finite? celsius)
    "—"
    (str (round (if (fahrenheit? unit) (+ (* celsius (/ 9 5)) 32) celsius)) "°")))

(defn percent [value]
  (if-not (finite? value) "—" (str (round value) "%")))

(defn- compass [degrees]
  (if-not (finite? degrees)
    ""
    (let [points ["N" "NE" "E" "SE" "S" "SW" "W" "NW"]
          normalised (mod degrees 360)
          index (int (mod (round (/ (+ normalised 360) 45)) 8))]
      (nth points index))))

(defn wind [speed-kmh degrees unit]
  (if-not (finite? speed-kmh)
    "—"
    (let [speed (if (fahrenheit? unit) (* speed-kmh 0.621371) speed-kmh)
          suffix (if (fahrenheit? unit) " mph" " km/h")
          direction (compass degrees)]
      (str (round speed) suffix (when (seq direction) (str " " direction))))))

(defn- fixed1 [x]
  ;; Java's "%.1f" on the values this widget receives (0–150, one decimal).
  (.toFixed x 1))

(defn rainfall [mm]
  (if-not (finite? mm) "—" (str (fixed1 mm) " mm")))

(defn uv [value]
  (if-not (finite? value) "—" (fixed1 value)))

(defn- aqi-band [aqi]
  (cond
    (<= aqi 50) "Good"
    (<= aqi 100) "Moderate"
    (<= aqi 150) "Sensitive"
    (<= aqi 200) "Unhealthy"
    (<= aqi 300) "Very unhealthy"
    :else "Hazardous"))

(defn aqi [value label]
  (if-not (finite? value)
    "—"
    (let [rounded (round value)
          category (let [l (some-> label string/trim)]
                     (if (and l (seq l)) l (aqi-band rounded)))]
      (str rounded " " category))))

(defn pressure [hpa]
  (if-not (finite? hpa) "—" (str (round hpa) " hPa")))

(defn visibility [km]
  (if-not (finite? km)
    "—"
    (if (>= km 10)
      (str (round km) " km")
      (str (fixed1 km) " km"))))

(defn sun [sunrise sunset]
  (let [rise (clock-from-api sunrise)
        set (clock-from-api sunset)]
    (if (and (nil? rise) (nil? set))
      "—"
      (str (or rise "—") " / " (or set "—")))))

(def ^:private wmo
  {0 "Clear" 1 "Mainly clear" 2 "Partly cloudy" 3 "Overcast"
   45 "Fog" 48 "Fog"
   51 "Light drizzle" 53 "Drizzle" 55 "Heavy drizzle"
   56 "Freezing drizzle" 57 "Freezing drizzle"
   61 "Light rain" 63 "Rain" 65 "Heavy rain"
   66 "Freezing rain" 67 "Freezing rain"
   71 "Light snow" 73 "Snow" 75 "Heavy snow" 77 "Snow grains"
   80 "Light showers" 81 "Showers" 82 "Heavy showers"
   85 "Snow showers" 86 "Heavy snow showers"
   95 "Thunderstorm" 96 "Thunderstorm with hail" 99 "Thunderstorm with hail"})

(defn condition-text [provided code]
  (let [p (some-> provided string/trim)]
    (if (and p (seq p))
      p
      (if (nil? code) "Weather unavailable" (get wmo code "Weather")))))

;; ---------------------------------------------------------------------------
;; Statistics
;; ---------------------------------------------------------------------------

(def stat-order
  ["temperature" "feels_like" "humidity" "wind" "rain_probability" "hourly"
   "rainfall" "uv_index" "air_quality" "pressure" "visibility" "sun"])

(def ^:private stat-set (set stat-order))

(def default-stats
  ["temperature" "feels_like" "humidity" "wind" "rain_probability" "hourly"
   "uv_index" "sun"])

(def label-keys
  {"temperature" "widget_stat_temperature"
   "feels_like" "widget_stat_feels_like"
   "humidity" "widget_stat_humidity"
   "wind" "widget_stat_wind"
   "rain_probability" "widget_stat_rain"
   "rainfall" "widget_stat_rainfall"
   "uv_index" "widget_stat_uv"
   "air_quality" "widget_stat_air"
   "pressure" "widget_stat_pressure"
   "visibility" "widget_stat_visibility"
   "sun" "widget_stat_sun"})

(defn parse-stats
  "Ordered, de-duplicated statistic keys. Unknown tokens are dropped;
  a nil/blank selection falls back to the released defaults."
  [serialized]
  (if (or (nil? serialized) (and (string? serialized) (string/blank? serialized)))
    default-stats
    (let [tokens (map string/trim (string/split serialized #","))]
      (->> tokens
           (filter #(contains? stat-set %))
           distinct
           vec))))

;; ---------------------------------------------------------------------------
;; Layout decisions — mirrors WeatherWidgetProvider exactly.
;; ---------------------------------------------------------------------------

(defn capacity [width height]
  (cond
    (and (pos? width) (pos? height) (< width 220) (< height 220)) 2
    (or (and (pos? width) (< width 340)) (and (pos? height) (< height 300))) 6
    (and (pos? height) (< height 380)) 8
    :else 12))

(defn- stat-value [stat weather unit]
  (case stat
    "feels_like" (temperature (:feelsLikeC weather) unit)
    "humidity" (percent (:humidity weather))
    "wind" (wind (:windKmh weather) (:windDirectionDegrees weather) unit)
    "rain_probability" (percent (:rainProbability weather))
    "rainfall" (rainfall (:rainfallMm weather))
    "uv_index" (uv (:uvIndex weather))
    "air_quality" (aqi (:aqi weather) (:aqiLabel weather))
    "pressure" (pressure (:pressureHpa weather))
    "visibility" (visibility (:visibilityKm weather))
    "sun" (sun (:sunrise weather) (:sunset weather))
    "—"))

(defn- freshness [fetched-at now]
  (cond
    (or (nil? fetched-at) (not (pos? fetched-at))) :missing
    (> (- now fetched-at) stale-after-ms) :stale
    :else :fresh))

(defn- status-model [weather compact narrow now]
  (cond
    (nil? weather)
    {:key "widget_status_missing" :arg nil :visible true}

    (= :missing (freshness (:fetchedAt weather) now))
    {:key "widget_status_missing" :arg nil :visible true}

    (= :stale (freshness (:fetchedAt weather) now))
    {:key "widget_status_stale" :arg (clock-time (:fetchedAt weather)) :visible true}

    :else
    {:key "widget_status_updated" :arg (clock-time (:fetchedAt weather))
     :visible (not (or compact narrow))}))

(defn- snapshot-input?
  "True when `weather` is a `daymark.voice.widget` snapshot rather than the
   older v2.5 decoded forecast map."
  [weather]
  (and (map? weather) (contains? weather :placeLabel)))

(def ^:private rich-marker-keys
  "Readings only the rich snapshot carries.

   `daymark.voice.widget/build-rich-widget-snapshot` always writes these keys
   (nil when a reading is unavailable); `build-widget-snapshot` never does. A
   single stray field on a slim snapshot — the fixture's stale `:temperatureC`,
   for instance — must not switch the widget to the rich rendering."
  [:temperatureC :feelsLikeC :humidity :windKmh :uvIndex :aqi :weatherCode
   :sunrise :hourly])

(defn- rich-snapshot?
  "True when `weather` is the rich v3.0 snapshot rather than the slim one.

   Two markers are required so one field dropped in transit (or one legacy
   field left behind) cannot flip the rendering path. Keys are checked rather
   than values because an unavailable reading rides along as `null`."
  [weather]
  (and (snapshot-input? weather)
       (>= (count (filter #(contains? weather %) rich-marker-keys)) 2)))

(def ^:private rich-stat-keys
  "Rich snapshot readings copied straight onto the view model's weather map."
  [:temperatureC :feelsLikeC :humidity :windKmh :windDirectionDegrees
   :rainProbability :rainfallMm :uvIndex :aqi :aqiLabel :pressureHpa
   :visibilityKm :weatherCode :sunrise :sunset])

(defn- number-or-nil [value]
  (when (finite? value) value))

(defn- string-or-nil [value]
  (when (string? value) value))

(defn- snapshot-hourly
  "Normalise snapshot hourly slots to the v2.5 `:hourly` row shape.

   Accepts the stored camelCase slot keys and the decoder's kebab-case ones, so
   a snapshot written by an older app build still renders."
  [hourly]
  (->> (if (sequential? hourly) hourly [])
       (filter map?)
       (keep (fn [slot]
               (let [time (string-or-nil (:time slot))]
                 (when time
                   {:time time
                    :temperatureC (number-or-nil (if (contains? slot :temperatureC)
                                                   (:temperatureC slot)
                                                   (:temperature slot)))
                    :precipitationProbability
                    (number-or-nil (if (contains? slot :precipitationProbability)
                                     (:precipitationProbability slot)
                                     (:precipitation-probability slot)))}))))
       vec))

(defn- parse-iso-ms [value]
  (when (string? value)
    (let [ms (.parse js/Date value)]
      (when (finite? ms) ms))))

(defn- snapshot->weather
  "Adapt a v3.0 widget snapshot to the view model's field names.

   The slim snapshot maps the seven display strings only. The rich snapshot also
   maps its statistics and hourly slots, which are exactly the v2.5 weather map's
   fields. Only named, coordinate-free keys are copied."
  [snapshot]
  (let [unit (:unit snapshot)
        base {:placeName (:placeLabel snapshot)
              :condition (:conditionLabel snapshot)
              :dayCue (:dayCue snapshot)
              :temperatureFormatted (:tempFormatted snapshot)
              :fetchedAt (parse-iso-ms (:updatedAtIso snapshot))
              :unit (case unit
                      "f" "fahrenheit"
                      "c" "celsius"
                      unit)}]
    (if (rich-snapshot? snapshot)
      (merge base
             (select-keys snapshot rich-stat-keys)
             {:hourly (snapshot-hourly (:hourly snapshot))})
      base)))

(defn render-model
  "Build the widget view model from a decoded snapshot map.

   Accepts the canonical v3.0 snapshots produced by
   `daymark.voice.widget/build-widget-snapshot` (slim, temperature only) and
   `daymark.voice.widget/build-rich-widget-snapshot` (slim plus statistics and
   hourly slots), or the older v2.5 decoded forecast map used by the parity
   fixtures. The rich snapshot renders exactly like the v2.5 map."
  [{:keys [weather options stats now]}]
  (let [snapshot? (snapshot-input? weather)
        rich? (rich-snapshot? weather)
        weather (if snapshot? (snapshot->weather weather) weather)
        has-weather? (some? weather)
        width (long (or (:width options) 0))
        height (long (or (:height options) 0))
        cap (capacity width height)
        compact? (= 2 cap)
        narrow? (and (pos? width) (< width 300))
        chosen (if (and snapshot? (not rich?))
                 ["temperature"]
                 (parse-stats stats))
        unit (:unit weather)
        place-text (let [p (some-> (:placeName weather) string/trim)]
                     (if (and p (seq p)) p ""))
        temp-text (or (:temperatureFormatted weather)
                      (temperature (:temperatureC weather) unit))
        cells (->> chosen
                   (remove #{"temperature" "hourly"})
                   vec)
        stats-rows (for [index (range (min 12 (count cells)))
                         :let [stat (nth cells index)
                               visible (< index cap)]]
                     {:index index
                      :stat stat
                      :labelKey (get label-keys stat)
                      :value (stat-value stat weather unit)
                      :visible visible})
        rows (for [row (range 6)]
               {:index row
                :visible (and (< (* row 2) (count cells)) (< (* row 2) cap))})
        hourly-visible (and (some #{"hourly"} chosen)
                            (> cap 2)
                            (or (zero? height) (>= height 300))
                            (seq (:hourly weather)))
        hourly (vec (take 4 (:hourly weather)))
        footer-visible (not (or compact? narrow? (and (pos? height) (< height 300))))]
    {:capacity cap
     :compact compact?
     :narrow narrow?
     :paddingDp (if compact? 8 14)
     :tempSizeSp (if compact? 30 38)
     :place {:text place-text
             :isDefault (empty? place-text)
             :visible true}
     :status (status-model weather compact? narrow? now)
     :current {:visible (and has-weather? (contains? (set chosen) "temperature"))}
     :temp {:text temp-text}
     :condition {:text (condition-text (:condition weather) (:weatherCode weather))
                 :visible (not compact?)}
     :stats (mapv (fn [row] (assoc row :visible (and has-weather? (:visible row)))) stats-rows)
     :rows (mapv (fn [row] (assoc row :visible (and has-weather? (:visible row)))) rows)
     :hourly {:visible (boolean (and has-weather? hourly-visible))
              :captionKey "widget_next_hours"
              :slots (mapv (fn [h]
                             {:time (or (clock-from-api (:time h)) "—")
                              :temp (temperature (:temperatureC h) unit)
                              :rain (percent (:precipitationProbability h))})
                           hourly)}
     :footer {:text "Daymark · Open-Meteo"
              :visible footer-visible}}))

(defn render
  "Entry point invoked by the Android widget receiver.

  input-json: JSON string
    {\"now\": ms, \"options\": {\"width\": dp, \"height\": dp},
     \"stats\": \"temperature,feels_like,...\", \"weather\": <snapshot or null>}
  returns: JSON string view model."
  [input-json]
  (try
    (let [parsed (js->clj (.parse js/JSON input-json) :keywordize-keys true)
          weather (:weather parsed)
          model (render-model {:weather weather
                               :options (:options parsed)
                               :stats (:stats parsed)
                               :now (long (or (:now parsed) 0))})]
      (.stringify js/JSON (clj->js model)))
    (catch :default _
      (.stringify js/JSON
                  (clj->js (render-model {:weather nil
                                          :options nil
                                          :stats nil
                                          :now 0}))))))

(def version daymark.version/version)
