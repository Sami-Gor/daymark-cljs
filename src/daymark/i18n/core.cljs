(ns daymark.i18n.core
  (:require [clojure.string :as str]
            [daymark.i18n.en :as en]
            [daymark.i18n.es :as es]
            [daymark.i18n.fr :as fr]))

(def locales [:en :fr :es])

(def dictionaries
  {:en en/dict
   :fr fr/dict
   :es es/dict})

(defn t
  ([locale k]
   (or (get (dictionaries locale) k)
       (get en/dict k)
       (name k)))
  ([locale k params]
   (reduce (fn [text [token value]]
             (str/replace text (str "{" (name token) "}") (str value)))
           (t locale k)
           params)))

(def ^:private intl-locales
  {:en "en-GB" :fr "fr-FR" :es "es-ES"})

(defn format-date
  "Long weekday and date from an Open-Meteo local timestamp or date string.
   The date is read as a plain calendar date, so no timezone shift is applied."
  [iso locale]
  (when (and (string? iso) (>= (count iso) 10))
    (let [year (js/parseInt (subs iso 0 4) 10)
          month (dec (js/parseInt (subs iso 5 7) 10))
          day (js/parseInt (subs iso 8 10) 10)]
      (when-not (js/isNaN year)
        (let [date (js/Date. (.UTC js/Date year month day))
              formatter (js/Intl.DateTimeFormat
                         (get intl-locales locale "en-GB")
                         #js {:weekday "long" :month "long" :day "numeric" :timeZone "UTC"})]
          (.format formatter date))))))

(defn format-time
  "Wall-clock time from an Open-Meteo local timestamp. No timezone conversion."
  [iso locale]
  (when (and (string? iso) (>= (count iso) 16))
    (let [hour (js/parseInt (subs iso 11 13) 10)
          minute (subs iso 14 16)]
      (if (= locale :en)
        (let [hour12 (let [wrapped (mod hour 12)] (if (zero? wrapped) 12 wrapped))
              suffix (t locale (if (< hour 12) :time.am :time.pm))]
          (str hour12 ":" minute " " suffix))
        (str (subs iso 11 13) ":" minute)))))
