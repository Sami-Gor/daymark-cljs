(ns daymark.voice.widget-prop-test
  (:require [cljs.test :refer [deftest is]]
            [clojure.string :as str]
            [clojure.test.check :as tc]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]
            [daymark.voice.widget :as widget]))

(def ^:private value-gen
  (gen/one-of
   [(gen/return nil)
    gen/boolean
    gen/small-integer
    (gen/double* {:infinite? false :NaN? false :min -1000 :max 1000})
    gen/string-ascii
    gen/keyword
    (gen/vector gen/small-integer 0 3)
    (gen/map gen/keyword gen/small-integer {:max-elements 3})]))

(def ^:private input-gen
  (gen/map gen/keyword value-gen {:max-elements 10}))

(def ^:private sentinel "COORD-LEAK-9f3a")

(defn- snapshot-ok? [input]
  (let [snap (widget/build-widget-snapshot input)
        rendered (pr-str snap)]
    (and (= widget/snapshot-keys (vec (keys snap)))
         (not-any? widget/forbidden-keys (keys snap))
         (not (str/includes? rendered sentinel))
         (not (str/includes? rendered ":latitude"))
         (not (str/includes? rendered ":longitude"))
         (every? string? (vals snap)))))

(deftest snapshots-reject-coordinates-on-arbitrary-maps
  (let [result (tc/quick-check 80
                               (prop/for-all [generated input-gen
                                              lat (gen/double* {:min -85 :max 85 :infinite? false :NaN? false})
                                              lon (gen/double* {:min -180 :max 180 :infinite? false :NaN? false})]
                                 (let [forecast (merge (when (map? (:forecast generated)) (:forecast generated))
                                                       {:latitude sentinel
                                                        :longitude sentinel
                                                        :lat sentinel
                                                        :lon sentinel
                                                        :temperature lat})
                                       input (merge generated
                                                    {:lat lat
                                                     :lon lon
                                                     :latitude sentinel
                                                     :longitude sentinel
                                                     :forecast forecast
                                                     :place-label "Place"
                                                     :updated-at "2026-12-12T12:00:00.000Z"})]
                                   (snapshot-ok? input))))]
    (is (:pass? result)
        (pr-str (select-keys result [:fail :shrunk :result])))))
