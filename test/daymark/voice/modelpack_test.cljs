(ns daymark.voice.modelpack-test
  (:require [cljs.test :refer [deftest is testing]]
            [daymark.voice.modelpack :as pack]))

(deftest asset-pack-status-mapping
  (testing "every Play AssetPackStatus code collapses onto a voice-bar status"
    (doseq [[name code] pack/status-codes]
      (is (contains? pack/statuses (pack/status-name code))
          (str name " did not map to a known status"))))
  (is (= "installed" (pack/status-name 3)))
  (is (= "not_installed" (pack/status-name 0)))
  (is (= "downloading" (pack/status-name 2)))
  (is (= "downloading" (pack/status-name 6)))
  (is (= "downloading" (pack/status-name 7)))
  (is (= "downloading" (pack/status-name 8)))
  (is (= "error" (pack/status-name 4)))
  (is (= "error" (pack/status-name 5)))
  (testing "waiting for Wi-Fi keeps the pre-existing error-and-retry behaviour"
    (is (= "error" (pack/status-name 1))))
  (testing "missing or unknown codes never claim an install"
    (is (= "error" (pack/status-name nil)))
    (is (= "error" (pack/status-name 99)))))

(deftest download-percentage
  (is (= 0 (pack/progress 0 0)))
  (is (= 0 (pack/progress nil nil)))
  (is (= 0 (pack/progress 10 0)))
  (is (= 50 (pack/progress 512 1024)))
  (is (= 100 (pack/progress 1024 1024)))
  (is (= 100 (pack/progress 2048 1024)) "over-reported bytes stay clamped")
  (is (= 0 (pack/progress -5 1024)) "negative counters stay clamped"))

(deftest readiness-requires-an-assets-path
  (is (true? (pack/ready? "installed" "/data/user/0/pkg/assets/voice_models")))
  (is (false? (pack/ready? "installed" nil)))
  (is (false? (pack/ready? "installed" "")))
  (is (false? (pack/ready? "installed" "   ")))
  (is (false? (pack/ready? "downloading" "/data/user/0/pkg/assets/voice_models")))
  (is (false? (pack/ready? "not_installed" nil))))

(deftest pack-state-normalisation
  (let [installed (pack/from-pack-state #js {:status 3
                                             :bytes 900
                                             :total 900
                                             :path "/assets/voice_models"})]
    (is (= "installed" (:status installed)))
    (is (true? (:ready installed)))
    (is (= 100 (:progress installed))))
  (let [queued (pack/from-pack-state #js {:status 2 :bytes 90 :total 900})]
    (is (= "downloading" (:status queued)))
    (is (false? (:ready queued)))
    (is (= 10 (:progress queued))))
  (testing "an empty native payload is an error, never a silent install"
    (let [missing (pack/from-pack-state #js {})]
      (is (= "error" (:status missing)))
      (is (false? (:ready missing)))
      (is (= 0 (:progress missing))))))
