(ns daymark.voice.narration-test
  (:require [cljs.test :refer [deftest is]]
            [daymark.voice.narration :as narration]))

(def ^:private forecast
  {:current {:temperature 12 :feels-like 10 :weather-code 3 :uv-index 1 :wind-speed 14}
   :hourly [{:time "2026-06-21T12:00" :temperature 12 :precipitation-probability 60
             :precipitation 0 :uv-index 1 :weather-code 3 :wind-speed 14 :wind-gusts 20 :snowfall 0}]
   :daily [{:date "2026-06-21" :weather-code 3 :temp-max 14 :temp-min 8
            :sunrise "2026-06-21T05:00" :sunset "2026-06-21T21:00"}]
   :air {:us-aqi 42}})

(deftest hear-today-covers-every-locale
  (doseq [locale [:en :fr :es]]
    (let [script (narration/hear-today forecast locale :c)]
      (is (re-find #"12°" script))
      (is (re-find #"42" script))
      (is (re-find #"60" script))))
  (is (not= (narration/hear-today forecast :en :c)
            (narration/hear-today forecast :fr :c)))
  (is (re-find #"54°" (narration/hear-today forecast :en :f))))
