(ns daymark.weather.schema
  "Open-Meteo forecast boundary: grid-round first, then validate with Malli.

   The clean map carries current temperature, feels-like, weather code, and the
   next five hourly temperature and precipitation-probability readings. Raw
   coordinates are never placed on the request URL."
  (:require [daymark.privacy.grid :as grid]
            [malli.core :as m]))

(def ^:private forecast-url-base "https://api.open-meteo.com/v1/forecast")
(def ^:private max-response-chars (* 4 1024 1024))
(def ^:private fetch-timeout-ms 10000)

(defn- finite? [value]
  (and (number? value) (js/Number.isFinite value)))

(def ^:private finite-number
  [:fn {:error/message "expected a finite number"} finite?])

(def weather-response
  "Open-Meteo forecast fields this phase reads. Unknown keys are ignored."
  [:map {:closed false}
   [:current
    [:map {:closed false}
     [:time {:optional true} [:maybe :string]]
     [:temperature_2m finite-number]
     [:apparent_temperature finite-number]
     [:weather_code finite-number]]]
   [:hourly
    [:map {:closed false}
     [:time [:vector :string]]
     [:temperature_2m [:vector [:maybe finite-number]]]
     [:precipitation_probability [:vector [:maybe finite-number]]]]]])

(defn condition-label
  "Plain-English label for a WMO weather code."
  [code]
  (case (long code)
    0 "Clear"
    (1 2) "Mostly clear"
    3 "Overcast"
    (45 48) "Misty"
    (51 53 55 56 57) "Drizzle"
    (61 63 65 66 67) "Rain"
    (71 73 75 77) "Snow"
    (80 81 82) "Showers"
    (85 86) "Snow showers"
    (95 96 99) "Thunder"
    "Changeable"))

(defn- hour-key [time]
  (if (and (string? time) (>= (count time) 13))
    (subs time 0 13)
    time))

(defn- next-five-hours [current-time hourly]
  (let [rows (mapv (fn [time temperature precipitation]
                     {:time time
                      :temperature temperature
                      :precipitation-probability precipitation})
                   (:time hourly)
                   (:temperature_2m hourly)
                   (:precipitation_probability hourly))
        start (hour-key current-time)
        upcoming (if (string? start)
                  (vec (drop-while #(neg? (compare (hour-key (:time %)) start)) rows))
                  rows)
        chosen (vec (take 5 upcoming))
        usable? (fn [{:keys [time temperature precipitation-probability]}]
                  (and (string? time)
                       (seq time)
                       (finite? temperature)
                       (finite? precipitation-probability)))]
    (when (and (= 5 (count chosen)) (every? usable? chosen))
      chosen)))

(defn- malformed []
  {:error :malformed
   :message "Weather service sent data in an unexpected shape."})

(defn- ->clj [payload]
  (if (object? payload)
    (js->clj payload :keywordize-keys true)
    payload))

(defn decode-weather
  "Validate `payload` and return a clean forecast map, or `{:error :malformed ...}`.

   `latitude` and `longitude` are the rounded coordinates that were requested.
   Values echoed by the service are not copied into the result."
  [payload latitude longitude]
  (let [data (->clj payload)]
    (if-not (m/validate weather-response data)
      (malformed)
      (let [current (:current data)
            hourly (next-five-hours (:time current) (:hourly data))]
        (if-not hourly
          (malformed)
          {:latitude latitude
           :longitude longitude
           :temperature (:temperature_2m current)
           :feels-like (:apparent_temperature current)
           :weather-code (long (:weather_code current))
           :condition (condition-label (:weather_code current))
           :hourly hourly})))))

(defn- forecast-url [latitude longitude]
  (let [params (js/URLSearchParams.)]
    (.set params "latitude" (str latitude))
    (.set params "longitude" (str longitude))
    (.set params "current" "temperature_2m,apparent_temperature,weather_code")
    (.set params "hourly" "temperature_2m,precipitation_probability")
    (.set params "forecast_days" "2")
    (.set params "timezone" "auto")
    (str forecast-url-base "?" (.toString params))))

(defn forecast-request
  "Build the Open-Meteo request for a raw fix. The URL contains only the grid cell.

   Throws RangeError when `lat` or `lon` cannot be rounded."
  [lat lon]
  (let [{:keys [latitude longitude]} (grid/round-to-grid lat lon)]
    {:latitude latitude
     :longitude longitude
     :url (forecast-url latitude longitude)}))

(defn- fetch-init []
  (if (and (exists? js/AbortSignal) (.-timeout js/AbortSignal))
    #js {:signal (.timeout js/AbortSignal fetch-timeout-ms)}
    #js {}))

(defn- read-body [resp latitude longitude]
  (if-not (.-ok resp)
    {:error :http
     :status (.-status resp)
     :message "Weather data isn't available right now. Try again shortly."}
    (-> (.text resp)
        (.then (fn [text]
                 (if (> (count text) max-response-chars)
                   {:error :malformed
                    :message "Weather service sent a response we could not read."}
                   (try
                     (decode-weather (js/JSON.parse text) latitude longitude)
                     (catch :default _
                       {:error :malformed
                        :message "Weather service sent a response we could not read."}))))))))

(defn- error-result [err]
  (cond
    (instance? js/RangeError err)
    {:error :invalid-coordinates
     :message (.-message err)}

    (or (= (.-name err) "AbortError")
        (= (.-name err) "TimeoutError"))
    {:error :timeout
     :message "The weather service took too long to respond."}

    :else
    {:error :network
     :message "We couldn't reach the weather service."}))

(defn fetch-weather
  "Fetch the forecast for a raw `lat`/`lon`.

   Rounds on device first, requests that cell from Open-Meteo, and resolves to
   either a clean forecast map or a map of `:error` and `:message`. The
   function does not read the device position."
  [lat lon]
  (-> (js/Promise.resolve nil)
      (.then (fn [_] (forecast-request lat lon)))
      (.then (fn [{:keys [latitude longitude url]}]
               (-> (js/fetch url (fetch-init))
                   (.then #(read-body % latitude longitude)))))
      (.catch (fn [err] (error-result err)))))
