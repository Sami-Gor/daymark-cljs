(ns daymark.privacy.storage-test
  (:require [cljs.test :refer [deftest is]]
            [daymark.privacy.storage :as storage]))

(deftest only-locale-and-unit-can-be-stored
  (is (= ["daymark.locale" "fr"] (storage/store-entry "daymark.locale" "fr")))
  (is (= ["daymark.unit" "f"] (storage/store-entry "daymark.unit" "f")))
  (is (nil? (storage/store-entry "daymark.locale" "de")))
  (is (nil? (storage/store-entry "daymark.unit" "kelvin")))
  (is (nil? (storage/store-entry "daymark.coords" "51.5,-0.125")))
  (is (nil? (storage/store-entry "forecast" "{}")))
  (is (= #{"daymark.locale" "daymark.unit"} storage/allowed-keys)))
