(ns daymark.styles
  (:require [garden.core :as garden]
            [garden.stylesheet :as stylesheet]))

(def ^:private outline-none-token
  "daymark-outline-none")

(def styles
  [
  ;; Daymark — web shell.
  ;; This stylesheet is a port of the original Daymark design system
  ;; (Sami-Gor/daymark, artifacts/weather-app/src/index.css) onto the
  ;; ClojureScript component tree. Tokens, type scale, panel treatment and the
  ;; two-column composition follow the original; class names follow this repo.
  ;; Do not re-tune these values without a visual comparison against the
  ;; original app.
  (stylesheet/at-font-face
    {
     :font-family "'Plus Jakarta Sans'"
     :font-style "normal"
     :font-weight "200 800"
     :font-display "swap"
     :src "url('./fonts/plus-jakarta-sans-latin.woff2') format('woff2')"
    })

  (stylesheet/at-font-face
    {
     :font-family "'Fraunces'"
     :font-style "normal"
     :font-weight "500 700"
     :font-display "swap"
     :src "url('./fonts/fraunces-latin.woff2') format('woff2')"
    })

  (stylesheet/at-font-face
    {
     :font-family "'DM Mono'"
     :font-style "normal"
     :font-weight "400"
     :font-display "swap"
     :src "url('./fonts/dm-mono-latin-400.woff2') format('woff2')"
    })

  (stylesheet/at-font-face
    {
     :font-family "'DM Mono'"
     :font-style "normal"
     :font-weight "500"
     :font-display "swap"
     :src "url('./fonts/dm-mono-latin-500.woff2') format('woff2')"
    })

  [":root"
   {
    :color-scheme "light"
    ;; Palette — the original light theme, unchanged values.
    :--paper "#E7F4F8" ;; hsl(194 55% 94%) page
    :--card "#F2FAFC" ;; hsl(195 64% 97%) card fill
    :--card-translucent "rgba(242, 250, 252, 0.67)"
    :--well "#DCEDF2" ;; hsl(194 36% 88%) inset
    :--ink "#1C263F" ;; hsl(224 38% 18%) foreground
    :--muted "#4A6278" ;; hsl(208 24% 38%)
    :--line "#CADCE3" ;; hsl(197 31% 84%) hairline
    ;; Control boundary. The lightest step of the --line hue family that still
    ;; clears 3:1 against BOTH --paper and --card (SC 1.4.11), for the few
    ;; controls whose edge is their only affordance: the search field, its
    ;; results popover. Measured against the rendered surfaces:
    ;;   #6C8F9D vs --paper #E7F4F8 = 3.09:1
    ;;   #6C8F9D vs --card  #F2FAFC = 3.28:1
    ;; Decorative card borders stay on --line (they are not the sole affordance
    ;; for a card).
    :--control-line "#6C8F9D" ;; hsl(197 20% 52%)
    :--accent "#226C9B" ;; hsl(203 64% 37%) primary
    :--on-accent "#F2FAFC"
    :--coral "#E48058" ;; hsl(17 72% 62%) accent
    :--sun "#FADA5C" ;; hsl(48 94% 67%) secondary
    :--peak "#9B2B1D" ;; warning ink
    :--sun-fill "#C98A18"
    :--rain "#226C9B"
    :--rain-fill "#226C9B"
    :--temp-fill "#226C9B"
    :--snow-fill "#4A7FA8"
    :--storm-fill "#6A4E8C"
    ;; Status families — the original UV/alert badge hues.
    :--chip-green "#2E7D57"
    :--tint-green "rgba(142, 214, 178, 0.42)"
    :--ink-green "#1F5E3F"
    :--chip-amber "#C6A21A"
    :--tint-amber "rgba(250, 218, 92, 0.5)"
    :--ink-amber "#6B4A08"
    :--chip-orange "#E28A3C"
    :--tint-orange "rgba(246, 176, 110, 0.5)"
    :--ink-orange "#7A3A12"
    :--chip-red "#C4523F"
    :--tint-red "rgba(240, 138, 122, 0.5)"
    :--ink-red "#8A2418"
    :--chip-violet "#8A5AA8"
    :--tint-violet "rgba(206, 174, 226, 0.5)"
    :--ink-violet "#5B2E74"
    :--chip-purple "#7A5AC0"
    :--tint-purple "rgba(196, 178, 236, 0.5)"
    :--ink-purple "#432B7A"
    :--chip-maroon "#9C4A5C"
    :--tint-maroon "rgba(226, 168, 180, 0.5)"
    :--ink-maroon "#6B2434"
    :--chip-blue "#3E7FA8"
    :--tint-blue "rgba(160, 206, 232, 0.5)"
    :--ink-blue "#1D4F73"
    :--chip-rose "#B05A7A"
    :--tint-rose "rgba(236, 178, 198, 0.5)"
    :--ink-rose "#7A2A44"
    ;; Type — the original three families, self-hosted.
    :--serif "'Fraunces', Georgia, 'Times New Roman', serif"
    :--sans "'Plus Jakarta Sans', system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif"
    :--mono "'DM Mono', ui-monospace, SFMono-Regular, Menlo, monospace"
    :--radius "1.25rem"
    :--panel-radius "23px"
    :--shadow-panel "0 12px 36px hsl(203 64% 37% / 0.055)"
    :--shadow-float "0 22px 44px -26px hsl(215 40% 20% / 0.55)"
   }]

  [:*
   {
    :box-sizing "border-box"
   }]

  ;; Tailwind preflight neutralises the UA super/sub baseline in the original
  ;; (index.css ships `sub, sup { vertical-align: baseline; font-size: 75%;
  ;; line-height: 0; position: relative }`). Without it the hero unit floats a
  ;; whole line box too high.
  [:sup
   {
    :position "relative"
    :vertical-align "baseline"
    :font-size "75%"
    :line-height "0"
   }]

  [:body
   {
    :margin "0"
    :overflow-x "hidden"
    ;; The original paints two soft corner washes over the sky background.
    :background "radial-gradient(circle at 83% 7%, hsl(48 94% 67% / 0.14), transparent 24rem), radial-gradient(circle at 0% 74%, hsl(199 65% 43% / 0.08), transparent 28rem), var(--paper)"
    :color "var(--ink)"
    :font-family "var(--sans)"
    :font-size "16px"
    :line-height "1.5"
    :-webkit-font-smoothing "antialiased"
    :-moz-osx-font-smoothing "grayscale"
   }]

  [
   :button
   :input
   
   {
    :font "inherit"
    :color "inherit"
   }]

  ;; ---------------------------------------------------------------- shell
  [
   :.topbar
   :.page
   :.site-footer
   
   {
    :width "100%"
    :max-width "1480px"
    :margin-inline "auto"
    :padding-inline "clamp(18px, 4vw, 68px)"
   }]

  [:.topbar
   {
    :display "flex"
    :align-items "center"
    :justify-content "space-between"
    :gap "24px"
    :margin-top "26px"
    :margin-bottom "clamp(35px, 6vw, 72px)"
   }]

  [:.page
   {
    :padding-top "0"
    :padding-bottom "52px"
   }]

  [:.skip
   {
    :position "absolute"
    :width "1px"
    :height "1px"
    :padding "0"
    :margin "-1px"
    :overflow "hidden"
    :clip "rect(0, 0, 0, 0)"
    :white-space "nowrap"
    :border "0"
   }]

  [:.skip:focus
   {
    :position "fixed"
    :z-index "3"
    :top "max(0.5rem, env(safe-area-inset-top, 0px))"
    :left "max(0.5rem, env(safe-area-inset-left, 0px))"
    :width "auto"
    :height "auto"
    :margin "0"
    :clip "auto"
    :overflow "visible"
    :min-height "44px"
    :padding "0.5rem 0.9rem"
    :background "var(--accent)"
    :color "var(--on-accent)"
    :border-radius "999px"
    :text-decoration "none"
    :font-size "12px"
    :font-weight "700"
   }]

  ;; ---------------------------------------------------------- brand block
  [:.brand
   {
    :display "flex"
    :align-items "center"
    :gap "12px"
    :min-width "0"
   }]

  [:.mark
   {
    :color "var(--accent)"
    :display "block"
    :width "38px"
    :height "38px"
    :flex "none"
   }]

  ;; Before the forecast lands the wordmark carries the page heading.
  ;; -------------------------------------------------------- hero atmosphere
  ;; The original paints a warm sun glow and a cool wash behind the hero.
  [:.today-hero
   {
    :position "relative"
   }]

  [".today-hero::before"
   {
    :content "''"
    :position "absolute"
    :inset "-10% 0 auto"
    :height "74%"
    :z-index "0"
    :pointer-events "none"
    :background "radial-gradient(58% 68% at 26% 6%, hsl(48 94% 67% / 0.28), transparent 72%), radial-gradient(52% 62% at 88% 0%, hsl(203 64% 37% / 0.14), transparent 74%)"
   }]

  [".today-hero > *"
   {
    :position "relative"
    :z-index "1"
   }]

  ;; ----------------------------------------------------------------- hero
  [:.hero-grid
   {
    :display "grid"
    :grid-template-columns "minmax(0, 1.15fr) minmax(300px, 0.85fr)"
    :gap "clamp(18px, 4vw, 56px)"
    :align-items "start"
   }]

  [:.hero-location
   {
    :min-width "0"
   }]

  [:.place-name
   {
    :margin "0 0 7px"
    :font-family "var(--serif)"
    :font-size "clamp(40px, 5vw, 58px)"
    :font-weight "600"
    :letter-spacing "-0.06em"
    :line-height "0.95"
    :color "var(--ink)"
    :text-wrap "balance"
    :overflow-wrap "break-word"
   }]

  [:.date-line
   {
    :margin "0"
    :color "var(--muted)"
    :font-size "13px"
   }]

  [:.temp-block
   {
    :display "flex"
    :justify-content "flex-end"
    :align-items "flex-end"
    :gap "15px"
    :padding-top "54px"
    :min-width "0"
   }]

  [:.hero-temp
   {
    :margin "0"
    :font-family "var(--serif)"
    :font-size "clamp(84px, 13vw, 156px)"
    :font-weight "500"
    :letter-spacing "-0.1em"
    :line-height "0.72"
    :color "var(--accent)"
   }]

  [".hero-temp .temp-unit"
   {
    :position "relative"
    :top "-0.55em"
    :margin-left "9px"
    :font-family "var(--sans)"
    :font-size "0.25em"
    :font-weight "700"
    :letter-spacing "-0.03em"
    :color "var(--accent)"
   }]

  [:.feels
   {
    :padding-bottom "4px"
    :color "var(--muted)"
    :font-size "12px"
    :line-height "1.5"
   }]

  [".feels strong"
   {
    :display "block"
    :color "var(--ink)"
    :font-size "14px"
    :font-weight "700"
   }]

  [:.temperature-condition
   {
    :display "block"
    :margin-top "2px"
    :color "var(--muted)"
    :font-size "10px"
   }]

  ;; -------------------------------------------------------------- day cue
  [:.day-cue
   {
    :display "flex"
    :align-items "center"
    :justify-content "center"
    :gap "clamp(14px, 4vw, 26px)"
    :margin-top "clamp(26px, 4.5vw, 46px)"
    :min-height "clamp(84px, 22vw, 104px)"
   }]

  [:.day-cue-emoji
   {
    :font-size "clamp(64px, 19vw, 88px)"
    :line-height "1"
   }]

  ;; The original keeps a fixed slot under the cue for "Hear today", which is
  ;; present on Android and empty on the web build.
  [:.day-cue-action
   {
    :display "flex"
    :flex-direction "column"
    :align-items "center"
    :gap "10px"
    :margin-top "18px"
    :min-height "46px"
   }]

  [".day-cue-action .voice-band"
   {
    :margin-top "0"
   }]

  ;; ----------------------------------------------------------- hero actions
  [:.hero-actions
   {
    :display "flex"
    :flex-wrap "wrap"
    :align-items "center"
    :gap "8px"
    :margin-top "15px"
   }]

  ;; The original keeps search and "Use my location" on one row: its controls are
  ;; 134px wide, ours 144px because of the 44px target, which would push the row
  ;; over 707px at 768 and wrap. Allowing the search to flex-shrink keeps the
  ;; original's single row without changing any width.
  (stylesheet/at-media {:min-width "521px"}
    [:.hero-actions
     {
      :flex-wrap "nowrap"
     }])

  ;; ---------------------------------------------------------------- search
  [:.search
   {
    :position "relative"
    :flex "1 1 100%"
    :min-width "0"
    :max-width "560px"
   }]

  [".search label"
   {
    :position "absolute"
    :width "1px"
    :height "1px"
    :overflow "hidden"
    :clip "rect(0, 0, 0, 0)"
    :white-space "nowrap"
   }]

  [".search input"
   {
    :width "100%"
    :min-height "44px"
    :padding "9px 14px"
    :border "1px solid var(--control-line)"
    :border-radius "999px"
    :background "var(--card)"
    :color "var(--ink)"
    :font-size "12px"
    :font-weight "600"
   }]

  [".search input::placeholder"
   {
    :color "var(--muted)"
    :font-weight "500"
   }]

  [:.results
   {
    :position "absolute"
    :z-index "40"
    :top "calc(100% + 6px)"
    :left "0"
    :right "0"
    :max-height "300px"
    :overflow "auto"
    :margin "0"
    :padding "6px"
    :list-style "none"
    :border "1px solid var(--control-line)"
    :border-radius "14px"
    :background "var(--card)"
    :box-shadow "var(--shadow-float)"
   }]

  [".results button"
   {
    :display "block"
    :width "100%"
    :min-height "44px"
    :padding "10px 12px"
    :border "0"
    :border-radius "10px"
    :background "transparent"
    :text-align "left"
    :font-size "12px"
    :cursor "pointer"
   }]

  [".results button:hover"
   {
    :background "rgba(250, 218, 92, 0.4)"
   }]

  ;; --------------------------------------------------------------- buttons
  [:.btn
   {
    :display "inline-flex"
    :align-items "center"
    :gap "7px"
    :min-height "44px"
    :min-width "44px"
    :padding "9px 14px"
    :border "1px solid var(--line)"
    :border-radius "999px"
    :background "transparent"
    :color "var(--accent)"
    :font-size "11px"
    :font-weight "600"
    :text-decoration "none"
    :cursor "pointer"
    :transition "transform 0.2s ease, background 0.2s ease"
   }]

  [:.btn:hover
   {
    :background "var(--card-translucent)"
    :transform "translateY(-1px)"
   }]

  [:.btn-primary
   {
    :border-color "var(--accent)"
    :background "var(--accent)"
    :color "var(--on-accent)"
    :font-size "13px"
    :font-weight "700"
   }]

  [:.btn-primary:hover
   {
    :background "#1D5C84"
   }]

  [:.btn-quiet.is-live
   {
    :border-color "var(--accent)"
    :color "var(--accent)"
    :font-weight "700"
   }]

  [:button:disabled
   {
    :cursor "default"
    :background "var(--well)"
    :border-color "var(--line)"
    :color "var(--muted)"
    :transform "none"
   }]

  [
   :button:focus-visible
   :input:focus-visible
   :a:focus-visible
   :select:focus-visible
   "[tabindex]:focus-visible"
   
   {
    ;; --accent #226C9B rather than --sun: the sun ring measured 1.23:1 against
    ;; --paper, 1.30 vs --card and 1.14 vs --well, failing SC 1.4.11 / SC 2.4.11
    ;; on every control. --accent measures 5.07:1 vs paper, 5.39 vs card and
    ;; 4.73 vs well — all well above the 3.0 floor beside the rule.
    :outline "2px solid var(--accent)"
    :outline-offset "2px"
   }]

  [:.location
   {
    :width "auto"
    :margin-top "0"
   }]

  [:.geo-status
   {
    :flex "1 1 100%"
    :margin "0"
    :color "var(--muted)"
    :font-size "12px"
   }]

  ;; ----------------------------------------------------------- voice band
  [:.voice-band
   {
    :display "flex"
    :flex-direction "column"
    :align-items "center"
    :gap "8px"
    :max-width "560px"
    :margin "18px auto 0"
    :text-align "center"
   }]

  [".voice-band h2"
   {
    :margin "0"
    :font-family "var(--mono)"
    :font-size "10px"
    :font-weight "500"
    :letter-spacing "0.11em"
    :text-transform "uppercase"
    :color "var(--accent)"
   }]

  [".voice-band .muted"
   {
    :margin "0"
    :font-size "11px"
    :line-height "1.45"
   }]

  [:.voice-actions
   {
    :display "flex"
    :flex-wrap "wrap"
    :justify-content "center"
    :gap "10px"
    :margin-top "4px"
   }]

  [:.voice-answer
   {
    :margin "8px 0 0"
    :padding "12px 14px"
    :border "1px solid var(--line)"
    :border-radius "14px"
    :background "var(--card-translucent)"
    :font-family "var(--sans)"
    :font-size "13px"
    :font-weight "600"
    :line-height "1.5"
    :text-align "left"
   }]

  ;; --------------------------------------------------------- content grid
  [:.content-grid
   {
    :display "grid"
    :grid-template-columns "repeat(2, minmax(0, 1fr))"
    :gap "28px"
    :align-items "stretch"
    :margin-top "clamp(45px, 7vw, 82px)"
   }]

  [".content-grid > *"
   {
    :min-width "0"
   }]

  [:.section-wide
   {
    :grid-column "1 / -1"
   }]

  ;; ----------------------------------------------------------------- cards
  [:.card
   {
    :border "1px solid var(--line)"
    :border-radius "var(--panel-radius)"
    :background "var(--card-translucent)"
    :box-shadow "var(--shadow-panel)"
    :backdrop-filter "blur(10px)"
    :-webkit-backdrop-filter "blur(10px)"
    :padding "20px 22px 22px"
    :font-size "13px"
    :line-height "1.5"
   }]

  [:.section-heading
   {
    :display "flex"
    :align-items "baseline"
    :justify-content "space-between"
    :gap "10px"
    :margin "0 0 13px"
   }]

  [:.section-title
   {
    :margin "0"
    :font-family "var(--serif)"
    :font-size "23px"
    :font-weight "600"
    :letter-spacing "-0.035em"
    :color "var(--ink)"
   }]

  [:.section-meta
   {
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "10px"
    :text-transform "uppercase"
    :letter-spacing "0.1em"
   }]

  ;; Premium promo surfaces — index.css:551-558. Temperature, chance of rain,
  ;; sun & daylight and air carry the 34px gradient card with a 24px inner
  ;; panel; details, daily, UV and the micro sections stay on .panel (23px,
  ;; 67% translucent, blur).
  [:.promo-card
   {
    :padding "20px 16px 16px"
    :border "1px solid hsl(197 31% 84% / 0.65)"
    :border-radius "34px"
    :background "linear-gradient(180deg, var(--promo-tint, var(--card)) 0%, hsl(0 0% 100% / 0.96) 46%)"
    :box-shadow "0 30px 56px -36px hsl(210 45% 22% / 0.5), 0 10px 24px -18px hsl(210 45% 22% / 0.28)"
    :backdrop-filter "none"
    :-webkit-backdrop-filter "none"
   }]

  [".promo-card .section-heading"
   {
    :margin-bottom "0"
   }]

  [".promo-card .section-title"
   {
    :font-size "26px"
   }]

  [:.promo-panel
   {
    :margin-top "14px"
    :padding "16px"
    :border "1px solid hsl(197 31% 84% / 0.8)"
    :border-radius "24px"
    :background "hsl(0 0% 100% / 0.72)"
    :box-shadow "0 16px 34px -28px hsl(210 45% 22% / 0.45)"
   }]

  [:.promo-temperature
   {
    :--promo-tint "hsl(205 70% 96%)"
   }]

  [:.promo-rain
   {
    :--promo-tint "hsl(208 62% 95%)"
   }]

  [:.promo-air
   {
    :--promo-tint "hsl(152 38% 95%)"
   }]

  [:.promo-sun
   {
    :--promo-tint "hsl(38 85% 95%)"
   }]

  [:h3
   {
    :margin "18px 0 6px"
    :font-family "var(--mono)"
    :font-size "10px"
    :font-weight "500"
    :letter-spacing "0.1em"
    :text-transform "uppercase"
    :color "var(--muted)"
   }]

  [".card p"
   {
    :margin "0.5rem 0 0"
   }]

  [".card p:first-of-type"
   {
    :margin-top "0"
   }]

  [:.muted
   {
    :color "var(--muted)"
   }]

  [:.hero-meta
   {
    :margin "6px 0 0"
    :font-size "13px"
   }]

  ;; Only the dew-point value is the large serif line; the chip beside it keeps
  ;; .badge typography. The original selects the value itself, not the first
  ;; element child (which is the badge).
  [:.dew-temp
   {
    :font-family "var(--serif)"
    :font-size "22px"
    :font-weight "600"
    :color "var(--ink)"
   }]

  [:.kicker
   {
    :margin "0"
    :font-family "var(--mono)"
    :font-size "10px"
    :font-weight "500"
    :letter-spacing "0.1em"
    :text-transform "uppercase"
    :color "var(--muted)"
   }]

  ;; ------------------------------------------------------ hourly trend chart
  [:.chart-wrap
   {
    :position "relative"
    :height "clamp(142px, 22vw, 192px)"
    :margin-top "4px"
   }]

  [:.trend-dot
   {
    :position "absolute"
    :width "9px"
    :height "9px"
    :margin "-4.5px 0 0 -4.5px"
    :border "2px solid var(--card)"
    :border-radius "50%"
    :background "var(--accent)"
    :box-shadow "0 0 0 3px rgba(34, 108, 155, 0.16)"
   }]

  [:.trend-value
   {
    :position "absolute"
    :transform "translate(-50%, -170%)"
    :font-family "var(--serif)"
    :font-size "15px"
    :font-weight "600"
    :color "var(--ink)"
    :white-space "nowrap"
   }]

  [:.chart
   {
    :width "100%"
    :height "100%"
    :display "block"
   }]

  [:.trend-line
   {
    :stroke "var(--accent)"
    :stroke-width "2"
    :stroke-linecap "round"
    :stroke-linejoin "round"
    :fill "none"
   }]

  [:.trend-area
   {
    :fill "url(#trend-area)"
   }]

  [:.hour-labels
   {
    :display "flex"
    :justify-content "space-between"
    :gap "4px"
    :margin "10px 0 0"
    :padding "0"
    :list-style "none"
   }]

  [".hour-labels li"
   {
    :min-width "0"
    :display "flex"
    :flex-direction "column"
    :gap "2px"
    :align-items "center"
    :text-align "center"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "10px"
   }]

  [".hour-labels strong"
   {
    :font-family "var(--mono)"
    :font-size "12px"
    :font-weight "500"
    :color "var(--ink)"
   }]

  [".hour-labels .peak"
   {
    :color "var(--accent)"
    :font-weight "700"
   }]

  ;; ------------------------------------------------------------------ rain
  ;; Original composition (index.css .rain-summary / .rain-timeline / .rain-point):
  ;; a peak-first summary, then a five-point droplet timeline with the percentage
  ;; under its droplet and the time under the percentage, joined by a hairline.
  [:.rain-summary
   {
    :display "grid"
    :justify-items "center"
    :gap "4px"
    :margin "0"
    :padding "2px 0 0"
    :text-align "center"
   }]

  [:.rain-peak
   {
    :font-family "var(--serif)"
    :font-size "clamp(46px, 13vw, 62px)"
    :font-weight "600"
    :line-height "1"
    :letter-spacing "-0.03em"
    :color "var(--accent)"
   }]

  [:.rain-peak-note
   {
    :margin "0"
    :color "var(--muted)"
    :font-size "14px"
   }]

  [:.rain-timeline
   {
    :position "relative"
    :display "grid"
    :grid-auto-flow "column"
    :grid-auto-columns "minmax(0, 1fr)"
    :gap "clamp(4px, 2vw, 18px)"
    :max-width "430px"
    :margin "20px auto 0"
    :padding "0"
    :list-style "none"
   }]

  [".rain-timeline::before"
   {
    :content "\"\""
    :position "absolute"
    :left "10%"
    :right "10%"
    :top "17px"
    :height "1px"
    :background "hsl(203 40% 86%)"
    :z-index "0"
   }]

  [:.rain-point
   {
    :position "relative"
    :z-index "1"
    :display "grid"
    :justify-items "center"
    :gap "5px"
    :min-width "0"
   }]

  [:.rain-drop-wrap
   {
    :display "grid"
    :place-items "center"
    :width "34px"
    :height "34px"
    :border-radius "50%"
    :background "hsl(0 0% 100% / 0.94)"
   }]

  [:.rain-drop
   {
    :color "hsl(203 72% 86%)"
    :transition "transform 0.3s ease"
   }]

  [".rain-i2 .rain-drop"
   {
    :color "hsl(203 72% 76%)"
   }]

  [".rain-i3 .rain-drop"
   {
    :color "hsl(203 72% 62%)"
   }]

  [".rain-i4 .rain-drop"
   {
    :color "hsl(203 72% 50%)"
   }]

  [".rain-i5 .rain-drop"
   {
    :color "hsl(203 72% 40%)"
   }]

  [:.rain-point-value
   {
    :font-family "var(--mono)"
    :font-size "11px"
    :color "var(--muted)"
   }]

  [:.rain-point-time
   {
    :font-family "var(--mono)"
    :font-size "10px"
    :color "var(--muted)"
    :white-space "nowrap"
   }]

  [".rain-point-peak .rain-drop-wrap"
   {
    :background "#fff"
    :box-shadow "0 0 0 7px hsl(203 74% 55% / 0.14), 0 6px 14px hsl(203 74% 55% / 0.28)"
   }]

  [".rain-point-peak .rain-drop"
   {
    :transform "scale(1.18)"
   }]

  [".rain-point-peak .rain-point-value"
   {
    :color "var(--accent)"
    :font-weight "700"
   }]

  [".rain-point-peak .rain-point-time"
   {
    :color "var(--ink)"
   }]

  [".promo-rain .promo-panel > .rain-footer"
   {
    :margin "18px 0 0"
    :padding-top "12px"
    :border-top "1px solid hsl(197 31% 84% / 0.6)"
    :text-align "center"
    :color "var(--muted)"
    :font-size "12px"
   }]

  ;; --------------------------------------------------------------- outlook
  [:.days
   {
    :display "grid"
    :gap "0"
    :margin "0"
    :padding "0"
    :list-style "none"
   }]

  [:.day
   {
    :display "grid"
    :grid-template-columns "1.25rem minmax(4.5rem, 0.8fr) minmax(0, 1.2fr) auto"
    :gap "4px 12px"
    :align-items "center"
    :min-height "56px"
    :border-bottom "1px solid var(--line)"
    :font-size "12px"
   }]

  [:.day:last-child
   {
    :border-bottom "0"
   }]

  [:.day-icon
   {
    :display "flex"
    :align-self "center"
    :color "var(--coral)"
   }]

  [".day-icon .icon"
   {
    :width "18px"
    :height "18px"
   }]

  [".day > span:nth-child(2)"
   {
    :font-weight "700"
   }]

  [".day strong"
   {
    :font-family "var(--serif)"
    :font-size "18px"
    :font-weight "600"
    :white-space "nowrap"
   }]

  [:.day-extra
   {
    :grid-column "2 / -1"
    :display "flex"
    :flex-wrap "wrap"
    :gap "2px 14px"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "10px"
   }]

  ;; -------------------------------------------------------------------- UV
  ;; Continuous AQI scale — the original's 6px segmented bar with a ring marker
  ;; sitting on it (index.css .air-scale / .air-marker). Kept as HTML rather than
  ;; an SVG: a viewBox with `height: auto` scaled the bar's height with the card
  ;; width, which is what turned it into fat pills with a floating black dot.
  [:.scale
   {
    :position "relative"
    :display "flex"
    :width "100%"
    :height "6px"
    :margin "18px 0 8px"
    :border-radius "999px"
   }]

  [:.scale-seg
   {
    :display "block"
    :flex "1 1 0"
    :height "100%"
   }]

  [:.scale-seg:first-child
   {
    :border-radius "999px 0 0 999px"
   }]

  [:.scale-seg:last-child
   {
    :border-radius "0 999px 999px 0"
   }]

  [:.scale-seg.aq-good
   {
    :background "#3FB98A"
   }]

  [:.scale-seg.aq-moderate
   {
    :background "#E8B93F"
   }]

  [:.scale-seg.aq-sensitive
   {
    :background "#E8763F"
   }]

  [:.scale-seg.aq-unhealthy
   {
    :background "var(--chip-red)"
   }]

  [:.scale-seg.aq-very-unhealthy
   {
    :background "var(--chip-purple)"
   }]

  [:.scale-seg.aq-hazardous
   {
    :background "var(--chip-maroon)"
   }]

  [:.scale-marker
   {
    :position "absolute"
    :top "50%"
    :width "13px"
    :height "13px"
    :transform "translate(-50%, -50%)"
   }]

  [".scale-marker i"
   {
    :position "absolute"
    :inset "2px"
    :display "block"
    :border "2px solid var(--card)"
    :border-radius "50%"
    :box-shadow "0 0 0 1px var(--line)"
   }]

  ;; Hourly UV strip — the original's vertical bars (index.css .uv-timeline).
  [:.uv-timeline
   {
    :display "flex"
    :justify-content "center"
    :gap "8px"
    :margin "16px 0 0"
    :padding "0 6px"
    :list-style "none"
   }]

  [:.uv-timeline-col
   {
    :display "flex"
    :flex "1 1 0"
    :min-width "0"
    :max-width "44px"
    :flex-direction "column"
    :align-items "center"
    :gap "7px"
   }]

  [:.uv-timeline-bar-wrap
   {
    :display "flex"
    :align-items "flex-end"
    :justify-content "center"
    :width "100%"
    :height "46px"
   }]

  [:.uv-timeline-bar
   {
    :display "block"
    :width "9px"
    :max-width "72%"
    :border-radius "999px"
    :background "var(--muted)"
   }]

  [:.uv-timeline-bar.uv-low
   {
    :background "#52B788"
   }]

  [:.uv-timeline-bar.uv-moderate
   {
    :background "#D9B33A"
   }]

  [:.uv-timeline-bar.uv-high
   {
    :background "#E28A3C"
   }]

  [:.uv-timeline-bar.uv-very-high
   {
    :background "#C4523F"
   }]

  [:.uv-timeline-bar.uv-extreme
   {
    :background "#8A5AA8"
   }]

  [:.uv-timeline-bar.uv-unavailable
   {
    :background "var(--well)"
   }]

  [:.uv-timeline-time
   {
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
    :line-height "1"
    :white-space "nowrap"
   }]

  ;; 3-day UV outlook — the original's mini cards (index.css .uv-days / .uv-day).
  ;; Previously these li elements reused `.day`, the three-day forecast grid, so
  ;; four grid columns were applied to two children and the label/value collided.
  [:.uv-days
   {
    :display "grid"
    :grid-template-columns "repeat(3, minmax(0, 1fr))"
    :gap "14px"
    :margin "10px 0 0"
    :padding "0"
    :list-style "none"
   }]

  [:.uv-day
   {
    :display "flex"
    :flex-direction "column"
    :gap "3px"
    :padding "15px 16px 16px"
    :border "1px solid rgba(202, 220, 227, 0.7)"
    :border-radius "16px"
    :background "rgba(242, 250, 252, 0.55)"
   }]

  [:.uv-day-label
   {
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "10px"
    :letter-spacing "0.06em"
    :text-transform "uppercase"
   }]

  [:.uv-day-value
   {
    :font-family "var(--serif)"
    :font-size "26px"
    :font-weight "600"
    :line-height "1"
    :color "var(--ink)"
   }]

  [:.uv-day-level
   {
    :font-size "11px"
    :color "var(--muted)"
   }]

  [:.uv-day-track
   {
    :display "block"
    :height "4px"
    :margin-top "7px"
    :border-radius "999px"
    :background "var(--well)"
    :overflow "hidden"
   }]

  [".uv-day-track span"
   {
    :display "block"
    :height "100%"
    :border-radius "999px"
    :background "var(--muted)"
   }]

  [".uv-day-track .uv-low"
   {
    :background "#52B788"
   }]

  [".uv-day-track .uv-moderate"
   {
    :background "#D9B33A"
   }]

  [".uv-day-track .uv-high"
   {
    :background "#E28A3C"
   }]

  [".uv-day-track .uv-very-high"
   {
    :background "#C4523F"
   }]

  [".uv-day-track .uv-extreme"
   {
    :background "#8A5AA8"
   }]

  [".uv-day-track .uv-unavailable"
   {
    :background "var(--well)"
   }]

  [:.uv-window
   {
    :padding-left "12px"
    :border-left "3px solid var(--sun)"
    :font-weight "600"
    :color "var(--ink)"
   }]

  ;; ----------------------------------------------------------------- air
  [:.pollutants
   {
    :display "grid"
    :grid-template-columns "1fr 1fr"
    :gap "14px 16px"
    :margin "16px 0 0"
   }]

  [".pollutants dt"
   {
    :font-family "var(--mono)"
    :font-size "10px"
    :letter-spacing "0.06em"
    :text-transform "uppercase"
    :color "var(--muted)"
   }]

  [".pollutants dd"
   {
    :margin "2px 0 0"
    :font-family "var(--serif)"
    :font-size "18px"
    :font-weight "600"
    :color "var(--ink)"
   }]

  ;; --------------------------------------------------------------- badges
  [:.badge
   {
    :display "inline-flex"
    :align-items "center"
    :min-height "22px"
    :padding "3px 9px"
    :border-radius "999px"
    :font-family "var(--mono)"
    :font-size "10px"
    :font-weight "500"
    :letter-spacing "0.05em"
    :text-transform "uppercase"
    :line-height "1.2"
   }]

  [
   :.badge.uv-low
   :.badge.aq-good
   :.badge.dew-comfortable
   
   {
    :background "var(--tint-green)"
    :color "var(--ink-green)"
   }]

  [
   :.badge.uv-moderate
   :.badge.aq-moderate
   :.badge.dew-slightly-humid
   :.badge.risk-moderate
   
   {
    :background "var(--tint-amber)"
    :color "var(--ink-amber)"
   }]

  [
   :.badge.uv-high
   :.badge.aq-sensitive
   :.badge.dew-humid
   :.badge.risk-high
   
   {
    :background "var(--tint-orange)"
    :color "var(--ink-orange)"
   }]

  [
   :.badge.uv-very-high
   :.badge.aq-unhealthy
   :.badge.dew-very-humid
   :.badge.risk-severe
   
   {
    :background "var(--tint-red)"
    :color "var(--ink-red)"
   }]

  [:.badge.uv-extreme
   {
    :background "var(--tint-violet)"
    :color "var(--ink-violet)"
   }]

  [:.badge.aq-very-unhealthy
   {
    :background "var(--tint-purple)"
    :color "var(--ink-purple)"
   }]

  [:.badge.aq-hazardous
   {
    :background "var(--tint-maroon)"
    :color "var(--ink-maroon)"
   }]

  [:.badge.dew-dry
   {
    :background "var(--tint-blue)"
    :color "var(--ink-blue)"
   }]

  [:.badge.dew-muggy
   {
    :background "var(--tint-rose)"
    :color "var(--ink-rose)"
   }]

  [
   :.badge.uv-unavailable
   :.badge.aq-unavailable
   :.badge.dew-unavailable
   
   {
    :background "var(--well)"
    :color "var(--muted)"
   }]

  ;; ------------------------------------------------------------------ sun
  ;; Original arc (index.css .sun-panel-art … .promo-sun .sun-value): solar noon
  ;; and total daylight in the head, the bezier arc with the sun on the path at
  ;; the current position, and sunrise / sunset under the two ends.
  [:.sun-panel-art
   {
    :min-height "300px"
   }]

  [:.sun-panel-head
   {
    :display "flex"
    :align-items "flex-start"
    :justify-content "space-between"
    :gap "16px"
   }]

  [:.sun-now
   {
    :display "grid"
    :gap "2px"
   }]

  [:.sun-now-value
   {
    :font-family "var(--mono)"
    :font-size "10px"
    :text-transform "uppercase"
    :letter-spacing "0.08em"
    :color "var(--muted)"
   }]

  [:.sun-noon
   {
    :font-family "var(--serif)"
    :font-size "20px"
   }]

  [:.sun-total
   {
    :display "grid"
    :text-align "right"
   }]

  [".sun-total strong"
   {
    :font-family "var(--serif)"
    :font-size "27px"
    :letter-spacing "-0.02em"
   }]

  [".sun-total span"
   {
    :font-family "var(--mono)"
    :font-size "10px"
    :text-transform "uppercase"
    :letter-spacing "0.06em"
    :color "var(--muted)"
   }]

  [:.sun-arc
   {
    :position "relative"
    :height "clamp(148px, 42vw, 200px)"
    :margin "16px 6px 0"
   }]

  [:.sun-arc-svg
   {
    :position "absolute"
    :inset "0"
    :width "100%"
    :height "100%"
   }]

  [:.sun-arc-path
   {
    :stroke "var(--sun-fill)"
    :stroke-width "2.5"
    :stroke-linecap "round"
   }]

  [:.sun-horizon
   {
    :stroke "hsl(224 38% 18% / 0.18)"
    :stroke-width "1"
    :stroke-dasharray "3 4"
   }]

  [:.sun-dot
   {
    :position "absolute"
    :width "18px"
    :height "18px"
    :margin "-9px 0 0 -9px"
    :border-radius "50%"
    :background "radial-gradient(circle at 35% 30%, hsl(45 100% 74%), hsl(42 96% 55%))"
    :box-shadow "0 0 0 7px hsl(45 96% 62% / 0.22), 0 6px 16px hsl(42 96% 55% / 0.45)"
    :transition "left 1s cubic-bezier(0.22, 1, 0.36, 1), top 1s cubic-bezier(0.22, 1, 0.36, 1)"
   }]

  [:.sun-noon-tick
   {
    :position "absolute"
    :left "50%"
    :top "8%"
    :width "1px"
    :height "10px"
    :transform "translateX(-50%)"
    :background "hsl(42 96% 55% / 0.5)"
   }]

  [".promo-sun .sun-times"
   {
    :display "flex"
    :justify-content "space-between"
    :align-items "flex-end"
    :gap "12px"
    :margin-top "14px"
   }]

  [".promo-sun .sun-item"
   {
    :display "grid"
    :gap "2px"
   }]

  [".promo-sun .sun-item-end"
   {
    :text-align "right"
   }]

  [".promo-sun .sun-label"
   {
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
    :text-transform "uppercase"
    :letter-spacing "0.06em"
   }]

  [".promo-sun .sun-value"
   {
    :margin-top "3px"
    :font-family "var(--serif)"
    :font-size "17px"
   }]

  (stylesheet/at-media {:min-width "900px"}
    [:.sun-arc
     {
      :margin-left "40px"
      :margin-right "40px"
     }])

  ;; ------------------------------------------------------------- regional
  [:.regional-temp
   {
    :margin "6px 0 0"
    :font-family "var(--serif)"
    :font-size "46px"
    :font-weight "500"
    :letter-spacing "-0.04em"
    :line-height "1"
    :color "var(--ink)"
   }]

  ;; ---------------------------------------------------------------- risks
  [:.risks
   {
    :margin "0"
    :padding "0"
    :list-style "none"
   }]

  [:li.risk
   {
    :margin-top "14px"
    :padding "12px 14px 12px 16px"
    :border-left "4px solid var(--line)"
    :border-radius "0 14px 14px 0"
    :background "rgba(255, 255, 255, 0.55)"
   }]

  ["li.risk.risk-moderate"
   {
    :border-left-color "var(--chip-amber)"
   }]

  ["li.risk.risk-high"
   {
    :border-left-color "var(--chip-orange)"
   }]

  ["li.risk.risk-severe"
   {
    :border-left-color "var(--chip-red)"
   }]

  ["li.risk p"
   {
    :margin "4px 0 0"
   }]

  ["li.risk p:first-child"
   {
    :margin-top "0"
   }]

  ;; ---------------------------------------------------------------- icons
  [:.icon
   {
    :width "1.25em"
    :height "1.25em"
   }]

  [:.tone-sun
   {
    :color "var(--sun-fill)"
   }]

  [:.tone-rain
   {
    :color "var(--rain)"
   }]

  [:.tone-snow
   {
    :color "var(--snow-fill)"
   }]

  [:.tone-storm
   {
    :color "var(--storm-fill)"
   }]

  [:.tone-muted
   {
    :color "var(--muted)"
   }]

  [:.icon-cup
   {
    :width "1em"
    :height "1em"
   }]

  ;; --------------------------------------------------------------- states
  [:.status
   {
    :margin "18px 0 0"
    :color "var(--muted)"
    :font-size "13px"
   }]

  [:.status-error
   {
    :margin "18px 0 0"
    :color "var(--peak)"
    :font-size "13px"
    :font-weight "600"
   }]

  ;; --------------------------------------------------------------- footer
  [:.site-footer
   {
    :display "flex"
    :align-items "center"
    :justify-content "space-between"
    :gap "14px"
    :margin-top "45px"
    :padding-bottom "calc(52px + env(safe-area-inset-bottom, 0px))"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
    :letter-spacing "0.04em"
    :text-transform "uppercase"
   }]

  [:.version
   {
    :margin "0"
   }]

  [:.footer-links
   {
    :display "flex"
    :flex-wrap "wrap"
    :gap "6px 18px"
    :align-items "center"
   }]

  [".site-footer a"
   {
    :display "inline-flex"
    :align-items "center"
    :gap "6px"
    :min-height "44px"
    :min-width "44px"
    :color "var(--accent)"
    :text-decoration "none"
   }]

  [".site-footer a:hover"
   {
    :text-decoration "underline"
    :text-underline-offset "3px"
   }]

  ;; -------------------------------------------------------------- privacy
  [:.privacy
   {
    :max-width "880px"
    :margin "0 auto"
    :padding "calc(26px + env(safe-area-inset-top, 0px)) max(20px, env(safe-area-inset-right, 0px)) calc(60px + env(safe-area-inset-bottom, 0px)) max(20px, env(safe-area-inset-left, 0px))"
   }]

  [".privacy h1"
   {
    :font-family "var(--serif)"
    :font-size "clamp(32px, 5vw, 46px)"
    :font-weight "600"
    :letter-spacing "-0.04em"
    :line-height "1.05"
   }]

  [".privacy h2"
   {
    :margin-top "32px"
    :margin-bottom "0"
    :font-family "var(--serif)"
    :font-size "21px"
    :font-weight "600"
    :letter-spacing "-0.02em"
   }]

  [
   ".privacy p"
   ".privacy li"
   
   {
    :font-size "14px"
    :line-height "1.65"
   }]

  [".privacy a"
   {
    :color "var(--accent)"
   }]

  [".privacy code"
   {
    :font-family "var(--mono)"
    :font-size "12px"
   }]

  [:.privacy-brand
   {
    :display "flex"
    :align-items "center"
    :gap "12px"
    :margin "0 0 18px"
   }]

  [".privacy-brand a"
   {
    :color "var(--ink)"
    :font-family "var(--serif)"
    :font-size "22px"
    :font-weight "600"
    :letter-spacing "-0.035em"
    :text-decoration "none"
   }]

  [:.privacy-lang
   {
    :display "flex"
    :flex-wrap "wrap"
    :gap "8px"
    :margin "16px 0 28px"
   }]

  [".privacy-lang a"
   {
    :padding "6px 13px"
    :border "1px solid var(--line)"
    :border-radius "999px"
    :background "var(--card-translucent)"
    :color "var(--accent)"
    :font-size "12px"
    :font-weight "600"
    :text-decoration "none"
   }]

  [".privacy-lang a[aria-current=\"page\"]"
   {
    :border-color "transparent"
    :background "var(--sun)"
    :color "#43310A"
   }]

  [:.disclaimer
   {
    :margin-top "18px"
    :padding "14px 16px"
    :border "1px solid var(--line)"
    :border-radius "16px"
    :background "rgba(255, 255, 255, 0.6)"
   }]

  ;; ------------------------------------------------------------ responsive
  ;; ===================================================== P2 — seven sections
  ;; Rules below are the original React components (index.css), with the token
  ;; names mapped onto this stylesheet: the paired row, The useful bits, A look
  ;; ahead, Regional comparison, the Temperature chart, and the UV / AQI cards.
  [:.pair-card
   {
    :display "grid"
    :grid-template-columns "1fr"
    :padding "18px 16px"
    :border-radius "34px"
    :border "1px solid rgba(202, 220, 227, 0.65)"
    :background "linear-gradient(180deg, hsl(205 62% 97%) 0%, hsl(0 0% 100% / 0.96) 46%)"
    :box-shadow "0 30px 56px -36px hsl(210 45% 22% / 0.5), 0 10px 24px -18px hsl(210 45% 22% / 0.28)"
   }]

  [".pair-card > section"
   {
    :min-width "0"
   }]

  [".pair-card > section + section"
   {
    :margin-top "18px"
    :padding-top "18px"
    :border-top "1px solid rgba(202, 220, 227, 0.7)"
   }]

  [".pair-card .panel"
   {
    :border "0"
    :background "transparent"
    :box-shadow "none"
    :padding "0"
   }]

  ;; The original `.panel` surface: the glass card the four panels sit on.
  ;; (The nine-section layout stretched `.card` instead; P2 components use the
  ;; original class name, so it needs the original surface here.)
  [:.panel
   {
    :border "1px solid var(--line)"
    :border-radius "var(--panel-radius)"
    :background "var(--card-translucent)"
    :box-shadow "var(--shadow-panel)"
    :backdrop-filter "blur(10px)"
    :-webkit-backdrop-filter "blur(10px)"
   }]

  ;; Inside the paired row the regional section is a column, not a full-width
  ;; band: .micro-wide would otherwise span both columns and force a second row.
  [".pair-card > .micro-wide"
   {
    :grid-column "auto"
   }]

  [:.details-wide
   {
    :grid-column "1 / -1"
   }]

  [:.uv-wide
   {
    :grid-column "1 / -1"
   }]

  [:.air-wide
   {
    :grid-column "1 / -1"
   }]

  [:.micro-wide
   {
    :grid-column "1 / -1"
   }]

  ;; --- The useful bits -------------------------------------------------
  [:.details-panel
   {
    :padding "16px"
   }]

  [:.detail-grid
   {
    :display "grid"
    :grid-template-columns "1fr"
    :gap "12px"
   }]

  [:.detail
   {
    :min-height "0"
    :padding "15px 16px"
    :border "1px solid rgba(202, 220, 227, 0.65)"
    :border-radius "18px"
    :background "hsl(0 0% 100% / 0.72)"
   }]

  [:.detail-icon
   {
    :color "var(--accent)"
    :margin-bottom "14px"
   }]

  [".detail-icon .icon"
   {
    :width "17px"
    :height "17px"
   }]

  [:.detail-label
   {
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
    :letter-spacing "0.06em"
    :text-transform "uppercase"
   }]

  [:.detail-value
   {
    :margin-top "5px"
    :font-family "var(--serif)"
    :font-size "20px"
    :font-weight "600"
   }]

  [:.detail-sub
   {
    :color "var(--muted)"
    :font-size "11px"
   }]

  [:.detail-dew
   {
    :display "grid"
    :grid-template-columns "minmax(0, 1fr) 112px"
    :gap "14px"
    :align-items "stretch"
   }]

  [:.dew-main
   {
    :min-width "0"
   }]

  [:.dew-scale
   {
    :position "relative"
    :display "grid"
    :grid-template-columns "8px minmax(0, 1fr)"
    :gap "8px"
    :min-height "156px"
   }]

  [:.dew-scale-track
   {
    :position "relative"
    :display "flex"
    :flex-direction "column"
    :border-radius "999px"
    :background "var(--well)"
   }]

  [:.dew-scale-seg
   {
    :display "block"
    :min-height "0"
   }]

  [:.dew-scale-seg:first-child
   {
    :border-radius "999px 999px 0 0"
   }]

  [:.dew-scale-seg:last-child
   {
    :border-radius "0 0 999px 999px"
   }]

  [:.dew-band-dry
   {
    :background "hsl(199 72% 82%)"
   }]

  [:.dew-band-comfortable
   {
    :background "hsl(157 45% 76%)"
   }]

  [:.dew-band-slightly-humid
   {
    :background "hsl(48 82% 74%)"
   }]

  [:.dew-band-humid
   {
    :background "hsl(28 82% 74%)"
   }]

  [:.dew-band-very-humid
   {
    :background "hsl(12 76% 75%)"
   }]

  [:.dew-band-muggy
   {
    :background "hsl(350 56% 74%)"
   }]

  [:.dew-scale-marker
   {
    :position "absolute"
    :left "50%"
    :width "16px"
    :height "16px"
    :margin-top "-8px"
    :transform "translateX(-50%)"
    :border-radius "50%"
    :background "hsl(0 0% 100%)"
    :border "3px solid var(--accent)"
    :box-shadow "0 2px 8px hsl(210 45% 22% / 0.35)"
    :transition "top 0.9s cubic-bezier(0.22, 1, 0.36, 1)"
   }]

  [:.dew-scale-labels
   {
    :position "relative"
   }]

  [:.dew-scale-label
   {
    :position "absolute"
    :left "0"
    :transform "translateY(-50%)"
    :font-family "var(--mono)"
    :font-size "8.5px"
    :letter-spacing "0.01em"
    :color "var(--muted)"
    :white-space "nowrap"
   }]

  [:.dew-pill
   {
    :display "inline-flex"
    :padding "3px 7px"
    :border-radius "999px"
    :font-family "var(--mono)"
    :font-size "9px"
    :font-weight "500"
    :letter-spacing "0.03em"
    :text-transform "uppercase"
   }]

  [
   :.dew-pill.dew-dry
   :.dew-pill.dew-comfortable
   
   {
    :color "hsl(157 46% 28%)"
    :background "hsl(157 48% 78% / 0.42)"
   }]

  [:.dew-pill.dew-slightly-humid
   {
    :color "hsl(37 71% 35%)"
    :background "hsl(44 88% 67% / 0.58)"
   }]

  [:.dew-pill.dew-humid
   {
    :color "hsl(21 71% 37%)"
    :background "hsl(25 85% 67% / 0.6)"
   }]

  [:.dew-pill.dew-very-humid
   {
    :color "hsl(350 62% 36%)"
    :background "hsl(350 72% 78% / 0.5)"
   }]

  [:.dew-pill.dew-muggy
   {
    :color "hsl(9 69% 38%)"
    :background "hsl(10 77% 67% / 0.58)"
   }]

  [:.dew-pill.dew-unavailable
   {
    :color "var(--muted)"
    :background "var(--well)"
   }]

  [:.dew-explainer
   {
    :margin "10px 0 0"
    :color "var(--muted)"
    :font-size "11px"
    :line-height "1.45"
   }]

  ;; --- A look ahead ----------------------------------------------------
  [:.forecast-panel
   {
    :padding "12px"
   }]

  [:.day-row
   {
    :display "grid"
    :grid-template-columns "minmax(70px, 1fr) 45px minmax(76px, 1fr) 80px"
    :align-items "center"
    :gap "10px"
    :min-height "65px"
    :border-bottom "1px solid rgba(202, 220, 227, 0.72)"
   }]

  [:.day-row:last-child
   {
    :border-bottom "0"
   }]

  [:.day-name
   {
    :font-size "12px"
    :font-weight "700"
   }]

  [:.day-date
   {
    :display "block"
    :margin-top "3px"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
    :font-weight "400"
   }]

  [:.day-icon
   {
    :justify-self "center"
    :color "var(--accent)"
   }]

  [".day-icon .icon"
   {
    :width "21px"
    :height "21px"
   }]

  [:.temps
   {
    :display "flex"
    :gap "8px"
    :align-items "baseline"
   }]

  [:.high
   {
    :font-family "var(--serif)"
    :font-size "18px"
    :font-weight "600"
   }]

  [:.low
   {
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "11px"
   }]

  [:.rain-chance
   {
    :color "var(--accent)"
    :font-family "var(--mono)"
    :font-size "10px"
    :text-align "right"
   }]

  ;; --- Regional comparison ---------------------------------------------
  [:.micro-panel
   {
    :padding "0 20px 18px"
    :overflow "hidden"
   }]

  [:.micro-intro
   {
    :display "flex"
    :align-items "flex-start"
    :justify-content "space-between"
    :gap "14px"
    :padding "16px 0"
    :border-bottom "1px solid rgba(202, 220, 227, 0.8)"
   }]

  [".micro-intro p"
   {
    :max-width "620px"
    :margin "0"
    :color "var(--muted)"
    :font-size "11px"
    :line-height "1.45"
   }]

  [".micro-intro strong"
   {
    :flex "0 0 auto"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "11px"
    :font-weight "500"
   }]

  [:.micro-rows
   {
    :display "grid"
    :grid-template-columns "repeat(3, minmax(0, 1fr))"
    :gap "12px"
    :padding-top "15px"
   }]

  [:.micro-row
   {
    :position "relative"
    :min-width "0"
    :padding "14px"
    :border "1px solid var(--line)"
    :border-radius "15px"
    :background "rgba(242, 250, 252, 0.8)"
   }]

  [:.micro-metric
   {
    :display "flex"
    :align-items "center"
    :gap "7px"
    :color "var(--accent)"
   }]

  [".micro-metric .icon"
   {
    :width "17px"
    :height "17px"
   }]

  [".micro-metric strong"
   {
    :color "var(--ink)"
    :font-size "11px"
   }]

  [:.micro-value-group
   {
    :display "grid"
    :grid-template-columns "repeat(2, minmax(0, 1fr))"
    :gap "12px"
    :margin-top "15px"
   }]

  [".micro-value-group span"
   {
    :min-width "0"
    :display "flex"
    :flex-direction "column"
    :gap "4px"
   }]

  [".micro-value-group small"
   {
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
    :text-transform "uppercase"
   }]

  ;; The original clips comparison values with `overflow: hidden` + ellipsis on a
  ;; 63.6px column, which truncates "0.2 mm" by 2px in both apps. The values are
  ;; short by design, so let them paint into the 12px column gap instead of
  ;; showing an ellipsis. Typography, size and spacing are unchanged.
  [".micro-value-group b"
   {
    :overflow "visible"
    :color "var(--ink)"
    :font-family "var(--serif)"
    :font-size "18px"
    :font-weight "600"
    :text-overflow "clip"
    :white-space "nowrap"
   }]

  [:.micro-delta
   {
    :display "inline-flex"
    :align-items "center"
    :gap "3px"
    :margin-top "13px"
    :color "var(--accent)"
    :font-family "var(--mono)"
    :font-size "9px"
   }]

  [".micro-delta .icon"
   {
    :width "13px"
    :height "13px"
   }]

  [:.micro-delta-amber
   {
    :color "hsl(37 71% 35%)"
   }]

  ;; --- Temperature chart -----------------------------------------------
  [:.temp-chart
   {
    :position "relative"
    :height "clamp(142px, 38vw, 192px)"
    :margin-top "4px"
   }]

  [:.temp-chart-svg
   {
    :position "absolute"
    :inset "0"
    :width "100%"
    :height "100%"
   }]

  [:.temp-line
   {
    :stroke "var(--accent)"
    :stroke-width "2"
    :stroke-linecap "round"
    :stroke-linejoin "round"
   }]

  [:.temp-dot
   {
    :position "absolute"
    :width "9px"
    :height "9px"
    :margin "-4.5px 0 0 -4.5px"
    :border "2px solid var(--card)"
    :border-radius "50%"
    :background "var(--accent)"
    :box-shadow "0 0 0 3px rgba(34, 108, 155, 0.16)"
   }]

  [:.temp-value
   {
    :position "absolute"
    :transform "translate(-50%, -170%)"
    :font-family "var(--serif)"
    :font-size "15px"
    :font-weight "600"
    :color "var(--ink)"
   }]

  [:.temp-icon
   {
    :position "absolute"
    :top "2px"
    :transform "translateX(-50%)"
    :color "rgba(34, 108, 155, 0.72)"
   }]

  [".temp-icon .icon"
   {
    :width "14px"
    :height "14px"
   }]

  [:.temp-times
   {
    :display "flex"
    :justify-content "space-between"
    :margin-top "10px"
    :gap "4px"
   }]

  [:.temp-time
   {
    :min-width "0"
    :font-family "var(--mono)"
    :font-size "10px"
    :color "var(--muted)"
    :text-align "center"
   }]

  ;; --- Sun on your skin (UV) --------------------------------------------
  [:.uv-panel
   {
    :padding "24px 26px 26px"
   }]

  [:.uv-hero
   {
    :display "flex"
    :align-items "flex-start"
    :justify-content "space-between"
    :gap "28px"
   }]

  [:.uv-now
   {
    :min-width "0"
   }]

  [:.uv-kicker
   {
    :display "block"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
    :letter-spacing "0.07em"
    :text-transform "uppercase"
   }]

  [:.uv-score-line
   {
    :display "flex"
    :align-items "center"
    :gap "12px"
    :margin-top "6px"
   }]

  [".uv-score-line strong"
   {
    :font-family "var(--serif)"
    :font-size "54px"
    :font-weight "500"
    :line-height "0.9"
   }]

  [:.uv-score.uv-low
   {
    :color "hsl(157 46% 28%)"
   }]

  [:.uv-score.uv-moderate
   {
    :color "hsl(37 71% 32%)"
   }]

  [:.uv-score.uv-high
   {
    :color "hsl(21 71% 34%)"
   }]

  [:.uv-score.uv-very-high
   {
    :color "hsl(9 69% 36%)"
   }]

  [:.uv-score.uv-extreme
   {
    :color "hsl(324 52% 36%)"
   }]

  [:.uv-score.uv-unavailable
   {
    :color "var(--ink)"
   }]

  [:.uv-badge
   {
    :display "inline-flex"
    :padding "5px 10px"
    :border-radius "999px"
    :color "var(--muted)"
    :background "var(--well)"
    :font-family "var(--mono)"
    :font-size "10px"
    :font-weight "500"
    :text-transform "uppercase"
    :letter-spacing "0.05em"
   }]

  [:.uv-badge.uv-low
   {
    :color "hsl(157 46% 28%)"
    :background "hsl(157 48% 74% / 0.4)"
   }]

  [:.uv-badge.uv-moderate
   {
    :color "hsl(37 71% 32%)"
    :background "hsl(44 88% 67% / 0.5)"
   }]

  [:.uv-badge.uv-high
   {
    :color "hsl(21 71% 34%)"
    :background "hsl(25 85% 67% / 0.5)"
   }]

  [
   :.uv-badge.uv-very-high
   :.uv-badge.uv-extreme
   
   {
    :color "hsl(9 69% 36%)"
    :background "hsl(10 77% 67% / 0.5)"
   }]

  [:.uv-advice
   {
    :max-width "430px"
    :margin "10px 0 0"
    :color "var(--muted)"
    :font-size "12px"
    :line-height "1.5"
   }]

  [:.uv-window-note
   {
    :max-width "430px"
    :margin "8px 0 0"
    :color "var(--ink)"
    :font-size "12px"
    :font-weight "600"
    :line-height "1.45"
   }]

  [:.uv-window-note-quiet
   {
    :color "var(--muted)"
    :font-weight "500"
   }]

  [:.uv-peak-inline
   {
    :flex "0 0 auto"
    :margin-left "6px"
    :padding "18px 0 6px 26px"
    :border-left "1px solid rgba(202, 220, 227, 0.8)"
    :text-align "right"
   }]

  [".uv-peak-inline > span"
   {
    :display "block"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
    :letter-spacing "0.07em"
    :text-transform "uppercase"
   }]

  [".uv-peak-inline strong"
   {
    :display "block"
    :margin-top "4px"
    :font-family "var(--serif)"
    :font-size "18px"
    :line-height "1"
   }]

  [".uv-peak-inline small"
   {
    :display "block"
    :margin-top "3px"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
   }]

  [:.uv-subheading
   {
    :display "flex"
    :justify-content "space-between"
    :margin "24px 0 12px"
    :padding-top "18px"
    :border-top "1px solid rgba(202, 220, 227, 0.7)"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
    :letter-spacing "0.07em"
    :text-transform "uppercase"
   }]

  [:.uv-hours
   {
    :display "grid"
    :grid-template-columns "repeat(5, minmax(0, 1fr))"
    :gap "0"
   }]

  [:.uv-hour
   {
    :display "flex"
    :flex-direction "column"
    :align-items "center"
    :gap "6px"
    :padding "12px 6px"
    :color "var(--muted)"
   }]

  [".uv-hour + .uv-hour"
   {
    :border-left "1px solid rgba(202, 220, 227, 0.7)"
   }]

  [".uv-hour span"
   {
    :font-family "var(--mono)"
    :font-size "9px"
   }]

  [".uv-hour strong"
   {
    :font-family "var(--serif)"
    :font-size "19px"
    :font-weight "600"
   }]

  [:.uv-day-bar
   {
    :width "100%"
    :height "5px"
    :margin-top "12px"
    :border-radius "999px"
    :background "rgba(220, 237, 242, 0.9)"
    :overflow "hidden"
   }]

  [".uv-day-bar i"
   {
    :display "block"
    :height "100%"
    :border-radius "inherit"
   }]

  [".uv-day-bar .uv-low"
   {
    :background "hsl(157 46% 55%)"
   }]

  [".uv-day-bar .uv-moderate"
   {
    :background "hsl(44 76% 55%)"
   }]

  [".uv-day-bar .uv-high"
   {
    :background "hsl(25 80% 58%)"
   }]

  [".uv-day-bar .uv-very-high"
   {
    :background "hsl(9 62% 52%)"
   }]

  [".uv-day-bar .uv-extreme"
   {
    :background "hsl(324 52% 52%)"
   }]

  ;; --- Air around you ---------------------------------------------------
  [:.air-hero
   {
    :display "flex"
    :align-items "flex-start"
    :justify-content "space-between"
    :gap "28px"
   }]

  [:.air-now
   {
    :flex "0 0 auto"
   }]

  [:.air-kicker
   {
    :display "block"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
    :letter-spacing "0.07em"
    :text-transform "uppercase"
   }]

  [:.air-score-line
   {
    :display "flex"
    :align-items "center"
    :gap "12px"
    :margin-top "6px"
   }]

  [".air-score-line strong"
   {
    :font-family "var(--serif)"
    :font-size "54px"
    :font-weight "500"
    :line-height "0.9"
   }]

  [:.air-score.aqi-good
   {
    :color "#3FB98A"
   }]

  [:.air-score.aqi-moderate
   {
    :color "hsl(37 76% 40%)"
   }]

  [:.air-score.aqi-sensitive
   {
    :color "hsl(21 71% 45%)"
   }]

  [:.air-score.aqi-unhealthy
   {
    :color "hsl(9 58% 45%)"
   }]

  [:.air-score.aqi-very-unhealthy
   {
    :color "hsl(272 55% 45%)"
   }]

  [:.air-score.aqi-hazardous
   {
    :color "hsl(0 45% 35%)"
   }]

  [:.air-badge
   {
    :display "inline-flex"
    :padding "5px 10px"
    :border-radius "999px"
    :color "var(--muted)"
    :background "var(--well)"
    :font-family "var(--mono)"
    :font-size "10px"
    :font-weight "500"
    :text-transform "uppercase"
    :letter-spacing "0.05em"
   }]

  [:.air-badge.aq-good
   {
    :color "hsl(157 46% 28%)"
    :background "hsl(157 48% 74% / 0.4)"
   }]

  [:.air-badge.aq-moderate
   {
    :color "hsl(37 71% 32%)"
    :background "hsl(44 88% 67% / 0.5)"
   }]

  [:.air-badge.aq-sensitive
   {
    :color "hsl(21 71% 34%)"
    :background "hsl(25 85% 67% / 0.5)"
   }]

  [:.air-badge.aq-unhealthy
   {
    :color "hsl(9 69% 36%)"
    :background "hsl(10 77% 67% / 0.5)"
   }]

  [:.air-badge.aq-very-unhealthy
   {
    :color "hsl(272 55% 38%)"
    :background "hsl(272 60% 80% / 0.45)"
   }]

  [:.air-badge.aq-hazardous
   {
    :color "hsl(0 45% 30%)"
    :background "hsl(0 30% 70% / 0.5)"
   }]

  [:.air-context-line
   {
    :max-width "520px"
    :margin "5px 0 0"
    :color "var(--ink)"
    :font-size "12.5px"
    :line-height "1.55"
   }]

  [:.air-scape-row-placeholder
   {
    :display "none"
   }]

  (stylesheet/at-media {:min-width "900px"}
    [:.pair-card
     {
      :grid-template-columns "repeat(2, minmax(0, 1fr))"
      :column-gap "26px"
     }]

    [".pair-card > section + section"
     {
      :margin-top "0"
      :padding-top "0"
      :border-top "0"
      :border-left "1px solid rgba(202, 220, 227, 0.7)"
      :padding-left "26px"
     }]

    [:.detail-grid
     {
      :grid-template-columns "minmax(0, 1fr) minmax(0, 1.35fr)"
     }])

  ;; --- UV outlook + AQI scale details -----------------------------------
  [:.uv-day-name
   {
    :color "var(--ink)"
    :font-size "12px"
    :font-weight "700"
   }]

  [:.uv-day-score
   {
    :margin-top "6px"
    :font-family "var(--serif)"
    :font-size "29px"
    :font-weight "600"
    :line-height "1"
    :color "var(--ink)"
   }]

  [:.uv-day-score.uv-low
   {
    :color "hsl(157 46% 28%)"
   }]

  [:.uv-day-score.uv-moderate
   {
    :color "hsl(37 71% 32%)"
   }]

  [:.uv-day-score.uv-high
   {
    :color "hsl(21 71% 34%)"
   }]

  [:.uv-day-score.uv-very-high
   {
    :color "hsl(9 69% 36%)"
   }]

  [:.uv-day-score.uv-extreme
   {
    :color "hsl(324 52% 36%)"
   }]

  [:.air-scale-row
   {
    :margin-top "18px"
   }]

  [:.air-scale
   {
    :position "relative"
    :display "flex"
    :height "6px"
    :border-radius "999px"
   }]

  [:.air-scale-segment
   {
    :height "100%"
   }]

  [:.air-scale-good
   {
    :width "33.33%"
    :border-radius "999px 0 0 999px"
    :background "#3FB98A"
   }]

  [:.air-scale-moderate
   {
    :width "33.34%"
    :background "#E8B93F"
   }]

  [:.air-scale-sensitive
   {
    :width "33.33%"
    :border-radius "0 999px 999px 0"
    :background "#E8763F"
   }]

  [:.air-marker
   {
    :position "absolute"
    :top "50%"
    :width "13px"
    :height "13px"
    :transform "translate(-50%, -50%)"
   }]

  [".air-marker i"
   {
    :position "absolute"
    :inset "2px"
    :display "block"
    :border "2px solid var(--card)"
    :border-radius "50%"
    :box-shadow "0 0 0 1px var(--line)"
    :background "var(--muted)"
   }]

  [".air-marker-current i"
   {
    :inset "1px"
    :border-width "3px"
   }]

  [".air-marker i.aq-good"
   {
    :background "#3FB98A"
   }]

  [".air-marker i.aq-moderate"
   {
    :background "#E8B93F"
   }]

  [".air-marker i.aq-sensitive"
   {
    :background "#E8763F"
   }]

  [".air-marker i.aq-unhealthy"
   {
    :background "var(--chip-red)"
   }]

  [".air-marker i.aq-very-unhealthy"
   {
    :background "var(--chip-purple)"
   }]

  [".air-marker i.aq-hazardous"
   {
    :background "var(--chip-maroon)"
   }]

  [".air-marker-who i"
   {
    :background "#E8B93F"
   }]

  [".air-marker-city i"
   {
    :background "#E8763F"
   }]

  [:.air-marker-current
   {
    :transition "left 0.9s cubic-bezier(0.22, 1, 0.36, 1)"
   }]

  [:.air-scale-axis
   {
    :display "flex"
    :justify-content "space-between"
    :margin-top "7px"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
   }]

  [:.air-stats
   {
    :display "grid"
    :grid-template-columns "repeat(4, minmax(0, 1fr))"
    :margin-top "18px"
   }]

  [:.air-stat
   {
    :min-width "0"
    :padding "2px 16px"
    :border-left "1px solid rgba(202, 220, 227, 0.7)"
   }]

  [:.air-stat:first-child
   {
    :border-left "0"
    :padding-left "0"
   }]

  [:.air-stat-label
   {
    :display "block"
    :color "var(--ink)"
    :font-family "var(--mono)"
    :font-size "10px"
    :font-weight "500"
    :letter-spacing "0.05em"
   }]

  [".air-stat strong"
   {
    :display "block"
    :margin-top "6px"
    :font-family "var(--serif)"
    :font-size "24px"
    :line-height "1"
   }]

  [".air-stat em"
   {
    :margin-left "4px"
    :color "var(--muted)"
    :font-family "var(--mono)"
    :font-size "9px"
    :font-style "normal"
   }]

  [".air-stat small"
   {
    :display "block"
    :margin-top "4px"
    :color "var(--muted)"
    :font-size "11px"
   }]

  ;; ====================================================== P3 — brand + bar
  ;; The original TopBar and LocationSearch (index.css .topbar … .icon-button),
  ;; with this app's 44px minimum target size kept on the three controls.
  [:.topbar
   {
    :display "flex"
    :align-items "center"
    :justify-content "space-between"
    :gap "24px"
    :margin-bottom "clamp(35px, 6vw, 72px)"
   }]

  [:.brand
   {
    :display "flex"
    :align-items "center"
    :gap "12px"
    :min-width "0"
    :color "var(--ink)"
   }]

  [:.brand-mark
   {
    :width "38px"
    :height "38px"
    :display "grid"
    :place-items "center"
    :flex "none"
   }]

  [".brand-mark img"
   {
    :width "100%"
    :height "100%"
    :display "block"
   }]

  [:.brand-name
   {
    :margin "0"
    :font-family "var(--serif)"
    :font-size "22px"
    :font-weight "600"
    :letter-spacing "-0.035em"
    :line-height "1.1"
    :color "var(--ink)"
   }]

  [:h1.brand-name
   {
    :font-size "28px"
   }]

  [:.brand-note
   {
    :margin "2px 0 0 3px"
    :color "var(--muted)"
    :font-size "10px"
    :font-weight "700"
    :letter-spacing "0.15em"
    :text-transform "uppercase"
   }]

  [:.top-actions
   {
    :display "flex"
    :align-items "center"
    :gap "10px"
   }]

  [:.locale-select-wrap
   {
    :position "relative"
    :display "inline-flex"
   }]

  [:.locale-select
   {
    :padding "6px 10px"
    :border "1px solid var(--line)"
    :border-radius "999px"
    :color "var(--accent)"
    :background "rgba(242, 250, 252, 0.36)"
    :font-family "var(--mono)"
    :font-size "11px"
    :cursor "pointer"
   }]

  [:.locale-select:focus-visible
   {
    :outline "2px solid rgba(34, 108, 155, 0.8)"
    :outline-offset "2px"
   }]

  [:.unit-switch
   {
    :display "flex"
    :padding "4px"
    :background "rgba(242, 250, 252, 0.7)"
    :border "1px solid var(--line)"
    :border-radius "999px"
   }]

  [:.unit-button
   {
    :min-width "44px"
    :min-height "44px"
    :padding "7px 9px"
    :border "0"
    :border-radius "999px"
    :color "var(--muted)"
    :background "transparent"
    :font-family "var(--mono)"
    :font-size "12px"
    :cursor "pointer"
    :transition "background 0.2s ease, color 0.2s ease"
   }]

  [:.unit-button:hover
   {
    :color "var(--ink)"
    :background "var(--well)"
   }]

  [:.unit-button.active
   {
    :color "#43310A"
    :background "var(--sun)"
    :font-weight "500"
   }]

  [:.icon-button
   {
    :width "44px"
    :height "44px"
    :display "grid"
    :place-items "center"
    :border "1px solid var(--line)"
    :border-radius "50%"
    :background "rgba(242, 250, 252, 0.72)"
    :color "var(--muted)"
    :cursor "pointer"
   }]

  [:.icon-button:hover
   {
    :color "var(--accent)"
    :background "var(--card)"
   }]

  [".icon-button .icon"
   {
    :width "17px"
    :height "17px"
   }]

  [:.sr-only
   {
    :position "absolute"
    :width "1px"
    :height "1px"
    :padding "0"
    :margin "-1px"
    :overflow "hidden"
    :clip "rect(0, 0, 0, 0)"
    :white-space "nowrap"
    :border "0"
   }]

  ;; Search: the original field with the magnifier inside it.
  [:.location-search
   {
    :position "relative"
    :flex "1 1 100%"
    :min-width "0"
    :max-width "560px"
   }]

  [:.location-search-field
   {
    :display "flex"
    :align-items "center"
    :gap "8px"
    :min-height "44px"
    :padding "9px 14px"
    :border "1px solid var(--control-line)"
    :border-radius "999px"
    :color "var(--muted)"
    :background "var(--card)"
   }]

  [:.location-search-field:focus-within
   {
    :outline "2px solid rgba(34, 108, 155, 0.8)"
    :outline-offset "2px"
   }]

  [".location-search-field .icon"
   {
    :width "16px"
    :height "16px"
    :flex "none"
   }]

  [".location-search-field input"
   {
    :flex "1"
    :min-width "0"
    :border "0"
    :padding "0"
    :background "transparent"
    :color "var(--ink)"
    :font-size "12px"
    :font-weight "600"
    :outline outline-none-token
   }]

  [".location-search-field input::placeholder"
   {
    :color "var(--muted)"
    :font-weight "500"
   }]

  ;; neutralise the nine-section field chrome, now that the wrapper owns it
  [".search input"
   {
    :min-height "0"
    :border "0"
    :padding "0"
    :background "transparent"
   }]

  [:.local-button
   {
    :display "inline-flex"
    :align-items "center"
    :gap "7px"
    :margin-top "15px"
    :min-height "44px"
    :padding "9px 14px"
    :border "1px solid rgba(202, 220, 227, 0.6)"
    :border-radius "999px"
    :color "var(--accent)"
    :background "rgba(242, 250, 252, 0.5)"
    :font-size "12px"
    :font-weight "600"
    :cursor "pointer"
    :transition "background 0.2s ease, transform 0.2s ease"
   }]

  ;; The original's button is inline-flex and never shrinks; the search is the
  ;; flexible child. Without this the button loses 5px at 768 and its label
  ;; wraps to two lines.
  [".hero-actions .local-button"
   {
    :margin-top "0"
    :flex "0 0 auto"
   }]

  [".local-button .icon"
   {
    :width "16px"
    :height "16px"
   }]

  [:.local-button:hover
   {
    :background "rgba(242, 250, 252, 0.6)"
   }]

  [:.local-button:disabled
   {
    :opacity "0.6"
    :cursor "progress"
   }]

  (stylesheet/at-media {:max-width "800px"}
    [:.topbar
     {
      :margin-top "19px"
      :padding-top "0"
     }]

    [
     :.hero-grid
     :.content-grid
     
     {
      :grid-template-columns "1fr"
     }]

    [:.temp-block
     {
      :justify-content "flex-start"
      :margin-top "38px"
      :padding-top "0"
     }]

    [:.hero-temp
     {
      :font-size "clamp(108px, 31vw, 170px)"
     }]

    [:.content-grid
     {
      :margin-top "53px"
     }]

    [:.micro-intro
     {
      :flex-wrap "wrap"
     }]

    [:.micro-rows
     {
      :grid-template-columns "1fr"
     }])

  (stylesheet/at-media {:max-width "520px"}
    [
     :.topbar
     :.page
     
     {
      :padding-inline "max(20px, env(safe-area-inset-left))"
      :padding-right "max(20px, env(safe-area-inset-right))"
     }]

    [:.topbar
     {
      :margin-top "calc(19px + env(safe-area-inset-top, 0px))"
      :flex-wrap "wrap"
      :align-items "center"
      :gap "14px"
      :margin-bottom "30px"
     }]

    [:.brand
     {
      :flex "1 1 auto"
     }]

    [:.brand-note
     {
      :display "none"
     }]

    [:.place-name
     {
      :font-size "clamp(36px, 12vw, 52px)"
     }]

    [:.hero-temp
     {
      :font-size "clamp(84px, 26vw, 118px)"
     }]

    [:.temp-block
     {
      :margin-top "34px"
     }]

    [:.hero-actions
     {
      :gap "10px 8px"
     }]

    [:.btn
     {
      :min-height "44px"
      :padding "10px 15px"
      :font-size "12px"
     }]

    [:.content-grid
     {
      :gap "24px"
      :margin-top "46px"
     }]

    ;; The mobile tightening applies to standard panels only.
    ;; Promo cards retain their original padding at every width.
    [".card:not(.promo-card)"
     {
      :padding "16px 15px 18px"
     }]

    [:.day
     {
      :grid-template-columns "1.1rem minmax(4rem, 0.8fr) minmax(0, 1fr) auto"
      :gap "3px 8px"
     }]

    ;; Original mobile UV/outlook rules (index.css 507-515).
    [:.uv-timeline
     {
      :gap "4px"
      :margin-top "14px"
      :padding "0 2px"
     }]

    [:.uv-timeline-col
     {
      :max-width "28px"
      :gap "6px"
     }]

    [:.uv-timeline-bar-wrap
     {
      :height "38px"
     }]

    [:.uv-timeline-bar
     {
      :width "7px"
     }]

    [:.uv-days
     {
      :gap "9px"
     }]

    [:.uv-day
     {
      :padding "13px 13px 14px"
     }]

    [:.uv-panel
     {
      :padding "16px 15px"
     }]

    [
     :.uv-hero
     :.air-hero
     
     {
      :flex-direction "column"
      :gap "12px"
     }]

    [:.uv-peak-inline
     {
      :width "100%"
      :margin-left "0"
      :padding "14px 0 0"
      :border-left "0"
      :border-top "1px solid rgba(202, 220, 227, 0.8)"
      :text-align "left"
     }]

    [:.day-row
     {
      :grid-template-columns "minmax(64px, 1fr) 36px minmax(68px, 1fr) 55px"
      :gap "5px"
     }]

    [:.forecast-panel
     {
      :padding-left "12px"
      :padding-right "12px"
     }]

    [:.details-panel
     {
      :padding "16px"
     }]

    [:.air-stats
     {
      :grid-template-columns "repeat(2, minmax(0, 1fr))"
      :row-gap "16px"
     }]

    [".air-stat:nth-child(odd)"
     {
      :border-left "0"
      :padding-left "0"
     }]

    [:.micro-panel
     {
      :padding "0 15px 15px"
     }]

    [:.micro-intro
     {
      :display "block"
      :padding "15px 0"
     }]

    [".micro-intro strong"
     {
      :display "block"
      :margin-top "6px"
     }]

    [".micro-intro p"
     {
      :margin-top "0"
     }]

    [:.site-footer
     {
      :flex-direction "column"
      :align-items "flex-start"
      :margin-top "40px"
     }])

  (stylesheet/at-media {:prefers-reduced-motion "reduce"}
    [
     :*
     "*::before"
     "*::after"
     
     {
      :animation-duration "0.01ms !important"
      :animation-iteration-count "1 !important"
      :transition-duration "0.01ms !important"
     }])
])

(def ^:private plus-functions
  "Functions whose `+` must keep CSS whitespace. `min(` does not match
   inside `minmax(` because the character before `min` is a letter."
  ["calc(" "clamp(" "min(" "max("])

(defn- plus-function-at
  "Name of a plus-function starting at `i`, or nil."
  [^String css i]
  (some (fn [^String name]
          (when (and (<= (+ i (count name)) (count css))
                     (.regionMatches css i name 0 (count name))
                     (or (zero? i)
                         (not (Character/isLetterOrDigit
                                (.charAt css (dec i))))))
            name))
        plus-functions))

(defn repair-minified
  "Restore whitespace around `+` inside calc, clamp, min, and max.

   YUI deletes that whitespace, and CSS then drops the declaration.
   `outline: none` is carried as `outline-none-token` so this does not
   rewrite an intentional `outline:0`."
  [css]
  (let [sb (StringBuilder.)
        n (count css)]
    (loop [i 0 depth 0]
      (if (>= i n)
        (-> (str sb)
            (.replace (str "outline:" outline-none-token) "outline:none")
            (.replace (str "outline: " outline-none-token) "outline:none"))
        (if-let [name (plus-function-at css i)]
          (do (.append sb name)
              (recur (+ i (count name)) (inc depth)))
          (cond
            (and (pos? depth) (= \( (.charAt ^String css i)))
            (do (.append sb \()
                (recur (inc i) (inc depth)))

            (and (pos? depth) (= \) (.charAt ^String css i)))
            (do (.append sb \))
                (recur (inc i) (dec depth)))

            (and (pos? depth) (= \+ (.charAt ^String css i)))
            (do (.append sb " + ")
                (recur (inc i) depth))

            :else
            (do (.append sb (.charAt ^String css i))
                (recur (inc i) depth))))))))

(defn repair-samples!
  "Throw when the minifier repair drifts. Called from `bb check:css`."
  []
  (let [cases [["calc plus"
                "a{width:calc(100%+8px)}"
                "a{width:calc(100% + 8px)}"]
               ["clamp plus"
                "a{width:clamp(8px,100%+8px,40px)}"
                "a{width:clamp(8px,100% + 8px,40px)}"]
               ["min plus"
                "a{width:min(100%+8px,40px)}"
                "a{width:min(100% + 8px,40px)}"]
               ["max plus"
                "a{width:max(100%+8px,20px)}"
                "a{width:max(100% + 8px,20px)}"]
               ["nested calc and clamp"
                "a{width:calc(100%+clamp(1px,2%+3px,4px))}"
                "a{width:calc(100% + clamp(1px,2% + 3px,4px))}"]
               ["calc minus is left as YUI emitted it"
                "a{width:calc(100% - 8px)}"
                "a{width:calc(100% - 8px)}"]
               ["minmax is not treated as max"
                "a{grid-template-columns:minmax(0,1fr)}"
                "a{grid-template-columns:minmax(0,1fr)}"]
               ["intentional outline width stays zero"
                "a{outline:0}b{outline:0px}"
                "a{outline:0}b{outline:0px}"]
               ["outline none token"
                (str "a{outline:" outline-none-token "}")
                "a{outline:none}"]]
        bad (into []
                  (keep (fn [[label in expected]]
                          (let [got (repair-minified in)]
                            (when-not (= got expected)
                              {:label label :in in :got got :expected expected}))))
                  cases)]
    (when (seq bad)
      (throw (ex-info "CSS minifier repair samples failed" {:bad bad})))
    nil))

(defn generate! []
  (let [css (repair-minified (garden/css {:pretty-print? false} styles))]
    (spit "assets/public/styles.css" css)
    nil))
