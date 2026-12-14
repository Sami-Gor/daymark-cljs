(ns daymark.e2e.browser
  "Playwright session for the production PWA on http://127.0.0.1:4173."
  (:require ["playwright" :as pw]
            [cljs.test :as t]))

(def port "http://127.0.0.1:4173")
(def ^:private browser* (atom nil))
(def miss ::miss)

(defn context-options []
  (let [device (js->clj (aget (.-devices pw) "Desktop Chrome"))]
    (clj->js (assoc (dissoc device "defaultBrowserType")
                    "baseURL" port))))

(defn- ensure-browser []
  (if-let [browser @browser*]
    (js/Promise.resolve browser)
    (-> (.launch (.-chromium pw)
                 #js {:headless true
                      :args #js ["--no-sandbox" "--disable-dev-shm-usage"]})
        (.then (fn [browser]
                 (reset! browser* browser)
                 browser)))))

(defn open-page
  "A new browser context and page using the Desktop Chrome device profile."
  []
  (-> (ensure-browser)
      (.then (fn [browser] (.newContext browser (context-options))))
      (.then (fn [context]
               (.setDefaultTimeout context 20000)
               (.newPage context)))))

(defn poll
  "Resolve with the first non-`miss` value from `pred`, which may return a promise."
  [pred timeout-ms label]
  (let [start (js/Date.now)]
    ((fn step []
       (-> (js/Promise.resolve (pred))
           (.then (fn [value]
                    (cond
                      (not= miss value) value
                      (> (- (js/Date.now) start) timeout-ms)
                      (throw (js/Error. (str "timed out: " label)))
                      :else
                      (js/Promise. (fn [resolve]
                                     (js/setTimeout #(resolve (step)) 50))))))
           (.catch (fn [err]
                     (if (> (- (js/Date.now) start) timeout-ms)
                       (throw err)
                       (js/Promise. (fn [resolve]
                                      (js/setTimeout #(resolve (step)) 50)))))))))))

(defn wait-visible [locator]
  (.waitFor locator #js {:state "visible" :timeout 20000}))

(defn wait-count [locator n label]
  (-> (poll (fn []
              (.then (.count locator)
                     (fn [actual] (if (= actual n) actual miss))))
            20000
            label)
      (.catch (fn [_]
                (.then (.count locator)
                       (fn [actual]
                         (throw (js/Error. (str label " expected " n " elements, found " actual)))))))))

(defn capture-errors
  "Console and page errors, ignoring the shell's missing favicon."
  [page]
  (let [errors (atom [])]
    (.on page "console"
         (fn [message]
           (when (= (.type message) "error")
             (let [url (or (some-> (.location message) .-url) "")]
               (when-not (.endsWith url "/favicon.ico")
                 (swap! errors conj (str (.text message) " (" url ")")))))))
    (.on page "pageerror"
         (fn [error]
           (swap! errors conj (str error))))
    errors))

(defn by-text
  ([page text] (by-text page text nil))
  ([page text opts]
   (if opts
     (.getByText page text (clj->js opts))
     (.getByText page text))))

(defn by-role [page role opts]
  (.getByRole page role (clj->js opts)))

(defn clj [value]
  (js->clj value :keywordize-keys true))

(defonce _close-browser-on-exit
  (let [orig (get-method t/report [:cljs.test/default :end-run-tests])]
    (defmethod t/report [:cljs.test/default :end-run-tests] [m]
      (let [code (if (pos? (+ (:fail m) (:error m))) 1 0)
            finish (fn []
                     (when orig (orig m))
                     (js/process.exit code))
            browser @browser*]
        (if browser
          (-> (.close browser)
              (.then finish)
              (.catch finish))
          (finish))))))
