(ns daymark.voice.intent
  "Ask Daymark. Maps one ephemeral transcript to a short spoken answer.

   Locales are `:en`, `:fr`, and `:es`. The transcript is accent-folded and
   matched against `intent-order`; it is not returned and it is not stored.
   Coordinates on the forecast are ignored."
  (:require [cljs.spec.alpha :as s]
            [clojure.string :as str]
            [daymark.i18n.core :as i18n]
            [daymark.weather.domain :as domain]))

(def ^:private phrases
  {:en {:uv #{"uv" "sunscreen" "sunburn"}
        :air #{"air" "aqi" "pollution"}
        :wind #{"wind" "gust"}
        :rain #{"rain" "umbrella" "shower"}
        :sun #{"sunrise" "sunset" "daylight" "solar noon"}
        :outlook #{"tomorrow" "outlook" "three day" "3 day"}
        :temperature #{"temperature" "temp" "how hot" "how cold" "feels"}}
   :fr {:uv #{"uv" "solaire" "creme"}
        :air #{"air" "qualite" "pollution"}
        :wind #{"vent" "rafale"}
        :rain #{"pluie" "parapluie" "averse"}
        :sun #{"lever" "coucher" "soleil" "jour"}
        :outlook #{"demain" "prevision" "trois jour"}
        :temperature #{"temperature" "chaud" "froid" "ressenti"}}
   :es {:uv #{"uv" "solar" "protector"}
        :air #{"aire" "calidad" "contaminacion"}
        :wind #{"viento" "rafaga"}
        :rain #{"lluvia" "llov" "paraguas" "chubasco"}
        :sun #{"amanecer" "atardecer" "luz" "sol"}
        :outlook #{"manana" "pronostico" "tres dias"}
        :temperature #{"temperatura" "calor" "frio" "sensacion"}}})

(def intent-order
  "Match priority. The first intent whose phrase occurs in the transcript wins,
   so a question that mentions UV and sun is answered as UV."
  [:uv :air :wind :rain :sun :outlook :temperature])

(defn- fold [text]
  (-> (str/lower-case (or text ""))
      (str/replace #"é|è|ê" "e")
      (str/replace #"á|à" "a")
      (str/replace #"í" "i")
      (str/replace #"ó" "o")
      (str/replace #"ú" "u")
      (str/replace #"ñ" "n")))

(defn- mentions? [locale intent transcript]
  (some #(str/includes? transcript %) (get-in phrases [locale intent])))

(defn recognize
  "First intent in `transcript` for `locale`, or nil when nothing matches.

   `locale` is `:en`, `:fr`, or `:es`. Matching is case-insensitive and
   accent-folded. `intent-order` decides ties. The transcript is not retained."
  [locale transcript]
  (let [heard (fold transcript)]
    (first (filter #(mentions? locale % heard) intent-order))))

(defn- outlook-line [forecast locale unit]
  (let [day (second (:daily forecast))
        label (i18n/t locale :outlook.tomorrow)]
    (if day
      (i18n/t locale :voice.answer.outlook
              {:day label
               :high (or (domain/display-temp (:temp-max day) unit) "—")
               :low (or (domain/display-temp (:temp-min day) unit) "—")
               :condition (i18n/t locale (or (domain/condition-key (:weather-code day))
                                             :conditions.changeable))})
      (i18n/t locale :voice.answer.unknown))))

(defn answer
  "Spoken reply for a transcript. The transcript itself is not returned.

   `locale` is `:en`, `:fr`, or `:es` and `unit` is `:c` or `:f`. An
   unrecognised transcript returns the locale's unknown-intent sentence.
   Forecast coordinates are not read and cannot appear in the reply."
  [transcript forecast locale unit]
  (let [intent (recognize locale transcript)
        current (:current forecast)
        sun (domain/sun-path forecast)]
    (case intent
      :uv (i18n/t locale :voice.answer.uv
                  {:value (if (domain/finite? (:uv-index current))
                             (str (:uv-index current))
                             "—")})
      :air (i18n/t locale :voice.answer.air
                   {:value (if (domain/finite? (:us-aqi (:air forecast)))
                              (str (js/Math.round (:us-aqi (:air forecast))))
                              "—")})
      :wind (i18n/t locale :voice.answer.wind
                    {:value (or (domain/display-wind (:wind-speed current) unit) "—")})
      :rain (i18n/t locale :voice.answer.rain
                    {:value (or (:peak (domain/rain-timeline forecast)) 0)})
      :sun (if (:unavailable sun)
             (i18n/t locale :sun.unavailable)
             (i18n/t locale :voice.answer.sun
                     {:sunrise (or (i18n/format-time (:sunrise sun) locale) "—")
                      :sunset (or (i18n/format-time (:sunset sun) locale) "—")}))
      :outlook (outlook-line forecast locale unit)
      :temperature (i18n/t locale :voice.answer.temperature
                           {:temp (or (domain/display-temp (:temperature current) unit) "—")
                            :feels (or (domain/display-temp (:feels-like current) unit) "—")})
      (i18n/t locale :voice.answer.unknown))))

(s/def ::locale #{:en :fr :es})
(s/def ::unit #{:c :f})
(s/def ::intent #{:uv :air :wind :rain :sun :outlook :temperature})

(s/fdef recognize
  :args (s/cat :locale ::locale :transcript (s/nilable string?))
  :ret (s/nilable ::intent))

(s/fdef answer
  :args (s/cat :transcript (s/nilable string?)
               :forecast (s/nilable map?)
               :locale ::locale
               :unit ::unit)
  :ret (s/and string? #(pos? (count %))))
