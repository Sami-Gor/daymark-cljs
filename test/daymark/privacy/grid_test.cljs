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
