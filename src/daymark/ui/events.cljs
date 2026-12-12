(ns daymark.ui.events
  (:require [clojure.string :as str]
            [daymark.privacy.grid :as grid]
            [daymark.privacy.storage :as storage]
            [daymark.ui.db :as db]
            [daymark.voice.bridge :as voice]
            [daymark.voice.intent :as intent]
            [daymark.voice.narration :as narration]
            [daymark.voice.widget :as widget]
            [daymark.weather.schema :as weather]
            [daymark.i18n.core :as i18n]
            [re-frame.core :as rf]))

(defn- load-fx [db lat lon]
  (let [request-id (inc (:request-id db))]
    {:db (-> db
             (assoc :request-id request-id
                    :status :loading
                    :error nil))
     :weather/load {:lat lat
                    :lon lon
                    :request-id request-id}}))

(rf/reg-event-fx
 :boot
 (fn [_ _]
   (let [locale (or (storage/saved-locale) (storage/browser-locale))
         unit (or (storage/saved-unit) :c)
         place db/london
         supported? (voice/voice-supported?)]
     (-> (load-fx {:locale locale
                   :unit unit
                   :place place
                   :status :idle
                   :forecast nil
                   :error nil
                   :request-id 0
                   :voice-supported? supported?
                   :voice {:status "not_installed"
                           :progress 0
                           :answer nil
                           :speaking? false
                           :listening? false
                           :failure nil}
                   :geo :idle
                   :search {:query "" :results [] :seq 0}}
                  (:latitude place)
                  (:longitude place))
         (cond-> supported? (assoc :voice/refresh true))))))

(rf/reg-fx
 :weather/load
 (fn [{:keys [lat lon request-id]}]
   (-> (weather/load-forecast lat lon)
       (.then (fn [result]
                (rf/dispatch [:forecast/arrived request-id result])))
       (.catch (fn [_]
                 (rf/dispatch [:forecast/arrived request-id {:error :network}]))))))

(defn- place-label [db]
  (let [place (:place db)]
    (or (:title place)
        (i18n/t (:locale db) (or (:title-key place) :place.london)))))

(defn- failure-key [message]
  (let [text (str/lower-case (or message ""))]
    (cond
      (str/includes? text "denied") :voice.mic-denied
      (str/includes? text "not installed") :voice.needs-models
      :else :voice.error)))

(rf/reg-event-fx
 :forecast/arrived
 (fn [{:keys [db]} [_ request-id result]]
   (if (not= request-id (:request-id db))
     {}
     (if (:error result)
       {:db (assoc db :status :error :error (:error result))}
       (let [next-db (assoc db :status :ready :error nil :forecast result)]
         (cond-> {:db next-db}
           (voice/android-shell?)
           (assoc :widget/push
                  (widget/build-widget-snapshot
                   {:place-label (place-label next-db)
                    :forecast result
                    :locale (:locale next-db)
                    :unit (:unit next-db)
                    :updated-at (.toISOString (js/Date.))}))))))))

(rf/reg-event-fx
 :place/select
 (fn [{:keys [db]} [_ place]]
   (let [title (cond
                 (:title place) (:title place)
                 (:name place) (str (:name place)
                                    (when (:country place) (str ", " (:country place))))
                 :else nil)]
     (-> (load-fx db (:latitude place) (:longitude place))
         (update :db assoc
                 :place {:title title
                         :title-key (:title-key place)
                         :latitude (:latitude place)
                         :longitude (:longitude place)}
                 :geo :idle
                 :search {:query "" :results [] :seq (inc (get-in db [:search :seq] 0))})))))

(rf/reg-event-db
 :locale/set
 (fn [db [_ locale]]
   (when (#{:en :fr :es} locale)
     (storage/save-locale! locale)
     (set! (.-lang js/document.documentElement) (name locale)))
   (assoc db :locale locale)))

(rf/reg-event-db
 :unit/set
 (fn [db [_ unit]]
   (when (#{:c :f} unit)
     (storage/save-unit! unit))
   (assoc db :unit unit)))

(rf/reg-event-fx
 :search/change
 (fn [{:keys [db]} [_ query]]
   (let [seq (inc (get-in db [:search :seq] 0))]
     {:db (-> db
              (assoc-in [:search :query] query)
              (assoc-in [:search :seq] seq))
      :dispatch-later {:ms 280 :dispatch [:search/run query seq]}})))

(rf/reg-fx
 :search/fetch
 (fn [{:keys [query language seq]}]
   (-> (weather/search-places query language)
       (.then (fn [result]
                (rf/dispatch [:search/arrived seq result])))
       (.catch (fn [_]
                 (rf/dispatch [:search/arrived seq {:error :network}]))))))

(rf/reg-event-fx
 :search/run
 (fn [{:keys [db]} [_ query seq]]
   (if (not= seq (get-in db [:search :seq]))
     {}
       (let [trimmed (str/trim (or query ""))]
       (if (< (count trimmed) 2)
         {:db (assoc-in db [:search :results] [])}
         {:search/fetch {:query trimmed
                         :language (name (:locale db))
                         :seq seq}})))))

(rf/reg-event-db
 :search/arrived
 (fn [db [_ seq result]]
   (if (not= seq (get-in db [:search :seq]))
     db
     (assoc-in db [:search :results] (if (:error result) [] (:results result))))))

(rf/reg-event-db
 :geo/requesting
 (fn [db _]
   (assoc db :geo :requesting :error nil)))

(rf/reg-event-db
 :geo/failed
 (fn [db [_ reason]]
   (assoc db :geo reason)))

(defn request-device-position!
  "Coarse position, and only because the user pressed the button."
  []
  (cond
    (not (and (exists? js/navigator) (.-geolocation js/navigator)))
    (rf/dispatch [:geo/failed :unavailable])

    :else
    (do
      (rf/dispatch [:geo/requesting])
      (.getCurrentPosition
       (.-geolocation js/navigator)
       (fn [position]
         (rf/dispatch [:geo/received
                       (.. position -coords -latitude)
                       (.. position -coords -longitude)]))
       (fn [_]
         (rf/dispatch [:geo/failed :denied]))
       #js {:enableHighAccuracy false
            :timeout 12000
            :maximumAge 300000}))))

(rf/reg-event-fx
 :geo/received
 (fn [{:keys [db]} [_ lat lon]]
   (try
     (let [cell (grid/round-to-grid lat lon)]
       (-> (load-fx db (:latitude cell) (:longitude cell))
           (update :db assoc
                   :geo :idle
                   :place {:title-key :place.here
                           :latitude (:latitude cell)
                           :longitude (:longitude cell)}
                   :search {:query "" :results [] :seq (inc (get-in db [:search :seq] 0))})))
     (catch :default _
       {:db (assoc db :geo :denied)}))))

(defonce voice-progress (atom false))

(rf/reg-fx
 :widget/push
 (fn [snapshot]
   (when snapshot
     (-> (voice/update-widget snapshot)
         (.catch (fn [_] nil))))))

(rf/reg-fx
 :voice/refresh
 (fn [_]
   (when (voice/voice-supported?)
     (when-not @voice-progress
       (reset! voice-progress true)
       (voice/on-model-progress
        (fn [event]
          (rf/dispatch [:voice/progress (.-status event) (.-progress event)]))))
     (-> (voice/model-status)
         (.then (fn [result]
                  (rf/dispatch [:voice/status (.-status result) (.-ready result)])))
         (.catch (fn [_]
                   (rf/dispatch [:voice/status "error" false])))))))

(rf/reg-event-db
 :voice/status
 (fn [db [_ status _ready]]
   (update db :voice assoc
           :status (or status "not_installed")
           :progress (if (= status "installed") 100 (get-in db [:voice :progress] 0))
           :failure nil)))

(rf/reg-event-db
 :voice/progress
 (fn [db [_ status progress]]
   (update db :voice assoc :status status :progress (or progress 0))))

(rf/reg-event-fx
 :voice/download
 (fn [{:keys [db]} _]
   {:db (assoc-in db [:voice :failure] nil)
    :voice/download true}))

(rf/reg-fx
 :voice/download
 (fn [_]
   (-> (voice/download-models)
       (.then (fn [result]
                (rf/dispatch [:voice/status (.-status result) (.-ready result)])))
       (.catch (fn [_]
                 (rf/dispatch [:voice/status "error" false]))))))

(rf/reg-event-fx
 :voice/speak
 (fn [{:keys [db]} _]
   (if (nil? (:forecast db))
     {:db (assoc-in db [:voice :failure] :voice.error)}
     (let [script (narration/hear-today (:forecast db) (:locale db) (:unit db))]
       {:db (update db :voice assoc :speaking? true :failure nil)
        :voice/speak {:text script :locale (name (:locale db))}}))))

(rf/reg-fx
 :voice/speak
 (fn [{:keys [text locale]}]
   (-> (voice/speak text locale)
       (.then (fn [_] (rf/dispatch [:voice/idle :speaking?])))
       (.catch (fn [error]
                 (rf/dispatch [:voice/failed (failure-key (.-message error))]))))))

(rf/reg-event-fx
 :voice/stop
 (fn [{:keys [db]} _]
   {:db (assoc-in db [:voice :speaking?] false)
    :voice/stop true}))

(rf/reg-fx
 :voice/stop
 (fn [_]
   (-> (voice/stop-speaking) (.catch (fn [_] nil)))))

(rf/reg-event-fx
 :voice/listen
 (fn [{:keys [db]} _]
   {:db (update db :voice assoc :listening? true :answer nil :failure nil)
    :voice/listen true}))

(rf/reg-fx
 :voice/listen
 (fn [_]
   (-> (voice/listen-once)
       (.then (fn [result]
                (rf/dispatch [:voice/heard (.-transcript result)])))
       (.catch (fn [error]
                 (rf/dispatch [:voice/failed (failure-key (.-message error))]))))))

(rf/reg-event-db
 :voice/heard
 (fn [db [_ transcript]]
   (let [reply (intent/answer transcript (:forecast db) (:locale db) (:unit db))]
     (update db :voice assoc :listening? false :answer reply :failure nil))))

(rf/reg-event-fx
 :voice/cancel
 (fn [{:keys [db]} _]
   {:db (assoc-in db [:voice :listening?] false)
    :voice/cancel true}))

(rf/reg-fx
 :voice/cancel
 (fn [_]
   (-> (voice/cancel-listening) (.catch (fn [_] nil)))))

(rf/reg-event-db
 :voice/idle
 (fn [db [_ flag]]
   (assoc-in db [:voice flag] false)))

(rf/reg-event-db
 :voice/failed
 (fn [db [_ failure]]
   (update db :voice assoc :speaking? false :listening? false :failure failure)))
