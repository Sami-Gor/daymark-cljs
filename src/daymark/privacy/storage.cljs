(ns daymark.privacy.storage
  "The only localStorage Daymark is allowed to use.

   `daymark.locale` is en, fr, or es. `daymark.unit` is c or f.
   Coordinates, forecasts, and search history are never written."
  (:require [clojure.string :as str]))

(def locale-key "daymark.locale")
(def unit-key "daymark.unit")

(def allowed-keys #{locale-key unit-key})

(defn store-entry
  "Return `[key value]` when the pair is allowed, otherwise nil."
  [k v]
  (cond
    (and (= k locale-key) (#{"en" "fr" "es"} v)) [k v]
    (and (= k unit-key) (#{"c" "f"} v)) [k v]
    :else nil))

(defn- browser-storage
  "The browser storage object, or nil.

   Some strict browsers expose `localStorage` but throw a `SecurityError`
   as soon as the property is read (blocked cookies/site data, sandboxed
   frames). Reading it inside a try keeps boot alive: storage is simply
   unavailable and nothing is written."
  []
  (try
    (when (exists? js/localStorage) js/localStorage)
    (catch :default _ nil)))

(defn- read-allowed [k]
  (when-let [storage (browser-storage)]
    (let [value (try (.getItem storage k) (catch :default _ nil))]
      (when-let [[_ stored] (store-entry k value)]
        stored))))

(defn- write-allowed! [k v]
  (when-let [[key stored] (store-entry k v)]
    (when-let [storage (browser-storage)]
      (try (.setItem storage key stored) (catch :default _ nil)))))

(defn saved-locale []
  (when-let [value (read-allowed locale-key)]
    (keyword value)))

(defn saved-unit []
  (when-let [value (read-allowed unit-key)]
    (keyword value)))

(defn save-locale! [locale]
  (write-allowed! locale-key (name locale)))

(defn save-unit! [unit]
  (write-allowed! unit-key (name unit)))

(defn browser-locale
  "Best locale from the browser language. Nothing is written."
  []
  (let [lang (some-> (when (exists? js/navigator) (.-language js/navigator))
                     str/lower-case)]
    (cond
      (and (string? lang) (str/starts-with? lang "fr")) :fr
      (and (string? lang) (str/starts-with? lang "es")) :es
      :else :en)))
