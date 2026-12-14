(ns daymark.e2e.fixtures
  "Open-Meteo stand-ins shared by the PWA suite.")

(def places
  {:results [{:name "Paris"
              :country "France"
              :admin1 "Ile-de-France"
              :latitude 48.8566
              :longitude 2.3522}]})

(def air
  {:current {:us_aqi 42 :pm2_5 8 :pm10 12 :ozone 40 :nitrogen_dioxide 10}})

(def regional
  {:current {:temperature_2m 7.5 :precipitation 0}})

(def times
  ["2026-12-12T10:00"
   "2026-12-12T11:00"
   "2026-12-12T12:00"
   "2026-12-12T13:00"
   "2026-12-12T14:00"])

(defn- current []
  {:time "2026-12-12T10:00"
   :temperature_2m 8.2
   :apparent_temperature 6.4
   :relative_humidity_2m 70
   :dew_point_2m 3.1
   :weather_code 3
   :uv_index 1
   :wind_speed_10m 12
   :wind_direction_10m 180
   :wind_gusts_10m 20
   :is_day 1
   :precipitation 0
   :cloud_cover 80})

(defn- daily []
  {:time ["2026-12-12" "2026-12-13" "2026-12-14"]
   :weather_code [3 2 61]
   :temperature_2m_max [11 10 9]
   :temperature_2m_min [4 3 2]
   :uv_index_max [1 2 1]
   :sunrise ["2026-12-12T07:56" "2026-12-13T07:57" "2026-12-14T07:58"]
   :sunset ["2026-12-12T15:50" "2026-12-13T15:49" "2026-12-14T15:48"]
   :precipitation_probability_max [60 40 20]
   :precipitation_sum [1 0.2 0]
   :wind_gusts_10m_max [29 30 28]})

(defn forecast-with
  "Forecast body whose hourly temperatures are `temperatures` (nil for a gap)."
  ([temperatures] (forecast-with temperatures times))
  ([temperatures hourly-times]
   (let [n (count hourly-times)]
     {:latitude 51.5
      :longitude -0.125
      :timezone "Europe/London"
      :current (current)
      :hourly {:time (vec hourly-times)
               :temperature_2m (vec temperatures)
               :precipitation_probability (mapv #(* 10 (inc %)) (range n))
               :uv_index (vec (repeat n 1))
               :precipitation (vec (repeat n 0))
               :weather_code (vec (repeat n 3))
               :wind_speed_10m (vec (repeat n 12))
               :wind_gusts_10m (vec (repeat n 20))
               :snowfall (vec (repeat n 0))}
      :daily (daily)})))

(def london-forecast
  (forecast-with [8.2 8.4 8.6 8.8 9]))

(defn mock-open-meteo
  "Answer every Open-Meteo request with the fixture that matches its host."
  [page forecast]
  (.route page #"open-meteo\.com"
          (fn [route]
            (let [url (.url (.request route))
                  body (cond
                         (.includes url "geocoding-api") places
                         (.includes url "air-quality-api") air
                         (.includes url "models=") regional
                         :else forecast)]
              (.fulfill route #js {:status 200
                                   :contentType "application/json"
                                   :body (js/JSON.stringify (clj->js body))})))))
