#!/usr/bin/env bb
(ns build-android-release
  (:require [babashka.fs :as fs]
            [babashka.process :refer [shell]]
            [clojure.string :as str])
  (:import [java.security MessageDigest]))

(def unsigned? (boolean (some #{"--unsigned"} *command-line-args*)))

(defn die! [message]
  (binding [*out* *err*]
    (println message))
  (System/exit 1))

(defn java-major []
  (let [{:keys [exit out err]} (shell {:out :string :err :string :continue true} "java" "-version")
        text (str err out)]
    (when (zero? exit)
      (some-> (re-find #"version \"(?:1\.)?(\d+)" text) second parse-long))))

(defn sdk-dir []
  (or (not-empty (System/getenv "ANDROID_HOME"))
      (not-empty (System/getenv "ANDROID_SDK_ROOT"))
      (when (fs/exists? "android/local.properties")
        (some-> (re-find #"sdk\.dir=(.+)" (slurp "android/local.properties"))
                second
                str/trim
                not-empty))))

(defn sha256-hex [path]
  (let [digest (MessageDigest/getInstance "SHA-256")
        bytes (.digest digest (fs/read-all-bytes path))]
    (str/join (map #(format "%02x" (bit-and % 0xff)) bytes))))

(let [major (java-major)]
  (when-not (= 21 major)
    (die! (str "JDK 21 is required for the Android release build."
               (if major (str " Found Java " major ".") " Java was not found on PATH.")
               "\nInstall Temurin or OpenJDK 21 and set JAVA_HOME to that JDK, then re-run bb build:android."))))

(let [sdk (sdk-dir)]
  (cond
    (str/blank? sdk)
    (die! (str "Android SDK was not found.\n"
               "Set ANDROID_HOME or ANDROID_SDK_ROOT to the SDK root, or set sdk.dir in android/local.properties.\n"
               "Install Android SDK platform 36, then re-run bb build:android."))
    (not (fs/directory? sdk))
    (die! (str "Android SDK path does not exist: " sdk "\n"
               "Point ANDROID_HOME, ANDROID_SDK_ROOT, or android/local.properties sdk.dir at the installed SDK.\n"
               "Install Android SDK platform 36, then re-run bb build:android."))))

(when-not (or unsigned? (fs/exists? "android/keystore.properties"))
  (die! (str "android/keystore.properties is missing, so the release bundle cannot be signed.\n"
             "Copy android/keystore.properties.example to android/keystore.properties and fill in your release keystore.\n"
             "For a local unsigned bundle, re-run: bb scripts/build-android-release.bb --unsigned")))

(println (if unsigned?
          "Building an unsigned Android App Bundle."
          "Building a signed Android App Bundle."))
(shell "bb" "check:version")
(shell "bb" "check:privacy")
(shell "bb" "check:models")
(shell "bb" "build:web")
(shell "npx" "cap" "sync" "android")

;; The asset pack's assets/ dir is gitignored apart from its .gitkeep; make sure it
;; exists so :app:assetPackReleasePreBundleTask cannot fail on a fresh checkout.
(fs/create-dirs "android/voice_models/src/main/assets")

(let [epoch (str/trim (:out (shell {:out :string} "git" "log" "-1" "--format=%ct")))]
  (println "SOURCE_DATE_EPOCH=" epoch)
  (shell {:dir "android"
          :extra-env {"SOURCE_DATE_EPOCH" epoch}}
         "./gradlew" ":app:bundleRelease" "--no-daemon" "--stacktrace"))

(println "Re-checking privacy invariants against the merged release manifest.")
(shell "bb" "check:privacy")

(let [bundles (sort (map str (fs/glob "android/app/build/outputs/bundle" "**/*.aab")))]
  (when (empty? bundles)
    (die! "Gradle finished without writing an .aab under android/app/build/outputs/bundle."))
  (doseq [bundle bundles]
    (let [sum (sha256-hex bundle)
          checksum (str bundle ".sha256")]
      (spit checksum (str sum "  " (fs/file-name bundle) "\n"))
      (println "SHA-256" sum bundle))))

(shell "bb" "check:size")
(println "OK: Android release bundle is ready.")
