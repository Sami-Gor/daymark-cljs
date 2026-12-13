(ns daymark.i18n.date-test
  (:require [cljs.test :refer [deftest is testing]]
            [daymark.i18n.core :as i18n]))

(def ^:private hostile-inputs
  [nil
   ""
   " "
   "2026"
   "2026-12"
   "2026-1-12"
   "2026-12-1"
   "abcdefghij"
   "2026-AB-12T10:00"
   "2026-1A-12T10:00"
   "20x6-12-12T10:00"
   "2026/12/12T10:00"
   "2026-13-05"
   "2026-12-00"
   "2026-00-10"
   "2026-02-30"
   "2026-04-31"
   "2026-02-29"
   "2026-12-32"
   "2026-06-31"
   "0000-00-00"
   "9999-99-99"
   "-026-12-12"
   20261212
   true
   {:time "2026-12-12"}])

(deftest rejects-invalid-input
  (testing "anything that is not a real calendar date returns nil"
    (doseq [input hostile-inputs]
      (is (nil? (i18n/format-date input :en))
          (str "expected nil for " (pr-str input))))))

(deftest rejects-non-numeric-parts
  (testing "the confirmed crash case: letters in the month segment"
    (is (nil? (i18n/format-date "2026-AB-12T10:00" :en))))
  (testing "non-digits in every segment"
    (is (nil? (i18n/format-date "20X6-12-12T10:00" :en)))
    (is (nil? (i18n/format-date "2026-1Z-12T10:00" :en)))
    (is (nil? (i18n/format-date "2026-12-YZT10:00" :en)))))

(deftest rejects-rollovers-and-impossible-dates
  (is (nil? (i18n/format-date "2026-13-05" :en)))
  (is (nil? (i18n/format-date "2026-12-00" :en)))
  (is (nil? (i18n/format-date "2026-02-30" :en)))
  (is (nil? (i18n/format-date "2026-04-31" :en)))
  (is (nil? (i18n/format-date "2026-02-29" :en)) "2026 is not a leap year"))

(deftest accepts-real-dates
  (testing "English matches the original Intl rendering"
    (is (= "Saturday, December 12" (i18n/format-date "2026-12-12" :en)))
    (is (= "Saturday, December 12" (i18n/format-date "2026-12-12T10:00" :en))))
  (testing "a valid leap day"
    (is (= "Tuesday, February 29" (i18n/format-date "2028-02-29" :en)))
    (is (some? (i18n/format-date "2028-02-29T00:00" :en))))
  (testing "French and Spanish render"
    (is (= "samedi 12 décembre" (i18n/format-date "2026-12-12" :fr)))
    (is (= "sábado, 12 de diciembre" (i18n/format-date "2026-12-12" :es))))
  (testing "unknown locale falls back to en-US"
    (is (= "Saturday, December 12" (i18n/format-date "2026-12-12" :xx)))))

(deftest fallback-key-is-present
  (is (= "Today" (i18n/t :en :common.today)))
  (is (= "Aujourd'hui" (i18n/t :fr :common.today)))
  (is (= "Hoy" (i18n/t :es :common.today))))

(deftest never-throws
  (testing "format-date returns a value or nil, never an exception"
    (doseq [input hostile-inputs
            locale [:en :fr :es]]
      (try
        (let [result (i18n/format-date input locale)]
          (is (or (nil? result) (string? result))
              (str "unexpected result for " (pr-str input) " / " locale)))
        (catch :default error
          (is false (str "threw for " (pr-str input) " / " locale ": " error)))))))
