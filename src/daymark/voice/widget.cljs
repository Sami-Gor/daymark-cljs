(ns daymark.voice.widget
  "Coordinate-free snapshot for the Android home-screen widget."
  (:require [daymark.i18n.core :as i18n]
            [daymark.weather.domain :as domain]))

(def snapshot-keys
  [:placeLabel :tempFormatted :conditionLabel :dayCue :updatedAtIso :unit :locale])

(defn build-widget-snapshot
  "Only the fields the widget is allowed to store. Coordinates are dropped."
  [{:keys [place-label forecast locale unit updated-at]}]
  (let [current (:current forecast)
        cue (domain/day-cue forecast)]
    (select-keys
     {:placeLabel (or place-label "")
      :tempFormatted (or (domain/display-temp (:temperature current) unit) "—")
      :conditionLabel (i18n/t locale (or (domain/condition-key (:weather-code current))
                                         :conditions.changeable))
      :dayCue (i18n/t locale (:label-key cue))
      :updatedAtIso (or updated-at "")
      :unit (name unit)
      :locale (name locale)}
     snapshot-keys)))
