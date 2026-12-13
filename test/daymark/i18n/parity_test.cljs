(ns daymark.i18n.parity-test
  (:require [cljs.test :refer [deftest is]]
            [daymark.i18n.core :as i18n]
            [daymark.i18n.en :as en]
            [daymark.i18n.es :as es]
            [daymark.i18n.fr :as fr]))

(deftest dictionaries-have-the-same-keys
  (let [en-keys (set (keys en/dict))
        fr-keys (set (keys fr/dict))
        es-keys (set (keys es/dict))]
    (is (= en-keys fr-keys es-keys))
    (is (pos? (count en-keys)))
    (is (every? #(and (string? %) (seq %)) (concat (vals en/dict) (vals fr/dict) (vals es/dict))))))

(deftest french-and-spanish-are-translated
  (is (not= (i18n/t :en :risks.disclaimer) (i18n/t :fr :risks.disclaimer)))
  (is (not= (i18n/t :en :risks.disclaimer) (i18n/t :es :risks.disclaimer)))
  (is (not= (i18n/t :en :day-cue.rain) (i18n/t :fr :day-cue.rain)))
  (is (= "Ressenti 12°" (i18n/t :fr :hero.feels-like {:value "12°"})))
  (is (= "3:00 PM" (i18n/format-time "2026-06-21T15:00" :en)))
  (is (= "15:00" (i18n/format-time "2026-06-21T15:00" :fr)))
  (is (not= (i18n/t :en :footer.support) (i18n/t :fr :footer.support)))
  (is (not= (i18n/t :en :footer.support) (i18n/t :es :footer.support)))
  (is (not= (i18n/t :fr :footer.support) (i18n/t :es :footer.support)))
  (is (not= (i18n/t :en :footer.open-meteo) (i18n/t :fr :footer.open-meteo)))
  (is (not= (i18n/t :en :footer.open-meteo) (i18n/t :es :footer.open-meteo)))
  (is (not= (i18n/t :fr :footer.open-meteo) (i18n/t :es :footer.open-meteo))))
