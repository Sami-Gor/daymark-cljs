(ns daymark.privacy.grid-prop-test
  (:require [cljs.test :refer [deftest is]]
            [clojure.string :as str]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]
            [daymark.privacy.grid :as grid]
            [daymark.test-check :as check]))

(defn- milli-degrees
  "Uniform signed degrees from an inclusive millidegree integer.

   `offset` is the lower bound (for example -90). `milli` is
   0..span, so the endpoints are hit exactly."
  [offset milli]
  (js/parseFloat (.toFixed (+ offset (/ milli 1000.0)) 6)))

(def ^:private edge-latitudes
  "Latitudes that previously rounded one or two ulps under 3 km², plus the poles."
  [-90.0 90.0
   -89.975 89.975
   -89.93916 89.93916
   -76.65 76.65
   -74.8 74.8
   -71.025 71.025
   -67.2 67.2
   -0.0 0.0])

(def ^:private lat-gen
  "Uniform on [-90, 90] at 0.001° steps, with the known edges oversampled.

   gen/double* draws exponents, so it rarely reached the band above ~67°
   where the area product goes short. NaN and infinity stay out of this
   property; round-to-grid throws on them and rejected-coordinates covers that."
  (gen/frequency
   [[40 (gen/fmap #(milli-degrees -90.0 %) (gen/choose 0 180000))]
    [1 (gen/elements edge-latitudes)]]))

(def ^:private lon-gen
  (gen/frequency
   [[40 (gen/fmap #(milli-degrees -180.0 %) (gen/choose 0 360000))]
    [1 (gen/elements [-180.0 180.0 -0.0 0.0])]]))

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
  (let [result (check/check 200
                            (prop/for-all [lat lat-gen
                                           lon lon-gen]
                              (cell-ok? lat lon)))]
    (is (:pass? result)
        (pr-str (select-keys result [:fail :shrunk :result :seed])))))
