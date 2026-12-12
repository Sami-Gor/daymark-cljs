(ns daymark.ui.components.voice-bar
  (:require [daymark.i18n.core :as i18n]
            [re-frame.core :as rf]))

(defn voice-band []
  (when @(rf/subscribe [:voice/supported?])
    (let [locale @(rf/subscribe [:locale])
          state @(rf/subscribe [:voice/state])
          status (:status state)
          speaking? (boolean (:speaking? state))
          listening? (boolean (:listening? state))]
      [:section.voice-band {:aria-labelledby "voice-title"}
       [:div.voice-copy
        [:h2#voice-title (i18n/t locale :voice.title)]
        (if (= status "downloading")
          [:p.muted {:role "progressbar"
                     :aria-valuemin "0"
                     :aria-valuemax "100"
                     :aria-valuenow (or (:progress state) 0)}
           (i18n/t locale :voice.downloading {:progress (:progress state)})]
          [:p.muted
           (case status
             "installed" (i18n/t locale :voice.installed)
             "error" (i18n/t locale :voice.error)
             (i18n/t locale :voice.not-installed))])]
       (when (not= status "installed")
         [:button.btn.btn-quiet {:type "button"
                                 :on-click #(rf/dispatch [:voice/download])}
          (i18n/t locale :voice.download)])
       [:div.voice-actions
        [:button.btn.btn-primary
         {:type "button"
          :aria-pressed speaking?
          :disabled (and (not speaking?) (not= status "installed"))
          :on-click #(rf/dispatch [(if speaking? :voice/stop :voice/speak)])}
         (i18n/t locale (if speaking? :voice.stop :voice.hear))]
        [:button.btn.btn-quiet
         {:type "button"
          :class (when listening? "is-live")
          :aria-pressed listening?
          :disabled (and (not listening?) (not= status "installed"))
          :on-click #(rf/dispatch [(if listening? :voice/cancel :voice/listen)])}
         (i18n/t locale (if listening? :voice.cancel :voice.ask))]]
       (when-let [answer (:answer state)]
         [:p.voice-answer {:aria-live "polite"} answer])
       (when-let [failure (:failure state)]
         [:p.status-error {:role "alert"} (i18n/t locale failure)])])))
