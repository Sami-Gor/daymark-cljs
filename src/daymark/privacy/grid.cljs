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

(defn- six-decimal [value]
  (let [rounded (js/parseFloat (.toFixed value 6))]
    (if (js/Object.is rounded -0) 0 rounded)))

(defn- index-centre
  "Six-decimal centre of longitude index `k`.

   This is `toFixed` of `k * step`, not of an already-rounded centre with
   the step added or subtracted. That subtraction drifts by one unit in the
   last place (179.9868225269 prints as 179.986823, and 179.986822 does not
   round back to itself)."
  [index step]
  (six-decimal (* index step)))

(defn- toward-zero [index]
  (if (pos? index) (dec index) (inc index)))

(defn- basin-clipped?
  "True when index `k`'s rounding basin crosses ±180."
  [index step]
  (or (< (* (- index 0.5) step) -180)
      (> (* (+ index 0.5) step) 180)))

(defn- in-domain-width
  "Degrees of [-180, 180] that round to index `k` before seam adjustment.

   Math.round assigns k when lon/step is in [k - 1/2, k + 1/2)."
  [index step]
  (let [lo (* (- index 0.5) step)
        hi (* (+ index 0.5) step)
        left (max -180.0 lo)
        right (min 180.0 hi)]
    (max 0.0 (- right left))))

(defn- reaches-ordinary-longitude?
  "True when the basin intersects [-170, 170]. Those longitudes stay put."
  [index step]
  (let [lo (* (- index 0.5) step)
        hi (* (+ index 0.5) step)
        left (max -180.0 lo)
        right (min 180.0 hi)]
    (< (max left -170.0) (min right 170.0))))

(defn- seam-halves-below-floor?
  "True when each side of a cell centred on ±180 is under 3 km²."
  [latitude step]
  (< (/ (cell-area-km2 latitude step) 2) min-cell-area-km2))

(defn- clipped-preimage-below-floor?
  [latitude index step]
  (and (basin-clipped? index step)
       (< (cell-area-km2 latitude (in-domain-width index step))
          min-cell-area-km2)
       (not (reaches-ordinary-longitude? index step))
       (not (zero? index))))

(defn- round-longitude
  "Snap `longitude` onto the latitude's step, without a dateline sliver.

   The index comes from Math.round. If that index's six-decimal centre
   lies outside [-180, 180], the index moves one step toward zero. A cell
   centred on ±180 whose two halves are each under 3 km² is labelled 180
   on both sides. A cell that is still inside the range but clipped by the
   dateline down to under 3 km², and whose basin does not reach |lon| ≤ 170,
   moves one index toward zero as well. The pole cells are left alone: their
   basins already contain ordinary longitudes, and moving them would change
   the pinned results."
  [latitude longitude step]
  (let [index (js/Math.round (/ longitude step))
        centre (index-centre index step)
        index (if (or (> centre 180) (< centre -180))
                (toward-zero index)
                index)
        centre (index-centre index step)]
    (cond
      (and (or (= centre 180) (= centre -180))
           (seam-halves-below-floor? latitude step))
      180

      (clipped-preimage-below-floor? latitude index step)
      (index-centre (toward-zero index) step)

      :else centre)))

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
  only device-derived position that may be sent to Open-Meteo.

  Longitude uses the same six-decimal lattice as before. A centre that would
  fall past ±180 moves one index toward zero, and a cell centred on the
  antimeridian whose halves are each under 3 km² is labelled 180 on both
  sides. Latitudes and the longitude step are unchanged."
  [lat lon]
  (assert-latitude! lat)
  (assert-longitude! lon)
  (let [rounded-lat (round-coordinate lat grid-degrees)
        safe-lat (max (- max-grid-latitude)
                      (min max-grid-latitude rounded-lat))
        lon-step (longitude-grid-degrees safe-lat)]
    {:latitude safe-lat
     :longitude (round-longitude safe-lat lon lon-step)}))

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
  :ret (s/and number? #(>= % min-cell-area-km2)))

(s/fdef round-to-grid
  :args (s/cat :lat ::latitude :lon ::longitude)
  :ret ::cell
  :fn (fn [{:keys [ret]}]
        (and (>= (approximate-cell-area-km2 (:latitude ret)) min-cell-area-km2)
             (= ret (round-to-grid (:latitude ret) (:longitude ret))))))
