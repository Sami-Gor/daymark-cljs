(ns daymark.weather.regional
  "Which high-resolution Open-Meteo model, if any, covers an already rounded cell.

   Boxes are the cores of each regional domain, not the global fallback of a
   seamless model. Outside every box the comparison is omitted."
  (:require [daymark.privacy.grid :as grid]))

(def models
  [{:id :ukmo
    :api "ukmo_uk_deterministic_2km"
    :label-key :regional.ukmo
    :min-lat 49.5 :max-lat 61.5 :min-lon -10.0 :max-lon 3.0}
   {:id :arome
    :api "meteofrance_arome_france"
    :label-key :regional.arome
    :min-lat 41.5 :max-lat 51.1 :min-lon -5.0 :max-lon 8.2}
   {:id :icon-d2
    :api "icon_d2"
    :label-key :regional.icon-d2
    :min-lat 47.0 :max-lat 55.5 :min-lon 5.5 :max-lon 15.5}
   {:id :hrrr
    :api "ncep_hrrr_conus"
    :label-key :regional.hrrr
    :min-lat 24.5 :max-lat 49.5 :min-lon -125.0 :max-lon -66.5}])

(defn- inside? [latitude longitude model]
  (and (<= (:min-lat model) latitude (:max-lat model))
       (<= (:min-lon model) longitude (:max-lon model))))

(defn model-for-cell
  "Regional model for a grid cell, or nil when none covers it."
  [latitude longitude]
  (first (filter #(inside? latitude longitude %) models)))

(defn model-for
  "Round first, then choose a regional model. Throws RangeError on bad input."
  [lat lon]
  (let [{:keys [latitude longitude]} (grid/round-to-grid lat lon)]
    (model-for-cell latitude longitude)))
