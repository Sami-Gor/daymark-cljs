(ns daymark.weather.schema
  "Open-Meteo boundary. Every forecast, air-quality, and regional request is
   built from `daymark.privacy.grid/round-to-grid` output. Raw coordinates are
   not written into URLs or returned to the app."
  (:require [clojure.string :as str]
            [cljs.spec.alpha :as s]
            [daymark.privacy.grid :as grid]
            [daymark.weather.regional :as regional]
            [malli.core :as m]
            [malli.transform :as mt]))

(def ^:private forecast-base "https://api.open-meteo.com/v1/forecast")
(def ^:private air-base "https://air-quality-api.open-meteo.com/v1/air-quality")
(def ^:private geocoding-base "https://geocoding-api.open-meteo.com/v1/search")
(def ^:private max-response-chars (* 4 1024 1024))
(def ^:private fetch-timeout-ms 10000)
(def ^:private hour-cap 72)

(defn- finite? [value]
  (and (number? value) (js/Number.isFinite value)))

(def ^:private finite-number
  [:fn {:error/message "expected a finite number"} finite?])

(def ^:private maybe-numbers [:vector [:maybe finite-number]])
(def ^:private maybe-strings [:vector [:maybe :string]])

(def forecast-response
  "Open-Meteo forecast body. The map is open so a new field is not a hard
   failure; `strip-response` still removes every key this schema does not name.
   Echoed coordinates are not part of the schema and are discarded."
  [:map {:closed false}
   [:timezone {:optional true} [:maybe :string]]
   [:timezone_abbreviation {:optional true} [:maybe :string]]
   [:utc_offset_seconds {:optional true} [:maybe finite-number]]
   [:current
    [:map {:closed false}
     [:time {:optional true} [:maybe :string]]
     [:temperature_2m finite-number]
     [:apparent_temperature {:optional true} [:maybe finite-number]]
     [:relative_humidity_2m {:optional true} [:maybe finite-number]]
     [:dew_point_2m {:optional true} [:maybe finite-number]]
     [:weather_code finite-number]
     [:uv_index {:optional true} [:maybe finite-number]]
     [:wind_speed_10m {:optional true} [:maybe finite-number]]
     [:wind_direction_10m {:optional true} [:maybe finite-number]]
     [:wind_gusts_10m {:optional true} [:maybe finite-number]]
     [:is_day {:optional true} [:maybe finite-number]]
     [:precipitation {:optional true} [:maybe finite-number]]
     [:cloud_cover {:optional true} [:maybe finite-number]]]]
   [:hourly {:optional true}
    [:maybe
     [:map {:closed false}
      [:time [:vector :string]]
      [:temperature_2m {:optional true} maybe-numbers]
      [:precipitation_probability {:optional true} maybe-numbers]
      [:uv_index {:optional true} maybe-numbers]
      [:precipitation {:optional true} maybe-numbers]
      [:weather_code {:optional true} maybe-numbers]
      [:wind_speed_10m {:optional true} maybe-numbers]
      [:wind_gusts_10m {:optional true} maybe-numbers]
      [:snowfall {:optional true} maybe-numbers]]]]
   [:daily {:optional true}
    [:maybe
     [:map {:closed false}
      [:time [:vector :string]]
      [:weather_code {:optional true} maybe-numbers]
      [:temperature_2m_max {:optional true} maybe-numbers]
      [:temperature_2m_min {:optional true} maybe-numbers]
      [:uv_index_max {:optional true} maybe-numbers]
      [:sunrise {:optional true} maybe-strings]
      [:sunset {:optional true} maybe-strings]
      [:precipitation_probability_max {:optional true} maybe-numbers]
      [:precipitation_sum {:optional true} maybe-numbers]
      [:wind_gusts_10m_max {:optional true} maybe-numbers]]]]])

(def air-response
  "Current air-quality reading. Unexpected fields are stripped before use."
  [:map {:closed false}
   [:current {:optional true}
    [:maybe
     [:map {:closed false}
      [:us_aqi {:optional true} [:maybe finite-number]]
      [:pm2_5 {:optional true} [:maybe finite-number]]
      [:pm10 {:optional true} [:maybe finite-number]]
      [:ozone {:optional true} [:maybe finite-number]]
      [:nitrogen_dioxide {:optional true} [:maybe finite-number]]]]]])

(def geocoding-response
  "Place search results. Each hit's coordinates are grid-rounded by `decode-places`."
  [:map {:closed false}
   [:results {:optional true}
    [:maybe
     [:vector
      [:map {:closed false}
       [:name :string]
       [:latitude finite-number]
       [:longitude finite-number]
       [:country {:optional true} [:maybe :string]]
       [:admin1 {:optional true} [:maybe :string]]]]]]])

(def regional-response
  "Regional-model comparison. `:latitude` and `:longitude` are the model cell
   Open-Meteo echoes, which `decode-regional` reports separately from the
   rounded cell the app requested."
  [:map {:closed false}
   [:latitude {:optional true} [:maybe finite-number]]
   [:longitude {:optional true} [:maybe finite-number]]
   [:current {:optional true}
    [:maybe
     [:map {:closed false}
      [:temperature_2m {:optional true} [:maybe finite-number]]
      [:precipitation {:optional true} [:maybe finite-number]]]]]])

(defn- malformed []
  {:error :malformed})

(defn- ->clj [payload]
  (if (object? payload)
    (js->clj payload :keywordize-keys true)
    payload))

(def ^:private strip-extra
  "Strip every key a schema does not name, including on open maps.
   The default transformer skips `{:closed false}` maps; the boundary uses
   open maps so a new Open-Meteo field is not a hard failure, and still
   removes it before the app sees the body."
  (mt/strip-extra-keys-transformer {:accept (constantly true)}))

(defn- compile-boundary
  "Compile a schema's decoder and validator once, at load time."
  [schema]
  {:decode (m/decoder schema strip-extra)
   :validate (m/validator schema)})

(def ^:private forecast-boundary (compile-boundary forecast-response))
(def ^:private air-boundary (compile-boundary air-response))
(def ^:private geocoding-boundary (compile-boundary geocoding-response))
(def ^:private regional-boundary (compile-boundary regional-response))

(defn strip-response
  "Remove keys `schema` does not name.

   Forecast, air, geocoding, and regional maps stay open so an unfamiliar
   Open-Meteo field is not rejected outright. The boundary still drops those
   fields before validation, so they cannot ride into the app. Returns the
   stripped Clojure value. A payload that is not a map is returned unchanged
   and then fails validation."
  [schema payload]
  (m/decode schema (->clj payload) strip-extra))

(defn- validated
  "Stripped payload when it matches a compiled boundary, otherwise nil.

   A transformer exception is treated as a malformed body so callers can
   return a typed failure instead of throwing."
  [boundary payload]
  (try
    (let [data ((:decode boundary) (->clj payload))]
      (when ((:validate boundary) data)
        data))
    (catch :default _
      nil)))

(defn- at [values index]
  (when (and (vector? values) (< index (count values)))
    (nth values index)))

(defn- long-or-nil [value]
  (when (finite? value) (long value)))

(defn- project-hourly [hourly]
  (let [times (:time hourly)]
    (->> (range (min hour-cap (count times)))
         (mapv (fn [index]
                 {:time (nth times index)
                  :temperature (at (:temperature_2m hourly) index)
                  :precipitation-probability (at (:precipitation_probability hourly) index)
                  :uv-index (at (:uv_index hourly) index)
                  :precipitation (at (:precipitation hourly) index)
                  :weather-code (long-or-nil (at (:weather_code hourly) index))
                  :wind-speed (at (:wind_speed_10m hourly) index)
                  :wind-gusts (at (:wind_gusts_10m hourly) index)
                  :snowfall (at (:snowfall hourly) index)}))
         (filterv :time))))

(defn- project-daily [daily]
  (->> (range (min 3 (count (:time daily))))
       (mapv (fn [index]
               {:date (nth (:time daily) index)
                :weather-code (long-or-nil (at (:weather_code daily) index))
                :temp-max (at (:temperature_2m_max daily) index)
                :temp-min (at (:temperature_2m_min daily) index)
                :uv-max (at (:uv_index_max daily) index)
                :sunrise (at (:sunrise daily) index)
                :sunset (at (:sunset daily) index)
                :precipitation-probability (at (:precipitation_probability_max daily) index)
                :precipitation-sum (at (:precipitation_sum daily) index)
                :wind-gusts (at (:wind_gusts_10m_max daily) index)}))
       (filterv :date)))

(defn decode-forecast
  "Validate a forecast body and project it into the app's shape.

   Echoed coordinates and any other key the schema does not name are removed.
   `:latitude` and `:longitude` on the result are the rounded cell the caller
   already computed. A body that fails `forecast-response` returns
   `{:error :malformed}` and nothing else."
  [payload latitude longitude]
  (if-let [data (validated forecast-boundary payload)]
    (let [current (:current data)]
        {:latitude latitude
         :longitude longitude
         :timezone (:timezone data)
         :timezone-abbreviation (:timezone_abbreviation data)
         :utc-offset-seconds (:utc_offset_seconds data)
         :current {:time (:time current)
                   :temperature (:temperature_2m current)
                   :feels-like (:apparent_temperature current)
                   :humidity (:relative_humidity_2m current)
                   :dew-point (:dew_point_2m current)
                   :weather-code (long (:weather_code current))
                   :uv-index (:uv_index current)
                   :wind-speed (:wind_speed_10m current)
                   :wind-direction (:wind_direction_10m current)
                   :wind-gusts (:wind_gusts_10m current)
                   :is-day (when (finite? (:is_day current)) (= 1 (long (:is_day current))))
                   :precipitation (:precipitation current)
                   :cloud-cover (:cloud_cover current)}
         :hourly (project-hourly (or (:hourly data) {:time []}))
         :daily (project-daily (or (:daily data) {:time []}))})
    (malformed)))

(defn decode-air
  "Air-quality reading, or nil when the body is missing or malformed.

   Unexpected fields are stripped. Air quality is optional, so a bad body is
   nil rather than a typed error."
  [payload]
  (when-let [data (validated air-boundary payload)]
    (let [current (:current data)]
      (when current
        {:us-aqi (:us_aqi current)
         :pm25 (:pm2_5 current)
         :pm10 (:pm10 current)
         :ozone (:ozone current)
         :nitrogen-dioxide (:nitrogen_dioxide current)}))))

(defn decode-regional
  "Attach the regional model's comparison values.

   The request already asks for `temperature_2m,precipitation`; the response
   also carries the model grid cell's own latitude/longitude, which is what the
   original uses to state how far that grid sits from the requested cell."
  [payload model cell-latitude cell-longitude primary-temperature primary-precipitation]
  (when-let [data (when model (validated regional-boundary payload))]
      (let [temperature (:temperature_2m (:current data))
            precipitation (:precipitation (:current data))]
        (when (finite? temperature)
          {:id (:id model)
           :api (:api model)
           :label-key (:label-key model)
           :temperature temperature
           :precipitation precipitation
           :primary-temperature primary-temperature
           :primary-precipitation primary-precipitation
           :model-latitude (:latitude data)
           :model-longitude (:longitude data)
           :cell-latitude cell-latitude
           :cell-longitude cell-longitude
           :delta (when (finite? primary-temperature)
                    (- temperature primary-temperature))}))))

(defn round-places
  "Geocoding hits become grid cells before they can be stored or forecast."
  [results]
  (into []
        (keep (fn [place]
                (try
                  (let [cell (grid/round-to-grid (:latitude place) (:longitude place))]
                    {:name (:name place)
                     :country (:country place)
                     :admin1 (:admin1 place)
                     :latitude (:latitude cell)
                     :longitude (:longitude cell)})
                  (catch :default _ nil))))
        results))

(defn decode-places
  "Geocoding hits snapped to the privacy grid.

   Unexpected fields are stripped. A body that fails `geocoding-response`
   returns `{:error :malformed}`."
  [payload]
  (if-let [data (validated geocoding-boundary payload)]
    {:results (round-places (or (:results data) []))}
    (malformed)))

(defn- url [base params]
  (let [query (js/URLSearchParams.)]
    (doseq [[k v] params]
      (.set query (name k) (str v)))
    (str base "?" (.toString query))))

(defn- cell-of [lat lon]
  (grid/round-to-grid lat lon))

(defn forecast-request
  "Forecast URL for a raw fix. Only the rounded cell is present."
  [lat lon]
  (let [{:keys [latitude longitude]} (cell-of lat lon)]
    {:latitude latitude
     :longitude longitude
     :url (url forecast-base
               {:latitude latitude
                :longitude longitude
                :current "temperature_2m,apparent_temperature,relative_humidity_2m,dew_point_2m,weather_code,uv_index,wind_speed_10m,wind_direction_10m,wind_gusts_10m,is_day,precipitation,cloud_cover"
                :hourly "temperature_2m,precipitation_probability,uv_index,precipitation,weather_code,wind_speed_10m,wind_gusts_10m,snowfall"
                :daily "weather_code,temperature_2m_max,temperature_2m_min,uv_index_max,sunrise,sunset,precipitation_probability_max,precipitation_sum,wind_gusts_10m_max"
                :forecast_days 3
                :timezone "auto"})}))

(defn air-quality-request
  "Air-quality URL for a raw fix. Only the rounded cell is present."
  [lat lon]
  (let [{:keys [latitude longitude]} (cell-of lat lon)]
    {:latitude latitude
     :longitude longitude
     :url (url air-base
               {:latitude latitude
                :longitude longitude
                :current "us_aqi,pm2_5,pm10,ozone,nitrogen_dioxide"
                :timezone "auto"
                :forecast_days 1})}))

(defn regional-request
  "Nil when no regional model covers the rounded cell."
  [lat lon]
  (let [{:keys [latitude longitude]} (cell-of lat lon)
        model (regional/model-for-cell latitude longitude)]
    (when model
      {:latitude latitude
       :longitude longitude
       :model model
       :url (url forecast-base
                 {:latitude latitude
                  :longitude longitude
                  :current "temperature_2m,precipitation"
                  :forecast_days 1
                  :timezone "auto"
                  :models (:api model)})})))

(defn geocoding-request
  "Place search. The URL carries the query and locale, never a coordinate."
  [query language]
  {:url (url geocoding-base
             {:name query
              :count 8
              :language language
              :format "json"})})

(defn- fetch-init
  "Request init plus any timeout timer the caller must clear.

   `AbortSignal.timeout` is not present on older Android WebViews, so fall
   back to an explicit `AbortController` for those engines."
  []
  (if (and (exists? js/AbortSignal) (.-timeout js/AbortSignal))
    {:init #js {:signal (.timeout js/AbortSignal fetch-timeout-ms)}
     :timer nil}
    (if (exists? js/AbortController)
      (let [controller (js/AbortController.)
            timer (js/setTimeout (fn [] (.abort controller)) fetch-timeout-ms)]
        {:init #js {:signal (.-signal controller)}
         :timer timer})
      {:init #js {}
       :timer nil})))

(defn- error-result [err]
  (let [name (when err (.-name err))]
    (cond
      (instance? js/RangeError err)
      {:error :invalid-coordinates}

      (or (= name "AbortError")
          (= name "TimeoutError"))
      {:error :timeout}

      :else
      {:error :network})))

(defn- read-json [resp]
  (if-not (.-ok resp)
    {:error :http
     :status (.-status resp)}
    (-> (.text resp)
        (.then (fn [text]
                 (if (> (count text) max-response-chars)
                   {:error :malformed}
                   (try
                     {:ok (js/JSON.parse text)}
                     (catch :default _
                       {:error :malformed}))))))))

(defn- fetch-json [url]
  (let [{:keys [init timer]} (fetch-init)]
    (-> (js/fetch url init)
        (.then read-json)
        (.catch error-result)
        (.finally (fn [] (when timer (js/clearTimeout timer)))))))

(defn- optional-json [url]
  (-> (fetch-json url)
      (.then (fn [result] (when (:ok result) (:ok result))))
      (.catch (fn [_] nil))))

(defn load-forecast
  "Forecast, air quality, and a regional model for one raw position.

   Air quality and the regional model degrade to nil. The forecast does not."
  [lat lon]
  (-> (js/Promise.resolve nil)
      (.then (fn [_]
               (let [forecast (forecast-request lat lon)
                     air (air-quality-request lat lon)
                     region (regional-request lat lon)]
                 (-> (js/Promise.all
                      #js [(fetch-json (:url forecast))
                           (optional-json (:url air))
                           (if region (optional-json (:url region)) (js/Promise.resolve nil))])
                     (.then (fn [parts]
                              (let [forecast-body (aget parts 0)
                                    air-body (aget parts 1)
                                    region-body (aget parts 2)]
                                (if (:error forecast-body)
                                  forecast-body
                                  (let [decoded (decode-forecast (:ok forecast-body)
                                                                 (:latitude forecast)
                                                                 (:longitude forecast))]
                                    (if (:error decoded)
                                      decoded
                                      (assoc decoded
                                             :air (decode-air air-body)
                                             :regional (decode-regional region-body
                                                                        (:model region)
                                                                        (:latitude region)
                                                                        (:longitude region)
                                                                        (:temperature (:current decoded))
                                                                        (:precipitation (:current decoded))))))))))))
          ))
      (.catch error-result)))

(defn search-places
  "Search Open-Meteo and return places already snapped to the privacy grid."
  [query language]
  (let [name (str/trim (or query ""))]
    (if (< (count name) 2)
      (js/Promise.resolve {:results []})
      (let [request (geocoding-request name (or language "en"))]
        (-> (fetch-json (:url request))
            (.then (fn [result]
                     (if (:error result)
                       result
                       (decode-places (:ok result)))))
            (.catch error-result))))))

(s/def ::typed-failure
  (s/and map?
         #(keyword? (:error %))
         #(not-any? #{:lat :lon :latitude :longitude} (keys %))))

(s/fdef strip-response
  :args (s/cat :schema any? :payload any?)
  :ret any?)

(s/fdef decode-forecast
  :args (s/cat :payload any? :latitude number? :longitude number?)
  :ret (s/or :forecast map? :failure ::typed-failure))

(s/fdef decode-places
  :args (s/cat :payload any?)
  :ret (s/or :places map? :failure ::typed-failure))

(s/fdef decode-air
  :args (s/cat :payload any?)
  :ret (s/nilable map?))
