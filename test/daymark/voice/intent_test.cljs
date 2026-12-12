(ns daymark.voice.intent-test
  (:require [cljs.test :refer [deftest is]]
            [daymark.voice.intent :as intent]))

(def ^:private forecast
  {:current {:temperature 18 :feels-like 17 :weather-code 1 :uv-index 6 :wind-speed 20}
   :hourly [{:time "2026-06-21T12:00" :temperature 18 :precipitation-probability 10
             :precipitation 0 :uv-index 6 :weather-code 1 :wind-speed 20 :wind-gusts 24 :snowfall 0}]
   :daily [{:date "2026-06-21" :weather-code 1 :temp-max 22 :temp-min 12
            :sunrise "2026-06-21T05:00" :sunset "2026-06-21T21:00"}
           {:date "2026-06-22" :weather-code 61 :temp-max 16 :temp-min 9}]
   :air {:us-aqi 55}})

(deftest intents-answer-in-the-active-locale
  (is (re-find #"18°" (intent/answer "what is the temperature" forecast :en :c)))
  (is (re-find #"64°" (intent/answer "how hot is it" forecast :en :f)))
  (is (re-find #"10" (intent/answer "will it rain" forecast :en :c)))
  (is (re-find #"6" (intent/answer "what is the uv" forecast :en :c)))
  (is (re-find #"55" (intent/answer "how is the air" forecast :en :c)))
  (is (re-find #"20 km/h" (intent/answer "is it windy" forecast :en :c)))
  (is (re-find #"5:00 AM" (intent/answer "when is sunrise" forecast :en :c)))
  (is (re-find #"Rain" (intent/answer "what about tomorrow" forecast :en :c)))
  (is (re-find #"Il fait" (intent/answer "quelle temperature" forecast :fr :c)))
  (is (re-find #"pluie" (intent/answer "risque de pluie" forecast :fr :c)))
  (is (re-find #"Hace" (intent/answer "cual es la temperatura" forecast :es :c)))
  (is (re-find #"lluvia" (intent/answer "va a llover" forecast :es :c)))
  (is (re-find #"temperature" (intent/answer "hello there" forecast :en :c))))
