#!/usr/bin/env bb
(ns verify-privacy-invariants
  (:require [clojure.string :as str]
            [babashka.fs :as fs]))

(def errors (atom []))
(defn fail! [msg] (swap! errors conj msg))

(defn- grants-fine-location? [element]
  (and (str/includes? element "ACCESS_FINE_LOCATION")
       (not (str/includes? element "tools:node=\"remove\""))))

;; 1. AndroidManifest.xml invariants (checked whenever android/ is present)
(let [manifest "android/app/src/main/AndroidManifest.xml"]
  (when (fs/exists? manifest)
    (let [xml (slurp manifest)]
      (when (some grants-fine-location? (re-seq #"<uses-permission\b[^>]*>" xml))
        (fail! "PRIVACY VIOLATION: ACCESS_FINE_LOCATION is granted in AndroidManifest.xml"))
      (when-not (str/includes? xml "android.permission.ACCESS_COARSE_LOCATION")
        (fail! "PRIVACY VIOLATION: ACCESS_COARSE_LOCATION missing in AndroidManifest.xml"))
      (when-not (str/includes? xml "android.permission.RECORD_AUDIO")
        (fail! "PRIVACY VIOLATION: RECORD_AUDIO missing in AndroidManifest.xml"))
      (when-not (str/includes? xml "android:allowBackup=\"false\"")
        (fail! "PRIVACY VIOLATION: android:allowBackup=\"false\" missing in AndroidManifest.xml"))
      (when-not (str/includes? xml "android:dataExtractionRules=\"@xml/data_extraction_rules\"")
        (fail! "PRIVACY VIOLATION: dataExtractionRules missing in AndroidManifest.xml")))))

;; 2. Backup & D2D extraction rules must exclude everything
(doseq [f ["android/app/src/main/res/xml/backup_rules.xml"
           "android/app/src/main/res/xml/data_extraction_rules.xml"]]
  (when (fs/exists? f)
    (let [xml (slurp f)]
      (when-not (str/includes? xml "<exclude")
        (fail! (str "PRIVACY VIOLATION: " f " does not contain <exclude rules"))))))

;; 3. Strict CSP in _headers
(let [headers "assets/public/_headers"]
  (if-not (fs/exists? headers)
    (fail! "SECURITY VIOLATION: assets/public/_headers is missing")
    (let [h (slurp headers)]
      (doseq [directive ["default-src 'none'"
                         "script-src 'self'"
                         "frame-ancestors 'none'"]]
        (when-not (str/includes? h directive)
          (fail! (str "SECURITY VIOLATION: Missing CSP directive: " directive)))))))

;; 4. Ban browser Speech APIs, trackers, and unauthorized third-party hosts in src/
(doseq [file (fs/glob "src" "**/*.{cljs,clj,js,ts}")]
  (let [content (slurp (str file))]
    (doseq [banned ["speechSynthesis"
                    "SpeechRecognition"
                    "webkitSpeechRecognition"
                    "TextToSpeech"
                    "firebase"
                    "sentry"
                    "mixpanel"
                    "posthog"
                    "google-analytics"
                    "googletagmanager"]]
      (when (str/includes? content banned)
        (fail! (str "INVARIANT VIOLATION in " file ": forbidden token '" banned "'"))))))

;; 5. Native speech and trackers stay out of the Android sources
(when (fs/exists? "android/app/src/main/java")
  (doseq [file (fs/glob "android/app/src/main/java" "**/*.{java,kt}")]
    (let [content (slurp (str file))]
      (doseq [banned ["android.speech.tts"
                      "android.speech.SpeechRecognizer"
                      "firebase"
                      "sentry"
                      "mixpanel"
                      "posthog"
                      "google-analytics"
                      "googletagmanager"]]
        (when (str/includes? content banned)
          (fail! (str "INVARIANT VIOLATION in " file ": forbidden token '" banned "'")))))))

;; 6. Ensure service worker never caches Open-Meteo responses
(let [sw "assets/public/sw.js"]
  (when (fs/exists? sw)
    (let [js (slurp sw)]
      (when-not (str/includes? js "open-meteo.com")
        (fail! "OFFLINE INVARIANT: sw.js must explicitly bypass open-meteo.com requests")))))

(if (seq @errors)
  (do
    (binding [*out* *err*]
      (println "\n=== PRIVACY & SECURITY INVARIANT CHECK FAILED ===")
      (doseq [e @errors] (println " -" e)))
    (System/exit 1))
  (println "OK: All Daymark privacy and security invariants verified."))
