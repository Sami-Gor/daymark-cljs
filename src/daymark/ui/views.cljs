(ns daymark.ui.views
  (:require [clojure.string :as str]
            [daymark.i18n.core :as i18n]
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

(defn- hour-label [iso locale]
  (or (i18n/format-hour iso locale) "—"))

(defn- brand-name [heading?]
  (if heading?
    [:h1.brand-name "daymark"]
    [:p.brand-name "daymark"]))

(defn- topbar [locale unit heading?]
  [:header.topbar
   [:div.brand
    [:div.brand-mark
     [:img {:src "/daymark-logo.png" :alt "" :width "38" :height "38"}]]
    [:div
     (brand-name heading?)
     [:p.brand-note (text locale :brand.note)]]]
   [:div.top-actions
    [:label.locale-select-wrap
     [:span.sr-only (text locale :topbar.language)]
     [:select.locale-select
      {:value (name locale)
       :aria-label (text locale :topbar.language)
       :on-change #(rf/dispatch [:locale/set (keyword (.. % -target -value))])}
      (for [choice [:en :fr :es]]
        ^{:key (name choice)}
        [:option {:value (name choice)}
         (text locale (get {:en :topbar.english
                            :fr :topbar.french
                            :es :topbar.spanish} choice))])]]
    [:div.unit-switch
     [:button.unit-button
      {:type "button"
       :class (when (= unit :c) "active")
       :aria-label (text locale :topbar.unitCelsius)
       :aria-pressed (= unit :c)
       :on-click #(rf/dispatch [:unit/set :c])}
      "°C"]
     [:button.unit-button
      {:type "button"
       :class (when (= unit :f) "active")
       :aria-label (text locale :topbar.unitFahrenheit)
       :aria-pressed (= unit :f)
       :on-click #(rf/dispatch [:unit/set :f])}
      "°F"]]
    [:button.icon-button
     {:type "button"
      :aria-label (text locale :topbar.useLocation)
      :title (text locale :topbar.useLocation)
      :on-click #(rf/dispatch [:geo/request])}
     [icons/locate-fixed]]]])

(defn- search-panel [locale search]
  [:div.search.location-search
   [:label.sr-only {:for "place-search"} (text locale :search.label)]
   [:div.location-search-field
    [icons/search]
    [:input {:id "place-search"
            :type "search"
            :autoComplete "off"
            :placeholder (text locale :search.placeholder)
            :value (:query search)
            :on-change #(rf/dispatch [:search/change (.. % -target -value)])}]]
   (when (seq (:results search))
     [:ul.results
      (for [place (:results search)]
        [:li {:key (str (:name place) "-" (:latitude place) "-" (:longitude place))}
         [:button {:type "button"
                   :on-click #(rf/dispatch [:place/select place])}
          (:name place)
          (when (:country place)
            [:span.muted (str " · " (:country place))])]])])
   (when (:error search)
     [:p.muted.search-error {:role "alert"}
      (text locale (keyword (str "error." (name (:error search)))))])
   (when (and (not (:error search))
              (>= (count (str/trim (or (:query search) ""))) 2)
              (empty? (:results search)))
     [:p.muted {:role "status"} (text locale :search.empty)])])

(defn- location-control [locale geo]
  [:<>
   [:button.local-button {:type "button"
                          :on-click #(rf/dispatch [:geo/request])
                          :disabled (= geo :requesting)}
    [icons/locate-fixed]
    (text locale :search.use-location)]
   (when (#{:requesting :denied :unavailable :timeout} geo)
     [:p.geo-status {:role "status"}
      (case geo
        :requesting (text locale :search.locating)
        :denied (text locale :search.denied)
        :timeout (text locale :error.timeout)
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
       [:span.hero-temp-value (temp (:temperature current) unit)]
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

(defn- rain-intensity [value]
  (cond
    (<= value 10) "rain-i1"
    (<= value 25) "rain-i2"
    (<= value 50) "rain-i3"
    (<= value 75) "rain-i4"
    :else "rain-i5"))

(defn- rain-card [locale rain]
  (let [hours (:hours rain)
        values (mapv #(let [v (:precipitation-probability %)]
                        (if (domain/finite? v) (max 0 (min 100 v)) 0))
                     hours)
        peak-value (if (seq values) (apply max values) 0)
        peak-index (first (keep-indexed (fn [index v] (when (= v peak-value) index)) values))
        label (fn [index]
                (if (zero? index)
                  (text locale :common.now)
                  (hour-label (:time (nth hours index)) locale)))]
    [:section.card.promo-card.promo-rain.section-wide
     [:div.section-heading
      [:h2.section-title (text locale :rain.title)]
      [:span.section-meta (text locale :rain.meta)]]
     [:div.promo-panel
      (if (empty? hours)
        [:p (text locale :rain.none)]
        [:<>
         [:div.rain-summary
          [:strong.rain-peak (str (js/Math.round peak-value) "%")]
          [:p.rain-peak-note
           (if (pos? peak-value)
             (text-with locale :rain.peak-around {:time (label peak-index)})
             (text locale :rain.none))]]
         [:ol.rain-timeline
          {:aria-label (text-with locale :rain.peak-around {:time (label peak-index)})}
          (for [[index hour] (map-indexed vector hours)]
            (let [value (nth values index)]
              [:li.rain-point
               {:key (str (:time hour) "-" index)
                :class (str (rain-intensity value) (when (= index peak-index) " rain-point-peak"))
                :aria-label (str (label index) ", " (js/Math.round value) "%")}
               [:span.rain-drop-wrap [icons/droplet "rain-drop"]]
               [:span.rain-point-value (str (js/Math.round value) "%")]
               [:span.rain-point-time (label index)]]))]
         [:p.rain-footer (text locale :rain.caption)]])]]))

(defn- label-tail [k]
  (when (keyword? k)
    (last (str/split (name k) #"\."))))

(def ^:private aqi-edges [0 50 100 150 200 300 500])

(defn- hour-of [time]
  (when (and (string? time) (>= (count time) 13))
    (let [hour (js/parseInt (subs time 11 13) 10)]
      (when-not (js/isNaN hour) hour))))

(defn- uv-strip [locale uv]
  (let [hours (:strip uv)
        values (map :uv-index hours)
        finite (filter domain/finite? values)
        peak (max 0.1 (if (seq finite) (apply max finite) 0.1))]
    (when (< 1 (count hours))
      [:ul.uv-timeline {:aria-hidden "true"}
     (for [[index hour] (map-indexed vector hours)]
       (let [value (:uv-index hour)
             level (if (domain/finite? value) (:level (domain/uv-tier value)) :unavailable)
             share (if (domain/finite? value) (/ (double value) peak) 0)
             h (hour-of (:time hour))]
         [:li.uv-timeline-col {:key (str (:time hour) "-" index)}
          [:span.uv-timeline-bar-wrap
           [:span.uv-timeline-bar
            {:class (str "uv-" (name level))
             :style {:height (str (js/Math.round (+ 12 (* 88 share))) "%")}}]]
          ;; The original labels only every third hour (index.css .uv-timeline-time),
          ;; which is what keeps the labels from colliding on narrow cards.
          [:span.uv-timeline-time (if (and h (zero? (mod h 3))) (clock (:time hour) locale) "")]]))])))

(defn- daylight-label [minutes locale]
  (let [hours (quot minutes 60)
        mins (mod minutes 60)]
    (text-with locale :sun.daylight-value
               {:hours hours
                :minutes mins})))

(defn- minutes->iso-time [minutes]
  (let [hour (quot minutes 60)
        minute (mod minutes 60)]
    (str "2000-01-01T"
         (if (< hour 10) (str "0" hour) hour)
         ":"
         (if (< minute 10) (str "0" minute) minute))))

;; Point on the original decorative arc (index.css: `M 2 92 C 26 10, 74 10, 98 92`),
;; evaluated as a cubic bezier so the sun sits on the path at any progress.
(defn- arc-point [progress]
  (let [t (max 0 (min 1 (double (or progress 0.5))))
        u (- 1 t)
        x (+ (* 2 u u u) (* 78 u u t) (* 222 u t t) (* 98 t t t))
        y (+ (* 92 u u u) (* 30 u u t) (* 30 u t t) (* 92 t t t))]
    {:left (str (.toFixed x 2) "%")
     :top (str (.toFixed y 2) "%")}))

(defn- sun-card [locale sun]
  [:section.card.promo-card.promo-sun.section-wide
   [:div.section-heading
    [:h2.section-title (text locale :sun.title)]
    [:span.section-meta (text locale :sun.meta)]]
   [:div.promo-panel.sun-panel-art
    (if (:unavailable sun)
      [:p (text locale :sun.unavailable)]
      [:<>
       [:div.sun-panel-head
        [:div.sun-now
         [:span.sun-now-value (text locale :sun.solar-noon)]
         [:strong.sun-noon (clock (minutes->iso-time (:solar-noon-minutes sun)) locale)]]
        [:div.sun-total
         [:strong (daylight-label (:daylight-minutes sun) locale)]
         [:span (text locale :sun.daylight)]]]
       [:div.sun-arc
        [:svg.sun-arc-svg
         {:view-box "0 0 100 100"
          :preserve-aspect-ratio "none"
          :aria-hidden "true"
          :focusable "false"}
         [:path.sun-arc-path
          {:d "M 2 92 C 26 10, 74 10, 98 92"
           :vector-effect "non-scaling-stroke"
           :fill "none"}]
         [:path.sun-horizon
          {:d "M 0 92 H 100"
           :vector-effect "non-scaling-stroke"}]]
        [:span.sun-dot {:style (arc-point (:progress sun))}]
        [:span.sun-noon-tick]]
       [:div.sun-times
        [:div.sun-item
         [:span.sun-label (text locale :sun.sunrise)]
         [:span.sun-value (clock (:sunrise sun) locale)]]
        [:div.sun-item.sun-item-end
         [:span.sun-label (text locale :sun.sunset)]
         [:span.sun-value (clock (:sunset sun) locale)]]]])]])

;; ------------------------------------------------------------ useful bits
;; The original WeatherDetails: humidity, dew point and a vertical comfort
;; scale whose marker sits at the real dew point (thresholds in Celsius).

(def ^:private dew-bands
  [{:key :dew.dry :from 0 :to 5}
   {:key :dew.comfortable :from 5 :to 13}
   {:key :dew.slightly-humid :from 13 :to 16}
   {:key :dew.humid :from 16 :to 19}
   {:key :dew.very-humid :from 19 :to 21}
   {:key :dew.muggy :from 21 :to 26}])

(def ^:private dew-max 26)

(defn- pct [value total]
  (js/Math.min 100 (js/Math.max 0 (* 100 (/ (max 0 (min total value)) total)))))

(defn- useful-bits-card [locale unit dew]
  (let [value (:dew-point dew)
        humidity (:humidity dew)
        band (:label-key dew)
        marker (when (domain/finite? value) (.toFixed (pct value dew-max) 2))]
    [:section.details-wide
     [:div.section-heading
      [:h2.section-title (text locale :details.title)]
      [:span.section-meta (text locale :details.meta)]]
     [:div.panel.details-panel
      [:div.detail-grid
       [:div.detail
        [:div.detail-icon [icons/droplets]]
        [:div.detail-label (text locale :details.humidity)]
        [:div.detail-value (if (domain/finite? humidity)
                             (str (js/Math.round humidity) "%")
                             "—")]
        [:div.detail-sub (text locale :details.humiditySub)]]
       [:div.detail.detail-dew
        [:div.dew-main
         [:div.detail-icon [icons/thermometer]]
         [:div.detail-label (text locale :details.dewPoint)]
         [:div.detail-value (temp value unit)]
         [:div.detail-sub
          [:span {:class (str "dew-pill " (name band))} (text locale band)]]
         [:p.dew-explainer
          (text locale :details.dewFeel) " " (text locale :details.dewExplainer)]]
        [:div.dew-scale
         [:div.dew-scale-track
          (for [b dew-bands]
            ^{:key (name (:key b))}
            [:span.dew-scale-seg
             {:class (str "dew-band-" (name (:key b)))
              :style {:flex-grow (str (- (:to b) (:from b)))}}])
          (when marker
            [:span.dew-scale-marker {:style {:top (str marker "%")}}])]
         [:div.dew-scale-labels
          (for [b dew-bands]
            ^{:key (name (:key b))}
            [:span.dew-scale-label
             {:style {:top (str (.toFixed (pct (/ (+ (:from b) (:to b)) 2) dew-max) 2) "%")}}
             (text locale (:key b))])]]]]]]))

;; ------------------------------------------------------------- a look ahead

(defn- short-date [iso locale]
  (when (and (string? iso) (>= (count iso) 10))
    (let [date (js/Date. (str (subs iso 0 10) "T00:00:00Z"))]
      (.format (js/Intl.DateTimeFormat. (name locale)
                                        #js {:month "short" :day "numeric" :timeZone "UTC"})
               date))))

(declare temp-with-unit signed-delta)

(defn- look-ahead-card [locale unit days]
  (let [rows (for [day days]
               ^{:key (:date day)}
               [:div.day-row
                [:div.day-name
                 [:span (text locale (:label-key day))]
                 [:span.day-date (short-date (:date day) locale)]]
                [:span.day-icon
                 [icons/condition-icon (domain/condition-key (:weather-code day))]]
                [:div.temps
                 [:span.high (temp-with-unit (:temp-max day) unit)]
                 [:span.low (temp-with-unit (:temp-min day) unit)]]
                [:div.rain-chance
                 (str (js/Math.round (or (:precipitation-probability day) 0))
                      "% " (text locale :daily.rainSuffix))]])]
    [:section
     [:div.section-heading
      [:h2.section-title (text locale :daily.title)]
      [:span.section-meta (text locale :daily.meta)]]
     [:div.panel.forecast-panel
      (if (empty? days)
        [:p (text locale :daily.empty)]
        rows)]]))

;; ----------------------------------------------------- regional comparison

;; --------------------------------------------------------------------- UV

;; -------------------------------------------------------------------- air

(defn- temperature-card
  "The original Temperature section: five hourly points, the area under the
  line, a weather glyph per hour, the value above each dot and the hour below."
  [locale unit trend]
  (let [hours (:hours trend)
        n (count hours)
        temps (filterv domain/finite? (map :temperature hours))
        lowest (when (seq temps) (apply min temps))
        highest (when (seq temps) (apply max temps))
        points (trend-points hours lowest highest)
        pair (fn [point] (str (fmt-point (:x point)) " " (fmt-point (:y point))))
        line (when (seq points)
               (apply str (map-indexed (fn [index point]
                                         (str (if (zero? index) "M" "L") (pair point) " "))
                                       points)))
        area (when (< 1 (count points))
               (str line
                    "L" (fmt-point (:x (last points))) " 100 "
                    "L" (fmt-point (:x (first points))) " 100 Z"))
        x-of (fn [index] (if (<= n 1) 50 (* 100 (/ index (dec n)))))]
    [:section.card.promo-card.promo-temperature.section-wide
     [:div.section-heading
      [:h2.section-title (text locale :temperature.title)]
      [:span.section-meta (text locale :temperature.meta)]]
     [:div.promo-panel
      (if (seq points)
        [:<>
         [:div.temp-chart
          [:svg.temp-chart-svg
           {:view-box "0 0 100 100" :preserve-aspect-ratio "none"
            :aria-hidden "true" :focusable "false"}
           [:defs
            [:linearGradient {:id "temp-area" :x1 "0" :y1 "0" :x2 "0" :y2 "1"}
             [:stop {:offset "0%" :stop-color "rgba(34,108,155,0.28)"}]
             [:stop {:offset "100%" :stop-color "rgba(34,108,155,0)"}]]]
           (when area [:path.temp-area {:d area :fill "url(#temp-area)"}])
           [:path.temp-line {:d line :vector-effect "non-scaling-stroke" :fill "none"}]]
          (for [[index hour] (map-indexed vector hours)]
            (when (domain/finite? (:temperature hour))
              ^{:key (str "icon-" index)}
              [:span.temp-icon {:style {:left (str (fmt-point (x-of index)) "%")}}
               [icons/condition-icon (domain/condition-key (:weather-code hour))]]))
          (for [[index point] (map-indexed vector points)]
            ^{:key (str "dot-" index)}
            [:span.temp-dot
             {:style {:left (str (fmt-point (:x point)) "%")
                      :top (str (fmt-point (:y point)) "%")}}])
          (for [[index point] (map-indexed vector points)]
            ^{:key (str "value-" index)}
            [:span.temp-value
             {:style {:left (str (fmt-point (:x point)) "%")
                      :top (str (fmt-point (:y point)) "%")}}
             (temp (:temp point) unit)])]
         [:div.temp-times
          (for [[index hour] (map-indexed vector hours)]
            ^{:key (str "time-" index)}
            [:span.temp-time
             (if (zero? index) (text locale :common.now) (hour-label (:time hour) locale))])]]
        [:p (text locale :hourly.empty)])]]))

;; ----------------------------------------------------- regional comparison

(defn- temp-with-unit [value unit]
  (when (domain/finite? value)
    (str (domain/display-temp value unit) (if (= unit :f) "F" "C"))))

(defn- signed-delta [delta unit]
  (str (if (pos? delta) "+" "")
       (.toFixed (if (= unit :f) (* delta 1.8) delta) 1)
       (if (= unit :f) "°F" "°C")))

(defn- mm [value]
  (str (.toFixed value 1) " mm"))

(defn- signed-mm [value]
  (str (if (pos? value) "+" "") (.toFixed value 1) " mm"))

(defn- regional-card [locale unit regional]
  (when regional
    (let [primary (:primary regional)
          other (:temperature regional)
          delta (:delta regional)
          notable (and (domain/finite? delta)
                       (>= (js/Math.abs delta) (if (= unit :f) 1.8 1)))
          rain (:rainfall regional)
          rain-delta (:delta rain)
          rain-notable (and (domain/finite? rain-delta)
                            (>= (js/Math.abs rain-delta) 0.2))]
      [:section.micro-wide
       [:div.section-heading
        [:h2.section-title (text locale :micro.title)]
        [:span.section-meta (text locale :micro.meta)]]
       [:div.panel.micro-panel
        [:div.micro-intro
         [:p (text locale :micro.intro)]
         (when (:grid-distance regional)
           [:strong (text-with locale :micro.gridDistance
                               {:distance (:grid-distance regional)})])]
        [:div.micro-rows
         [:div.micro-row
          [:div.micro-metric
           [icons/thermometer]
           [:strong (text locale :micro.temperature)]]
          [:div.micro-value-group
           [:span [:small (text locale :micro.forecast)] [:b (temp-with-unit primary unit)]]
           [:span [:small (text locale :micro.model)] [:b (temp-with-unit other unit)]]]
          (when (domain/finite? delta)
            [:div {:class (str "micro-delta" (when notable " micro-delta-amber"))}
             [(if (pos? delta) icons/arrow-up icons/arrow-down)]
             [:span (signed-delta delta unit)]])]
         (when (and (domain/finite? (:primary rain)) (domain/finite? (:model rain)))
           [:div.micro-row
            [:div.micro-metric
             [icons/droplets]
             [:strong (text locale :micro.rainfall)]]
            [:div.micro-value-group
             [:span [:small (text locale :micro.forecast)] [:b (mm (:primary rain))]]
             [:span [:small (text locale :micro.model)] [:b (mm (:model rain))]]]
            (when (domain/finite? rain-delta)
              [:div {:class (str "micro-delta" (when rain-notable " micro-delta-amber"))}
               [(if (pos? rain-delta) icons/arrow-up icons/arrow-down)]
               [:span (signed-mm rain-delta)]])])]]])))

;; --------------------------------------------------------------------- UV

;; -------------------------------------------------------------------- air

;; ----------------------------------------------------- regional comparison

;; --------------------------------------------------------------------- UV

(defn- uv-value [value]
  (if (domain/finite? value)
    (str (if (integer? value) value (.toFixed value 1)))
    "—"))

(defn- uv-card [locale uv]
  (let [status (:status (:protection uv))]
    [:section.uv-wide
     [:div.section-heading
      [:h2.section-title (text locale :uv.title)]
      [:span.section-meta (text locale :uv.meta)]]
     [:div.panel.uv-panel
      [:div.uv-hero
       [:div.uv-now
        [:span.uv-kicker (text locale :uv.current)]
        [:div.uv-score-line
         [:strong {:class (str "uv-score " (name (or (:level uv) :unavailable)))}
          (uv-value (:current uv))]
         [:div {:class (str "uv-badge " (name (or (:level uv) :unavailable)))}
          (text locale (:label-key uv))]]
        [:p.uv-advice (text locale (:guide-key uv))]
        [:p {:class (str "uv-window-note" (when-not (= :window status) " uv-window-note-quiet"))}
         (case status
           :window (text-with locale :uv.window
                              {:start (clock (:start (:protection uv)) locale)
                               :end (clock (:end (:protection uv)) locale)})
           :none (text locale :uv.protection-none)
           (text locale :uv.protection-unavailable))]]
       [:div.uv-peak-inline
        [:span (text locale :uv.peak)]
        [:strong (uv-value (:peak uv))]
        (when (:peak-time uv)
          [:small (text-with locale :uv.around {:time (hour-label (:peak-time uv) locale)})])]]
      (uv-strip locale uv)
      [:div.uv-subheading [:span (text locale :uv.byHour)]]
      [:div.uv-hours
       (for [[index hour] (map-indexed vector (:hours uv))]
         ^{:key (str (:time hour) "-" index)}
         [:div.uv-hour
          [:span (hour-label (:time hour) locale)]
          [:strong (uv-value (:uv-index hour))]])]
      [:div.uv-days-wrap
       [:div.uv-subheading [:span (text locale :uv.outlook)]]
       [:div.uv-days
        (for [day (:days uv)]
          (let [tier (domain/uv-tier (:uv-max day))]
            ^{:key (:date day)}
            [:div.uv-day
             [:span.uv-day-name (text locale (:label-key day))]
             [:strong {:class (str "uv-day-score " (name (:level tier)))}
              (uv-value (:uv-max day))]
             [:span.uv-day-level (text locale (:label-key tier))]
             [:span.uv-day-bar
              [:i {:class (str "uv-" (name (:level tier)))
                   :style {:width (str (.toFixed (pct (:uv-max day) 11) 0) "%")}}]]]))]]]]))

;; -------------------------------------------------------------------- air

(defn- aqi-percent [value]
  (if (domain/finite? value) (.toFixed (js/Math.min 100 (js/Math.max 0 (* 100 (/ value 150)))) 2) "0"))

(defn- air-stat [locale label value sub]
  [:div.air-stat
   [:span.air-stat-label label]
   [:strong (if (domain/finite? value)
              [:<>
               (str (if (< value 10) (.toFixed value 1) (js/Math.round value)))
               [:em (text locale :air.unit)]]
              "—")]
   [:small (text locale sub)]])

(defn- air-card [locale air]
  [:section.card.promo-card.promo-air.section-wide
   [:div.section-heading
    [:h2.section-title (text locale :air.title)]
    [:span.section-meta (text locale :air.meta)]]
   [:div.promo-panel
    (if (:unavailable air)
      [:p (text locale :air.empty)]
      (let [reading (:reading air)
            band (label-tail (:label-key air))
            aqi (:us-aqi reading)]
        [:<>
         [:div.air-hero
          [:div.air-now
           [:span.air-kicker (text locale :air.kicker)]
           [:div.air-score-line
            [:strong {:class (str "air-score aqi-" band)}
             (if (domain/finite? aqi) (str (js/Math.round aqi)) "—")]
            [:div {:class (str "air-badge aq-" band)}
             (text locale (:label-key air))]]]
          [:p.air-context-line (text locale (:context-key air))]]
         [:div.air-scale-row
          [:div.air-scale
           [:div.air-scale-segment.air-scale-good]
           [:div.air-scale-segment.air-scale-moderate]
           [:div.air-scale-segment.air-scale-sensitive]
           [:div.air-marker.air-marker-current
            {:style {:left (str (aqi-percent aqi) "%")}} [:i {:class (str "aq-" band)}]]
           [:div.air-marker.air-marker-who {:style {:left "33.33%"}} [:i]]
           [:div.air-marker.air-marker-city {:style {:left "66.67%"}} [:i]]]
          [:div.air-scale-axis [:span "0"] [:span "150"]]]
         [:div.air-stats
          (air-stat locale "PM2.5" (:pm25 reading) :air.stat.pm25)
          (air-stat locale "PM10" (:pm10 reading) :air.stat.pm10)
          (air-stat locale "NO₂" (:nitrogen-dioxide reading) :air.stat.no2)
          (air-stat locale "O₃" (:ozone reading) :air.stat.o3)]]))]])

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
         (temperature-card locale unit @(rf/subscribe [:hour-trend]))
         (rain-card locale @(rf/subscribe [:rain]))
         (useful-bits-card locale unit @(rf/subscribe [:dew]))
         (sun-card locale @(rf/subscribe [:sun]))
         [:div.pair-card.section-wide
          (look-ahead-card locale unit @(rf/subscribe [:outlook]))
          (regional-card locale unit @(rf/subscribe [:regional]))]
         (uv-card locale @(rf/subscribe [:uv]))
         (air-card locale @(rf/subscribe [:air]))])]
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
