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
  {:en "en-US" :fr "fr-FR" :es "es-ES"})

(def ^:private days-in-month
  [31 28 31 30 31 30 31 31 30 31 30 31])

(defn- leap-year?
  [year]
  (and (zero? (mod year 4))
       (or (not (zero? (mod year 100)))
           (zero? (mod year 400)))))

(defn- parse-calendar-date
  "Strict YYYY-MM-DD reader for the leading calendar date of a timestamp.
   Returns [year month day] only for a real Gregorian date; nil otherwise, so
   impossible dates and rollovers are rejected instead of being normalised by
   the JS Date constructor."
  [iso]
  (when (and (string? iso) (>= (count iso) 10))
    (when-let [[_ year month day]
               (re-matches #"([0-9]{4})-([0-9]{2})-([0-9]{2})" (subs iso 0 10))]
      (let [year (js/parseInt year 10)
            month (js/parseInt month 10)
            day (js/parseInt day 10)
            limit (if (and (= month 2) (leap-year? year))
                    29
                    (nth days-in-month (dec month) 0))]
        ;; Date.UTC maps years 0-99 onto 1900-1999, so reject them outright
        ;; rather than silently formatting the wrong century.
        (when (and (<= 1000 year 9999) (<= 1 month 12) (<= 1 day limit))
          [year month day])))))

(defn format-date
  "Long weekday and date from an Open-Meteo local timestamp or date string.
   The date is read as a plain calendar date, so no timezone shift is applied.
   Returns nil for anything that is not a real calendar date, and never throws."
  [iso locale]
  (when-let [[year month day] (parse-calendar-date iso)]
    (try
      (let [date (js/Date. (.UTC js/Date year (dec month) day))
            formatter (js/Intl.DateTimeFormat
                       (get intl-locales locale "en-US")
                       #js {:weekday "long" :month "long" :day "numeric" :timeZone "UTC"})]
        (.format formatter date))
      (catch :default _ nil))))

(defn format-hour
  "Compact hour label for the five-point timelines: \"2 PM\" in English.
   Other locales keep the app's existing 24-hour clock rather than switching to
   the original's Intl hour-only form."
  [iso locale]
  (when (and (string? iso) (>= (count iso) 16))
    (let [hour (js/parseInt (subs iso 11 13) 10)]
      (if (= locale :en)
        (let [hour12 (let [wrapped (mod hour 12)] (if (zero? wrapped) 12 wrapped))]
          (str hour12 " " (t locale (if (< hour 12) :time.am :time.pm))))
        (subs iso 11 16)))))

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
