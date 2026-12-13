(ns daymark.voice.bridge
  "Capacitor bridge for on-device Android voice and the home-screen widget.

   The web app has no speech capability. `supported?` is the gate the UI
   uses: it is true only for the Android shell with the native plugin
   installed. None of these functions call a browser speech API."
  (:require ["@capacitor/core" :refer [Capacitor registerPlugin]]
            [cljs.spec.alpha :as s]))

(def voice-plugin (registerPlugin "DaymarkVoice"))
(def widget-plugin (registerPlugin "DaymarkWidget"))

(defn supported?
  "True only when `platform` is `\"android\"` and `voice?` is true.

   A web, iOS, or plugin-less host is false even if a caller sets `voice?`."
  [{:keys [platform voice?]}]
  (boolean (and (= platform "android") voice?)))

(s/fdef supported?
  :args (s/cat :host (s/keys :opt-un [::platform ::voice?]))
  :ret boolean?)

(defn host
  "Capacitor platform plus whether the voice and widget plugins are installed."
  []
  {:platform (.getPlatform Capacitor)
   :voice? (.isPluginAvailable Capacitor "DaymarkVoice")
   :widget? (.isPluginAvailable Capacitor "DaymarkWidget")})

(defn voice-supported?
  "Whether this process may show Hear Today and Ask Daymark."
  []
  (supported? (host)))

(defn android-shell?
  "Whether Capacitor reports the Android shell. This is not a voice check."
  []
  (= "android" (:platform (host))))

(defn model-status
  "Native voice-pack status: not installed, downloading, installed, or error."
  []
  (.getModelStatus voice-plugin))

(defn download-models
  "Ask the Android shell to fetch the pinned Kokoro and Parakeet pack once."
  []
  (.downloadModels voice-plugin))

(defn on-model-progress
  "Subscribe `handler` to native download progress events."
  [handler]
  (.addListener voice-plugin "modelProgress" handler))

(defn speak
  "Speak `text` with the on-device Kokoro voice for `locale`. Android only."
  [text locale]
  (.speak voice-plugin #js {:text text :locale locale}))

(defn stop-speaking
  "Stop the current on-device utterance."
  []
  (.stopSpeaking voice-plugin))

(defn listen-once
  "Record one short utterance and return its transcript. Android only."
  []
  (.listenOnce voice-plugin))

(defn cancel-listening
  "Drop the current recording without producing a transcript."
  []
  (.cancelListening voice-plugin))

(defn update-widget
  "Push a coordinate-free snapshot to the home-screen widget."
  [snapshot]
  (.updateSnapshot widget-plugin (clj->js snapshot)))
