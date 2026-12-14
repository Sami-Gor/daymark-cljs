(ns daymark.e2e.chart-e2e
  "Hourly trend chart. Missing temperatures are not plotted, the stroke is not
   stretched by the viewBox, and a degenerate series leaves no empty path."
  (:require-macros [daymark.e2e.async :refer [plet with-page deftest-p]])
  (:require [cljs.test :as t :refer [is testing]]
            [clojure.string :as str]
            [daymark.e2e.browser :as browser]
            [daymark.e2e.fixtures :as fixtures]
            [daymark.e2e.page-js :as page-js]))

(defn- parse-pairs [d]
  (let [trimmed (str/trim (or d ""))]
    {:commands (vec (re-seq #"[MLZ]" trimmed))
     :numbers (vec (remove str/blank? (str/split trimmed #"[A-Za-z]")))}))

(defn- path-commands [d]
  (vec (or (re-seq #"[MLZ][^MLZ]*" (str/trim d)) [])))

(defn- command-numbers [command]
  (->> (str/split (str/trim (subs command 1)) #"[\s,]+")
       (remove str/blank?)
       (mapv js/Number)))

(defn- assert-well-formed [d label]
  (is (and (string? d) (seq d)) (str label " must exist"))
  (is (not (re-find #"NaN|undefined|Infinity" (or d "")))
      (str label " must not contain NaN/undefined/Infinity"))
  (let [commands (path-commands (or d ""))]
    (is (pos? (count commands)) (str label " must contain commands"))
    (doseq [command commands]
      (let [letter (first command)
            numbers (command-numbers command)]
        (if (= letter "Z")
          (is (empty? numbers) (str label ": Z takes no coordinates"))
          (do
            (is (pos? (count numbers))
                (str label ": " letter " needs at least one coordinate pair"))
            (is (even? (count numbers))
                (str label ": " letter " coordinates must pair up"))
            (doseq [[index value] (map-indexed vector numbers)]
              (is (js/Number.isFinite value)
                  (str label ": " letter " coordinate " index " must be finite")))))))))

(defn- trend-card [page]
  (.filter (.locator page ".card")
           #js {:has (.getByRole page "heading" #js {:name "Temperature"})}))

(defn- open-with [page forecast]
  (let [errors (browser/capture-errors page)]
    (plet [_ (fixtures/mock-open-meteo page forecast)
           _ (.goto page "/")
           _ (browser/wait-visible (.first (browser/by-text page "Overcast")))]
      errors)))

(defn- dot-positions [page]
  (plet [raw (.evaluateAll (.locator page ".temp-dot") page-js/dot-positions)]
    (browser/clj raw)))

(deftest-p plots-every-finite-hour
  (with-page page
    (plet [errors (open-with page (fixtures/forecast-with [8.2 8.4 8.6 8.8 9]))
           _ (browser/wait-visible (browser/by-role page "heading" {:name "Temperature"}))
           _ (browser/wait-count (.locator page ".temp-dot") 5 "finite hours")
           dot-count (.count (.locator page ".temp-dot"))
           _ (browser/wait-count (.locator page ".temp-value") dot-count "temp values")
           _ (browser/wait-count (.locator (trend-card page) ".temp-time") 5 "temp times")
           line (.locator page "path.temp-line")
           _ (browser/wait-count line 1 "temp line")
           d (.getAttribute line "d")
           area (.getAttribute (.locator page "path.temp-area") "d")
           dots (dot-positions page)
           path-length (.getAttribute line "path-length")
           vector-effect (.getAttribute line "vector-effect")]
      (let [{:keys [commands]} (parse-pairs d)]
        (is d)
        (is (not (re-find #"NaN|undefined|Infinity" d)))
        (is (= 1 (count (filter #(= "M" %) commands))))
        (is (= 4 (count (filter #(= "L" %) commands))))
        (is (= [0 25 50 75 100] (mapv :left dots)))
        (is (< (:top (nth dots 4)) (:top (nth dots 0))))
        (assert-well-formed area "temp-area")
        (is (str/ends-with? (str/trim area) "Z"))
        (assert-well-formed d "temp-line")
        (is (= 7 (count (:numbers (parse-pairs area)))))
        (is (= [] @errors))
        (is (nil? path-length))
        (is (= "non-scaling-stroke" vector-effect))))))

(deftest-p skips-missing-hours
  (with-page page
    (plet [errors (open-with page (fixtures/forecast-with [8.2 nil 8.6 nil 9]))
           _ (browser/wait-count (.locator page ".temp-dot") 3 "sparse dots")
           dot-count (.count (.locator page ".temp-dot"))
           _ (browser/wait-count (.locator page ".temp-value") dot-count "sparse values")
           d (.getAttribute (.locator page "path.temp-line") "d")
           area (.getAttribute (.locator page "path.temp-area") "d")
           dots (dot-positions page)
           values (.allTextContents (.locator page ".temp-value"))]
      (let [commands (:commands (parse-pairs d))]
        (is d)
        (is (not (re-find #"NaN|undefined|Infinity" d)))
        (is (= 1 (count (filter #(= "M" %) commands))))
        (is (= 2 (count (filter #(= "L" %) commands))))
        (is (= 3 (count commands)))
        (is (= [0 50 100] (mapv :left dots)))
        (is (not (some #(or (= 25 (:left %)) (= 75 (:left %))) dots)))
        (is (not (some #(>= (:top %) 99) dots)))
        (is (= ["8°" "9°" "9°"] (browser/clj values)))
        (assert-well-formed d "temp-line (sparse)")
        (assert-well-formed area "temp-area (sparse)")
        (is (= 5 (count (:numbers (parse-pairs area)))))
        (is (= [] @errors))))))

(deftest-p renders-nothing-when-every-hour-is-missing
  (with-page page
    (plet [errors (open-with page (fixtures/forecast-with [nil nil nil nil nil]))
           _ (browser/wait-visible (browser/by-role page "heading" {:name "Temperature"}))
           _ (browser/wait-count (.locator page ".temp-dot") 0 "no dots")
           _ (browser/wait-count (.locator page ".temp-value") 0 "no values")
           _ (browser/wait-count (.locator page "path.temp-line") 0 "no line")
           _ (browser/wait-count (.locator page "path.temp-area") 0 "no area")
           _ (browser/wait-count (.locator page ".chart-wrap") 0 "no chart wrap")
           line-with-path (.count (.locator page "path.temp-line[d]"))]
      (is (zero? line-with-path))
      (plet [_ (browser/wait-visible (.first (browser/by-text page "Overcast")))
             _ (browser/wait-visible (.locator page ".hero-temp"))
             _ (browser/wait-visible (browser/by-role page "heading" {:name "Rain"}))]
        (is (= [] @errors))))))

(deftest-p draws-a-dot-but-no-area-for-one-hour
  (with-page page
    (plet [errors (open-with page (fixtures/forecast-with [8.2 nil nil nil nil]))
           _ (browser/wait-count (.locator page ".temp-dot") 1 "single dot")
           dot-count (.count (.locator page ".temp-dot"))
           _ (browser/wait-count (.locator page ".temp-value") dot-count "single value")
           _ (browser/wait-count (.locator page "path.temp-area") 0 "no area for one point")
           d (.getAttribute (.locator page "path.temp-line") "d")]
      (is d)
      (is (str/starts-with? (str/trim d) "M"))
      (is (zero? (count (filter #(= "L" %) (:commands (parse-pairs d))))))
      (is (= [] @errors)))))

(deftest-p survives-an-empty-hourly-array
  (with-page page
    (plet [errors (open-with page (fixtures/forecast-with [] []))
           _ (browser/wait-visible (.first (browser/by-text page "Overcast")))
           _ (browser/wait-visible (.locator page ".hero-temp"))
           _ (browser/wait-count (.locator page ".temp-dot") 0 "empty series")
           _ (browser/wait-count (.locator page ".chart-wrap") 0 "empty chart")]
      (is (= [] @errors)))))

(defn- close-to? [actual expected precision]
  (< (js/Math.abs (- actual expected))
     (/ (js/Math.pow 10 (- precision)) 2)))

(deftest-p draws-a-two-pixel-stroke-on-both-axes
  (with-page page
    (plet [_ (.setViewportSize page #js {:width 1280 :height 900})
           _ (open-with page (fixtures/forecast-with [8.2 8.4 8.6 8.8 9]))
           line (.locator page "path.temp-line")
           _ (browser/wait-count line 1 "stroke line")
           after (plet [raw (.evaluate line page-js/stroke-measure)]
                   (browser/clj raw))
           before (plet [raw (.evaluate line page-js/stroke-unpinned)]
                    (browser/clj raw))]
      (is (= "non-scaling-stroke" (:vectorEffect after)))
      (is (= "non-scaling-stroke" (:attribute after)))
      (is (close-to? (:x (:effective after)) 2 1))
      (is (close-to? (:y (:effective after)) 2 1))
      (is (> (/ (:x (:effective before)) (:y (:effective before))) 2))
      (is (close-to? (/ (:x (:effective after)) (:y (:effective after))) 1 1))
      (js/console.log "STROKE_MEASUREMENT"
                      (js/JSON.stringify (clj->js {:before before :after after}) nil 2)))))
