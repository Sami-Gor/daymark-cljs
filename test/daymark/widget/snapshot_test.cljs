(ns daymark.widget.snapshot-test
  "v3.0 widget snapshots versus the older v2.5 decoded forecast map.

  `daymark.widget.core/render-model` accepts both shapes. These tests pin the
  adaptation fields, the freshness boundary on `:updatedAtIso`, and the fact
  that coordinates never survive the trip to the widget view model."
  (:require [cljs.test :refer [deftest is testing]]
            [clojure.string :as str]
            [daymark.voice.widget :as voice-widget]
            [daymark.widget.core :as widget]))

(def ^:private updated-iso "2026-12-12T12:00:00.000Z")
(def ^:private updated-ms 1797076800000)
(def ^:private stale-after-ms (* 3 60 60 1000))

(def ^:private snapshot
  {:placeLabel "  London  "
   :tempFormatted "8°"
   :conditionLabel "Overcast"
   :dayCue "Wet"
   :updatedAtIso updated-iso
   :unit "c"
   :locale "en"
   ;; A stale v2.5 field must not override `:tempFormatted`.
   :temperatureC 99})

(defn- model
  ([weather opts]
   (model weather opts updated-ms))
  ([weather opts now]
   (widget/render-model {:weather weather
                         :options opts
                         :stats "temperature,feels_like,wind"
                         :now now})))

(defn- parsed [input-json]
  (js->clj (js/JSON.parse input-json) :keywordize-keys true))

(def ^:private forecast
  {:latitude 51.5074
   :longitude -0.1278
   :current {:temperature 8 :feels-like 6 :weather-code 3 :uv-index 1}
   :hourly [{:time "2026-12-12T12:00" :temperature 8 :precipitation-probability 80
             :precipitation 1 :uv-index 1 :weather-code 61 :wind-speed 10 :wind-gusts 20 :snowfall 0}]
   :daily [{:date "2026-12-12" :weather-code 61 :temp-max 9 :temp-min 4}]})

(deftest v3-snapshot-adapts-place-condition-and-temperature
  (let [m (model snapshot {:width 368 :height 194})]
    (testing "place label is trimmed and preferred over a v2.5 place name"
      (is (= "London" (get-in m [:place :text])))
      (is (false? (get-in m [:place :isDefault]))))
    (testing "formatted temperature is passed through, not recomputed"
      (is (= "8°" (get-in m [:temp :text]))))
    (testing "condition label is mapped onto the condition row"
      (is (= "Overcast" (get-in m [:condition :text])))
      (is (true? (get-in m [:condition :visible]))))
    (testing "the snapshot only exposes the temperature statistic"
      (is (true? (get-in m [:current :visible])))
      (is (every? (comp not :visible) (:stats m)))
      (is (every? (comp not :visible) (:rows m))))
    (testing "day cue is not part of the view model"
      (is (not (contains? m :dayCue))))
    (testing "fresh ISO timestamp is reported as an update"
      (is (= "widget_status_updated" (get-in m [:status :key])))
      (is (true? (get-in m [:status :visible]))))))

(deftest v25-map-path-ignores-snapshot-only-fields
  (let [map-weather {:placeName "London"
                     :temperatureC 9.8
                     :tempFormatted "99°"
                     :condition "Overcast"
                     :fetchedAt updated-ms
                     :unit "celsius"}
        m (model map-weather {:width 368 :height 194})]
    (is (= "10°" (get-in m [:temp :text])))
    (is (= "London" (get-in m [:place :text])))
    (is (= 6 (:capacity m)))
    (is (seq (filter :visible (:stats m))))))

(deftest v3-snapshot-unit-tags
  (testing "fahrenheit and celsius tags ride along without reformatting"
    (doseq [unit ["f" "c"]]
      (let [m (model (assoc snapshot :unit unit :tempFormatted "46°")
                     {:width 368 :height 194})]
        (is (= "46°" (get-in m [:temp :text])) (str "unit " unit))
        (is (= 6 (:capacity m))))))
  (testing "a snapshot without a formatted temperature degrades to an em dash"
    (let [m (model (dissoc snapshot :tempFormatted) {:width 368 :height 194})]
      (is (= "—" (get-in m [:temp :text])))
      (is (true? (get-in m [:current :visible]))))))

(deftest v3-snapshot-freshness-boundaries
  (let [at (fn [now] (model snapshot {:width 368 :height 194} now))]
    (is (= "widget_status_updated"
           (get-in (at (+ updated-ms (dec stale-after-ms))) [:status :key])))
    (is (= "widget_status_updated"
           (get-in (at (+ updated-ms stale-after-ms)) [:status :key])))
    (is (= "widget_status_stale"
           (get-in (at (+ updated-ms (inc stale-after-ms))) [:status :key])))
    (is (= "widget_status_updated"
           (get-in (at (- updated-ms 60000)) [:status :key]))))
  (testing "an absent or unparseable ISO timestamp is missing"
    (doseq [iso [nil "" "not-a-date"]]
      (let [m (model (assoc snapshot :updatedAtIso iso) {:width 368 :height 194})]
        (is (= "widget_status_missing" (get-in m [:status :key])) (str "iso " (pr-str iso)))
        (is (true? (get-in m [:status :visible])))))))

(deftest v3-snapshot-missing-values-degrade-safely
  (testing "blank place falls back to the default label"
    (doseq [label [nil "" "   "]]
      (let [m (model (assoc snapshot :placeLabel label) {:width 368 :height 194})]
        (is (= "" (get-in m [:place :text])) (str "label " (pr-str label)))
        (is (true? (get-in m [:place :isDefault]))))))
  (testing "blank condition falls back to the weather-code text"
    (let [m (model (assoc snapshot :conditionLabel "   ") {:width 368 :height 194})]
      (is (= "Weather unavailable" (get-in m [:condition :text])))))
  (testing "a snapshot with only a place label still renders"
    (let [m (model {:placeLabel "Nowhere"} {:width 176 :height 124})]
      (is (= "Nowhere" (get-in m [:place :text])))
      (is (= "—" (get-in m [:temp :text])))
      (is (= 2 (:capacity m)))
      (is (true? (:compact m)))
      (is (false? (get-in m [:condition :visible]))))))

(deftest v3-snapshot-render-hides-coordinates
  (let [snap (voice-widget/build-widget-snapshot
              {:place-label "London"
               :forecast forecast
               :locale :en
               :unit :c
               :updated-at updated-iso})
        out (widget/render
             (js/JSON.stringify
              (clj->js {:now updated-ms
                        :options {:width 368 :height 194}
                        :stats ""
                        :weather snap})))
        m (parsed out)]
    (is (= "London" (get-in m [:place :text])))
    (is (= "8°" (get-in m [:temp :text])))
    (is (= "widget_status_updated" (get-in m [:status :key])))
    (is (= 6 (:capacity m)))
    (is (false? (get-in m [:hourly :visible])))
    (is (false? (get-in m [:footer :visible])))
    (is (not (str/includes? out "51.5074")))
    (is (not (str/includes? out "-0.1278")))
    (is (not (re-find #"latitude|longitude" out)))))

(deftest built-snapshot-is-accepted-directly-by-render-model
  (let [snap (voice-widget/build-widget-snapshot
              {:place-label "London"
               :forecast forecast
               :locale :fr
               :unit :c
               :updated-at updated-iso})
        now (.parse js/Date (:updatedAtIso snap))
        m (widget/render-model {:weather snap
                                :options {:width 368 :height 194}
                                :stats "uv_index,pressure"
                                :now now})]
    (is (= voice-widget/snapshot-keys (vec (keys snap))))
    (is (= "London" (get-in m [:place :text])))
    (is (= (:tempFormatted snap) (get-in m [:temp :text])))
    (is (= (:conditionLabel snap) (get-in m [:condition :text])))
    (is (= "widget_status_updated" (get-in m [:status :key])))
    (is (every? (comp not :visible) (:stats m)))))
