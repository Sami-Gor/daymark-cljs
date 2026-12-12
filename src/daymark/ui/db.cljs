(ns daymark.ui.db)

(def london
  {:title-key :place.london
   :latitude 51.5
   :longitude -0.125})

(def default-db
  {:locale :en
   :unit :c
   :place london
   :status :idle
   :forecast nil
   :error nil
   :request-id 0
   :geo :idle
   :search {:query ""
            :results []
            :seq 0}})
