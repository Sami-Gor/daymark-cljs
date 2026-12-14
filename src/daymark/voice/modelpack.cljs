(ns daymark.voice.modelpack
  "Play Asset Delivery state, decided in ClojureScript.

   The Android shell reports only what Google Play gives it: the raw
   `AssetPackStatus` code, the byte counters, and the on-device assets path.
   Every user-visible decision — not installed, downloading, installed, error —
   and the download percentage is computed here, so the native layer stays a
   thin pass-through. Nothing in this namespace talks to the network."
  (:require [clojure.string :as str]
            [cljs.spec.alpha :as s]))

(def status-codes
  "`com.google.android.play.core.assetpacks.model.AssetPackStatus` constants."
  {:not-installed 0
   :waiting-for-wifi 1
   :in-progress 2
   :completed 3
   :failed 4
   :canceled 5
   :transferring 6
   :pending 7
   :requires-confirmation 8})

(def ^:private names-by-code
  (into {} (map (fn [[name code]] [code name])) status-codes))

(def statuses
  "The four states the voice bar renders."
  #{"not_installed" "downloading" "installed" "error"})

(defn status-name
  "Voice-bar status for a raw `AssetPackStatus` code.

   Missing or unknown codes report `\"error\"` so a silent native failure can
   never masquerade as an installed pack."
  [code]
  (case (names-by-code code)
    :completed "installed"
    (:in-progress :transferring :pending :requires-confirmation) "downloading"
    (:failed :canceled :waiting-for-wifi) "error"
    :not-installed "not_installed"
    "error"))

(defn progress
  "Whole percentage downloaded, clamped to 0–100.

   A pack without byte totals reports 0; the installed state is 100 by
   definition and the voice bar sets it from `status-name`."
  [downloaded total]
  (let [downloaded (or downloaded 0)
        total (or total 0)]
    (if (pos? total)
      (-> (* 100.0 downloaded) (/ total) int (max 0) (min 100))
      0)))

(defn ready?
  "True only when the pack is installed and Play reported its assets path.

   The native speak and listen calls still verify the model files they open,
   so a stale path degrades to a clear \"not installed\" rejection."
  [status path]
  (and (= "installed" status) (string? path) (not (str/blank? path))))

(defn from-pack-state
  "Normalise a native pack-state payload for the voice bar.

   `raw` is `{status code, bytes, total, path}`; any field may be missing."
  [^js raw]
  (let [status (status-name (.-status raw))]
    {:status status
     :ready (ready? status (.-path raw))
     :progress (progress (.-bytes raw) (.-total raw))}))

(s/fdef status-name
  :args (s/cat :code (s/nilable int?))
  :ret statuses)

(s/fdef ready?
  :args (s/cat :status string? :path (s/nilable string?))
  :ret boolean?)
