#!/usr/bin/env bb
(ns verify-model-pins
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.string :as str])
  (:import [java.security MessageDigest]))

(def lock-path "assets/voice-models.lock.json")
(def assets-root "android/voice_models/src/main/assets")
(def allowed-paths
  #{"kokoro/model_quantized.onnx"
    "kokoro/bm_fable.bin"
    "parakeet/encoder.int8.onnx"
    "parakeet/decoder.int8.onnx"
    "parakeet/joiner.int8.onnx"
    "parakeet/tokens.txt"})
(def allowed-families #{"kokoro" "parakeet"})

(def errors (atom []))
(defn fail! [msg] (swap! errors conj msg))

(defn- sha256-hex [path]
  (let [digest (MessageDigest/getInstance "SHA-256")
        bytes (.digest digest (fs/read-all-bytes path))]
    (str/join (map #(format "%02x" (bit-and % 0xff)) bytes))))

(defn- safe-relative? [path]
  (and (string? path)
       (not (str/blank? path))
       (not (str/starts-with? path "/"))
       (not (str/includes? path "\\"))
       (not (some #{".." ""} (str/split path #"/")))))

(defn- check-entry [entry]
  (let [{:keys [id family path sha256]} entry]
    (when-not (and (string? id) (seq id))
      (fail! (str "MODEL PIN: entry is missing an id: " entry)))
    (when-not (allowed-families family)
      (fail! (str "MODEL PIN: family is not allow-listed: " family)))
    (when-not (safe-relative? path)
      (fail! (str "MODEL PIN: path escapes the asset pack: " path)))
    (when-not (allowed-paths path)
      (fail! (str "MODEL PIN: path is not allow-listed: " path)))
    (when-not (and (string? sha256) (re-matches #"[0-9a-f]{64}" sha256))
      (fail! (str "MODEL PIN: sha256 must be 64 lowercase hex characters for " path)))))

(defn- check-present-file [entry]
  (let [target (fs/path assets-root (:path entry))]
    (when (fs/exists? target)
      (when-not (fs/regular-file? target)
        (fail! (str "MODEL PIN: expected a file at " target)))
      (let [actual (sha256-hex target)]
        (when-not (= actual (:sha256 entry))
          (fail! (str "MODEL PIN: SHA-256 mismatch for " (:path entry))))))))

(defn- extra-asset-files [allowed]
  (when (fs/exists? assets-root)
    (->> (fs/glob assets-root "**/*")
         (filter fs/regular-file?)
         (map #(str (fs/relativize assets-root %)))
         (remove allowed))))

(let [lock (try
             (json/parse-string (slurp lock-path) true)
             (catch Exception e
               (fail! (str "MODEL PIN: cannot read " lock-path ": " (.getMessage e)))
               nil))
      models (when (map? lock) (:models lock))]
  (when-not (and (map? lock) (sequential? models) (seq models))
    (fail! "MODEL PIN: lockfile must contain a non-empty models array"))
  (doseq [entry models] (check-entry entry))
  (let [paths (map :path models)]
    (when-not (apply distinct? paths)
      (fail! "MODEL PIN: duplicate paths in the lockfile"))
    (let [present (set paths)]
      (doseq [required allowed-paths]
        (when-not (present required)
          (fail! (str "MODEL PIN: allow-listed file is missing from the lockfile: " required))))
      (doseq [extra (extra-asset-files present)]
        (fail! (str "MODEL PIN: asset is not allow-listed: " extra)))
      (doseq [entry models] (check-present-file entry)))))

(if (seq @errors)
  (do
    (binding [*out* *err*]
      (println "\n=== VOICE MODEL PIN CHECK FAILED ===")
      (doseq [e @errors] (println " -" e)))
    (System/exit 1))
  (println "OK: Voice model allow-list and SHA-256 pins verified."))
