(ns daymark.voice.narration
  "Hear Today script. Pure: a forecast snapshot becomes one spoken paragraph.

   The paragraph is built from the forecast already on screen. It does not
   read coordinates, and it does not call a speech API."
  (:require [cljs.spec.alpha :as s]
            [clojure.string :as str]
            [daymark.i18n.core :as i18n]
            [daymark.weather.domain :as domain]))

(defn hear-today
  "One spoken paragraph for Hear Today.

   `locale` is `:en`, `:fr`, or `:es` and `unit` is `:c` or `:f`. Rain, UV,
   and air are included only when they cross the same thresholds as the page."
  [forecast locale unit]
  (let [current (:current forecast)
        temp (or (domain/display-temp (:temperature current) unit) "—")
        feels (or (domain/display-temp (:feels-like current) unit) "—")
        condition (i18n/t locale (or (domain/condition-key (:weather-code current))
                                     :conditions.changeable))
        cue (i18n/t locale (:label-key (domain/day-cue forecast)))
        rain-peak (:peak (domain/rain-timeline forecast))
        uv (:uv-index current)
        aqi (:us-aqi (:air forecast))
        parts [(i18n/t locale :voice.now {:temp temp :feels feels :condition condition})
               cue
               (when (and (domain/finite? rain-peak) (>= rain-peak 40))
                 (i18n/t locale :voice.rain {:value (js/Math.round rain-peak)}))
               (when (and (domain/finite? uv) (>= uv 3))
                 (i18n/t locale :voice.uv {:value (if (integer? uv) uv (.toFixed uv 1))}))
               (when (domain/finite? aqi)
                 (i18n/t locale :voice.air {:value (js/Math.round aqi)}))]]
    (str/join " " (remove nil? parts))))

(s/fdef hear-today
  :args (s/cat :forecast (s/nilable map?)
               :locale #{:en :fr :es}
               :unit #{:c :f})
  :ret string?)
