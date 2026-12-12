(ns daymark.ui.views
  (:require [clojure.string :as str]
            [daymark.i18n.core :as i18n]
            [daymark.ui.events :as events]
            [daymark.ui.icons :as icons]
            [daymark.ui.components.voice-bar :as voice-bar]
            [daymark.version :as version]
            [daymark.weather.domain :as domain]
            [re-frame.core :as rf]))

(defn- text [locale k]
  (i18n/t locale k))

(defn- text-with [locale k params]
  (i18n/t locale k params))

(defn- place-title [place locale]
  (or (:title place)
      (when-let [k (:title-key place)] (text locale k))
      ""))

(defn- temp [value unit]
  (or (domain/display-temp value unit) "—"))

(defn- clock [iso locale]
  (or (i18n/format-time iso locale) "—"))

(defn- wordmark [heading?]
  [(if heading? :h1.wordmark :p.wordmark) "Daymark"])

(defn- topbar [locale unit heading?]
  [:header.topbar
   [:div.brand
    [icons/mark]
    [:div
     (wordmark heading?)
     [:p.tagline (text locale :app.tagline)]]]
   [:div.controls
    [:div.seg {:role "group" :aria-label (text locale :locale.label)}
     (for [choice [:en :fr :es]]
       [:button {:key (name choice)
                 :type "button"
                 :aria-pressed (= locale choice)
                 :on-click #(rf/dispatch [:locale/set choice])}
        (str/upper-case (name choice))])]
    [:div.seg {:role "group" :aria-label (text locale :unit.label)}
     (for [choice [:c :f]]
       [:button {:key (name choice)
                 :type "button"
                 :aria-pressed (= unit choice)
                 :on-click #(rf/dispatch [:unit/set choice])}
        (text locale (keyword (str "unit." (name choice))))])]]])

(defn- search-panel [locale search]
  [:div.search
   [:label {:for "place-search"} (text locale :search.label)]
   [:input {:id "place-search"
            :type "search"
            :autoComplete "off"
            :placeholder (text locale :search.placeholder)
            :value (:query search)
            :on-change #(rf/dispatch [:search/change (.. % -target -value)])}]
   (when (seq (:results search))
     [:ul.results
      (for [place (:results search)]
        [:li {:key (str (:name place) "-" (:latitude place) "-" (:longitude place))}
         [:button {:type "button"
                   :on-click #(rf/dispatch [:place/select place])}
          (:name place)
          (when (:country place)
            [:span.muted (str " · " (:country place))])]])])
   (when (and (>= (count (str/trim (or (:query search) ""))) 2)
              (empty? (:results search)))
     [:p.muted {:role "status"} (text locale :search.empty)])])

(defn- location-control [locale geo]
  [:<>
   [:button.btn.location {:type "button"
                          :on-click events/request-device-position!
                          :disabled (= geo :requesting)}
    (text locale :search.use-location)]
   (when (#{:requesting :denied :unavailable} geo)
     [:p.geo-status {:role "status"}
      (case geo
        :requesting (text locale :search.locating)
        :denied (text locale :search.denied)
        :unavailable (text locale :search.unavailable))])])

(defn- hero [locale unit forecast]
  (let [current (:current forecast)
        condition (or (domain/condition-key (:weather-code current)) :conditions.changeable)]
    [:section.hero-grid {:aria-labelledby "place-title"}
     [:div.hero-location
      [:h1.place-name {:id "place-title"} (place-title @(rf/subscribe [:place]) locale)]
      [:p.date-line (or (i18n/format-date (:time current) locale) (text locale :common.today))]]
     [:div.temp-block
      [:p.hero-temp
       [:span.temp-value (temp (:temperature current) unit)]
       [:sup.temp-unit (if (= unit :f) "F" "C")]]
      [:div.feels
       [:span (text locale :hero.feels-like-label)]
       [:strong (temp (:feels-like current) unit)]
       [:span.temperature-condition (text locale condition)]]]]))

(defn- day-cue-block [locale cue]
  (when cue
    [:div.day-cue {:role "img" :aria-label (text locale (:label-key cue))}
     (for [[index emoji] (map-indexed vector (:emojis cue))]
       ^{:key (str "cue-" index)}
       [:span.day-cue-emoji {:aria-hidden "true"} emoji])]))

(defn- trend-points
  "Plottable points, one per hour that actually has a finite temperature.

  Missing (nil/NaN) hours are skipped entirely: they get no point, so no dot
  and no value label, and the path simply bridges the gap. x keeps the full
  hour-window mapping; y uses the band 72..30 and the span of the finite
  values only. Returns [] when nothing is plottable."
  [hours lowest highest]
  (let [n (count hours)
        x (fn [index] (if (<= n 1) 50 (* 100 (/ index (dec n)))))
        span (when (and (domain/finite? lowest) (domain/finite? highest))
               (max 1 (- highest lowest)))]
    (if (and (domain/finite? lowest) (domain/finite? highest) span)
      (vec (keep-indexed (fn [index hour]
                           (let [value (:temperature hour)]
                             (when (domain/finite? value)
                               {:x (x index)
                                :y (- 72 (* 42 (/ (- value lowest) span)))
                                :temp value})))
                         hours))
      [])))

(defn- fmt-point [value]
  (.toFixed value 2))

(defn- trend-chart
  "The SVG path plus the dots and value labels. Renders nothing when no hour
  has a finite temperature (no empty <path>, no invented copy)."
  [locale unit hours lowest highest]
  (let [points (trend-points hours lowest highest)
        pair (fn [point] (str (fmt-point (:x point)) " " (fmt-point (:y point))))
        line (when (seq points)
               (apply str (map-indexed (fn [index point]
                                         (str (if (zero? index) "M" "L") (pair point) " "))
                                       points)))
        area (when (< 1 (count points))
               (str line
                    "L" (fmt-point (:x (last points))) " 100 "
                    "L" (fmt-point (:x (first points))) " 100 Z"))]
    (when (seq points)
      [:div.chart-wrap
       [:svg.chart {:view-box "0 0 100 100" :preserve-aspect-ratio "none"
                    :aria-hidden "true" :focusable "false"}
        [:defs
         [:linearGradient {:id "trend-area" :x1 "0" :y1 "0" :x2 "0" :y2 "1"}
          [:stop {:offset "0%" :stop-color "rgba(34,108,155,0.28)"}]
          [:stop {:offset "100%" :stop-color "rgba(34,108,155,0)"}]]]
        (when area [:path.trend-area {:d area}])
        [:path.trend-line {:d line :vector-effect "non-scaling-stroke" :fill "none"}]]
       (for [[index point] (map-indexed vector points)]
         ^{:key (str "dot-" index)}
         [:span.trend-dot {:style {:left (str (fmt-point (:x point)) "%")
                                   :top (str (fmt-point (:y point)) "%")}}])
       (for [[index point] (map-indexed vector points)]
         ^{:key (str "value-" index)}
         [:span.trend-value {:style {:left (str (fmt-point (:x point)) "%")
                                     :top (str (fmt-point (:y point)) "%")}}
          (temp (:temp point) unit)])])))

(defn- trend-labels [locale hours peak-index]
  [:ol.hour-labels
   (for [[index hour] (map-indexed vector hours)]
     ^{:key index}
     [:li {:class (when (= index peak-index) "peak")}
      [:span (clock (:time hour) locale)]])])

(defn- trend-card [locale unit trend]
  (let [hours (:hours trend)
        temps (filterv domain/finite? (map :temperature hours))
        lowest (when (seq temps) (apply min temps))
        highest (when (seq temps) (apply max temps))
        peak-index (:peak-index trend)
        chart (when (seq temps) (trend-chart locale unit hours lowest highest))]
    [:section.card.promo-card.promo-temperature.section-wide
     [:div.section-heading
      [:h2.section-title (text locale :trend.title)]
      [:span.section-meta (text locale :trend.meta)]]
     (when chart
       [:div.promo-panel
        chart
        (trend-labels locale hours peak-index)])]))

(defn- rain-card [locale rain]
  (let [hours (:hours rain)
        peak (:peak rain)
        peak-index (when (and (domain/finite? peak) (pos? peak))
                     (first (keep-indexed
                             (fn [index hour]
                               (when (= peak (:precipitation-probability hour)) index))
                             hours)))
        peak-hour (when peak-index (nth hours peak-index))]
    [:section.card.promo-card.promo-rain.section-wide
     [:div.section-heading
      [:h2.section-title (text locale :rain.title)]
      [:span.section-meta (text locale :rain.meta)]]
     [:div.promo-panel
      (if peak-hour
        [:div.rain-summary
         [:strong (str (js/Math.round peak) "%")]
         [:p (text-with locale :rain.peak-around
                        {:time (clock (:time peak-hour) locale)})]]
        [:p.rain-summary (text locale :rain.none)])
      [:ol.rain-row
       (for [[index hour] (map-indexed vector hours)]
         (let [pop (or (:precipitation-probability hour) 0)]
           [:li {:key index :class (when (= index peak-index) "is-peak")}
            [:span (clock (:time hour) locale)]
            [:svg.rain-meter {:view-box "0 0 100 14" :width "100%" :height "14"
                              :aria-hidden "true" :focusable "false"}
             [:rect.track {:x 1 :y 3 :width 98 :height 8 :rx 4}]
             [:rect.fill {:x 1 :y 3
                          :width (max 0 (min 98 (* 0.98 pop)))
                          :height 8 :rx 4}]]
            [:strong (str (if (domain/finite? (:precipitation-probability hour))
                            (js/Math.round (:precipitation-probability hour))
                            "—")
                          "%")]]))]]]))

(defn- outlook-card [locale unit days]
  [:section.card
   [:div.section-heading
    [:h2.section-title (text locale :outlook.title)]
    [:span.section-meta (text locale :outlook.meta)]]
   [:ol.days
    (for [day days]
      (let [condition (or (domain/condition-key (:weather-code day)) :conditions.changeable)]
        [:li.day {:key (:date day)}
         [:span.day-icon (icons/condition-icon condition)]
         [:span (text locale (or (:label-key day) :outlook.today))]
         [:span (text locale condition)]
         [:strong (str (temp (:temp-max day) unit) " / " (temp (:temp-min day) unit))]
         [:span.day-extra.muted
          [:span (text-with locale :outlook.precip
                            {:value (if (domain/finite? (:precipitation-probability day))
                                      (js/Math.round (:precipitation-probability day))
                                      "—")})]
          (when-let [gusts (domain/display-wind (:wind-gusts day) unit)]
            [:span (text-with locale :outlook.gusts {:value gusts})])]]))]])

(defn- label-tail [k]
  (when (keyword? k)
    (last (str/split (name k) #"\."))))

(defn- uv-pos [value]
  (when (domain/finite? value)
    (max 0 (min 100 (* 100 (/ value 12))))))

(def ^:private aqi-edges [0 50 100 150 200 300 500])

(defn- aqi-pos [value]
  (when (domain/finite? value)
    (let [v (max 0 (min 500 value))
          idx (or (first (keep-indexed
                          (fn [index edge]
                            (when (and (< index 6)
                                       (>= v edge)
                                       (<= v (nth aqi-edges (inc index))))
                              index))
                          aqi-edges))
                  5)
          start (nth aqi-edges idx)
          end (nth aqi-edges (inc idx))
          frac (/ (- v start) (max 1 (- end start)))]
      (* 100 (/ (+ idx frac) 6)))))

(defn- band-scale [bands pos class-prefix]
  (let [count-bands (count bands)
        gap 1.4
        width (/ (- 100 (* (dec count-bands) gap)) count-bands)]
    [:svg.scale {:view-box "0 0 100 22" :aria-hidden "true" :focusable "false"}
     (for [[index band] (map-indexed vector bands)]
       ^{:key (name band)}
       [:rect {:x (* index (+ width gap))
               :y 12
               :width width
               :height 6
               :rx 3
               :class (str class-prefix (name band))}])
     (when (number? pos)
       [:circle.scale-marker {:cx pos :cy 5 :r 3}])]))

(defn- uv-card [locale uv]
  [:section.card.section-wide
   [:div.section-heading
    [:h2.section-title (text locale :uv.title)]
    [:span.section-meta (text locale :uv.meta)]]
   [:p.uv-now
    [:span.muted (text locale :uv.now)]
    [:strong (if (domain/finite? (:current uv))
               (str (if (integer? (:current uv)) (:current uv) (.toFixed (:current uv) 1)))
               "—")]
    [:span {:class (str "badge uv-" (name (or (:level uv) :unavailable)))}
     (text locale (:label-key uv))]]
   (band-scale [:low :moderate :high :very-high :extreme] (uv-pos (:current uv)) "uv-")
   [:p (text locale (:guide-key uv))]
   [:h3 (text locale :uv.hours)]
   [:ol.hour-labels
    (for [[index hour] (map-indexed vector (:hours uv))]
      [:li {:key index}
       [:span (clock (:time hour) locale)]
       [:strong (if (domain/finite? (:uv-index hour))
                  (str (js/Math.round (:uv-index hour)))
                  "—")]])]
   [:h3 (text locale :uv.days)]
   [:ol.days
    (for [day (:days uv)]
      [:li.day {:key (:date day)}
       [:span (if (:label-key day) (text locale (:label-key day)) (:date day))]
       [:strong (if (domain/finite? (:uv-max day)) (str (js/Math.round (:uv-max day))) "—")]])]
   [:h3 (text locale :uv.protection)]
   [:p {:class (when (= :window (:status (:protection uv))) "uv-window")}
    (case (:status (:protection uv))
      :window (text-with locale :uv.window {:start (clock (:start (:protection uv)) locale)
                                            :end (clock (:end (:protection uv)) locale)})
      :none (text locale :uv.protection-none)
      (text locale :uv.protection-unavailable))]])

(defn- sun-dot [progress]
  (let [angle (* js/Math.PI (- 1 progress))
        x (+ 100 (* 80 (js/Math.cos angle)))
        y (- 96 (* 80 (js/Math.sin angle)))]
    {:cx x :cy y}))

(defn- daylight-label [minutes locale]
  (let [hours (quot minutes 60)
        mins (mod minutes 60)]
    (text-with locale :sun.daylight-value
               {:hours hours
                :minutes (if (< mins 10) (str "0" mins) mins)})))

(defn- sun-card [locale sun]
  [:section.card.promo-card.promo-sun
   [:div.section-heading
    [:h2.section-title (text locale :sun.title)]
    [:span.section-meta (text locale :sun.meta)]]
   [:div.promo-panel
    (if (:unavailable sun)
      [:p (text locale :sun.unavailable)]
      (let [dot (sun-dot (:progress sun))]
        [:div
         [:svg.sun-arc {:view-box "0 0 200 110" :aria-hidden "true" :focusable "false"}
          [:line.horizon {:x1 "16" :y1 "96" :x2 "184" :y2 "96"}]
          [:path.arc {:d "M16 96 A84 84 0 0 1 184 96" :fill "none"}]
          [:circle.sun-dot (assoc dot :r 6)]]
         [:dl.sun-facts
          [:div [:dt (text locale :sun.sunrise)] [:dd (clock (:sunrise sun) locale)]]
          [:div [:dt (text locale :sun.solar-noon)]
           [:dd (clock (str "2000-01-01T"
                            (let [total (:solar-noon-minutes sun)
                                  hour (quot total 60)
                                  minute (mod total 60)]
                              (str (if (< hour 10) (str "0" hour) hour)
                                   ":"
                                   (if (< minute 10) (str "0" minute) minute))))
                       locale)]]
          [:div [:dt (text locale :sun.sunset)] [:dd (clock (:sunset sun) locale)]]
          [:div [:dt (text locale :sun.daylight)] [:dd (daylight-label (:daylight-minutes sun) locale)]]]]))]])

(defn- pollutant [locale label-key value]
  [:div
   [:dt.kicker (text locale label-key)]
   [:dd (if (domain/finite? value)
          (str (if (< value 10) (.toFixed value 1) (js/Math.round value)) " " (text locale :air.unit))
          "—")]])

(defn- air-card [locale air]
  [:section.card.promo-card.promo-air
   [:div.section-heading
    [:h2.section-title (text locale :air.title)]
    [:span.section-meta (text locale :air.meta)]]
   [:div.promo-panel
    (if (:unavailable air)
      [:p (text locale :air.unavailable)]
      [:div
       [:p.uv-now
        [:strong (if (domain/finite? (:us-aqi (:reading air)))
                    (str (js/Math.round (:us-aqi (:reading air))))
                    "—")]
        [:span {:class (str "badge aq-" (or (label-tail (:label-key air)) "unavailable"))}
         (text locale (:label-key air))]]
       (band-scale [:good :moderate :sensitive :unhealthy :very-unhealthy :hazardous]
                   (aqi-pos (:us-aqi (:reading air)))
                   "aq-")
       [:p (text locale (:context-key air))]
       [:dl.pollutants
        (pollutant locale :air.pm25 (:pm25 (:reading air)))
        (pollutant locale :air.pm10 (:pm10 (:reading air)))
        (pollutant locale :air.ozone (:ozone (:reading air)))
        (pollutant locale :air.no2 (:nitrogen-dioxide (:reading air)))]])]])

(defn- regional-card [locale unit regional]
  (when regional
    [:section.card
     [:div.section-heading
      [:h2.section-title (text locale :regional.title)]]
     [:p.kicker (text locale (:label-key regional))]
     [:p.regional-temp (:shown regional)]
     [:p (case (:relation regional)
           :warmer (text-with locale :regional.warmer {:delta (domain/display-delta (:delta regional) unit)})
           :cooler (text-with locale :regional.cooler {:delta (domain/display-delta (:delta regional) unit)})
           (text locale :regional.same))]]))

(defn- dew-card [locale unit dew]
  [:section.card
   [:div.section-heading
    [:h2.section-title (text locale :dew.title)]
    [:span.section-meta (text locale :dew.meta)]]
   (if (= (:label-key dew) :dew.unavailable)
     [:p (text locale :dew.unavailable)]
     [:div
      [:p.hero-meta
       [:span.dew-temp (temp (:dew-point dew) unit)]
       " · "
       [:span {:class (str "badge dew-" (or (label-tail (:label-key dew)) "unavailable"))}
        (text locale (:label-key dew))]]
      [:p (text-with locale :dew.humidity
                     {:value (if (domain/finite? (:humidity dew))
                               (js/Math.round (:humidity dew))
                               "—")})]])])

(defn- risks-card [locale risks]
  [:section.card
   [:div.section-heading
    [:h2.section-title (text locale :risks.title)]]
   [:p.disclaimer (text locale :risks.disclaimer)]
   (if (empty? risks)
     [:p (text locale :risks.none)]
     [:ul.risks
      (for [risk risks]
        [:li {:key (str (:hazard risk) "-" (name (:severity risk)))
              :class (str "risk risk-" (name (:severity risk)))}
         [:p
          [:strong (text locale (:title-key risk))]
          " · "
          [:span {:class (str "badge risk-" (name (:severity risk)))}
           (text locale (keyword (str "risks.severity." (name (:severity risk)))))]]
         [:p (text-with locale (:summary-key risk)
                        (update (:params risk)
                                :start #(clock % locale)
                                :end #(clock % locale)))]
         [:p.muted (text locale (:disclaimer-key risk))]])])])

(defn root []
  (let [locale @(rf/subscribe [:locale])
        unit @(rf/subscribe [:unit])
        status @(rf/subscribe [:status])
        error @(rf/subscribe [:error])
        forecast @(rf/subscribe [:forecast])
        cue @(rf/subscribe [:day-cue])]
    [:<>
     [:a.skip {:href "#forecast"} (text locale :nav.skip)]
     (topbar locale unit (nil? forecast))
     [:main#forecast.page {:tab-index "-1"}
      [:div.today-hero
       (when forecast
         [:<>
          (hero locale unit forecast)
          (day-cue-block locale cue)
          [:div.day-cue-action
           [voice-bar/voice-band]]])
       [:div.hero-actions
        (search-panel locale @(rf/subscribe [:search]))
        (location-control locale @(rf/subscribe [:geo]))]]
      (when (= status :loading)
        [:p.status {:role "status" :aria-live "polite"} (text locale :status.loading)])
      (when error
        [:p.status.status-error {:role "alert"}
         (text locale (keyword (str "error." (name error))))])
      (when-not forecast
        [voice-bar/voice-band])
      (when forecast
        [:div.content-grid
         (trend-card locale unit @(rf/subscribe [:hour-trend]))
         (rain-card locale @(rf/subscribe [:rain]))
         (dew-card locale unit @(rf/subscribe [:dew]))
         (sun-card locale @(rf/subscribe [:sun]))
         (outlook-card locale unit @(rf/subscribe [:outlook]))
         (regional-card locale unit @(rf/subscribe [:regional]))
         (uv-card locale @(rf/subscribe [:uv]))
         (air-card locale @(rf/subscribe [:air]))
         (risks-card locale @(rf/subscribe [:risks]))])]
     [:footer.site-footer
      [:p.version (text-with locale :footer.version {:version version/version})]
      [:nav.footer-links
       [:a {:href "https://open-meteo.com/"
            :target "_blank"
            :rel "noopener noreferrer"}
        (text locale :footer.open-meteo)]
       [:a {:href (str "/privacy/" (name locale) ".html")}
        (text locale :privacy.link)]
       [:a.support {:href "https://ko-fi.com/skylinelab"
                    :target "_blank"
                    :rel "noopener noreferrer"}
        [icons/cup]
        (text locale :footer.support)]]]]))
