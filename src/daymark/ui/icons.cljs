(ns daymark.ui.icons)

(defn- icon [class body]
  [:svg {:class (str "icon " class)
         :view-box "0 0 24 24"
         :width "1.25em"
         :height "1.25em"
         :fill "none"
         :stroke "currentColor"
         :stroke-width "1.75"
         :stroke-linecap "round"
         :stroke-linejoin "round"
         :aria-hidden "true"
         :focusable "false"}
   body])

(defn sun [tone]
  (icon (str "icon-sun " tone)
        [:g
         [:circle {:cx "12" :cy "12" :r "3.25"}]
         [:path {:d "M12 3.5v2.2M12 18.3v2.2M3.5 12h2.2M18.3 12h2.2"}]]))

(defn cloud [tone]
  (icon (str "icon-cloud " tone)
        [:path {:d "M7 17h9.5a3 3 0 0 0 .3-6 4.2 4.2 0 0 0-8.1-.4A2.8 2.8 0 0 0 7 17z"}]))

(defn sun-cloud [tone]
  (icon (str "icon-sun-cloud " tone)
        [:g
         [:circle {:cx "16.5" :cy "7" :r "2"}]
         [:path {:d "M16.5 3.4v1.2M19.2 4.5l-.8.8"}]
         [:path {:d "M6.5 18h9.2a2.7 2.7 0 0 0 .3-5.4 3.8 3.8 0 0 0-7.3-.4A2.5 2.5 0 0 0 6.5 18z"}]]))

(defn fog [tone]
  (icon (str "icon-fog " tone)
        [:g
         [:path {:d "M7 13.5h9.5a3 3 0 0 0 .3-6 4.2 4.2 0 0 0-8.1-.4A2.8 2.8 0 0 0 7 13.5z"}]
         [:path {:d "M7 16.8h10M8.5 19.4h7"}]]))

(defn drizzle [tone]
  (icon (str "icon-drizzle " tone)
        [:g
         [:path {:d "M7 14.5h9.5a3 3 0 0 0 .3-6 4.2 4.2 0 0 0-8.1-.4A2.8 2.8 0 0 0 7 14.5z"}]
         [:path {:d "M9 17.2v1.6M13.5 17.2v1.6"}]]))

(defn rain [tone]
  (icon (str "icon-rain " tone)
        [:g
         [:path {:d "M7 14.5h9.5a3 3 0 0 0 .3-6 4.2 4.2 0 0 0-8.1-.4A2.8 2.8 0 0 0 7 14.5z"}]
         [:path {:d "M8.5 17.2v2.3M12 17.2v2.3M15.5 17.2v2.3"}]]))

(defn showers [tone]
  (icon (str "icon-showers " tone)
        [:g
         [:path {:d "M7 13.2h9.5a3 3 0 0 0 .3-6 4.2 4.2 0 0 0-8.1-.4A2.8 2.8 0 0 0 7 13.2z"}]
         [:path {:d "M8.5 16v3.2M12 16v3.2M15.5 16v3.2"}]]))

(defn snow [tone]
  (icon (str "icon-snow " tone)
        [:g
         [:path {:d "M7 14h9.5a3 3 0 0 0 .3-6 4.2 4.2 0 0 0-8.1-.4A2.8 2.8 0 0 0 7 14z"}]
         [:circle {:cx "9" :cy "17.4" :r "0.9" :fill "currentColor" :stroke "none"}]
         [:circle {:cx "12" :cy "18.6" :r "0.9" :fill "currentColor" :stroke "none"}]
         [:circle {:cx "15" :cy "17.4" :r "0.9" :fill "currentColor" :stroke "none"}]]))

(defn thunder [tone]
  (icon (str "icon-thunder " tone)
        [:g
         [:path {:d "M7 13h9.5a3 3 0 0 0 .3-6 4.2 4.2 0 0 0-8.1-.4A2.8 2.8 0 0 0 7 13z"}]
         [:path {:d "M11.2 13.2 9.4 17.2h2.2l-1.2 3.6 4.4-5.2h-2.3l1.2-2.4z"}]]))

(defn condition-icon [k]
  (case k
    :conditions.clear (sun "tone-sun")
    :conditions.mostly-clear (sun-cloud "tone-sun")
    :conditions.overcast (cloud "tone-muted")
    :conditions.misty (fog "tone-muted")
    :conditions.changeable (sun-cloud "tone-muted")
    :conditions.drizzle (drizzle "tone-rain")
    :conditions.rain (rain "tone-rain")
    :conditions.showers (showers "tone-rain")
    (:conditions.snow :conditions.snow-showers) (snow "tone-snow")
    :conditions.thunder (thunder "tone-storm")
    (sun-cloud "tone-muted")))

;; Filled droplet, the original's lucide `Droplet` at size 20 with strokeWidth 0.
(defn droplet [class]
  [:svg {:class (str "icon " class)
         :view-box "0 0 24 24"
         :width "20"
         :height "20"
         :fill "currentColor"
         :stroke "none"
         :aria-hidden "true"
         :focusable "false"}
   [:path {:d "M12 22a7 7 0 0 0 7-7c0-2-1-3.9-3-5.5s-3.5-4-4-6.5c-.5 2.5-2 4.9-4 6.5C6 11.1 5 13 5 15a7 7 0 0 0 7 7z"}]])


;; lucide `Droplets`, `Thermometer`, `ArrowUp` / `ArrowDown` (stroke icons) for
;; the useful-bits and regional-comparison rows.
(defn droplets []
  (icon "icon-droplets"
        [:g
         [:path {:d "M7 16.3a5 5 0 0 0 5 4.7 5 5 0 0 0 5-4.7c0-1.5-.7-2.9-2.1-4.1S11.4 8.4 12 6c.6 2.4-1.5 4-2.9 5.2S7 14.8 7 16.3z"}]
         [:path {:d "M4.5 9.6a3 3 0 0 0 3 2.9 3 3 0 0 0 3-2.9c0-.9-.4-1.7-1.3-2.4S6.7 5 7 3.5c.3 1.5-.9 2.4-1.7 3.1S4.5 8.7 4.5 9.6z"}]]))

(defn thermometer []
  (icon "icon-thermometer"
        [:g
         [:path {:d "M14 14.76V5a2 2 0 0 0-4 0v9.76a4 4 0 1 0 4 0z"}]]))

(defn arrow-up []
  (icon "icon-arrow-up" [:path {:d "M12 19V5M5 12l7-7 7 7"}]))

(defn arrow-down []
  (icon "icon-arrow-down" [:path {:d "M12 5v14M19 12l-7 7-7-7"}]))

(defn search []
  (icon "icon-search"
        [:g
         [:circle {:cx "11" :cy "11" :r "7"}]
         [:path {:d "m20.5 20.5-4.2-4.2"}]]))

;; lucide `LocateFixed`
(defn locate-fixed []
  (icon "icon-locate"
        [:g
         [:path {:d "M2 12h3M19 12h3M12 2v3M12 19v3"}]
         [:circle {:cx "12" :cy "12" :r "7"}]
         [:circle {:cx "12" :cy "12" :r "3"}]]))

(defn cup []
  (icon "icon-cup"
        [:g
         [:path {:d "M7 8h8.5v6.2a3.2 3.2 0 0 1-3.2 3.2H10.2A3.2 3.2 0 0 1 7 14.2V8z"}]
         [:path {:d "M15.5 9.2h1.4a2 2 0 0 1 0 4H15.5"}]
         [:path {:d "M8.5 20.5h7"}]]))

(defn mark []
  [:svg.mark {:view-box "0 0 32 32" :width "32" :height "32"
              :aria-hidden "true" :focusable "false"}
   [:g {:fill "none" :stroke "currentColor" :stroke-width "1.75"
        :stroke-linecap "round" :stroke-linejoin "round"}
    [:circle {:cx "16" :cy "11.5" :r "4"}]
    [:path {:d "M16 3.5v2.25"}]
    [:path {:d "M8.9 6.2 10.5 7.75"}]
    [:path {:d "M23.1 6.2 21.5 7.75"}]
    [:path {:d "M16 15.5V22"}]
    [:path {:d "M6 23.5h20"}]]])
