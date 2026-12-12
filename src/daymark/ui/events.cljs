(ns daymark.ui.events
  (:require [clojure.string :as str]
            [daymark.privacy.grid :as grid]
            [daymark.privacy.storage :as storage]
            [daymark.ui.db :as db]
            [daymark.weather.schema :as weather]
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
         place db/london]
     (load-fx {:locale locale
               :unit unit
               :place place
               :status :idle
               :forecast nil
               :error nil
               :request-id 0
               :geo :idle
               :search {:query "" :results [] :seq 0}}
              (:latitude place)
              (:longitude place)))))

(rf/reg-fx
 :weather/load
 (fn [{:keys [lat lon request-id]}]
   (-> (weather/load-forecast lat lon)
       (.then (fn [result]
                (rf/dispatch [:forecast/arrived request-id result])))
       (.catch (fn [_]
                 (rf/dispatch [:forecast/arrived request-id {:error :network}]))))))

(rf/reg-event-db
 :forecast/arrived
 (fn [db [_ request-id result]]
   (if (not= request-id (:request-id db))
     db
     (if (:error result)
       (assoc db :status :error :error (:error result))
       (assoc db :status :ready :error nil :forecast result)))))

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
