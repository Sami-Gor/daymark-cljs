(ns daymark.core
  (:require [reagent.dom.client :as rdom]))

(defonce root (atom nil))

(defn root-view []
  [:main {:style {:font-family "system-ui, sans-serif"
                  :max-width "42rem"
                  :margin "3rem auto"
                  :padding "0 1.25rem"}}
   [:h1 "Daymark"]
   [:p "Phase 0 foundation initialized. Privacy invariants active."]])

(defn mount! []
  (when-let [el (.getElementById js/document "app")]
    (let [r (or @root (reset! root (rdom/create-root el)))]
      (rdom/render r [root-view]))))

(defn ^:export init! []
  (mount!))
