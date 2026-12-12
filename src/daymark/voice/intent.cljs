(ns daymark.voice.intent
  "Ask Daymark. Maps one ephemeral transcript to a short spoken answer."
  (:require [clojure.string :as str]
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

(def ^:private order [:uv :air :wind :rain :sun :outlook :temperature])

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
  "Spoken reply for a transcript. The transcript itself is not returned."
  [transcript forecast locale unit]
  (let [heard (fold transcript)
        intent (first (filter #(mentions? locale % heard) order))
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
