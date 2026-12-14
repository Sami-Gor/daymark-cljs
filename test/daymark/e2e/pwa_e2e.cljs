(ns daymark.e2e.pwa-e2e
  "Production PWA: offline shell, mocked Open-Meteo, CSP, locale and unit,
   privacy links, and the original layout."
  (:require-macros [daymark.e2e.async :refer [plet with-page deftest-p doseq-p]])
  (:require [cljs.test :refer [is testing]]
            [clojure.string :as str]
            [daymark.e2e.browser :as browser]
            [daymark.e2e.fixtures :as fixtures]
            [daymark.e2e.page-js :as page-js]))

(def ^:private desktop #js {:width 1280 :height 800})
(def ^:private mobile #js {:width 390 :height 800})
(def ^:private promo-padding [20 16 16 16])
(def ^:private standard-desktop [20 22 22 22])
(def ^:private standard-mobile [16 15 18 15])

(defn- boot [page]
  (let [requests (atom [])
        violations (atom [])]
    (.on page "request"
         (fn [request]
           (when (.includes (.url request) "open-meteo.com")
             (swap! requests conj (.url request)))))
    (.on page "console"
         (fn [message]
           (when (and (= (.type message) "error")
                      (re-find #"(?i)content security policy" (.text message)))
             (swap! violations conj (.text message)))))
    (plet [_ (.addInitScript page page-js/init-guards)
           _ (fixtures/mock-open-meteo page fixtures/london-forecast)
           _ (.goto page "/")
           _ (browser/wait-visible (.first (browser/by-text page "daymark" {:exact true})))
           _ (browser/wait-visible (.first (browser/by-text page "Overcast")))]
      {:meteo requests :csp violations})))

(defn- channel [value]
  (let [scaled (/ value 255)]
    (if (<= scaled 0.04045)
      (/ scaled 12.92)
      (js/Math.pow (/ (+ scaled 0.055) 1.055) 2.4))))

(defn- parse-color [input]
  (let [value (str/trim (or input ""))]
    (if-let [[_ digits] (re-matches #"(?i)#([0-9a-f]{6})" value)]
      [(js/parseInt (subs digits 0 2) 16)
       (js/parseInt (subs digits 2 4) 16)
       (js/parseInt (subs digits 4 6) 16)]
      (if-let [[_ red green blue]
               (re-matches #"(?i)rgba?\(\s*(\d+(?:\.\d+)?)\s*,\s*(\d+(?:\.\d+)?)\s*,\s*(\d+(?:\.\d+)?).*" value)]
        [(js/Number red) (js/Number green) (js/Number blue)]
        (throw (js/Error. (str "unparsed color " value)))))))

(defn- contrast [foreground background]
  (let [lum (fn [color]
              (let [[red green blue] (parse-color color)]
                (+ (* 0.2126 (channel red))
                   (* 0.7152 (channel green))
                   (* 0.0722 (channel blue)))))
        lighter (max (lum foreground) (lum background))
        darker (min (lum foreground) (lum background))]
    (/ (+ lighter 0.05) (+ darker 0.05))))

(defn- expect-px [actual expected label]
  (is (js/Number.isFinite actual) (str label " must be a finite px length, got " actual))
  (is (<= (js/Math.abs (- actual expected)) 0.5)
      (str label ": expected " expected "px ±0.5, got " actual "px")))

(defn- expect-padding [box [top right bottom left] card viewport]
  (expect-px (:paddingTop box) top (str card " paddingTop at " viewport))
  (expect-px (:paddingRight box) right (str card " paddingRight at " viewport))
  (expect-px (:paddingBottom box) bottom (str card " paddingBottom at " viewport))
  (expect-px (:paddingLeft box) left (str card " paddingLeft at " viewport)))

(defn- read-cards [page]
  (plet [raw (.evaluateAll (.locator page ".content-grid > .card") page-js/card-padding)]
    (browser/clj raw)))

(defn- expect-panel-padding [page viewport]
  (plet [cards (read-cards page)]
    (let [promo (filterv :promo cards)
          standard (filterv (complement :promo) cards)
          standard-padding (if (= viewport 1280) standard-desktop standard-mobile)]
      (is (= 4 (count promo)) (str "promo cards at " viewport))
      (is (= 0 (count standard)) (str "standard cards at " viewport))
      (when-not (#{1280 390 320} viewport)
        (throw (js/Error. (str "no pinned card padding at " viewport "px"))))
      (doseq [[index card] (map-indexed vector standard)]
        (expect-padding card standard-padding
                        (str "standard card " (inc index) " (" (:title card) ")")
                        viewport))
      (doseq [[index card] (map-indexed vector promo)]
        (expect-padding card promo-padding
                        (str "promo card " (inc index) " (" (:title card) ")")
                        viewport)))))

(defn- eval-page [page f]
  (plet [raw (.evaluate page f)]
    (browser/clj raw)))

(defn- eval-el [locator f]
  (plet [raw (.evaluate locator f)]
    (browser/clj raw)))

(defn- family-starts? [family prefixes]
  (boolean (some #(str/starts-with? (or family "") %) prefixes)))

(defn- assert-interactive [page viewport]
  (plet [_ (.fill (.getByLabel page "Location" #js {:exact true}) "Paris")
         _ (.waitFor (.first (.locator page ".results button")))
         boxes (eval-page page page-js/interactive-targets)]
    (let [seen (set (map :selector boxes))]
      (doseq [selector [".unit-button" ".icon-button" ".local-button"
                        ".location-search-field" ".results button" ".site-footer a"]]
        (is (contains? seen selector) (str selector " must be present at " viewport)))
      (doseq [box boxes]
        (is (>= (:width box) 44) (str (:selector box) " width at " viewport))
        (is (>= (:height box) 44) (str (:selector box) " height at " viewport))))))

(defn- check-fonts [page]
  (plet [loaded (eval-page page page-js/loaded-fonts)
         urls (eval-page page page-js/font-face-urls)]
    (is (:fraunces loaded) "Fraunces must be loaded for check(500 156px Fraunces)")
    (is (:sans loaded) "Plus Jakarta Sans must be loaded")
    (is (:mono loaded) "DM Mono must be loaded")
    (is (>= (count (:faces loaded)) 4))
    (doseq [face (:faces loaded)]
      (is (= "loaded" (:status face))
          (str "@font-face " (:family face) " " (:weight face) " must load, got " (:status face))))
    (is (>= (count urls) 4))
    (doseq-p [url urls]
      (plet [response (.get (.-request page) url)
             body (.body response)]
        (is (re-find #"\.woff2(\?|$)" url) "font src must be a .woff2 file")
        (is (.ok response) (str "font file " url " must be served, got HTTP " (.status response)))
        (is (> (.-byteLength body) 1024) (str "font file " url " must not be empty"))))))

(deftest-p loads-without-geolocation-and-keeps-a-strict-csp
  (with-page page
    (plet [bag (boot page)
           state (eval-page page page-js/counters)
           csp (.getAttribute (.locator page "meta[http-equiv=\"Content-Security-Policy\"]") "content")]
      (is (= 0 (:geo state)))
      (is (= [] (:csp state)))
      (is (= [] @(:csp bag)))
      (is (str/includes? csp "default-src 'none'"))
      (is (str/includes? csp "script-src 'self'"))
      (is (not (str/includes? csp "unsafe-eval"))))))

(deftest-p asks-open-meteo-only-for-the-rounded-london-cell
  (with-page page
    (plet [bag (boot page)]
      (let [urls @(:meteo bag)
            forecast-url (first (filter #(and (str/includes? % "/v1/forecast")
                                              (not (str/includes? % "models=")))
                                        urls))]
        (is forecast-url)
        (is (str/includes? forecast-url "latitude=51.5"))
        (is (str/includes? forecast-url "longitude=-0.125"))
        (is (not (str/includes? forecast-url "51.5074")))
        (is (not (str/includes? forecast-url "-0.1278")))
        (is (some #(and (str/includes? % "air-quality-api.open-meteo.com")
                        (str/includes? % "latitude=51.5"))
                  urls))))))

(deftest-p switches-language-and-temperature-unit
  (with-page page
    (plet [_ (boot page)
           _ (.selectOption (.locator page ".locale-select") "fr")
           _ (browser/wait-visible (browser/by-text page "la météo, simplement"))
           _ (.selectOption (.locator page ".locale-select") "es")
           _ (browser/wait-visible (browser/by-text page "el tiempo, sencillo"))
           _ (.selectOption (.locator page ".locale-select") "en")
           _ (browser/wait-visible (browser/by-text page "weather, simply"))
           _ (browser/wait-visible (.first (browser/by-text page "8°" {:exact true})))
           _ (.click (.locator page ".unit-button" #js {:hasText "°F"}))
           _ (browser/wait-visible (.first (browser/by-text page "47°" {:exact true})))]
      (is true))))

(deftest-p searches-for-a-place-and-requests-the-rounded-cell
  (with-page page
    (plet [bag (boot page)
           _ (.fill (.getByLabel page "Location" #js {:exact true}) "Paris")
           _ (.click (.getByRole page "button" #js {:name #"Paris"}))
           _ (browser/wait-visible (browser/by-text page "Paris, France"))]
      (let [urls @(:meteo bag)]
        (is (some #(and (str/includes? % "geocoding-api.open-meteo.com")
                        (str/includes? % "name=Paris"))
                  urls))
        (is (some #(and (str/includes? % "latitude=48.85")
                        (str/includes? % "longitude=2.35"))
                  urls))
        (is (not (some #(or (str/includes? % "48.8566")
                            (str/includes? % "2.3522"))
                       urls)))))))

(deftest-p skips-the-voice-bar-and-registers-the-service-worker
  (with-page page
    (plet [_ (boot page)
           _ (browser/wait-count (browser/by-role page "heading" {:name "On-device voice"}) 0 "voice heading")
           _ (browser/wait-count (browser/by-role page "button" {:name "Hear today"}) 0 "hear today")
           _ (browser/wait-count (browser/by-role page "button" {:name "Ask Daymark"}) 0 "ask daymark")
           registered (browser/poll (fn []
                                      (.then (.evaluate page page-js/service-worker-registered)
                                             (fn [ok] (if ok true browser/miss))))
                                    20000
                                    "service worker")]
      (is registered))))


(deftest-p locks-the-desktop-shell-and-type
  (with-page page
    (plet [_ (boot page)
           _ (.setViewportSize page desktop)
           _ (.evaluate page page-js/fonts-ready)
           page-width (eval-el (.locator page ".page") page-js/element-width)
           grid (eval-el (.locator page ".content-grid") page-js/grid-metrics)
           twelve (eval-page page page-js/twelve-column)
           wide (eval-page page page-js/wide-widths)
           tokens (eval-page page page-js/tokens)
           type (eval-page page page-js/type-scale)
           glass (eval-page page page-js/glass)]
      (testing "the shell is the original 1480px app-shell"
        (is (<= page-width 1480))
        (is (> page-width 1000)))
      (testing "desktop keeps the two-column card composition"
        (is (= 2 (count (:columns grid))))
        (expect-px (:gap grid) 28 "card grid gap at 1280")
        (is (false? twelve))
        (is (>= (count wide) 2))
        (doseq [width wide]
          (is (<= (js/Math.abs (- width (:width grid))) 1)
              (str ".section-wide card must span the full grid (" (:width grid) "px), got " width "px"))))
      (testing "identity tokens are the original Daymark values"
        (is (= "light" (:scheme tokens)))
        (is (= "#E7F4F8" (str/upper-case (:paper tokens))))
        (is (= "#F2FAFC" (str/upper-case (:card tokens))))
        (is (= "#CADCE3" (str/upper-case (:line tokens))))
        (is (= "#226C9B" (str/upper-case (:accent tokens))))
        (is (< (contrast (:line tokens) (:card tokens)) 2))
        (is (>= (contrast (:temp tokens) (:card tokens)) 3)))
      (testing "the display type scale is exact, not approximate"
        (expect-px (:place type) 58 ".place-name font-size at 1280")
        (expect-px (:temp type) 156 ".hero-temp font-size at 1280")
        (expect-px (:cue type) 88 ".day-cue-emoji font-size at 1280 (clamp(64px,19vw,88px))")
        (is (str/starts-with? (:placeFamily type) "Fraunces"))
        (is (= "rgb(34, 108, 155)" (:tempColor type)))
        (is (neg? (:tempSpacing type)))
        (is (<= (js/Math.abs (+ (/ (:tempSpacing type) (:temp type)) 0.1)) 0.01)
            (str "hero letter-spacing must be -0.1em, got " (:tempSpacing type) "px on " (:temp type) "px"))
        (is (family-starts? (:bodyFamily type) ["\"Plus Jakarta Sans\"" "Plus Jakarta Sans"]))
        (is (<= (js/Math.abs (- (/ (:bodyLineHeight type) (:bodySize type)) 1.5)) 0.01)
            (str "body line-height must be 1.5, got " (:bodyLineHeight type) "px / " (:bodySize type) "px"))
        (is (= "antialiased" (:bodySmoothing type)))
        (is (str/includes? (:background glass) "0.67"))
        (is (str/includes? (:blur glass) "blur(10px)"))))))

(deftest-p serves-the-webfonts
  (with-page page
    (plet [_ (boot page)
           _ (.setViewportSize page desktop)
           _ (.evaluate page page-js/fonts-ready)]
      (check-fonts page))))

(deftest-p locks-panel-geometry-and-section-meta
  (with-page page
    (plet [_ (boot page)
           _ (.setViewportSize page desktop)
           cards (plet [raw (.evaluateAll (.locator page ".content-grid > .card") page-js/card-geometry)]
                   (browser/clj raw))
           _ (expect-panel-padding page 1280)
           labels (plet [raw (.evaluateAll (.locator page ".section-meta") page-js/section-meta)]
                     (browser/clj raw))
           _ (browser/wait-count (.locator page "main") 1 "main")
           _ (browser/wait-count (.locator page "h1") 1 "h1")
           _ (browser/wait-count (browser/by-role page "banner" {}) 1 "banner")
           _ (browser/wait-count (browser/by-role page "contentinfo" {}) 1 "contentinfo")
           _ (browser/wait-count (.locator page "main header, main footer") 0 "no nested landmarks")]
      (testing "panel geometry: 4 promo cards and the paired row"
        (let [standard (filterv #(= "23px" (:radius %)) cards)
              promo (filterv #(= "34px" (:radius %)) cards)]
          (is (= 4 (count cards)))
          (is (= 0 (count standard)) "the pair and detail panels sit inside their own surfaces")
          (is (= 4 (count promo)) "the trend/rain/sun/air promo cards use the 34px radius")
          (doseq [card standard]
            (is (= ["1px" "1px" "1px" "1px"] (:border card))
                "a standard card edge is a 1px hairline, never 4px")
            (is (= "solid" (:borderStyle card))))
          (doseq [card promo]
            (is (str/includes? (:background card) "gradient") "a promo card is painted with a gradient")
            (is (= ["1px" "1px" "1px" "1px"] (:border card))
                "a promo card edge is a 1px hairline, never 4px"))))
      (testing "the eight section-meta labels are present and styled"
        (is (= 8 (count labels)))
        (is (= ["next hours" "hour by hour" "at a glance" "sunrise to sunset" "3 days"
                "forecast vs regional model" "uv forecast" "live aqi"]
               (mapv #(str/lower-case (:text %)) labels))
            "section-meta strings and order must match the original")
        (doseq [label labels]
          (is (> (count (:text label)) 1) "every section-meta label carries text")
          (is (family-starts? (:family label) ["\"DM Mono\"" "DM Mono"]))
          (is (= "10px" (:size label)))
          (is (= "uppercase" (:transform label)))
          (is (and (js/Number.isFinite (:spacing label)) (> (:spacing label) 0.5))
              (str "section-meta must be tracked out, got " (:spacing label))))))))

(deftest-p skip-link-chart-and-hero
  (with-page page
    (plet [_ (boot page)
           _ (.setViewportSize page desktop)
           _ (.press (.-keyboard page) "Tab")
           skip (browser/by-role page "link" {:name "Skip to forecast"})
           _ (browser/poll (fn []
                             (.then (.evaluate skip page-js/focused?)
                                    (fn [yes] (if yes true browser/miss))))
                           5000 "skip link focused")
           ring (eval-el skip page-js/focus-ring)
           page-bg (eval-page page page-js/page-background)
           _ (.press (.-keyboard page) "Enter")
           main (.locator page "main")
           _ (browser/poll (fn []
                             (.then (.evaluate main page-js/focused?)
                                    (fn [yes] (if yes true browser/miss))))
                           5000 "main focused")
           chart (.locator page "svg.temp-chart-svg")
           hidden (.getAttribute chart "aria-hidden")
           focusable (.getAttribute chart "focusable")
           view-box (.getAttribute chart "viewBox")
           degree (.first (browser/by-text page "8°" {:exact true}))
           _ (browser/wait-visible degree)
           degree-text (.innerText degree)
           sibling (eval-el degree page-js/next-sibling-text)
           privacy (.getAttribute (browser/by-role page "link" {:name "Privacy"}) "href")]
      (testing "the skip link works and its focus ring is visible"
        (is (>= (:width ring) 2))
        (is (not= "none" (:style ring)))
        (is (>= (contrast (:color ring) page-bg) 3)
            (str "focus ring " (:color ring) " on " page-bg " must reach 3:1")))
      (testing "the chart is decorative"
        (is (= "true" hidden))
        (is (= "false" focusable))
        (is (= "0 0 100 100" view-box)))
      (testing "hero copy, the web-only voice, and the privacy link"
        (is (= "8°" degree-text))
        (is (= "C" sibling))
        (is (= "/privacy/en.html" privacy))))))

(deftest-p interactive-targets-mobile-identity-and-overflow
  (with-page page
    (plet [_ (boot page)
           _ (.setViewportSize page desktop)
           _ (assert-interactive page 1280)
           _ (.goto page "/")
           _ (browser/wait-visible (.first (browser/by-text page "Overcast")))
           _ (.setViewportSize page mobile)
           _ (.goto page "/")
           _ (browser/wait-visible (.first (browser/by-text page "Overcast")))
           mobile-box (eval-page page page-js/mobile-metrics)
           _ (expect-panel-padding page 390)
           _ (.setViewportSize page #js {:width 320 :height 800})
           _ (expect-panel-padding page 320)
           _ (.setViewportSize page mobile)
           _ (assert-interactive page 390)]
      (testing "the mobile identity at 390"
        (expect-px (:place mobile-box) 46.8 ".place-name font-size at 390")
        (expect-px (:temp mobile-box) 101.4 ".hero-temp font-size at 390")
        (expect-px (:cue mobile-box) 74.1 ".day-cue-emoji font-size at 390")
        (is (= 1 (count (:columns mobile-box))) "mobile collapses to one column")
        (doseq [width (:wide mobile-box)]
          (is (<= (js/Math.abs (- width (:gridWidth mobile-box))) 1)
              (str ".section-wide card must span the single 390px column, got " width "px"))))
      (plet [_ (.setViewportSize page desktop)]
        (doseq-p [width [320 390 768 1280]]
          (plet [_ (.setViewportSize page #js {:width width :height 800})]
            (doseq-p [path ["/" "/privacy/en.html" "/privacy/fr.html" "/privacy/es.html"]]
              (plet [_ (.goto page path)
                     _ (when (= path "/")
                         (browser/wait-visible (.first (browser/by-text page "Overcast"))))
                     fits (eval-page page page-js/fits-viewport)]
                (is (true? fits) (str path " at " width))))))))))

(deftest-p links-to-the-locale-privacy-policy
  (with-page page
    (plet [_ (boot page)
           href (.getAttribute (browser/by-role page "link" {:name "Privacy"}) "href")
           _ (.selectOption (.locator page ".locale-select") "fr")
           _ (.click (browser/by-role page "link" {:name "Confidentialité"}))
           heading (browser/by-role page "heading" {:level 1})
           _ (browser/wait-visible heading)
           text (.textContent heading)
           _ (browser/wait-visible (browser/by-text page "Open-Meteo"))]
      (is (= "/privacy/en.html" href))
      (is (str/includes? text "Confidentialité")))))
