#!/usr/bin/env bb
(ns run-e2e
  "Serve dist/public and run the ClojureScript Playwright suite."
  (:require [babashka.process :as proc]))

(def port 4173)

(defn- port-open? [port]
  (try
    (with-open [_ (java.net.Socket. "127.0.0.1" (int port))]
      true)
    (catch Exception _
      false)))

(defn- wait-port! []
  (loop [n 0]
    (cond
      (port-open? port) true
      (>= n 100)
      (do (binding [*out* *err*]
            (println "E2E: the PWA server did not accept connections on" port))
          (System/exit 1))
      :else (do (Thread/sleep 100) (recur (inc n))))))

(defn- fail! [message]
  (binding [*out* *err*]
    (println message))
  (System/exit 1))

(when (port-open? port)
  (fail! (str "E2E: port " port " is already in use.")))

(let [server (proc/process {:dir "dist/public" :inherit true}
                           "python3" "-m" "http.server" (str port) "--bind" "127.0.0.1")]
  (try
    (wait-port!)
    (proc/shell "npx" "shadow-cljs" "compile" "node-e2e")
    (proc/shell "node" "target/node-e2e.js")
    (finally
      (try
        (proc/destroy-tree server)
        (catch Exception _ nil)))))
