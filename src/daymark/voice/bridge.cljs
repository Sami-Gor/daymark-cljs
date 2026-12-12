(ns daymark.voice.bridge
  "Capacitor bridge for on-device Android voice and the home-screen widget.
   The web app has no speech capability."
  (:require ["@capacitor/core" :refer [Capacitor registerPlugin]]))

(def voice-plugin (registerPlugin "DaymarkVoice"))
(def widget-plugin (registerPlugin "DaymarkWidget"))

(defn supported?
  "Voice exists only in the Android shell when the native plugin is installed."
  [{:keys [platform voice?]}]
  (boolean (and (= platform "android") voice?)))

(defn host []
  {:platform (.getPlatform Capacitor)
   :voice? (.isPluginAvailable Capacitor "DaymarkVoice")
   :widget? (.isPluginAvailable Capacitor "DaymarkWidget")})

(defn voice-supported? []
  (supported? (host)))

(defn android-shell? []
  (= "android" (:platform (host))))

(defn model-status []
  (.getModelStatus voice-plugin))

(defn download-models []
  (.downloadModels voice-plugin))

(defn on-model-progress [handler]
  (.addListener voice-plugin "modelProgress" handler))

(defn speak [text locale]
  (.speak voice-plugin #js {:text text :locale locale}))

(defn stop-speaking []
  (.stopSpeaking voice-plugin))

(defn listen-once []
  (.listenOnce voice-plugin))

(defn cancel-listening []
  (.cancelListening voice-plugin))

(defn update-widget [snapshot]
  (.updateSnapshot widget-plugin (clj->js snapshot)))
