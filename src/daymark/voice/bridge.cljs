(ns daymark.voice.bridge
  "Capacitor bridge for on-device Android voice and the home-screen widget.

   The web app has no speech capability. `supported?` is the gate the UI
   uses: it is true only for the Android shell with the native plugin
   installed. None of these functions call a browser speech API.

   The single `DaymarkVoice` plugin carries both features: speech, the
   on-demand voice pack, and the widget snapshot. Play Asset Delivery
   decisions live in `daymark.voice.modelpack`; Kotlin only reports Play's
   raw state."
  (:require ["@capacitor/core" :refer [Capacitor registerPlugin]]
            [cljs.spec.alpha :as s]
            [daymark.voice.modelpack :as modelpack]))

(def voice-plugin (registerPlugin "DaymarkVoice"))

(defn supported?
  "True only when `platform` is `\"android\"` and `voice?` is true.

   A web, iOS, or plugin-less host is false even if a caller sets `voice?`."
  [{:keys [platform voice?]}]
  (boolean (and (= platform "android") voice?)))

(s/fdef supported?
  :args (s/cat :host (s/keys :opt-un [::platform ::voice?]))
  :ret boolean?)

(defn host
  "Capacitor platform plus whether the voice-and-widget plugin is installed."
  []
  (let [voice? (.isPluginAvailable Capacitor "DaymarkVoice")]
    {:platform (.getPlatform Capacitor)
     :voice? voice?
     :widget? voice?}))

(defn voice-supported?
  "Whether this process may show Hear Today and Ask Daymark."
  []
  (supported? (host)))

(defn android-shell?
  "Whether Capacitor reports the Android shell. This is not a voice check."
  []
  (= "android" (:platform (host))))

(defn- pack-result [raw]
  (let [{:keys [status ready]} (modelpack/from-pack-state raw)]
    #js {:status status :ready ready}))

(defn model-status
  "Native voice-pack status: not installed, downloading, installed, or error."
  []
  (-> (.packState voice-plugin) (.then pack-result)))

(defn download-models
  "Ask the Android shell to fetch the pinned Kokoro and Parakeet pack once."
  []
  (-> (.fetchPack voice-plugin) (.then pack-result)))

(defn on-model-progress
  "Subscribe `handler` to normalised download progress events."
  [handler]
  (.addListener
   voice-plugin
   "packProgress"
   (fn [raw]
     (let [{:keys [status progress]} (modelpack/from-pack-state raw)]
       (handler #js {:status status :progress progress})))))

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
  (.updateSnapshot voice-plugin (clj->js snapshot)))
