(ns daymark.privacy.grid
  "Latitude-aware coordinate grid applied on device before any Open-Meteo request.

   This is the Daymark 2.x algorithm: latitude never uses a step smaller than
   0.025°, and the longitude step widens only enough to keep the represented
   cell at or above 3 km². Rounding matches JavaScript Math.round (half toward
   +∞) and six-decimal normalisation. Exact poles are moved to the last
   non-zero-area cell, because a cell centred on ±90° has no longitude extent.

   The only value that may leave the device is the map from `round-to-grid`.
   It has `:latitude` and `:longitude` and nothing else."
  (:require [cljs.spec.alpha :as s]))

(def grid-degrees
  "Minimum latitude step in degrees. The longitude step is never smaller."
  0.025)

(def min-cell-area-km2
  "Smallest cell surface, in km², that the longitude step is allowed to represent."
  3)

(def max-grid-latitude
  "Highest absolute latitude that still has a non-zero cell. Exact poles clamp here."
  (- 90 grid-degrees))

(def km-per-degree
  "Kilometres along one degree of latitude. Longitude is scaled by cos(latitude)."
  111.32)

(def ^:private double-epsilon
  "2^-52. Adding `step` times this moves a positive step up by one or two ulps."
  (js/Math.pow 2 -52))

(defn- finite? [value]
  (and (number? value) (js/Number.isFinite value)))

(defn- cell-top-latitude
  "Upper edge of the latitude cell. Area is measured here so the result stays conservative."
  [latitude]
  (let [absolute (min (js/Math.abs latitude) max-grid-latitude)]
    (min 90 (+ absolute (/ grid-degrees 2)))))

(defn- cell-area-km2
  "km² of a `longitude-step` cell, measured at the top of the latitude cell.

   Multiplication order matches the historical area formula. The ulp correction
   in `longitude-grid-degrees` has to use this same product, or it can clear a
   different rounding than the one callers observe."
  [latitude longitude-step]
  (let [top (cell-top-latitude latitude)
        km-width (* km-per-degree grid-degrees)
        km-height (* km-per-degree
                      longitude-step
                      (js/Math.cos (* top (/ js/Math.PI 180))))]
    (* km-width km-height)))

(defn longitude-grid-degrees
  "Longitude step at `latitude`, in degrees.

   Never smaller than `grid-degrees`. Widens only when a 0.025° longitude
   span would put the cell under `min-cell-area-km2`.

   Dividing that floor by the cell width can round one or two ulps low, so the
   area product comes back as just under 3. Those ulps are added back here.
   The step only grows, and only when the reported area would otherwise miss
   `min-cell-area-km2`."
  [latitude]
  (let [top (cell-top-latitude latitude)
        km-width (* km-per-degree grid-degrees)
        cosine (js/Math.cos (* top (/ js/Math.PI 180)))
        required (/ min-cell-area-km2 (* km-width km-per-degree cosine))]
    (loop [step (max grid-degrees required)]
      (let [area (cell-area-km2 latitude step)
            widened (+ step (* (js/Math.abs step) double-epsilon))]
        (if (or (>= area min-cell-area-km2)
                (not (finite? area))
                (= widened step))
          step
          (recur widened))))))

(defn approximate-cell-area-km2
  "Approximate km² of the cell `longitude-grid-degrees` selects at `latitude`.

   Area is measured at the top of the latitude cell, so the figure stays
   conservative. It is at least `min-cell-area-km2` for every in-range latitude."
  [latitude]
  (cell-area-km2 latitude (longitude-grid-degrees latitude)))

(defn- round-coordinate [coordinate step]
  (let [scaled (* (js/Math.round (/ coordinate step)) step)
        rounded (js/parseFloat (.toFixed scaled 6))]
    (if (js/Object.is rounded -0) 0 rounded)))

(defn- assert-latitude! [lat]
  (when-not (and (finite? lat) (<= -90 lat 90))
    (throw (js/RangeError. "latitude must be a finite value between -90 and 90"))))

(defn- assert-longitude! [lon]
  (when-not (and (finite? lon) (<= -180 lon 180))
    (throw (js/RangeError. "longitude must be a finite value between -180 and 180"))))

(defn round-to-grid
  "Snap a raw device fix to the privacy grid.

   Returns `{:latitude :longitude}`. Throws RangeError when either coordinate
   is not a finite value inside its geographic range. The returned pair is the
   only device-derived position that may be sent to Open-Meteo."
  [lat lon]
  (assert-latitude! lat)
  (assert-longitude! lon)
  (let [rounded-lat (round-coordinate lat grid-degrees)
        safe-lat (max (- max-grid-latitude)
                      (min max-grid-latitude rounded-lat))
        lon-step (longitude-grid-degrees safe-lat)
        rounded-lon (round-coordinate lon lon-step)]
    {:latitude safe-lat
     :longitude (max -180 (min 180 rounded-lon))}))

(s/def ::latitude
  (s/and number? #(and (js/Number.isFinite %) (<= -90 % 90))))

(s/def ::longitude
  (s/and number? #(and (js/Number.isFinite %) (<= -180 % 180))))

(s/def ::cell
  (s/keys :req-un [::latitude ::longitude]))

(s/fdef longitude-grid-degrees
  :args (s/cat :latitude ::latitude)
  :ret (s/and number? #(>= % grid-degrees)))

(s/fdef approximate-cell-area-km2
  :args (s/cat :latitude ::latitude)
  :ret (s/and number? #(>= % (- min-cell-area-km2 1e-6))))

(s/fdef round-to-grid
  :args (s/cat :lat ::latitude :lon ::longitude)
  :ret ::cell
  :fn (fn [{:keys [ret]}]
        (and (>= (approximate-cell-area-km2 (:latitude ret)) (- min-cell-area-km2 1e-6))
             (= ret (round-to-grid (:latitude ret) (:longitude ret))))))
