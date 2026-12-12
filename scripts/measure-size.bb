#!/usr/bin/env bb
(ns measure-size
  (:require [babashka.fs :as fs]
            [babashka.process :refer [shell]]
            [clojure.string :as str]))

(def web-files
  [["dist/public/js/main.js" "dist/public/js/main.js"]
   ["dist/public/styles.css" "dist/public/styles.css"]])

(defn- fail! [msg]
  (binding [*out* *err*] (println msg))
  (System/exit 1))

(defn- node-sizes [path]
  (-> (shell {:out :string :err :string}
             "node" "-e"
             (str "const fs=require('fs'); const zlib=require('zlib');"
                  "const b=fs.readFileSync(process.argv[1]);"
                  "const g=zlib.gzipSync(b,{level:9}).length;"
                  "const r=zlib.brotliCompressSync(b).length;"
                  "process.stdout.write([b.length,g,r].join(' '));")
             path)
      :out
      str/trim
      (str/split #" ")
      (->> (mapv parse-long))))

(defn- print-row [label raw gzip brotli]
  (println (format "%-32s %10d raw  %10d gzip  %10d brotli" label raw gzip brotli)))

(defn- web-shell-bytes []
  (let [files (->> (fs/glob "dist/public" "**/*")
                   (filter fs/regular-file?)
                   (sort-by str))]
    (when (empty? files)
      (fail! "SIZE: dist/public has no files. Run bb build:web first."))
    (let [blob (fs/create-temp-file {:prefix "daymark-shell-" :suffix ".bin"})]
      (try
        (with-open [out (java.io.BufferedOutputStream. (java.io.FileOutputStream. (fs/file blob)))]
          (doseq [file files]
            (.write out (fs/read-all-bytes file))))
        (node-sizes (str blob))
        (finally (fs/delete-if-exists blob))))))

(defn- android-packages []
  (let [roots ["android/app/build/outputs" "android/voice_models/build/outputs"]]
    (->> roots
         (filter fs/exists?)
         (mapcat #(fs/glob % "**/*.{aab,apk,apks}"))
         (filter fs/regular-file?)
         (sort-by str))))

(println "Daymark size report")
(println "Web shell files are compressed individually. The dist/public total compresses the files concatenated in sorted path order.")
(doseq [[label path] web-files]
  (when-not (fs/regular-file? path)
    (fail! (str "SIZE: missing " path ". Run bb build:web first.")))
  (let [[raw gzip brotli] (node-sizes path)]
    (print-row label raw gzip brotli)))
(let [[raw gzip brotli] (web-shell-bytes)]
  (print-row "dist/public" raw gzip brotli))
(let [packages (android-packages)]
  (if (empty? packages)
    (println "Android packages: not built")
    (doseq [pkg packages]
      (println (format "%-32s %10d raw" (str pkg) (fs/size pkg))))))
