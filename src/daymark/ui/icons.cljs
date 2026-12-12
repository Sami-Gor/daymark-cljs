(ns daymark.ui.icons)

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
