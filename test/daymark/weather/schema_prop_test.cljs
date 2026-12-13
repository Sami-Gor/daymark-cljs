(ns daymark.weather.schema-prop-test
  (:require [cljs.test :refer [deftest is testing]]
            [clojure.string :as str]
            [clojure.test.check :as tc]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]
            [daymark.weather.schema :as weather]
            [malli.core :as m]))

(def ^:private valid-forecast
  {:timezone "Europe/London"
   :current {:time "2026-12-12T10:00"
             :temperature_2m 8.2
             :apparent_temperature 6.4
             :weather_code 3
             :uv_index 1}
   :hourly {:time ["2026-12-12T10:00" "2026-12-12T11:00"]
            :temperature_2m [8.2 8.4]}
   :daily {:time ["2026-12-12"]
           :temperature_2m_max [11]
           :temperature_2m_min [4]
           :weather_code [3]}})

(def ^:private malformed-gen
  (gen/one-of
   [(gen/return nil)
    (gen/return {})
    (gen/return [])
    (gen/return "forecast")
    (gen/return {:current {}})
    (gen/return {:current {:temperature_2m "hot" :weather_code 1}})
    (gen/return {:current {:temperature_2m js/NaN :weather_code 1}})
    (gen/return {:current {:temperature_2m 1 :weather_code "x"}})
    (gen/return {:current {:temperature_2m 1}})
    (gen/return {:current {:temperature_2m js/Infinity :weather_code 0}})]))

(defn- typed-failure? [result]
  (and (map? result)
       (= :malformed (:error result))
       (string? (:message result))
       (= #{:error :message} (set (keys result)))))

(defn- known-forecast-keys []
  #{:timezone :timezone_abbreviation :utc_offset_seconds :current :hourly :daily})

(def ^:private extra-key-gen
  (gen/such-that (complement (known-forecast-keys))
                 (gen/fmap #(keyword (str "extra-" %)) gen/nat)
                 20))

(deftest malformed-forecasts-are-typed-failures
  (testing "a known-bad body does not throw and does not leak coordinates"
    (doseq [payload [{} nil {:current {:temperature_2m "hot" :weather_code 1}}
                     {:latitude 51.5074 :longitude -0.1278}]]
      (is (typed-failure? (weather/decode-forecast payload 51.5 -0.125)))))
  (let [result (tc/quick-check 80
                               (prop/for-all [payload malformed-gen]
                                 (typed-failure? (weather/decode-forecast payload 0 0))))]
    (is (:pass? result)
        (pr-str (select-keys result [:fail :shrunk :result])))))

(deftest unexpected-fields-are-stripped
  (testing "a marker key is removed from the decoded forecast and from the stripped body"
    (let [marker "unexpected-field-marker"
          payload (-> valid-forecast
                      (assoc :tracker marker
                             :latitude 51.5074
                             :longitude -0.1278)
                      (assoc-in [:current :extra] marker))
          stripped (weather/strip-response weather/forecast-response payload)
          decoded (weather/decode-forecast payload 51.5 -0.125)]
      (is (m/validate weather/forecast-response stripped))
      (is (not (contains? stripped :tracker)))
      (is (not (contains? stripped :latitude)))
      (is (not (contains? (:current stripped) :extra)))
      (is (nil? (:error decoded)))
      (is (= 51.5 (:latitude decoded)))
      (is (= -0.125 (:longitude decoded)))
      (is (not (str/includes? (pr-str decoded) marker)))
      (is (not (str/includes? (pr-str decoded) "51.5074")))))
  (let [result (tc/quick-check 60
                               (prop/for-all [extra-key extra-key-gen
                                              extra-val (gen/fmap #(str "leak-" %) gen/nat)]
                                 (let [payload (assoc valid-forecast extra-key extra-val)
                                       stripped (weather/strip-response weather/forecast-response payload)
                                       decoded (weather/decode-forecast payload 10 20)]
                                   (and (not (contains? stripped extra-key))
                                        (m/validate weather/forecast-response stripped)
                                        (nil? (:error decoded))
                                        (not (contains? decoded extra-key))
                                        (= 10 (:latitude decoded))
                                        (= 20 (:longitude decoded))
                                        (not (str/includes? (pr-str decoded) extra-val))))))]
    (is (:pass? result)
        (pr-str (select-keys result [:fail :shrunk :result])))))

(deftest places-and-air-follow-the-same-boundary
  (is (typed-failure? (weather/decode-places {:results "nope"})))
  (is (nil? (weather/decode-air {:current {:us_aqi "bad"}})))
  (let [stripped (weather/strip-response weather/air-response
                                         {:current {:us_aqi 42 :extra "leak"}
                                          :tracker "leak"})]
    (is (not (contains? stripped :tracker)))
    (is (not (contains? (:current stripped) :extra)))
    (is (= 42 (:us-aqi (weather/decode-air {:current {:us_aqi 42 :extra "leak"}}))))))
