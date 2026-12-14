#!/usr/bin/env bb
(ns verify-privacy-invariants
  (:require [babashka.fs :as fs]
            [babashka.process :refer [shell]]
            [clojure.string :as str]))

(def errors (atom []))
(defn fail! [msg] (swap! errors conj msg))

(def storage-file "src/daymark/privacy/storage.cljs")
(def network-file "src/daymark/weather/schema.cljs")
(def open-meteo-connect
  #{"https://api.open-meteo.com"
    "https://air-quality-api.open-meteo.com"
    "https://geocoding-api.open-meteo.com"})
(def cdn-hosts
  ["fonts.googleapis.com"
   "fonts.gstatic.com"
   "cdn.jsdelivr.net"
   "unpkg.com"
   "cdnjs.cloudflare.com"
   "ajax.googleapis.com"
   "use.typekit.net"
   "bootstrapcdn.com"])
(def speech-tokens
  ["speechSynthesis"
   "SpeechRecognition"
   "webkitSpeechRecognition"
   "TextToSpeech"
   "android.speech.tts"
   "android.speech.SpeechRecognizer"])
(def tracker-tokens
  ["firebase"
   "sentry"
   "mixpanel"
   "posthog"
   "google-analytics"
   "googletagmanager"])
(def backup-domains ["root" "file" "database" "sharedpref" "external"])
(def merged-manifests
  ["android/app/build/intermediates/merged_manifests/release/processReleaseMainManifest/AndroidManifest.xml"
   "android/app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml"
   "android/app/build/intermediates/merged_manifest/release/AndroidManifest.xml"])

(defn- grants-fine-location? [element]
  (and (str/includes? element "ACCESS_FINE_LOCATION")
       (not (str/includes? element "tools:node=\"remove\""))))

(defn- without-fine-removals [xml]
  (str/replace xml
               #"<uses-permission\b[^>]*ACCESS_FINE_LOCATION[^>]*tools:node=\"remove\"[^>]*/?>|<uses-permission\b[^>]*tools:node=\"remove\"[^>]*ACCESS_FINE_LOCATION[^>]*/?>"
               ""))

(defn- check-source-manifest [xml]
  (when (str/includes? (without-fine-removals xml) "ACCESS_FINE_LOCATION")
    (fail! "PRIVACY VIOLATION: ACCESS_FINE_LOCATION is granted in AndroidManifest.xml"))
  (when (some grants-fine-location? (re-seq #"<uses-permission\b[^>]*>" xml))
    (fail! "PRIVACY VIOLATION: ACCESS_FINE_LOCATION is granted in AndroidManifest.xml"))
  (doseq [[needle message]
          [["android.permission.ACCESS_COARSE_LOCATION" "ACCESS_COARSE_LOCATION missing in AndroidManifest.xml"]
           ["android.permission.RECORD_AUDIO" "RECORD_AUDIO missing in AndroidManifest.xml"]
           ["android:allowBackup=\"false\"" "android:allowBackup=\"false\" missing in AndroidManifest.xml"]
           ["android:dataExtractionRules=\"@xml/data_extraction_rules\"" "dataExtractionRules missing in AndroidManifest.xml"]
           ["android:fullBackupContent=\"@xml/backup_rules\"" "fullBackupContent missing in AndroidManifest.xml"]]]
    (when-not (str/includes? xml needle)
      (fail! (str "PRIVACY VIOLATION: " message)))))

(defn- check-merged-manifest [path xml]
  (when (str/includes? xml "ACCESS_FINE_LOCATION")
    (fail! (str "PRIVACY VIOLATION: ACCESS_FINE_LOCATION found in merged manifest " path)))
  (when-not (str/includes? xml "android:allowBackup=\"false\"")
    (fail! (str "PRIVACY VIOLATION: android:allowBackup=\"false\" missing in merged manifest " path))))

(defn- check-backup [path]
  (if-not (fs/exists? path)
    (fail! (str "PRIVACY VIOLATION: missing " path))
    (let [xml (slurp path)]
      (when (str/includes? xml "<include")
        (fail! (str "PRIVACY VIOLATION: " path " contains an <include rule")))
      (doseq [domain backup-domains]
        (when-not (str/includes? xml (str "domain=\"" domain "\""))
          (fail! (str "PRIVACY VIOLATION: " path " does not exclude domain " domain)))))))

(defn- csp-text [path text]
  (or (when-let [header (re-find #"Content-Security-Policy:\s*([^\n\"]+)" text)]
        (second header))
      (when-let [meta (re-find #"content=\"([^\"]*default-src[^\"]*)\"" text)]
        (second meta))
      (do (fail! (str "SECURITY VIOLATION: no Content-Security-Policy in " path))
          "")))

(defn- connect-sources [csp]
  (when-let [match (re-find #"connect-src\s+([^;]+)" csp)]
    (->> (str/split (str/trim (second match)) #"\s+")
         (remove str/blank?)
         set)))

(defn- check-csp [path]
  (if-not (fs/exists? path)
    (fail! (str "SECURITY VIOLATION: " path " is missing"))
    (let [text (slurp path)
          csp (csp-text path text)]
      (doseq [directive ["default-src 'none'" "script-src 'self'"]]
        (when-not (str/includes? csp directive)
          (fail! (str "SECURITY VIOLATION: " path " is missing CSP directive " directive))))
      (when (str/includes? text "unsafe-eval")
        (fail! (str "SECURITY VIOLATION: " path " allows unsafe-eval")))
      (doseq [host cdn-hosts]
        (when (str/includes? text host)
          (fail! (str "SECURITY VIOLATION: " path " references external host " host))))
      (let [sources (connect-sources csp)]
        (when-not (= sources open-meteo-connect)
          (fail! (str "SECURITY VIOLATION: " path " connect-src must be only Open-Meteo, found " sources)))))))

(defn- scan-file [file]
  (let [path (str file)
        content (slurp path)
        storage? (str/ends-with? path storage-file)
        network? (str/ends-with? path network-file)]
    (doseq [banned (concat speech-tokens tracker-tokens)]
      (when (str/includes? content banned)
        (fail! (str "INVARIANT VIOLATION in " path ": forbidden token '" banned "'"))))
    (when (str/includes? content "document.cookie")
      (fail! (str "INVARIANT VIOLATION in " path ": cookies are forbidden")))
    (when (and (not storage?)
               (or (str/includes? content "localStorage")
                   (str/includes? content "sessionStorage")
                   (str/includes? content "indexedDB")))
      (fail! (str "INVARIANT VIOLATION in " path ": browser storage is only allowed in " storage-file)))
    (when (and (not network?)
               (some #(str/includes? content %) ["js/fetch" "XMLHttpRequest" "WebSocket"]))
      (fail! (str "INVARIANT VIOLATION in " path ": network access is only allowed in " network-file)))))

;; 1. Source manifest, then any merged release manifest that a local or CI build produced.
(let [manifest "android/app/src/main/AndroidManifest.xml"]
  (if-not (fs/exists? manifest)
    (fail! "PRIVACY VIOLATION: AndroidManifest.xml is missing")
    (check-source-manifest (slurp manifest))))

(doseq [path merged-manifests
        :when (fs/exists? path)]
  (check-merged-manifest path (slurp path)))

;; 1b. Every home-screen widget must opt out of periodic polling.
(let [infos (fs/glob "android/app/src/main/res/xml" "*widget*_info.xml")]
  (when (empty? infos)
    (fail! "PRIVACY VIOLATION: no widget info XML found"))
  (doseq [info infos]
    (when-not (str/includes? (slurp (str info)) "android:updatePeriodMillis=\"0\"")
      (fail! (str "PRIVACY VIOLATION: " info " must set android:updatePeriodMillis=\"0\"")))))

;; 2. Backup and device-transfer rules exclude every domain and include nothing.
(doseq [path ["android/app/src/main/res/xml/backup_rules.xml"
              "android/app/src/main/res/xml/data_extraction_rules.xml"]]
  (check-backup path))

;; 3. Strict CSP on the static host file and the document policy.
(check-csp "assets/public/_headers")
(when-not (str/includes? (slurp "assets/public/_headers") "frame-ancestors 'none'")
  (fail! "SECURITY VIOLATION: assets/public/_headers is missing CSP directive frame-ancestors 'none'"))
(check-csp "assets/public/index.html")

(def privacy-headings
  {"en" "Privacy"
   "fr" "Confidentialité"
   "es" "Privacidad"})

(def privacy-aliases
  {"en" ["privacy/index.html" "privacy.html"]
   "fr" ["fr/privacy/index.html" "fr/privacy.html"]
   "es" ["es/privacy/index.html" "es/privacy.html"]})

(defn- check-rendered-privacy [path locale]
  (check-csp path)
  (when (fs/exists? path)
    (let [html (slurp path)
          html-lower (str/lower-case html)]
      (when-not (str/includes? html (str "lang=\"" locale "\""))
        (fail! (str "PRIVACY VIOLATION: " path " is not lang=\"" locale "\"")))
      (when-not (str/includes? html (str "<h1>" (privacy-headings locale) "</h1>"))
        (fail! (str "PRIVACY VIOLATION: " path " is missing its heading")))
      (doseq [needle ["Open-Meteo" "daymark.locale" "daymark.unit"
                      "/privacy/en.html" "/privacy/fr.html" "/privacy/es.html"
                      "href=\"/styles.css\""]]
        (when-not (str/includes? html needle)
          (fail! (str "PRIVACY VIOLATION: " path " is missing " needle))))
      (when (or (str/includes? html-lower "<script")
                (str/includes? html-lower "onclick=")
                (str/includes? html-lower "javascript:"))
        (fail! (str "SECURITY VIOLATION: " path " contains an inline script or handler"))))))

(defn- check-rendered-privacy-alias [dir locale]
  (let [canonical (str dir "/privacy/" locale ".html")
        aliases (map #(str dir "/" %) (get privacy-aliases locale))]
    (when-not (fs/exists? canonical)
      (fail! (str "PRIVACY VIOLATION: " canonical " is missing")))
    (doseq [alias aliases]
      (if-not (fs/exists? alias)
        (fail! (str "PRIVACY VIOLATION: " alias " is missing"))
        (do
          (when (and (fs/exists? canonical)
                     (not= (slurp canonical) (slurp alias)))
            (fail! (str "PRIVACY VIOLATION: " alias " does not match canonical " canonical)))
          (check-rendered-privacy alias locale))))))

(let [dir (str (fs/create-temp-dir {:prefix "daymark-privacy-"}))]
  (try
    (let [{:keys [exit err]} (shell {:continue true :out :string :err :string}
                                    "bb" "scripts/render_privacy.bb" dir)]
      (if-not (zero? exit)
        (fail! (str "PRIVACY VIOLATION: privacy renderer failed: " err))
        (doseq [locale ["en" "fr" "es"]]
          (check-rendered-privacy (str dir "/privacy/" locale ".html") locale)
          (check-rendered-privacy-alias dir locale))))
    (finally
      (fs/delete-tree dir))))

;; 4. Speech APIs, trackers, cookies, and storage boundaries.
(doseq [file (concat (fs/glob "src" "**/*.{cljs,cljc,clj,js,ts}")
                     (when (fs/exists? "android/app/src/main/java")
                       (fs/glob "android/app/src/main/java" "**/*.{java,kt}")))]
  (scan-file file))

;; 5. The service worker must bypass live Open-Meteo responses.
(let [sw "assets/public/sw.js"]
  (if-not (fs/exists? sw)
    (fail! "OFFLINE INVARIANT: assets/public/sw.js is missing")
    (when-not (str/includes? (slurp sw) "open-meteo.com")
      (fail! "OFFLINE INVARIANT: sw.js must explicitly bypass open-meteo.com requests"))))

(if (seq @errors)
  (do
    (binding [*out* *err*]
      (println "\n=== PRIVACY & SECURITY INVARIANT CHECK FAILED ===")
      (doseq [e (distinct @errors)] (println " -" e)))
    (System/exit 1))
  (println "OK: All Daymark privacy and security invariants verified."))
