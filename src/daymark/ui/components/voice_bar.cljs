(ns daymark.ui.components.voice-bar
  (:require [daymark.i18n.core :as i18n]
            [daymark.voice.bridge :as voice]
            [re-frame.core :as rf]))

(defn voice-bar []
  (when @(rf/subscribe [:voice/supported?])
    (let [locale @(rf/subscribe [:locale])
          state @(rf/subscribe [:voice/state])
          status (:status state)]
      [:section.card.voice-bar
       [:h2 (i18n/t locale :voice.title)]
       [:p.muted
        (case status
          "installed" (i18n/t locale :voice.installed)
          "downloading" (i18n/t locale :voice.downloading {:progress (:progress state)})
          "error" (i18n/t locale :voice.error)
          (i18n/t locale :voice.not-installed))]
       (when (not= status "installed")
         [:button.ghost {:type "button"
                         :on-click #(rf/dispatch [:voice/download])}
          (i18n/t locale :voice.download)])
       [:div.voice-actions
        (if (:speaking? state)
          [:button {:type "button" :on-click #(rf/dispatch [:voice/stop])}
           (i18n/t locale :voice.stop)]
          [:button {:type "button"
                    :disabled (not= status "installed")
                    :on-click #(rf/dispatch [:voice/speak])}
           (i18n/t locale :voice.hear)])
        (if (:listening? state)
          [:button {:type "button" :on-click #(rf/dispatch [:voice/cancel])}
           (i18n/t locale :voice.cancel)]
          [:button {:type "button"
                    :disabled (not= status "installed")
                    :on-click #(rf/dispatch [:voice/listen])}
           (i18n/t locale :voice.ask)])]
       (when-let [answer (:answer state)]
         [:p.cue answer])
       (when-let [failure (:failure state)]
         [:p.status-error (i18n/t locale failure)])])))
