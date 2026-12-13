(ns daymark.weather.domain
  "Pure readings derived from a validated forecast. No network and no DOM.

   Severe-weather rows are forecast risks only. They are never official warnings.")

(def day-cue-thresholds
  {:rain-probability 40
   :rain-mm 0.5
   :uv-sun 3
   :cloud-sun-max 60
   :dominant-ratio 0.6
   :dominant-min-hours 2
   :rain-dominant-probability 80})

(def alert-thresholds
  {:wind-speed {:moderate 40 :high 60 :severe 80}
   :wind-gust {:moderate 55 :high 75 :severe 100}
   :rain-mm {:moderate 4 :high 8 :severe 15}
   :snow-cm {:moderate 1 :high 3 :severe 6}
   :heat-c {:moderate 30 :high 35 :severe 40}
   :cold-c {:moderate -10 :high -18 :severe -25}})

(def ^:private clear-codes #{0 1 2})
(def ^:private fog-codes #{45 48})
(def ^:private snow-codes #{71 73 75 77 85 86})
(def ^:private storm-codes #{95 96 99})
(def ^:private severe-storm-codes #{96 99})
(def ^:private weekday-keys [:day.sun :day.mon :day.tue :day.wed :day.thu :day.fri :day.sat])

(defn finite? [value]
  (and (number? value) (js/Number.isFinite value)))

(defn display-temp
  "Celsius from Open-Meteo, shown in the selected unit."
  [celsius unit]
  (when (finite? celsius)
    (let [shown (if (= unit :f) (+ (* celsius 1.8) 32) celsius)]
      (str (js/Math.round shown) "°"))))

(defn display-delta
  "A temperature difference. Fahrenheit changes the scale and does not add 32."
  [celsius unit]
  (when (finite? celsius)
    (let [shown (js/Math.abs (if (= unit :f) (* celsius 1.8) celsius))]
      (str (js/Math.round shown) "°"))))

(defn display-wind
  [kmh unit]
  (when (finite? kmh)
    (if (= unit :f)
      (str (js/Math.round (* kmh 0.621371)) " mph")
      (str (js/Math.round kmh) " km/h"))))

(defn condition-key [code]
  (when (finite? code)
    (case (long code)
      0 :conditions.clear
      (1 2) :conditions.mostly-clear
      3 :conditions.overcast
      (45 48) :conditions.misty
      (51 53 55 56 57) :conditions.drizzle
      (61 63 65 66 67) :conditions.rain
      (71 73 75 77) :conditions.snow
      (80 81 82) :conditions.showers
      (85 86) :conditions.snow-showers
      (95 96 99) :conditions.thunder
      :conditions.changeable)))

(defn- date-key [iso]
  (when (and (string? iso) (>= (count iso) 10))
    (subs iso 0 10)))

(defn- hour-key [iso]
  (when (and (string? iso) (>= (count iso) 13))
    (subs iso 0 13)))

(defn- minutes-of-day [iso]
  (when (and (string? iso) (>= (count iso) 16))
    (+ (* (js/parseInt (subs iso 11 13) 10) 60)
       (js/parseInt (subs iso 14 16) 10))))

(defn- weekday-key [iso]
  (when-let [date (date-key iso)]
    (let [[_ y m d] (re-matches #"(\d{4})-(\d{2})-(\d{2})" date)
          utc (js/Date. (js/Date.UTC (js/parseInt y 10) (dec (js/parseInt m 10)) (js/parseInt d 10)))]
      (nth weekday-keys (.getUTCDay utc)))))

(defn- current-time [bundle]
  (or (:time (:current bundle))
      (:time (first (:hourly bundle)))))

(defn- today-indexes [bundle]
  (let [now (current-time bundle)
        today (date-key now)
        hourly (:hourly bundle)]
    (keep-indexed
     (fn [index hour]
       (when (and (:time hour)
                  (= today (date-key (:time hour)))
                  (or (nil? now) (>= (compare (:time hour) now) 0)))
         index))
     hourly)))

(defn- neutral-cue [code]
  (cond
    (and (finite? code) (snow-codes (long code))) {:cue :neutral :label-key :day-cue.snow :emojis ["❄"]}
    (and (finite? code) (fog-codes (long code))) {:cue :neutral :label-key :day-cue.fog :emojis ["☁"]}
    :else {:cue :neutral :label-key :day-cue.cloud :emojis ["☁"]}))

(defn day-cue
  "Sunglasses, umbrella, both, or neither, from the rest of today."
  [bundle]
  (let [current (:current bundle)
        hourly (:hourly bundle)
        limits day-cue-thresholds
        indexes (today-indexes bundle)
        code (:weather-code current)]
    (if (seq indexes)
      (let [rows (map hourly indexes)
            rainy? (fn [hour]
                     (or (and (finite? (:precipitation-probability hour))
                              (>= (:precipitation-probability hour) (:rain-probability limits)))
                         (and (finite? (:precipitation hour))
                              (>= (:precipitation hour) (:rain-mm limits)))
                         (and (finite? (:weather-code hour))
                              (storm-codes (long (:weather-code hour))))))
            daylight? (fn [hour]
                        (or (not (finite? (:uv-index hour)))
                            (pos? (:uv-index hour))))
            rainy-hours (count (filter rainy? rows))
            daylight (filter daylight? rows)
            sunny-hours (count (filter #(and (finite? (:weather-code %))
                                             (clear-codes (long (:weather-code %))))
                                       daylight))
            max-pop (apply max -1 (keep :precipitation-probability rows))
            raining-now (and (finite? (:precipitation current)) (pos? (:precipitation current)))
            bright-now (and (finite? code)
                            (clear-codes (long code))
                            (or (not (finite? (:cloud-cover current)))
                                (< (:cloud-cover current) (:cloud-sun-max limits)))
                            (or (not (finite? (:uv-index current)))
                                (>= (:uv-index current) (:uv-sun limits))))
            meaningful-rain (or raining-now (pos? rainy-hours))
            meaningful-sun (or (pos? sunny-hours) bright-now)
            rain-dominant (or (>= max-pop (:rain-dominant-probability limits))
                              (and (>= rainy-hours (:dominant-min-hours limits))
                                   (>= (/ rainy-hours (count rows)) (:dominant-ratio limits))))
            sun-dominant (and (>= sunny-hours (:dominant-min-hours limits))
                              (pos? (count daylight))
                              (>= (/ sunny-hours (count daylight)) (:dominant-ratio limits)))]
        (cond
          (and raining-now meaningful-sun) {:cue :mixed :label-key :day-cue.mixed :emojis ["😎" "☔"]}
          raining-now {:cue :rain :label-key :day-cue.rain :emojis ["☔"]}
          (and rain-dominant (not sun-dominant)) {:cue :rain :label-key :day-cue.rain :emojis ["☔"]}
          (and sun-dominant (not rain-dominant)) {:cue :sun :label-key :day-cue.sun :emojis ["😎"]}
          (and meaningful-sun meaningful-rain) {:cue :mixed :label-key :day-cue.mixed :emojis ["😎" "☔"]}
          meaningful-rain {:cue :rain :label-key :day-cue.rain :emojis ["☔"]}
          meaningful-sun {:cue :sun :label-key :day-cue.sun :emojis ["😎"]}
          :else (neutral-cue code)))
      (neutral-cue code))))

(defn- upcoming-hours [bundle]
  (let [now (hour-key (current-time bundle))
        hourly (:hourly bundle)]
    (vec (if now
           (drop-while #(neg? (compare (hour-key (:time %)) now)) hourly)
           hourly))))

(defn hour-trend
  "The next five hours, with the warmest one marked."
  [bundle]
  (let [hours (vec (take 5 (upcoming-hours bundle)))
        temps (keep :temperature hours)
        peak (when (seq temps) (apply max temps))]
    {:hours hours
     :peak-index (when peak
                   (first (keep-indexed #(when (= peak (:temperature %2)) %1) hours)))}))

(defn rain-timeline
  [bundle]
  (let [hours (vec (take 5 (upcoming-hours bundle)))
        pops (keep :precipitation-probability hours)]
    {:hours hours
     :peak (when (seq pops) (apply max pops))}))

(defn outlook
  "Three local days, labelled today, tomorrow, then the weekday."
  [bundle]
  (let [today (date-key (current-time bundle))]
    (mapv (fn [index day]
            (assoc day :label-key
                   (cond
                     (zero? index) :outlook.today
                     (= 1 index) :outlook.tomorrow
                     :else (weekday-key (:date day)))))
          (range)
          (take 3 (:daily bundle)))))

(defn uv-tier [value]
  (cond
    (not (finite? value)) {:level :unavailable :label-key :uv.unavailable :guide-key :uv.guide.unavailable}
    (< value 3) {:level :low :label-key :uv.low :guide-key :uv.guide.low}
    (< value 6) {:level :moderate :label-key :uv.moderate :guide-key :uv.guide.moderate}
    (< value 8) {:level :high :label-key :uv.high :guide-key :uv.guide.high}
    (< value 11) {:level :very-high :label-key :uv.very-high :guide-key :uv.guide.very-high}
    :else {:level :extreme :label-key :uv.extreme :guide-key :uv.guide.extreme}))

(defn- protection-window [bundle]
  (let [today (date-key (current-time bundle))
        rows (->> (:hourly bundle)
                  (filter #(= today (date-key (:time %))))
                  vec)]
    (if (empty? rows)
      {:status :unavailable}
      (let [runs (loop [index 0 start nil best nil]
                   (if (> index (count rows))
                     best
                     (let [value (when (< index (count rows)) (:uv-index (nth rows index)))
                           hot (and (finite? value) (>= value 3))]
                       (cond
                         hot (recur (inc index) (or start index) best)
                         start (let [run {:start start :end (dec index)
                                          :peak (apply max (map :uv-index (subvec rows start index)))}]
                                 (recur (inc index) nil (if (or (nil? best) (> (:peak run) (:peak best))) run best)))
                         :else (recur (inc index) nil best)))))]
        (cond
          runs {:status :window
                :start (:time (nth rows (:start runs)))
                :end (if (< (inc (:end runs)) (count rows))
                       (:time (nth rows (inc (:end runs))))
                       (:time (nth rows (:end runs))))
                :peak (:peak runs)}
          (some #(finite? (:uv-index %)) rows) {:status :none}
          :else {:status :unavailable})))))

(defn uv-report [bundle]
  (let [raw (vec (take 6 (upcoming-hours bundle)))
        leads? (= (hour-key (:time (first raw))) (hour-key (current-time bundle)))
        hours (vec (take 5 (if leads? (rest raw) raw)))
        days (take 3 (:daily bundle))
        today (date-key (current-time bundle))
        day (first (:daily bundle))
        hour-of (fn [iso] (when (and (string? iso) (>= (count iso) 13))
                            (js/parseInt (subs iso 11 13) 10)))
        start-hour (hour-of (:sunrise day))
        end-hour (hour-of (:sunset day))
        today-rows (filter #(= today (date-key (:time %))) (:hourly bundle))
        strip (if (and start-hour end-hour)
                (filter (fn [row]
                          (let [h (hour-of (:time row))]
                            (and h (>= h start-hour) (<= h end-hour))))
                        today-rows)
                (filter #(pos? (or (:uv-index %) 0)) today-rows))
        peak-row (->> (:hourly bundle)
                      (filter #(and (= today (date-key (:time %))) (finite? (:uv-index %))))
                      (sort-by :uv-index >)
                      first)]
    (assoc (uv-tier (:uv-index (:current bundle)))
           :peak (:uv-max (first days))
           :peak-time (:time peak-row)
           :strip (vec strip)
           :current (:uv-index (:current bundle))
           :hours hours
           :days (mapv (fn [index day]
                         {:date (:date day)
                          :uv-max (:uv-max day)
                          :label-key (cond
                                       (zero? index) :outlook.today
                                       (= 1 index) :outlook.tomorrow
                                       :else (weekday-key (:date day)))})
                       (range)
                       days)
           :protection (protection-window bundle))))

(defn sun-path [bundle]
  (let [day (first (:daily bundle))
        sunrise (:sunrise day)
        sunset (:sunset day)
        rise (minutes-of-day sunrise)
        set (minutes-of-day sunset)
        now (minutes-of-day (current-time bundle))]
    (if (and rise set (> set rise))
      (let [span (- set rise)
            progress (if now
                       (max 0 (min 1 (/ (- now rise) span)))
                       0)]
        {:sunrise sunrise
         :sunset sunset
         :solar-noon-minutes (js/Math.round (+ rise (/ span 2)))
         :daylight-minutes span
         :progress progress})
      {:unavailable true})))

(defn- aqi-band [value]
  (cond
    (not (finite? value)) {:label-key :air.unavailable :context-key :air.context.unavailable}
    (<= value 50) {:label-key :air.good :context-key :air.context.good}
    (<= value 100) {:label-key :air.moderate :context-key :air.context.moderate}
    (<= value 150) {:label-key :air.sensitive :context-key :air.context.sensitive}
    (<= value 200) {:label-key :air.unhealthy :context-key :air.context.unhealthy}
    (<= value 300) {:label-key :air.very-unhealthy :context-key :air.context.very-unhealthy}
    :else {:label-key :air.hazardous :context-key :air.context.hazardous}))

(defn air-summary [bundle]
  (let [air (:air bundle)]
    (if (and air (some finite? [(:us-aqi air) (:pm25 air) (:pm10 air) (:ozone air) (:nitrogen-dioxide air)]))
      (assoc (aqi-band (:us-aqi air)) :reading air)
      {:unavailable true :label-key :air.unavailable :context-key :air.context.unavailable})))

(defn dew-comfort [bundle]
  (let [dew (:dew-point (:current bundle))
        humidity (:humidity (:current bundle))
        band (cond
               (not (finite? dew)) :unavailable
               (< dew 5) :dry
               (< dew 13) :comfortable
               (< dew 16) :slightly-humid
               (< dew 19) :humid
               (<= dew 21) :very-humid
               :else :muggy)]
    {:dew-point dew
     :humidity humidity
     :label-key (keyword (str "dew." (name band)))}))

(def ^:private severity-rank {:moderate 1 :high 2 :severe 3})

(defn- higher-severity [left right]
  (cond
    (nil? left) right
    (nil? right) left
    (>= (severity-rank left) (severity-rank right)) left
    :else right))

(defn- severity-above [value thresholds]
  (cond
    (not (finite? value)) nil
    (>= value (:severe thresholds)) :severe
    (>= value (:high thresholds)) :high
    (>= value (:moderate thresholds)) :moderate
    :else nil))

(defn- severity-below [value thresholds]
  (cond
    (not (finite? value)) nil
    (<= value (:severe thresholds)) :severe
    (<= value (:high thresholds)) :high
    (<= value (:moderate thresholds)) :moderate
    :else nil))

(defn- civil-ms [iso]
  (when-let [[_ y mo d h mi] (re-matches #"(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}).*" (or iso ""))]
    (.getTime (js/Date. (js/Date.UTC (js/parseInt y 10)
                                     (dec (js/parseInt mo 10))
                                     (js/parseInt d 10)
                                     (js/parseInt h 10)
                                     (js/parseInt mi 10))))))

(defn- next-day [bundle]
  (let [now (current-time bundle)
        start (civil-ms now)
        end (when start (+ start (* 24 60 60 1000)))]
    (if-not start
      []
      (->> (:hourly bundle)
           (filter (fn [hour]
                     (when-let [at (civil-ms (:time hour))]
                       (and (>= at start) (<= at end)))))
           vec))))

(defn- strongest [hours value-key qualifies?]
  (loop [rows hours start nil best nil index 0]
    (if (> index (count rows))
      best
      (let [value (when (< index (count rows)) (value-key (nth rows index)))
            ok (and (finite? value) (qualifies? value))]
        (if ok
          (recur rows (or start index) best (inc index))
          (if start
            (let [slice (subvec rows start index)
                  peak (apply max (keep value-key slice))
                  run {:start (:time (nth rows start))
                       :end (:time (nth rows (dec index)))
                       :peak peak}]
              (recur rows nil (if (or (nil? best) (> peak (:peak best))) run best) (inc index)))
            (recur rows nil best (inc index))))))))

(defn- risk [hazard severity title-key summary-key params]
  {:type :forecast-risk
   :official? false
   :hazard hazard
   :severity severity
   :title-key title-key
   :summary-key summary-key
   :params params
   :disclaimer-key :risks.disclaimer})

(defn severe-risks
  "Forecast-derived risks for the next day. Every row carries the disclaimer key."
  [bundle unit]
  (let [hours (next-day bundle)
        limits alert-thresholds
        wind-gust (strongest hours :wind-gusts #(>= % (:moderate (:wind-gust limits))))
        wind-speed (strongest hours :wind-speed #(>= % (:moderate (:wind-speed limits))))
        gust-sev (when wind-gust (severity-above (:peak wind-gust) (:wind-gust limits)))
        speed-sev (when wind-speed (severity-above (:peak wind-speed) (:wind-speed limits)))
        wind-sev (higher-severity gust-sev speed-sev)
        rain (strongest hours :precipitation #(>= % (:moderate (:rain-mm limits))))
        snow (strongest hours :snowfall #(>= % (:moderate (:snow-cm limits))))
        thunder (filter #(and (finite? (:weather-code %)) (storm-codes (long (:weather-code %)))) hours)
        severe-thunder (some #(severe-storm-codes (long (:weather-code %))) thunder)
        today (first (:daily bundle))
        heat (severity-above (:temp-max today) (:heat-c limits))
        cold (severity-below (:temp-min today) (:cold-c limits))
        rows (cond-> []
               wind-sev (conj (risk :wind wind-sev :risks.wind.title :risks.wind.summary
                                    {:start (:start (or wind-gust wind-speed))
                                     :end (:end (or wind-gust wind-speed))
                                     :gusts (if wind-gust (display-wind (:peak wind-gust) unit) "")}))
               (seq thunder) (conj (risk :thunderstorm (if severe-thunder :high :moderate)
                                         (if severe-thunder :risks.thunder.severe-title :risks.thunder.title)
                                         :risks.thunder.summary
                                         {:start (:time (first thunder))}))
               rain (conj (let [sev (severity-above (:peak rain) (:rain-mm limits))]
                            (risk :rain sev
                                  (if (= sev :severe) :risks.rain.severe-title :risks.rain.title)
                                  :risks.rain.summary
                                  {:rate (.toFixed (:peak rain) 1)
                                   :start (:start rain)
                                   :end (:end rain)})))
               snow (conj (risk :snow (severity-above (:peak snow) (:snow-cm limits))
                                :risks.snow.title :risks.snow.summary
                                {:rate (.toFixed (:peak snow) 1)
                                 :start (:start snow)
                                 :end (:end snow)}))
               heat (conj (risk :heat heat
                                (case heat
                                  :severe :risks.heat.severe-title
                                  :high :risks.heat.high-title
                                  :risks.heat.title)
                                :risks.heat.summary
                                {:value (display-temp (:temp-max today) unit)}))
               cold (conj (risk :cold cold
                                (case cold
                                  :severe :risks.cold.severe-title
                                  :high :risks.cold.high-title
                                  :risks.cold.title)
                                :risks.cold.summary
                                {:value (display-temp (:temp-min today) unit)})))]
    rows))

(defn- distance-km
  "Great-circle distance between the requested cell and the model's own grid
  cell, matching the original's `distanceKm` helper."
  [lat1 lon1 lat2 lon2]
  (let [rad (fn [deg] (/ (* js/Math.PI deg) 180))
        d-lat (rad (- lat2 lat1))
        d-lon (rad (- lon2 lon1))
        a (+ (js/Math.pow (js/Math.sin (/ d-lat 2)) 2)
             (* (js/Math.cos (rad lat1)) (js/Math.cos (rad lat2))
                (js/Math.pow (js/Math.sin (/ d-lon 2)) 2)))]
    (* 2 6371 (js/Math.asin (js/Math.sqrt a)))))

(defn regional-comparison [bundle unit]
  (when-let [regional (:regional bundle)]
    (let [primary (:temperature (:current bundle))
          other (:temperature regional)
          delta (when (and (finite? primary) (finite? other)) (- other primary))
          rain-primary (:precipitation (:current bundle))
          rain-model (:precipitation regional)
          rain-delta (when (and (finite? rain-primary) (finite? rain-model))
                       (- rain-model rain-primary))
          distance (when (and (finite? (:cell-latitude regional))
                              (finite? (:cell-longitude regional))
                              (finite? (:model-latitude regional))
                              (finite? (:model-longitude regional)))
                     (.toFixed (distance-km (:cell-latitude regional) (:cell-longitude regional)
                                            (:model-latitude regional) (:model-longitude regional))
                               1))]
      (assoc regional
             :primary primary
             :delta delta
             :shown (display-temp other unit)
             :relation (cond
                         (not (and (finite? delta) (>= (js/Math.abs delta) 0.5))) :same
                         (pos? delta) :warmer
                         :else :cooler)
             :rainfall {:primary rain-primary :model rain-model :delta rain-delta}
             :grid-distance distance))))
