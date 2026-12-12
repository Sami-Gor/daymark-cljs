(ns daymark.core
  (:require [daymark.weather.schema :as weather]
            [reagent.core :as r]
            [reagent.dom.client :as rdom]))

(defonce root (atom nil))

(defonce weather-state (r/atom {:status :idle}))

(def sample-location
  "Fixed sample. Loaded only from the button, then rounded before Open-Meteo."
  {:label "London"
   :lat 51.5074
   :lon -0.1278})

(defn- show-temp [value]
  (str (js/Math.round value) "°"))

(defn- show-sample! []
  (reset! weather-state {:status :loading})
  (let [{:keys [lat lon]} sample-location]
    (-> (weather/fetch-weather lat lon)
        (.then (fn [result]
                 (reset! weather-state
                         (if (:error result)
                           {:status :error :message (:message result)}
                           {:status :ready :weather result}))))
        (.catch (fn [_]
                  (reset! weather-state
                          {:status :error
                           :message "We couldn't reach the weather service."}))))))

(defn root-view []
  (let [{:keys [status weather message]} @weather-state]
    [:main {:style {:font-family "system-ui, sans-serif"
                    :max-width "42rem"
                    :margin "3rem auto"
                    :padding "0 1.25rem"}}
     [:h1 "Daymark"]
     [:p "On-device grid rounding is active. Location is never requested automatically."]
     [:button {:type "button"
               :on-click show-sample!
               :disabled (= status :loading)
               :style {:font "inherit"
                       :padding "0.55rem 0.9rem"
                       :border "1px solid #1c1917"
                       :background "#faf8f5"
                       :cursor "pointer"}}
      (if (= status :loading) "Loading sample…" "Show London sample")]
     (case status
       :ready [:p {:style {:margin-top "1.25rem"}}
               [:strong (show-temp (:temperature weather))]
               " · "
               (:condition weather)]
       :error [:p {:style {:margin-top "1.25rem"}} message]
       nil)]))

(defn mount! []
  (when-let [el (.getElementById js/document "app")]
    (let [r (or @root (reset! root (rdom/create-root el)))]
      (rdom/render r [root-view]))))

(defn ^:export init! []
  (mount!))
