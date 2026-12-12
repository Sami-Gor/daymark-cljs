(ns daymark.ui.subs
  (:require [daymark.weather.domain :as domain]
            [re-frame.core :as rf]))

(rf/reg-sub :locale (fn [db _] (:locale db)))
(rf/reg-sub :unit (fn [db _] (:unit db)))
(rf/reg-sub :place (fn [db _] (:place db)))
(rf/reg-sub :status (fn [db _] (:status db)))
(rf/reg-sub :error (fn [db _] (:error db)))
(rf/reg-sub :geo (fn [db _] (:geo db)))
(rf/reg-sub :search (fn [db _] (:search db)))
(rf/reg-sub :forecast (fn [db _] (:forecast db)))
(rf/reg-sub :voice/supported? (fn [db _] (:voice-supported? db)))
(rf/reg-sub :voice/state (fn [db _] (or (:voice db) {})))

(rf/reg-sub
 :day-cue
 :<- [:forecast]
 (fn [forecast _]
   (when forecast (domain/day-cue forecast))))

(rf/reg-sub
 :hour-trend
 :<- [:forecast]
 (fn [forecast _]
   (when forecast (domain/hour-trend forecast))))

(rf/reg-sub
 :rain
 :<- [:forecast]
 (fn [forecast _]
   (when forecast (domain/rain-timeline forecast))))

(rf/reg-sub
 :outlook
 :<- [:forecast]
 (fn [forecast _]
   (when forecast (domain/outlook forecast))))

(rf/reg-sub
 :uv
 :<- [:forecast]
 (fn [forecast _]
   (when forecast (domain/uv-report forecast))))

(rf/reg-sub
 :sun
 :<- [:forecast]
 (fn [forecast _]
   (when forecast (domain/sun-path forecast))))

(rf/reg-sub
 :air
 :<- [:forecast]
 (fn [forecast _]
   (when forecast (domain/air-summary forecast))))

(rf/reg-sub
 :dew
 :<- [:forecast]
 (fn [forecast _]
   (when forecast (domain/dew-comfort forecast))))

(rf/reg-sub
 :risks
 :<- [:forecast]
 :<- [:unit]
 (fn [[forecast unit] _]
   (when forecast (domain/severe-risks forecast unit))))

(rf/reg-sub
 :regional
 :<- [:forecast]
 :<- [:unit]
 (fn [[forecast unit] _]
   (when forecast (domain/regional-comparison forecast unit))))
