(ns daymark.e2e.async
  "Promise steps that keep the cljs.test env alive across awaits."
  #?(:cljs (:require-macros [daymark.e2e.async :refer [plet with-page deftest-p doseq-p]])))

#?(:clj
   (defmacro plet
     "Like `let`, but each right-hand side may be a promise.

      Assertion counts live on `cljs.test/*current-env*`. Restoring a
      `binding` would throw those counts away, so each step assigns the var
      and leaves the updated environment in place."
     [bindings & body]
     (if (seq bindings)
       (let [[sym expr & more] bindings
             env (gensym "env")]
         `(let [~env cljs.test/*current-env*]
            (-> (js/Promise.resolve ~expr)
                (.then (fn [~sym]
                         (set! cljs.test/*current-env* ~env)
                         (plet ~more ~@body))))))
       `(do ~@body))))

#?(:clj
   (defmacro with-page
     "Bind `sym` to a fresh Playwright page and close its context afterwards."
     [sym & body]
     `(plet [~sym (daymark.e2e.browser/open-page)]
        (-> (try
              (js/Promise.resolve (do ~@body))
              (catch :default err#
                (js/Promise.reject err#)))
            (.finally (fn []
                        (.close (.context ~sym))))))))

#?(:clj
   (defmacro deftest-p
     "A cljs.test test whose body may return a promise."
     [name & body]
     `(cljs.test/deftest ~name
        (cljs.test/async done#
          (let [env# cljs.test/*current-env*]
            (-> (try
                  (js/Promise.resolve (do ~@body))
                  (catch :default err#
                    (js/Promise.reject err#)))
                (.then (fn [_#]
                         (done#)))
                (.catch (fn [err#]
                          (set! cljs.test/*current-env* env#)
                          (cljs.test/is false (str "uncaught: "
                                                   (or (.-stack err#) err#)))
                          (done#)))))))))

#?(:clj
   (defmacro doseq-p
     "Sequential `doseq` whose body may return a promise."
     [[sym coll] & body]
     `(let [items# ~coll]
        ((fn step# [idx#]
           (if (>= idx# (count items#))
             (js/Promise.resolve nil)
             (plet [~sym (nth items# idx#)]
               (-> (js/Promise.resolve (do ~@body))
                   (.then (fn [_#]
                            (step# (inc idx#))))))))
         0))))
