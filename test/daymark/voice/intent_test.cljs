(ns daymark.voice.intent-test
  (:require [cljs.test :refer [deftest is testing]]
            [clojure.string :as str]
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

;; ---------------------------------------------------------------------------
;; Locale coverage, folding, and hostile input
;; ---------------------------------------------------------------------------

(def ^:private probes
  "One phrase and one distinctive answer fragment per intent and locale."
  {:en {:uv ["sunscreen" #"UV index is 6"]
        :air ["aqi" #"air quality index is 55"]
        :wind ["gust" #"20 km/h"]
        :rain ["umbrella" #"10 percent"]
        :sun ["sunrise" #"5:00 AM"]
        :outlook ["tomorrow" #"Rain"]
        :temperature ["how cold" #"18°"]}
   :fr {:uv ["solaire" #"indice UV est de 6"]
        :air ["qualite" #"qualité de l'air est de 55"]
        :wind ["rafale" #"20 km/h"]
        :rain ["parapluie" #"10 pour cent"]
        :sun ["coucher" #"05:00"]
        :outlook ["demain" #"Pluie"]
        :temperature ["ressenti" #"18°"]}
   :es {:uv ["protector" #"índice UV es 6"]
        :air ["contaminacion" #"calidad del aire es 55"]
        :wind ["rafaga" #"20 km/h"]
        :rain ["paraguas" #"10 por ciento"]
        :sun ["amanecer" #"05:00"]
        :outlook ["pronostico" #"Lluvia"]
        :temperature ["sensacion" #"18°"]}})

(def ^:private coordinate-forecast
  (assoc forecast
         :latitude "LAT-SENTINEL"
         :longitude "LON-SENTINEL"
         :lat "LAT-SENTINEL"
         :lon "LON-SENTINEL"))

(deftest every-intent-is-recognised-and-answered-in-every-locale
  (doseq [[locale intents] probes
          [expected [phrase answer-pattern]] intents]
    (testing (str (name locale) " asks for " (name expected))
      (is (= expected (intent/recognize locale phrase)))
      (is (re-find answer-pattern (intent/answer phrase forecast locale :c))))))

(deftest unit-selection-flows-through-the-answer
  (is (re-find #"64°" (intent/answer "temperature" forecast :en :f)))
  (is (re-find #"12 mph" (intent/answer "wind" forecast :en :f)))
  (is (re-find #"64°" (intent/answer "température" forecast :fr :f)))
  (is (re-find #"64°" (intent/answer "temperatura" forecast :es :f))))

(deftest accent-folding-and-case-insensitivity
  (doseq [[locale phrase expected]
          [[:fr "TEMPÉRATURE" :temperature]
           [:fr "Prévision" :outlook]
           [:fr "LEVER DU SOLEIL" :sun]
           [:es "MAÑANA" :outlook]
           [:es "SENSACIÓN" :temperature]
           [:es "¿Va a LLOVER?" :rain]
           [:en "WHAT IS THE UV" :uv]
           [:en "How Cold Is It?" :temperature]]]
    (is (= expected (intent/recognize locale phrase)) (str locale " " phrase))))

(deftest earlier-intents-win-ties
  (is (= :uv (intent/recognize :en "uv and sunrise")))
  (is (= :uv (intent/recognize :fr "coucher solaire")))
  (is (= :uv (intent/recognize :es "amanecer uv")))
  (is (= :rain (intent/recognize :en "rain or tomorrow"))))

(deftest unknown-queries-fall-back-per-locale
  (doseq [locale [:en :fr :es]]
    (let [unknown (intent/answer "zzzz" forecast locale :c)]
      (is (string? unknown))
      (is (pos? (count unknown)))
      (is (nil? (intent/recognize locale "zzzz")))
      (is (nil? (intent/recognize locale nil)))
      (is (= unknown (intent/answer nil forecast locale :c)))
      (is (= unknown (intent/answer "" forecast locale :c)))))
  (is (re-find #"température" (intent/answer "merci" forecast :fr :c)))
  (is (re-find #"temperatura" (intent/answer "hola" forecast :es :c)))
  (is (= 3 (count (distinct (map #(intent/answer "zzzz" forecast % :c) [:en :fr :es]))))))

(deftest answers-are-strings-and-leak-no-coordinates
  (doseq [[locale intents] probes
          [_ [phrase _]] intents
          unit [:c :f]]
    (let [spoken (intent/answer phrase coordinate-forecast locale unit)]
      (is (string? spoken) (str locale " " phrase " " unit))
      (is (pos? (count spoken)))
      (is (not (str/includes? spoken "SENTINEL")))
      (is (not (str/includes? spoken "51.5074")))))
  (testing "the transcript itself is never echoed back"
    (is (not (str/includes? (intent/answer "LAT-SENTINEL uv" coordinate-forecast :en :c)
                            "SENTINEL")))))

(deftest answers-survive-nil-and-empty-forecasts
  (doseq [[locale intents] probes
          [_ [phrase _]] intents
          empty-forecast [nil
                          {}
                          {:current {} :hourly [] :daily [] :air {}}]]
    (let [spoken (intent/answer phrase empty-forecast locale :c)]
      (is (string? spoken) (str locale " " phrase))
      (is (pos? (count spoken))))))
