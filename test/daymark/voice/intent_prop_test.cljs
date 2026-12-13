(ns daymark.voice.intent-prop-test
  (:require [cljs.test :refer [deftest is]]
            [clojure.string :as str]
            [clojure.test.check :as tc]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]
            [daymark.voice.intent :as intent]))

(def ^:private forecast
  {:latitude "LAT-SENTINEL"
   :longitude "LON-SENTINEL"
   :lat "LAT-SENTINEL"
   :lon "LON-SENTINEL"
   :current {:temperature 18 :feels-like 17 :weather-code 1 :uv-index 6 :wind-speed 20}
   :hourly [{:time "2026-06-21T12:00" :temperature 18 :precipitation-probability 10
             :precipitation 0 :uv-index 6 :weather-code 1 :wind-speed 20 :wind-gusts 24 :snowfall 0}]
   :daily [{:date "2026-06-21" :weather-code 1 :temp-max 22 :temp-min 12
            :sunrise "2026-06-21T05:00" :sunset "2026-06-21T21:00"}
           {:date "2026-06-22" :weather-code 61 :temp-max 16 :temp-min 9}]
   :air {:us-aqi 55}})

(def ^:private triggers
  "One phrase per intent that does not also name an earlier intent."
  {:en {:uv "sunscreen"
        :air "aqi"
        :wind "gust"
        :rain "umbrella"
        :sun "sunrise"
        :outlook "tomorrow"
        :temperature "how cold"}
   :fr {:uv "solaire"
        :air "qualite"
        :wind "rafale"
        :rain "parapluie"
        :sun "coucher"
        :outlook "demain"
        :temperature "ressenti"}
   :es {:uv "protector"
        :air "contaminacion"
        :wind "rafaga"
        :rain "paraguas"
        :sun "amanecer"
        :outlook "pronostico"
        :temperature "sensacion"}})

(def ^:private locales [:en :fr :es])

(def ^:private pad-gen
  (gen/fmap #(apply str %)
            (gen/vector (gen/elements ["b" "z"]) 0 6)))

(def ^:private noise-gen
  (gen/fmap #(apply str %)
            (gen/vector (gen/elements ["b" "z" " "]) 0 12)))

(defn- unknown [locale]
  (intent/answer "bz bz" forecast locale :c))

(deftest each-locale-parses-its-own-phrases
  (let [result (tc/quick-check 60
                               (prop/for-all [locale (gen/elements locales)
                                              intent-key (gen/elements intent/intent-order)
                                              prefix pad-gen
                                              suffix pad-gen]
                                 (let [phrase (get-in triggers [locale intent-key])
                                       transcript (str prefix phrase suffix)
                                       heard (intent/recognize locale transcript)
                                       spoken (intent/answer transcript forecast locale :c)]
                                   (and (= intent-key heard)
                                        (string? spoken)
                                        (not= spoken (unknown locale))
                                        (not (str/includes? spoken "LAT-SENTINEL"))
                                        (not (str/includes? spoken "LON-SENTINEL"))))))]
    (is (:pass? result)
        (pr-str (select-keys result [:fail :shrunk :result])))))

(deftest unknown-transcripts-stay-in-locale-and-drop-coordinates
  (let [result (tc/quick-check 40
                               (prop/for-all [locale (gen/elements locales)
                                              noise noise-gen]
                                 (let [spoken (intent/answer noise forecast locale :c)]
                                   (and (nil? (intent/recognize locale noise))
                                        (= spoken (unknown locale))
                                        (not (str/includes? spoken "LAT-SENTINEL"))))))]
    (is (:pass? result)
        (pr-str (select-keys result [:fail :shrunk :result])))))

(deftest the-same-question-is-answered-in-the-active-locale
  (let [en (intent/answer "uv" forecast :en :c)
        fr (intent/answer "uv" forecast :fr :c)
        es (intent/answer "uv" forecast :es :c)]
    (is (not= en fr))
    (is (not= en es))
    (is (not= fr es))))
