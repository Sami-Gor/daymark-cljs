(ns daymark.privacy.grid-test
  (:require [cljs.spec.alpha :as s]
            [cljs.test :refer [deftest is testing]]
            [daymark.privacy.grid :as grid]))

(defn- cell [lat lon]
  (grid/round-to-grid lat lon))

(defn- area-ok? [lat]
  (>= (grid/approximate-cell-area-km2 lat) grid/min-cell-area-km2))

(defn- ret-spec [sym]
  (:ret (s/get-spec sym)))

(deftest equator
  (testing "origin stays on the 0.025° cell and the longitude step does not widen"
    (is (= {:latitude 0 :longitude 0} (cell 0 0)))
    (is (= grid/grid-degrees (grid/longitude-grid-degrees 0)))
    (is (area-ok? 0)))
  (testing "a positive half-step rounds toward +∞, the same half-step south of zero collapses to 0"
    (is (= {:latitude 0.025 :longitude 0.025} (cell 0.0125 0.0125)))
    (is (= {:latitude 0 :longitude 0} (cell 0 -0.0125))))
  (testing "longitude on the equator keeps the minimum step"
    (is (= {:latitude 0 :longitude 10} (cell 0 10.0125)))))

(deftest mid-latitudes
  (testing "London sample used by the temporary view"
    (is (= {:latitude 51.5 :longitude -0.125} (cell 51.5074 -0.1278)))
    (is (= grid/grid-degrees (grid/longitude-grid-degrees 51.5)))
    (is (area-ok? 51.5)))
  (testing "a point already on the grid is unchanged"
    (is (= {:latitude 40.7 :longitude -74} (cell 40.7 -74)))
    (is (= {:latitude 51.5 :longitude -0.125} (cell 51.5 -0.125))))
  (testing "Reykjavík stays on the 0.025° longitude step"
    (let [rounded (cell 64.1466 -21.9426)]
      (is (= {:latitude 64.15 :longitude -21.95} rounded))
      (is (= grid/grid-degrees (grid/longitude-grid-degrees (:latitude rounded))))
      (is (area-ok? (:latitude rounded))))))

(deftest high-latitudes-and-poles
  (testing "longitude widens above the latitude where 0.025° would fall under 3 km²"
    (is (> (grid/longitude-grid-degrees 67.2) grid/grid-degrees))
    (is (> (grid/longitude-grid-degrees 80) grid/grid-degrees))
    (is (> (grid/longitude-grid-degrees 89.975) grid/grid-degrees)))
  (testing "80°N keeps at least 3 km² and snaps to the widened longitude step"
    (let [rounded (cell 80.1234 179.4567)]
      (is (= {:latitude 80.125 :longitude 179.442036} rounded))
      (is (> (grid/longitude-grid-degrees (:latitude rounded)) grid/grid-degrees))
      (is (area-ok? (:latitude rounded)))
      (is (= rounded (cell (:latitude rounded) (:longitude rounded))))))
  (testing "exact poles move to the last in-range cell instead of a zero-area point"
    (let [north (cell 90 180)
          south (cell -90 -180)]
      (is (= grid/max-grid-latitude (:latitude north)))
      (is (= (- grid/max-grid-latitude) (:latitude south)))
      (is (= {:latitude 89.975 :longitude 177.544599} north))
      (is (= {:latitude -89.975 :longitude -177.544599} south))
      (is (area-ok? (:latitude north)))
      (is (area-ok? (:latitude south)))
      (is (<= -180 (:longitude north) 180))
      (is (<= -180 (:longitude south) 180)))))

(deftest negative-coordinates
  (testing "southern and western values round symmetrically"
    (is (= {:latitude -51.5 :longitude 0.125} (cell -51.5074 0.1278)))
    (is (= {:latitude -33.875 :longitude 151.2} (cell -33.8688 151.2093)))
    (is (= {:latitude -33.875 :longitude 151.2} (cell -33.875 151.2))))
  (testing "a cell just south and west of the origin becomes zero, not negative zero"
    (let [rounded (cell -0.0001 -0.0001)
          negative-zero (js/parseFloat "-0")]
      (is (= {:latitude 0 :longitude 0} rounded))
      (is (true? (js/Object.is (:latitude rounded) 0)))
      (is (true? (js/Object.is (:longitude rounded) 0)))
      (is (false? (js/Object.is (:latitude rounded) negative-zero)))
      (is (false? (js/Object.is (:longitude rounded) negative-zero)))))
  (testing "high southern latitude widens longitude the same way as the north"
    (let [rounded (cell -80.1234 -179.4567)]
      (is (= {:latitude -80.125 :longitude -179.442036} rounded))
      (is (area-ok? (:latitude rounded))))))

(deftest exact-step-boundaries
  (testing "coordinates that already sit on a step are idempotent"
    (doseq [[lat lon] [[0 0]
                       [51.5 -0.125]
                       [-33.875 151.2]
                       [0.075 -0.075]
                       [89.975 0]]]
      (is (= {:latitude lat :longitude lon} (cell lat lon))
          (str [lat lon]))))
  (testing "half-step boundaries follow JavaScript Math.round"
    (is (= 51.525 (:latitude (cell 51.5125 0))))
    (is (= 51.475 (:latitude (cell 51.4875 0))))
    (is (= 0.025 (:latitude (cell 0.0125 0))))
    (is (= 0 (:latitude (cell -0.0125 0)))))
  (testing "rounding a second time does not move the cell"
    (doseq [[lat lon] [[0 0.0125]
                       [51.5074 -0.1278]
                       [51.5125 0]
                       [67.2 12.5]
                       [80.1234 179.4567]
                       [90 180]
                       [-90 -180]]]
      (let [once (cell lat lon)]
        (is (= once (cell (:latitude once) (:longitude once))))))))

(deftest float-rounding-keeps-minimum-area
  (testing "seed 1797203412846 stays coarse, on the grid, and idempotent"
    ;; Original failure and the shrunk input. Both snapped to a cell whose
    ;; exact step round-tripped one ulp under 3 km². The six-decimal cell
    ;; is unchanged; only the area floor is restored.
    (doseq [[lat lon expected]
            [[74.7942616584769 -1.4895944477899548e-9
              {:latitude 74.8 :longitude 0}]
             [71.03125 1
              {:latitude 71.025 :longitude 1.013207}]
             [76.65 1
              {:latitude 76.65 :longitude 1.00745}]
             [-76.65 -1
              {:latitude -76.65 :longitude -1.00745}]]]
      (let [rounded (cell lat lon)]
        (is (= expected rounded) (pr-str [lat lon]))
        (is (>= (grid/approximate-cell-area-km2 (:latitude rounded))
                grid/min-cell-area-km2)
            (pr-str rounded))
        (is (>= (grid/longitude-grid-degrees (:latitude rounded))
                grid/grid-degrees))
        (is (= rounded (cell (:latitude rounded) (:longitude rounded))))
        (is (true? (js/Object.is (:longitude rounded) (:longitude expected)))))))
  (testing "a latitude between cells can sit two ulps under 3 km²"
    ;; One nudge still reports 2.9999999999999996 here. The correction has
    ;; to keep going until the same area product clears the floor.
    (doseq [lat [-89.93916 89.93916]]
      (is (>= (grid/approximate-cell-area-km2 lat) grid/min-cell-area-km2) lat)
      (is (>= (grid/longitude-grid-degrees lat) grid/grid-degrees) lat)))
  (testing "the registered spec is the 3 km² floor, and every grain cell meets it"
    ;; One ulp under 3 must fail the spec. The old formula produced exactly
    ;; this double on the latitudes the property test used to shrink to.
    (let [area-ret (ret-spec `grid/approximate-cell-area-km2)
          step-ret (ret-spec `grid/longitude-grid-degrees)
          cell-fn (:fn (s/get-spec `grid/round-to-grid))]
      (is (s/valid? area-ret grid/min-cell-area-km2))
      (is (not (s/valid? area-ret 2.9999999999999996)))
      (doseq [i (range -3599 3600)]
        (let [lat (js/parseFloat (.toFixed (* i grid/grid-degrees) 6))
              area (grid/approximate-cell-area-km2 lat)
              step (grid/longitude-grid-degrees lat)]
          (is (s/valid? area-ret area) lat)
          (is (s/valid? step-ret step) lat)))
      (doseq [[lat lon] [[74.7942616584769 -1.4895944477899548e-9]
                         [71.03125 1]
                         [90 0]
                         [-90 0]
                         [0 0]]]
        (is (s/valid? cell-fn {:ret (cell lat lon)}) [lat lon])))))

(deftest rejected-coordinates
  (testing "non-finite and out-of-range positions are not rounded into a request"
    (doseq [lat [js/NaN js/Infinity (- js/Infinity) 90.0001 -90.0001]]
      (is (thrown? js/RangeError (cell lat 0))))
    (doseq [lon [js/NaN 180.0001 -180.0001]]
      (is (thrown? js/RangeError (cell 0 lon))))
    (is (= "latitude must be a finite value between -90 and 90"
           (.-message (try (cell 91 0) (catch :default e e)))))
    (is (= "longitude must be a finite value between -180 and 180"
           (.-message (try (cell 0 181) (catch :default e e)))))))

(defn- legacy-round
  "Pre-change six-decimal rounding, including the clamp at ±180."
  [coordinate step]
  (let [scaled (* (js/Math.round (/ coordinate step)) step)
        rounded (js/parseFloat (.toFixed scaled 6))]
    (if (js/Object.is rounded -0) 0 rounded)))

(defn- legacy-cell
  "Parent revision: round, then clamp the centre into [-180, 180]."
  [lat lon]
  (let [rounded-lat (legacy-round lat grid/grid-degrees)
        safe-lat (max (- grid/max-grid-latitude)
                      (min grid/max-grid-latitude rounded-lat))
        step (grid/longitude-grid-degrees safe-lat)
        rounded-lon (legacy-round lon step)]
    {:latitude safe-lat
     :longitude (max -180 (min 180 rounded-lon))}))

(defn- idempotent-at? [lat lon]
  (let [once (cell lat lon)]
    (= once (cell (:latitude once) (:longitude once)))))

(def ^:private seam-longitudes
  [179.99 179.999349 180 -179.999349 -179.99 -180])

(def ^:private seam-latitudes
  [0 40 67.2 67.225 67.25 67.275 67.3 74.8 80 85.75 89.975])

(defn- preimage-area
  "km² of a longitude span `width` at `lat`, using the production area formula's
   factors. The span is the measured preimage, not the nominal step."
  [lat width]
  (let [absolute (min (js/Math.abs lat) grid/max-grid-latitude)
        top (min 90 (+ absolute (/ grid/grid-degrees 2)))
        km-width (* grid/km-per-degree grid/grid-degrees)
        km-height (* grid/km-per-degree
                      width
                      (js/Math.cos (* top (/ js/Math.PI 180))))]
    (* km-width km-height)))

(defn- basin-width
  "In-domain degrees that Math.round assigns to index `k`.

   A basin that does not cross ±180 has width equal to the step. A clipped
   basin uses the length of its intersection with [-180, 180]."
  [k step]
  (let [lo (* (- k 0.5) step)
        hi (* (+ k 0.5) step)]
    (if (and (>= lo -180) (<= hi 180))
      step
      (max 0 (- (min 180 hi) (max -180 lo))))))

(defn- index-centre
  [k step]
  (let [rounded (js/parseFloat (.toFixed (* k step) 6))]
    (if (js/Object.is rounded -0) 0 rounded)))

(defn- minimum-preimage-area
  "Smallest km² of any longitude value `round-to-grid` emits at `lat`.

   An unclipped basin is one step wide, so its area is the nominal cell.
   A basin that crosses ±180 contributes only its in-domain length, and
   `round-to-grid` decides which six-decimal longitude that length belongs
   to. Lengths that land on the same longitude are added before the area
   is computed."
  [lat]
  (let [step (grid/longitude-grid-degrees lat)
        k0 (- (js/Math.round (/ -180 step)) 3)
        k1 (+ (js/Math.round (/ 180 step)) 3)]
    (loop [k k0 widths {}]
      (if (> k k1)
        (reduce (fn [acc width]
                  (let [area (preimage-area lat width)]
                    (if (nil? acc) area (min acc area))))
                nil
                (vals widths))
        (let [lo (* (- k 0.5) step)
              hi (* (+ k 0.5) step)
              width (basin-width k step)]
          (if-not (pos? width)
            (recur (inc k) widths)
            (let [clipped? (or (< lo -180) (> hi 180))
                  out (if clipped?
                        (let [left (max -180 lo)
                              right (min 180 hi)
                              probe (min 180 (max -180 (/ (+ left right) 2)))]
                          (:longitude (cell lat probe)))
                        (index-centre k step))]
              (recur (inc k)
                     (update widths out (fnil + 0) width)))))))))

(deftest seam-boundaries
  (testing "equator keeps mirror images; each half is still at least 3 km²"
    (is (= 180 (:longitude (cell 0 180))))
    (is (= -180 (:longitude (cell 0 -180))))
    (is (= 180 (:longitude (cell 0 179.99))))
    (is (= -180 (:longitude (cell 0 -179.99)))))
  (testing "above 39.211° the two halves of a seam-centred cell share the label 180"
    (is (= 180 (:longitude (cell 40 180))))
    (is (= 180 (:longitude (cell 40 -180))))
    (is (= 180 (:longitude (cell 40 179.999349))))
    (is (= 180 (:longitude (cell 40 -179.999349)))))
  (testing "the listed seam longitudes at each latitude"
    (doseq [lat seam-latitudes
            lon seam-longitudes]
      (is (idempotent-at? lat lon) [lat lon])
      (is (<= -180 (:longitude (cell lat lon)) 180) [lat lon])))
  (testing "67.25° pulls the overflowing centre back in index space"
    (is (= 179.986823 (:longitude (cell 67.25 180))))
    (is (= -179.986823 (:longitude (cell 67.25 -180))))
    (is (= 179.986823 (:longitude (cell 67.25 179.99))))
    (is (= 179.986823 (:longitude (cell 67.25 179.999349))))
    (is (= -179.986823 (:longitude (cell 67.25 -179.99))))
    (is (= -179.986823 (:longitude (cell 67.25 -179.999349))))
    (is (= {:latitude 67.25 :longitude 179.986823} (cell 67.25 179.986822)))
    (is (= {:latitude 67.25 :longitude 179.986823} (cell 67.25 179.986823)))
    (is (idempotent-at? 67.25 179.986822))
    (is (idempotent-at? 67.25 179.986823))
    (is (idempotent-at? 67.25 180))
    (is (idempotent-at? 67.25 -180)))
  (testing "neighbouring grains stay mirrors and idempotent"
    (doseq [[lat positive negative] [[67.2 179.962900 -179.962900]
                                     [67.225 179.974832 -179.974832]
                                     [67.275 179.973792 -179.973792]
                                     [67.3 179.985876 -179.985876]]]
      (is (= positive (:longitude (cell lat 180))) lat)
      (is (= negative (:longitude (cell lat -180))) lat)
      (is (idempotent-at? lat 180))
      (is (idempotent-at? lat -180))))
  (testing "higher seam latitudes and the pinned poles"
    (is (= 179.973575 (:longitude (cell 74.8 180))))
    (is (= -179.973575 (:longitude (cell 74.8 -180))))
    (is (= 179.954460 (:longitude (cell 80 180))))
    (is (= -179.954460 (:longitude (cell 80 -180))))
    (is (= 179.934442 (:longitude (cell 85.75 180))))
    (is (= -179.934442 (:longitude (cell 85.75 -180))))
    (is (= {:latitude 89.975 :longitude 177.544599} (cell 90 180)))
    (is (= {:latitude -89.975 :longitude -177.544599} (cell -90 -180)))
    (is (= {:latitude 89.975 :longitude 177.544599} (cell 89.975 180)))
    (is (= {:latitude 89.975 :longitude -177.544599} (cell 89.975 -180)))))

(deftest preimage-width-stays-at-least-three-square-kilometres
  (testing "67.25° and 85.75° no longer emit a sub-3 km² sliver"
    (doseq [lat [67.25 85.75]]
      (is (>= (minimum-preimage-area lat) grid/min-cell-area-km2) lat)))
  (testing "every other grain's actual preimage is at least 3 km²"
    ;; ±89.975 is the pinned pole cell. Its basin is clipped by ±180 and
    ;; already covers every legal longitude out to about ±155°, so widening
    ;; it would move |lon| ≤ 170. The measured area there is about 1.666 km².
    (doseq [i (range -3599 3600)]
      (let [lat (js/parseFloat (.toFixed (* i grid/grid-degrees) 6))]
        (when-not (= (js/Math.abs lat) grid/max-grid-latitude)
          (is (>= (minimum-preimage-area lat) grid/min-cell-area-km2) lat)))))
  (testing "the pinned pole cells keep their centres and their clipped area"
    (let [north (minimum-preimage-area 89.975)
          south (minimum-preimage-area -89.975)]
      (is (< 1.6 north 1.7))
      (is (< 1.6 south 1.7))
      (is (= 177.544599 (:longitude (cell 89.975 180))))
      (is (= -177.544599 (:longitude (cell -89.975 -180)))))))

(deftest ordinary-longitudes-match-the-parent-clamp
  (testing "city pins"
    (is (= {:latitude 51.5 :longitude -0.125} (cell 51.5 -0.125)))
    (is (= {:latitude -33.875 :longitude 151.2} (cell -33.875 151.2)))
    (is (= {:latitude 0 :longitude 0} (cell 0 0))))
  (testing "|longitude| ≤ 170 is unchanged at every latitude grain"
    (doseq [i (range -3599 3600)]
      (let [lat (js/parseFloat (.toFixed (* i grid/grid-degrees) 6))
            mismatch (some (fn [lon]
                             (when-not (= (legacy-cell lat lon) (cell lat lon))
                               lon))
                           (range -170 171))]
        (is (nil? mismatch) [lat mismatch])))))
