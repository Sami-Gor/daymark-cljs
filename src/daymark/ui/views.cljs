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

(defn- bar-height [value lowest highest]
  (let [span (max 1 (- highest lowest))
        ratio (/ (- (or value lowest) lowest) span)]
    (max 8 (js/Math.round (* 64 (+ 0.15 (* 0.85 ratio)))))))

(defn- wordmark [heading?]
  [(if heading? :h1.wordmark :p.wordmark) "Daymark"])

(defn- masthead [locale unit heading?]
  [:header.masthead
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

(defn- search-panel [locale search geo]
  [:section.search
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
     [:p.muted {:role "status"} (text locale :search.empty)])
   [:button.ghost {:type "button"
                   :on-click events/request-device-position!
                   :disabled (= geo :requesting)}
    (text locale :search.use-location)]
   (when (#{:requesting :denied :unavailable} geo)
     [:p.geo-status {:role "status"}
      (case geo
        :requesting (text locale :search.locating)
        :denied (text locale :search.denied)
        :unavailable (text locale :search.unavailable))])])

(defn- hero [locale unit forecast cue]
  (let [current (:current forecast)
        condition (or (domain/condition-key (:weather-code current)) :conditions.changeable)]
    [:section.hero
     [:h1.place-name (place-title @(rf/subscribe [:place]) locale)]
     [:p.hero-temp
      [:span.temp-value (temp (:temperature current) unit)]
      [:sup.temp-unit (if (= unit :f) "F" "C")]]
     [:p.hero-meta.condition-row
      (icons/condition-icon condition)
      [:span
       (text locale condition)
       " · "
       (text-with locale :hero.feels-like {:value (temp (:feels-like current) unit)})]]
     (when cue
       [:p.cue
        [:span.cue-icons (icons/cue-icons cue)]
        [:span (text locale (:label-key cue))]])]))

(defn- trend-bars [hours lowest highest peak-index]
  [:svg.chart {:view-box "0 0 250 90" :role "img"}
   (for [[index hour] (map-indexed vector hours)]
     (let [height (if (and lowest highest)
                    (bar-height (:temperature hour) lowest highest)
                    8)]
       ^{:key index}
       [:rect {:x (+ 8 (* index 48))
               :y (- 78 height)
               :width 28
               :height height
               :rx 6
               :class (if (= index peak-index) "bar peak" "bar")}]))])

(defn- trend-labels [locale unit hours peak-index]
  [:ol.hour-labels
   (for [[index hour] (map-indexed vector hours)]
     ^{:key index}
     [:li {:class (when (= index peak-index) "peak")}
      [:span (clock (:time hour) locale)]
      [:strong (temp (:temperature hour) unit)]
      (when (= index peak-index)
        [:em (text locale :trend.peak)])])])

(defn- trend-card [locale unit trend]
  (let [hours (:hours trend)
        temps (keep :temperature hours)
        lowest (when (seq temps) (apply min temps))
        highest (when (seq temps) (apply max temps))]
    [:section.card
     [:h2 (text locale :trend.title)]
     (when (seq hours)
       [:div
        (trend-bars hours lowest highest (:peak-index trend))
        (trend-labels locale unit hours (:peak-index trend))])]))

(defn- rain-card [locale rain]
  [:section.card
   [:h2 (text locale :rain.title)]
   [:ol.rain-row
    (for [[index hour] (map-indexed vector (:hours rain))]
      (let [pop (or (:precipitation-probability hour) 0)]
        [:li {:key index}
         [:span (clock (:time hour) locale)]
         [:span.rain-track {:aria-hidden "true"}
          [:svg {:view-box "0 0 100 8" :width "100%" :height "8"}
           [:rect {:x 0 :y 2 :width 100 :height 4 :rx 2 :class "track"}]
           [:rect {:x 0 :y 2 :width (max 0 (min 100 pop)) :height 4 :rx 2 :class "fill"}]]]
         [:strong (str (if (domain/finite? (:precipitation-probability hour))
                         (js/Math.round (:precipitation-probability hour))
                         "—")
                       "%")]]))]])

(defn- outlook-card [locale unit days]
  [:section.card
   [:h2 (text locale :outlook.title)]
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

(defn- uv-card [locale uv]
  [:section.card
   [:h2 (text locale :uv.title)]
   [:p.uv-now
    [:span.muted (text locale :uv.now)]
    [:strong (if (domain/finite? (:current uv))
               (str (if (integer? (:current uv)) (:current uv) (.toFixed (:current uv) 1)))
               "—")]
    [:span (text locale (:label-key uv))]]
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
   [:p (case (:status (:protection uv))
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
  [:section.card
   [:h2 (text locale :sun.title)]
   (if (:unavailable sun)
     [:p (text locale :sun.unavailable)]
     (let [dot (sun-dot (:progress sun))]
       [:div
        [:svg.sun-arc {:view-box "0 0 200 110" :role "img" :aria-label (text locale :sun.title)}
         [:path {:d "M16 96 A84 84 0 0 1 184 96" :fill "none" :class "arc"}]
         [:circle (assoc dot :r 6 :class "sun-dot")]]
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
         [:div [:dt (text locale :sun.daylight)] [:dd (daylight-label (:daylight-minutes sun) locale)]]]]))])

(defn- pollutant [locale label-key value]
  [:div
   [:dt (text locale label-key)]
   [:dd (if (domain/finite? value)
          (str (if (< value 10) (.toFixed value 1) (js/Math.round value)) " " (text locale :air.unit))
          "—")]])

(defn- air-card [locale air]
  [:section.card
   [:h2 (text locale :air.title)]
   (if (:unavailable air)
     [:p (text locale :air.unavailable)]
     [:div
      [:p.uv-now
       [:strong (if (domain/finite? (:us-aqi (:reading air)))
                   (str (js/Math.round (:us-aqi (:reading air))))
                   "—")]
       [:span (text locale (:label-key air))]]
      [:p (text locale (:context-key air))]
      [:dl.pollutants
       (pollutant locale :air.pm25 (:pm25 (:reading air)))
       (pollutant locale :air.pm10 (:pm10 (:reading air)))
       (pollutant locale :air.ozone (:ozone (:reading air)))
       (pollutant locale :air.no2 (:nitrogen-dioxide (:reading air)))]])])

(defn- regional-card [locale unit regional]
  (when regional
    [:section.card
     [:h2 (text locale :regional.title)]
     [:p.eyebrow (text locale (:label-key regional))]
     [:p.hero-temp.regional-temp (:shown regional)]
     [:p (case (:relation regional)
           :warmer (text-with locale :regional.warmer {:delta (domain/display-delta (:delta regional) unit)})
           :cooler (text-with locale :regional.cooler {:delta (domain/display-delta (:delta regional) unit)})
           (text locale :regional.same))]]))

(defn- dew-card [locale unit dew]
  [:section.card
   [:h2 (text locale :dew.title)]
   (if (= (:label-key dew) :dew.unavailable)
     [:p (text locale :dew.unavailable)]
     [:div
      [:p.hero-meta (temp (:dew-point dew) unit) " · " (text locale (:label-key dew))]
      [:p (text-with locale :dew.humidity
                     {:value (if (domain/finite? (:humidity dew))
                               (js/Math.round (:humidity dew))
                               "—")})]])])

(defn- risks-card [locale risks]
  [:section.card
   [:h2 (text locale :risks.title)]
   [:p.disclaimer (text locale :risks.disclaimer)]
   (if (empty? risks)
     [:p (text locale :risks.none)]
     [:ul.risks
      (for [risk risks]
        [:li.risk {:key (str (:hazard risk) "-" (name (:severity risk)))}
         [:p
          [:strong (text locale (:title-key risk))]
          " · "
          [:span (text locale (keyword (str "risks.severity." (name (:severity risk)))))]]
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
        forecast @(rf/subscribe [:forecast])]
    [:<>
     [:a.skip {:href "#forecast"} (text locale :nav.skip)]
     (masthead locale unit (nil? forecast))
     [:main#forecast.page {:tab-index "-1"}
      (when forecast
        (hero locale unit forecast @(rf/subscribe [:day-cue])))
      (search-panel locale @(rf/subscribe [:search]) @(rf/subscribe [:geo]))
      (when (= status :loading)
        [:p.status {:role "status" :aria-live "polite"} (text locale :status.loading)])
      (when error
        [:p.status.status-error {:role "alert"}
         (text locale (keyword (str "error." (name error))))])
      [voice-bar/voice-bar]
      (when forecast
        [:div.stack
         (trend-card locale unit @(rf/subscribe [:hour-trend]))
         (rain-card locale @(rf/subscribe [:rain]))
         (outlook-card locale unit @(rf/subscribe [:outlook]))
         (uv-card locale @(rf/subscribe [:uv]))
         (sun-card locale @(rf/subscribe [:sun]))
         (air-card locale @(rf/subscribe [:air]))
         (regional-card locale unit @(rf/subscribe [:regional]))
         (dew-card locale unit @(rf/subscribe [:dew]))
         (risks-card locale @(rf/subscribe [:risks]))])]
     [:footer.site-footer
      [:p.version version/version]
      [:a {:href (str "/privacy/" (name locale) ".html")}
       (text locale :privacy.link)]]]))
