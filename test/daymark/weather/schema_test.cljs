(ns daymark.weather.schema-test
  (:require [cljs.test :refer [deftest is testing]]
            [daymark.weather.schema :as weather]))

(def ^:private payload
  {:latitude 51.5074
   :longitude -0.1278
   :timezone "Europe/London"
   :current {:time "2026-12-12T10:20"
             :temperature_2m 8.2
             :apparent_temperature 6.4
             :relative_humidity_2m 72
             :dew_point_2m 3.5
             :weather_code 3
             :uv_index 1
             :is_day 1
             :wind_speed_10m 12}
   :hourly {:time ["2026-12-12T10:00" "2026-12-12T11:00"]
            :temperature_2m [8.2 8.0]
            :precipitation_probability [20 30]
            :uv_index [1 1]}
   :daily {:time ["2026-12-12" "2026-12-13" "2026-12-14"]
           :temperature_2m_max [9 10 8]
           :temperature_2m_min [3 4 2]
           :weather_code [3 2 61]
           :uv_index_max [1 2 1]
           :sunrise ["2026-12-12T08:00" "2026-12-13T08:01" "2026-12-14T08:02"]
           :sunset ["2026-12-12T15:50" "2026-12-13T15:49" "2026-12-14T15:48"]}})

(deftest decode-forecast-drops-echoed-coordinates
  (let [decoded (weather/decode-forecast payload 51.5 -0.125)]
    (is (= 51.5 (:latitude decoded)))
    (is (= -0.125 (:longitude decoded)))
    (is (= 8.2 (:temperature (:current decoded))))
    (is (= 6.4 (:feels-like (:current decoded))))
    (is (= 3 (:weather-code (:current decoded))))
    (is (= 2 (count (:hourly decoded))))
    (is (= 3 (count (:daily decoded))))
    (is (nil? (:error decoded)))))

(deftest decode-forecast-rejects-an-empty-body
  (is (= :malformed (:error (weather/decode-forecast {} 0 0))))
  (is (= "Weather service sent data in an unexpected shape."
         (:message (weather/decode-forecast {} 0 0)))))

(deftest requests-use-the-grid-cell-only
  (testing "forecast"
    (let [request (weather/forecast-request 51.5074 -0.1278)]
      (is (= 51.5 (:latitude request)))
      (is (= -0.125 (:longitude request)))
      (is (re-find #"^https://api\.open-meteo\.com/v1/forecast\?" (:url request)))
      (is (re-find #"latitude=51\.5(?:&|$)" (:url request)))
      (is (re-find #"longitude=-0\.125(?:&|$)" (:url request)))
      (is (re-find #"dew_point_2m" (:url request)))
      (is (re-find #"is_day" (:url request)))
      (is (not (re-find #"51\.5074" (:url request))))
      (is (not (re-find #"-0\.1278" (:url request))))))
  (testing "air quality"
    (let [request (weather/air-quality-request 51.5074 -0.1278)]
      (is (re-find #"^https://air-quality-api\.open-meteo\.com/v1/air-quality\?" (:url request)))
      (is (re-find #"us_aqi" (:url request)))
      (is (re-find #"nitrogen_dioxide" (:url request)))
      (is (not (re-find #"51\.5074" (:url request))))))
  (testing "regional model is omitted outside coverage and rounded inside it"
    (is (nil? (weather/regional-request -33.8688 151.2093)))
    (let [london (weather/regional-request 51.5074 -0.1278)]
      (is (= :ukmo (:id (:model london))))
      (is (re-find #"models=ukmo_uk_deterministic_2km" (:url london)))
      (is (re-find #"latitude=51\.5(?:&|$)" (:url london)))
      (is (not (re-find #"51\.5074" (:url london))))))
  (testing "geocoding carries the locale and no coordinates"
    (let [url (:url (weather/geocoding-request "Paris" "fr"))]
      (is (re-find #"^https://geocoding-api\.open-meteo\.com/v1/search\?" url))
      (is (re-find #"language=fr" url))
      (is (not (re-find #"latitude=" url)))))
  (testing "selected places are grid cells"
    (is (= [{:name "London" :country "United Kingdom" :admin1 "England"
             :latitude 51.5 :longitude -0.125}]
           (weather/round-places [{:name "London"
                                   :country "United Kingdom"
                                   :admin1 "England"
                                   :latitude 51.5074
                                   :longitude -0.1278}]))))
  (is (thrown? js/RangeError (weather/forecast-request 91 0))))
