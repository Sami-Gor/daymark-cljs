(ns daymark.voice.widget
  "Coordinate-free snapshot for the Android home-screen widget.

   The snapshot is the only weather state the widget stores. It is a fixed
   set of display strings. `:lat`, `:lon`, `:latitude`, and `:longitude` are
   never copied, including when they arrive on the forecast or beside it."
  (:require [cljs.spec.alpha :as s]
            [daymark.i18n.core :as i18n]
            [daymark.weather.domain :as domain]))

(def snapshot-keys
  "Fields the Android widget is allowed to store, in wire order."
  [:placeLabel :tempFormatted :conditionLabel :dayCue :updatedAtIso :unit :locale])

(def forbidden-keys
  "Keys that must not appear on a widget snapshot, whatever the caller passed."
  #{:lat :lon :latitude :longitude})

(defn- as-name
  "Widget wire value for a locale or unit. Non-names fall back so an arbitrary
   input map still produces a snapshot."
  [value fallback]
  (cond
    (keyword? value) (name value)
    (symbol? value) (name value)
    (string? value) value
    :else fallback))

(defn build-widget-snapshot
  "Only the fields the widget is allowed to store.

   `input` may be any map. Missing forecast data becomes empty strings and
   the neutral day cue. Keys other than the seven in `snapshot-keys` are
   dropped, and `forbidden-keys` are never copied from the input or the
   forecast. The function does not throw."
  [input]
  (let [input (if (map? input) input {})
        forecast (let [forecast (:forecast input)]
                   (when (map? forecast) forecast))
        current (let [current (:current forecast)]
                  (when (map? current) current))
        locale (:locale input)
        unit (:unit input)
        cue (try
              (domain/day-cue forecast)
              (catch :default _
                {:label-key :day-cue.cloud}))
        label-key (or (:label-key cue) :day-cue.cloud)]
    (select-keys
     {:placeLabel (let [label (:place-label input)]
                    (if (string? label) label ""))
      :tempFormatted (or (try
                           (domain/display-temp (:temperature current) unit)
                           (catch :default _ nil))
                         "—")
      :conditionLabel (or (try
                            (i18n/t locale (or (domain/condition-key (:weather-code current))
                                               :conditions.changeable))
                            (catch :default _ nil))
                          "")
      :dayCue (or (try
                    (i18n/t locale label-key)
                    (catch :default _ nil))
                  "")
      :updatedAtIso (let [updated (:updated-at input)]
                      (if (string? updated) updated ""))
      :unit (as-name unit "c")
      :locale (as-name locale "en")}
     snapshot-keys)))

(s/fdef build-widget-snapshot
  :args (s/cat :input any?)
  :ret (s/and map?
              #(= snapshot-keys (vec (keys %)))
              #(not-any? forbidden-keys (keys %))))
