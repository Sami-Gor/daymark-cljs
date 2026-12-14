(ns daymark.voice.widget-test
  (:require [cljs.test :refer [deftest is]]
            [daymark.voice.bridge :as voice]
            [daymark.voice.widget :as widget]
            [daymark.widget.core :as widget-core]))

(def ^:private forecast
  {:latitude 51.5074
   :longitude -0.1278
   :current {:temperature 8 :feels-like 6 :weather-code 3 :uv-index 1}
   :hourly [{:time "2026-12-12T12:00" :temperature 8 :precipitation-probability 80
             :precipitation 1 :uv-index 1 :weather-code 61 :wind-speed 10 :wind-gusts 20 :snowfall 0}]
   :daily [{:date "2026-12-12" :weather-code 61 :temp-max 9 :temp-min 4}]})

(defn- snapshot [locale]
  (widget/build-widget-snapshot
   {:place-label "London"
    :forecast forecast
    :locale locale
    :unit :c
    :updated-at "2026-12-12T12:00:00.000Z"}))

(deftest widget-snapshot-has-no-coordinates
  (doseq [locale [:en :fr :es]]
    (let [snap (snapshot locale)
          rendered (pr-str snap)]
      (is (= widget/snapshot-keys (vec (keys snap))))
      (is (not-any? #{:lat :lon :latitude :longitude} (keys snap)))
      (is (not (re-find #"51\.5074" rendered)))
      (is (not (re-find #"-0\.1278" rendered)))
      (is (= "8°" (:tempFormatted snap)))
      (is (seq (:conditionLabel snap)))
      (is (seq (:dayCue snap)))))
  (is (not= (:conditionLabel (snapshot :en)) (:conditionLabel (snapshot :fr))))
  (is (not= (:conditionLabel (snapshot :en)) (:conditionLabel (snapshot :es))))
  (is (not= (:dayCue (snapshot :fr)) (:dayCue (snapshot :es)))))

(deftest voice-is-android-only
  (is (false? (voice/supported? {:platform "web" :voice? false})))
  (is (false? (voice/supported? {:platform "web" :voice? true})))
  (is (false? (voice/supported? {:platform "ios" :voice? true})))
  (is (false? (voice/supported? {:platform "android" :voice? false})))
  (is (true? (voice/supported? {:platform "android" :voice? true}))))

(deftest snapshot-is-accepted-directly-by-widget-core
  (let [snap (snapshot :en)
        now (.parse js/Date (:updatedAtIso snap))
        out (widget-core/render
             (js/JSON.stringify
              (clj->js {:now now
                        :options {:width 368 :height 194}
                        :stats ""
                        :weather snap})))
        parsed (js->clj (js/JSON.parse out) :keywordize-keys true)]
    (is (= "London" (get-in parsed [:place :text])))
    (is (= (:tempFormatted snap) (get-in parsed [:temp :text])))
    (is (= (:conditionLabel snap) (get-in parsed [:condition :text])))
    (is (= "widget_status_updated" (get-in parsed [:status :key])))
    (is (= 6 (:capacity parsed)))
    (is (not (re-find #"latitude|longitude" out)))))
