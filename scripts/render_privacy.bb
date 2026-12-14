#!/usr/bin/env bb
(ns render-privacy
  "Render the localized privacy pages from `daymark.privacy.policy`.

   Writes the canonical pages `privacy/en.html`, `privacy/fr.html`, and
   `privacy/es.html` under the directory passed as the first argument (default
   `dist/public`). Also writes the legacy static aliases with the same content:
   directory indexes `privacy/index.html`, `fr/privacy/index.html`, and
   `es/privacy/index.html`, plus clean-URL files `privacy.html`,
   `fr/privacy.html`, and `es/privacy.html` so Cloudflare Pages serves the
   exact legacy paths directly with HTTP 200 instead of a trailing-slash
   redirect. The pages link only to `/styles.css` and contain no scripts."
  (:require [babashka.classpath :as cp]
            [babashka.fs :as fs]
            [hiccup2.core :as h]))

(cp/add-classpath "src")
(require '[daymark.privacy.policy :as policy])

(def mark
  [:svg {:class "mark"
         :viewBox "0 0 32 32"
         :width "28"
         :height "28"
         :aria-hidden "true"
         :focusable "false"}
   [:g {:fill "none"
        :stroke "currentColor"
        :stroke-width "1.75"
        :stroke-linecap "round"
        :stroke-linejoin "round"}
    [:circle {:cx "16" :cy "11.5" :r "4"}]
    [:path {:d "M16 3.5v2.25"}]
    [:path {:d "M8.9 6.2 10.5 7.75"}]
    [:path {:d "M23.1 6.2 21.5 7.75"}]
    [:path {:d "M16 15.5V22"}]
    [:path {:d "M6 23.5h20"}]]])

(defn- language-link [current lang]
  (let [attrs {:href (str "/privacy/" (:lang lang) ".html")
               :hreflang (:lang lang)
               :lang (:lang lang)}]
    [:a (if (= (:lang current) (:lang lang))
          (assoc attrs :aria-current "page")
          attrs)
     (:label lang)]))

(defn- block->hiccup [block]
  (if (string? block)
    [:p block]
    block))

(defn- nav-label [lang]
  (:nav (first (filter #(= lang (:lang %)) policy/languages))))

(defn- section->hiccup [section]
  (list
   (when-let [heading (:heading section)]
     [:h2 heading])
   (for [block (:blocks section)]
     (block->hiccup block))))

(defn render-page
  "HTML document for one policy page. No inline script and no external asset
   other than the same-origin stylesheet."
  [page]
  (let [nav (nav-label (:lang page))]
    (str "<!doctype html>\n"
         (h/html
          [:html {:lang (:lang page)}
           [:head
            [:meta {:charset "UTF-8"}]
            [:meta {:name "viewport"
                    :content "width=device-width, initial-scale=1, viewport-fit=cover"}]
            (h/raw (str "<meta http-equiv=\"Content-Security-Policy\" content=\""
                        policy/content-security-policy "\">"))
            [:title (:title page)]
            [:link {:rel "stylesheet" :href "/styles.css"}]]
           [:body
            [:article {:class "privacy"}
             [:p {:class "privacy-brand"}
              mark
              [:a {:href "/"} "Daymark"]]
             [:nav {:class "privacy-lang" :aria-label nav}
              (for [lang policy/languages]
                (language-link page lang))]
             [:h1 (:heading page)]
             (for [section (:sections page)]
               (section->hiccup section))]]]))))

(def alias-targets
  "Legacy v2 URL aliases. Each page is written both as a directory index and as
   a clean-URL `.html` file: Cloudflare Pages serves `/privacy` from
   `privacy.html` with HTTP 200 (the directory index alone triggers a 308 to
   `/privacy/`). All links in the page are root-relative, so the same HTML works
   at each alias path."
  {"en" ["privacy/index.html" "privacy.html"]
   "fr" ["fr/privacy/index.html" "fr/privacy.html"]
   "es" ["es/privacy/index.html" "es/privacy.html"]})

(defn write-all!
  "Write every locale and its legacy alias under `root` (a `dist/public`-style directory)."
  [root]
  (let [dir (fs/file root "privacy")]
    (fs/create-dirs dir)
    (doseq [page policy/pages]
      (let [locale (:lang page)
            html (render-page page)
            canonical (fs/file dir (str locale ".html"))
            targets (get alias-targets locale)]
        (when (empty? targets)
          (throw (ex-info (str "No privacy alias target for locale " locale) {:locale locale})))
        (spit canonical html)
        (doseq [target targets]
          (let [alias (fs/file root target)]
            (fs/create-dirs (fs/parent alias))
            (spit alias html)))))
    (println "Rendered" (count policy/pages) "privacy pages and legacy aliases under" (str root))))

(defn -main [& args]
  (write-all! (or (first args) "dist/public")))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
