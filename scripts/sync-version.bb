#!/usr/bin/env bb
(ns sync-version
  (:require [clojure.edn :as edn]
            [clojure.string :as str]))

(def check? (boolean (some #{"--check"} *command-line-args*)))
(def version-file "version.edn")

(defn die! [lines]
  (binding [*out* *err*]
    (println "VERSION DRIFT")
    (doseq [line lines] (println " -" line)))
  (System/exit 1))

(defn cache-name [version-name]
  (str "daymark-shell-v" version-name))

(defn read-version []
  (let [{:keys [version-name version-code]} (edn/read-string (slurp version-file))]
    (when-not (and (string? version-name) (seq version-name) (pos-int? version-code))
      (die! ["version.edn must contain :version-name string and positive :version-code"]))
    {:version-name version-name
     :version-code version-code
     :cache-name (cache-name version-name)}))

(defn package-version [text]
  (second (re-find #"\"version\"\s*:\s*\"([^\"]+)\"" text)))

(defn gradle-version [text]
  {:version-name (second (re-find #"versionName\s+\"([^\"]+)\"" text))
   :version-code (some-> (re-find #"versionCode\s+(\d+)" text) second parse-long)})

(defn sw-cache [text]
  (second (re-find #"const CACHE_NAME = '([^']+)';" text)))

(defn shadow-version [text]
  (second (re-find #"#shadow/env \[\"DAYMARK_VERSION\" \"([^\"]+)\"\]" text)))

(defn cljs-version [text]
  (second (re-find #"\(goog-define version \"([^\"]+)\"\)" text)))

(defn rewrite [path text]
  (if check?
    text
    (do (spit path text) text)))

(let [{:keys [version-name version-code cache-name]} (read-version)
      drifts (atom [])]
  (let [path "package.json"
        before (slurp path)
        after (str/replace-first before #"(\"version\"\s*:\s*)\"[^\"]*\"" (str "$1\"" version-name "\""))]
    (when-not (= version-name (package-version (if check? before after)))
      (swap! drifts conj (str path " version is not " version-name)))
    (rewrite path after))
  (let [path "android/app/build.gradle"
        before (slurp path)
        after (-> before
                  (str/replace #"versionCode\s+\d+" (str "versionCode " version-code))
                  (str/replace #"versionName\s+\"[^\"]*\"" (str "versionName \"" version-name "\"")))
        found (gradle-version (if check? before after))]
    (when-not (and (= version-name (:version-name found))
                   (= version-code (:version-code found)))
      (swap! drifts conj (str path " versionName/versionCode is not " version-name " / " version-code)))
    (rewrite path after))
  (let [path "assets/public/sw.js"
        before (slurp path)
        after (str/replace before #"const CACHE_NAME = '[^']+';" (str "const CACHE_NAME = '" cache-name "';"))]
    (when-not (= cache-name (sw-cache (if check? before after)))
      (swap! drifts conj (str path " CACHE_NAME is not " cache-name)))
    (rewrite path after))
  (let [path "shadow-cljs.edn"
        before (slurp path)
        after (str/replace before #"#shadow/env \[\"DAYMARK_VERSION\" \"[^\"]+\"\]"
                           (str "#shadow/env [\"DAYMARK_VERSION\" \"" version-name "\"]"))]
    (when-not (= version-name (shadow-version (if check? before after)))
      (swap! drifts conj (str path " DAYMARK_VERSION default is not " version-name)))
    (rewrite path after))
  (let [path "src/daymark/version.cljs"
        before (slurp path)
        after (str/replace before #"\(goog-define version \"[^\"]+\"\)"
                           (str "(goog-define version \"" version-name "\")"))]
    (when-not (= version-name (cljs-version (if check? before after)))
      (swap! drifts conj (str path " goog-define is not " version-name)))
    (rewrite path after))
  (when (seq @drifts)
    (die! @drifts))
  (println (if check?
             (str "OK: version " version-name " (" version-code ") matches package.json, Gradle, the service worker, and shadow-cljs.")
             (str "OK: synced version " version-name " (" version-code ")."))))
