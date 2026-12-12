(ns daymark.weather.schema-test
  (:require [cljs.test :refer [deftest is testing]]
            [daymark.weather.schema :as weather]))

(def ^:private payload
  {:latitude 51.5074
   :longitude -0.1278
   :generationtime_ms 0.12
   :current {:time "2026-12-12T10:20"
             :temperature_2m 8.2
             :apparent_temperature 6.4
             :weather_code 3
             :interval 900}
   :hourly {:time ["2026-12-12T08:00"
                   "2026-12-12T09:00"
                   "2026-12-12T10:00"
                   "2026-12-12T11:00"
                   "2026-12-12T12:00"
                   "2026-12-12T13:00"
                   "2026-12-12T14:00"
                   "2026-12-12T15:00"]
            :temperature_2m [1 2 3 4 5 6 7 8]
            :precipitation_probability [0 10 20 30 40 50 60 70]}})

(deftest decode-weather-reads-only-the-needed-fields
  (let [decoded (weather/decode-weather payload 51.5 -0.125)]
    (is (= {:latitude 51.5
            :longitude -0.125
            :temperature 8.2
            :feels-like 6.4
            :weather-code 3
            :condition "Overcast"
            :hourly [{:time "2026-12-12T10:00" :temperature 3 :precipitation-probability 20}
                     {:time "2026-12-12T11:00" :temperature 4 :precipitation-probability 30}
                     {:time "2026-12-12T12:00" :temperature 5 :precipitation-probability 40}
                     {:time "2026-12-12T13:00" :temperature 6 :precipitation-probability 50}
                     {:time "2026-12-12T14:00" :temperature 7 :precipitation-probability 60}]}
           decoded))
    (is (nil? (:error decoded)))))

(deftest decode-weather-rejects-a-payload-that-cannot-fill-five-hours
  (is (= :malformed
         (:error (weather/decode-weather {:current {:temperature_2m 1
                                                    :apparent_temperature 1
                                                    :weather_code 0}}
                                         0 0))))
  (is (= :malformed
         (:error (weather/decode-weather
                  (assoc-in payload [:hourly :temperature_2m 2] nil)
                  51.5 -0.125))))
  (is (= "Weather service sent data in an unexpected shape."
         (:message (weather/decode-weather {} 0 0)))))

(deftest forecast-request-sends-the-grid-cell-only
  (testing "London's raw sample is rounded before it is written into the URL"
    (let [request (weather/forecast-request 51.5074 -0.1278)]
      (is (= 51.5 (:latitude request)))
      (is (= -0.125 (:longitude request)))
      (is (re-find #"^https://api\.open-meteo\.com/v1/forecast\?" (:url request)))
      (is (re-find #"latitude=51\.5(?:&|$)" (:url request)))
      (is (re-find #"longitude=-0\.125(?:&|$)" (:url request)))
      (is (not (re-find #"51\.5074" (:url request))))
      (is (not (re-find #"-0\.1278" (:url request))))))
  (testing "unusable coordinates are refused before a URL exists"
    (is (thrown? js/RangeError (weather/forecast-request 91 0)))))
