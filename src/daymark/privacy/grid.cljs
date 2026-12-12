(ns daymark.privacy.grid
  "Latitude-aware coordinate grid applied on device before any Open-Meteo request.

   This is the Daymark 2.x algorithm: latitude never uses a step smaller than
   0.025°, and the longitude step widens only enough to keep the represented
   cell at or above 3 km². Rounding matches JavaScript Math.round (half toward
   +∞) and six-decimal normalisation. Exact poles are moved to the last
   non-zero-area cell, because a cell centred on ±90° has no longitude extent.")

(def grid-degrees 0.025)
(def min-cell-area-km2 3)
(def max-grid-latitude (- 90 grid-degrees))
(def km-per-degree 111.32)

(defn- finite? [value]
  (and (number? value) (js/Number.isFinite value)))

(defn- cell-top-latitude
  "Upper edge of the latitude cell. Area is measured here so the result stays conservative."
  [latitude]
  (let [absolute (min (js/Math.abs latitude) max-grid-latitude)]
    (min 90 (+ absolute (/ grid-degrees 2)))))

(defn longitude-grid-degrees
  "Longitude step at `latitude`. Never smaller than the 0.025° latitude step."
  [latitude]
  (let [top (cell-top-latitude latitude)
        km-width (* km-per-degree grid-degrees)
        cosine (js/Math.cos (* top (/ js/Math.PI 180)))
        required (/ min-cell-area-km2 (* km-width km-per-degree cosine))]
    (max grid-degrees required)))

(defn approximate-cell-area-km2
  "Approximate km² of the cell that `longitude-grid-degrees` selects at `latitude`."
  [latitude]
  (let [longitude-step (longitude-grid-degrees latitude)
        top (cell-top-latitude latitude)
        km-width (* km-per-degree grid-degrees)
        km-height (* km-per-degree
                      longitude-step
                      (js/Math.cos (* top (/ js/Math.PI 180))))]
    (* km-width km-height)))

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
