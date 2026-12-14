(ns daymark.test-check
  "Shared quick-check runner.

   Every property logs the seed test.check actually used. Set
   TEST_CHECK_SEED to replay one. CI does not pin a seed; an unset
   variable leaves test.check's clock seed in place."
  (:require [clojure.string :as str]
            [clojure.test.check :as tc]))

(defn- env-seed
  "Integer from TEST_CHECK_SEED, or nil when the variable is absent or blank."
  []
  (let [raw (when (exists? js/process)
              (unchecked-get (.-env js/process) "TEST_CHECK_SEED"))]
    (when (and (string? raw) (pos? (count (str/trim raw))))
      (let [n (js/parseInt raw 10)]
        (when-not (js/Number.isNaN n) n)))))

(defn check
  "Run `property` for `num-tests` trials and print the seed.

   Passes `{:seed n}` only when TEST_CHECK_SEED is set. Otherwise
   test.check chooses the seed and this function reports it."
  [num-tests property]
  (let [seed (env-seed)
        result (tc/quick-check num-tests property
                               (cond-> {} (some? seed) (assoc :seed seed)))]
    (js/console.log (str "test.check seed=" (:seed result)
                         (if (some? seed) " source=TEST_CHECK_SEED" "")))
    result))
