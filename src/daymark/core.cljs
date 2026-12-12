(ns daymark.core
  (:require [daymark.ui.events]
            [daymark.ui.subs]
            [daymark.ui.views :as views]
            [re-frame.core :as rf]
            [reagent.dom.client :as rdom]))

(defonce root (atom nil))

(defn register-sw!
  "Offline shell only. The worker refuses to cache Open-Meteo responses."
  []
  (when (and (exists? js/navigator) (.-serviceWorker js/navigator))
    (.register (.-serviceWorker js/navigator) "/sw.js")))

(defn mount! []
  (when-let [el (.getElementById js/document "app")]
    (let [mounted (or @root (reset! root (rdom/create-root el)))]
      (rdom/render mounted [views/root]))))

(defn ^:export init! []
  (rf/dispatch-sync [:boot])
  (when (exists? js/document)
    (set! (.-lang js/document.documentElement) (name @(rf/subscribe [:locale]))))
  (mount!)
  (register-sw!))
