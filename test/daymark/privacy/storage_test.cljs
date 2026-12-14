(ns daymark.privacy.storage-test
  (:require [cljs.test :refer [deftest is]]
            [daymark.privacy.storage :as storage]))

;; These tests run under the shadow-cljs `:node-test` target, so there is no
;; DOM. Node's `navigator` is a getter-only property on `globalThis` and
;; `localStorage` may be absent (or present but unusable). Host globals cannot
;; be assigned directly, so each helper installs a configurable property on
;; `js/globalThis`, runs the thunk, and restores the original property
;; descriptor (or deletes the property when it did not exist) in a `finally`,
;; so no test leaks state into the next one.

(defn- global-descriptor [prop]
  (js/Object.getOwnPropertyDescriptor js/globalThis prop))

(defn- define-global! [prop descriptor]
  (js/Object.defineProperty js/globalThis prop descriptor)
  nil)

(defn- restore-global! [prop original]
  (if (some? original)
    (define-global! prop original)
    (js-delete js/globalThis prop))
  nil)

(defn- with-global
  "Run `f` with `prop` installed on `globalThis` using `descriptor`.

   A nil descriptor removes the property for the duration of the call."
  [prop descriptor f]
  (let [original (global-descriptor prop)]
    (try
      (if (some? descriptor)
        (define-global! prop descriptor)
        (js-delete js/globalThis prop))
      (f)
      (finally
        (restore-global! prop original)))))

(defn- with-language
  "Run `f` with `js/navigator.language` set to `language`."
  [language f]
  (with-global "navigator"
               #js {:configurable true
                    :enumerable true
                    :writable true
                    :value #js {:language language}}
               f))

(defn- without-local-storage [f]
  (with-global "localStorage" nil f))

(defn- with-throwing-local-storage
  "Run `f` with a `localStorage` getter that throws, like a SecurityError in
   browsers that block site data."
  [f]
  (with-global "localStorage"
               #js {:configurable true
                    :enumerable true
                    :get (fn [] (throw (js/Error. "SecurityError")))}
               f))

(defn- with-recording-local-storage
  "Run `f` with an in-memory `localStorage` that appends writes to `writes`."
  [writes f]
  (with-global "localStorage"
               #js {:configurable true
                    :enumerable true
                    :writable true
                    :value #js {:getItem (fn [_key] nil)
                                :setItem (fn [k v] (swap! writes conj [k v]))
                                :removeItem (fn [_key] nil)}}
               f))

(defn- returns-normally?
  "True when `f` completes without throwing."
  [f]
  (try
    (f)
    true
    (catch :default _ false)))

(deftest only-locale-and-unit-can-be-stored
  (is (= ["daymark.locale" "fr"] (storage/store-entry "daymark.locale" "fr")))
  (is (= ["daymark.unit" "f"] (storage/store-entry "daymark.unit" "f")))
  (is (nil? (storage/store-entry "daymark.locale" "de")))
  (is (nil? (storage/store-entry "daymark.unit" "kelvin")))
  (is (nil? (storage/store-entry "daymark.coords" "51.5,-0.125")))
  (is (nil? (storage/store-entry "forecast" "{}")))
  (is (= #{"daymark.locale" "daymark.unit"} storage/allowed-keys)))

(deftest browser-locale-normalizes-language-case
  (doseq [[language expected] [["fr" :fr]
                               ["FR" :fr]
                               ["FR-fr" :fr]
                               ["es" :es]
                               ["es-ES" :es]
                               ["ES" :es]
                               ["en" :en]
                               ["en-GB" :en]]]
    (with-language language
      (fn []
        (is (= expected (storage/browser-locale))
            (str language " should resolve to " expected))))))

(deftest browser-locale-defaults-to-en-when-language-is-missing
  (with-language nil
    (fn []
      (is (= :en (storage/browser-locale))))))

(deftest browser-locale-writes-nothing
  (let [writes (atom [])]
    (with-recording-local-storage
      writes
      (fn []
        (with-language "FR-fr"
          (fn []
            (is (= :fr (storage/browser-locale)))
            (is (= [] @writes) "browser-locale must not write to storage")))))))

(deftest saved-locale-is-nil-without-local-storage
  (without-local-storage
    (fn []
      (is (nil? (storage/saved-locale)))
      (is (nil? (storage/saved-unit))))))

(deftest save-locale-does-not-throw-without-local-storage
  (without-local-storage
    (fn []
      (is (true? (returns-normally? #(storage/save-locale! :fr))))
      (is (true? (returns-normally? #(storage/save-unit! :f)))))))

(deftest saved-locale-is-nil-when-local-storage-getter-throws
  (with-throwing-local-storage
    (fn []
      (is (nil? (storage/saved-locale)))
      (is (nil? (storage/saved-unit))))))

(deftest save-locale-does-not-throw-when-local-storage-getter-throws
  (with-throwing-local-storage
    (fn []
      (is (true? (returns-normally? #(storage/save-locale! :fr))))
      (is (true? (returns-normally? #(storage/save-unit! :f)))))))

(deftest storage-is-restored-after-helper-tests
  ;; Guards the helpers themselves: the globals the suite relies on still
  ;; resolve normally once the installed properties have been restored.
  (let [writes (atom [])]
    (with-recording-local-storage
      writes
      (fn []
        (storage/save-locale! :es)
        (is (= [["daymark.locale" "es"]] @writes)
            "an available storage is still written through")))))
