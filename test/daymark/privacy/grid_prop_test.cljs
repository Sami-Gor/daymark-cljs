(ns daymark.privacy.grid-prop-test
  (:require [cljs.test :refer [deftest is]]
            [clojure.string :as str]
            [clojure.test.check :as tc]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]
            [daymark.privacy.grid :as grid]))

(def ^:private lat-gen
  (gen/double* {:min -85.0 :max 85.0 :infinite? false :NaN? false}))

(def ^:private lon-gen
  (gen/double* {:min -180.0 :max 180.0 :infinite? false :NaN? false}))

(defn- on-latitude-grid?
  "True when `latitude` sits on the 0.025° grain, within float noise."
  [latitude]
  (let [nearest (js/Math.round (/ latitude grid/grid-degrees))]
    (< (js/Math.abs (- latitude (* nearest grid/grid-degrees))) 1e-5)))

(defn- raw-leaked?
  "True when the printed cell still contains a raw coordinate that rounding changed."
  [raw rounded rendered]
  (and (not (== raw rounded))
       (string? rendered)
       (str/includes? rendered (.toFixed raw 8))))

(defn- cell-ok?
  "Privacy checks for one rounded cell: grain, area, idempotence, no raw leak."
  [lat lon]
  (let [cell (grid/round-to-grid lat lon)
        again (grid/round-to-grid (:latitude cell) (:longitude cell))
        area (grid/approximate-cell-area-km2 (:latitude cell))
        lon-step (grid/longitude-grid-degrees (:latitude cell))
        rendered (pr-str cell)]
    (and (>= grid/grid-degrees 0.025)
         (on-latitude-grid? (:latitude cell))
         (>= lon-step 0.025)
         (>= area 3.0)
         (= cell again)
         (= [:latitude :longitude] (vec (keys cell)))
         (not (raw-leaked? lat (:latitude cell) rendered))
         (not (raw-leaked? lon (:longitude cell) rendered))
         (<= -90 (:latitude cell) 90)
         (<= -180 (:longitude cell) 180))))

(deftest grid-cells-stay-coarse-and-idempotent
  (let [result (tc/quick-check 200
                               (prop/for-all [lat lat-gen
                                              lon lon-gen]
                                 (cell-ok? lat lon)))]
    (is (:pass? result)
        (pr-str (select-keys result [:fail :shrunk :result :seed])))))
