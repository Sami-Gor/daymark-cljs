(ns daymark.privacy.policy
  "Privacy copy for English, French, and Spanish.

   This is the source of the pages served at `/privacy/en.html`,
   `/privacy/fr.html`, and `/privacy/es.html`. `scripts/render_privacy.bb`
   renders it to static HTML during `bb build:web`. The pages stay
   script-free and style themselves from the app stylesheet only."
  (:require [clojure.string :as str]))

(def content-security-policy
  "Same document policy as the app shell. `frame-ancestors` lives on the
   host `_headers` file, which these static pages do not repeat."
  (str/join "; "
            ["default-src 'none'"
             "script-src 'self'"
             "style-src 'self'"
             "font-src 'self'"
             "img-src 'self' data:"
             "connect-src https://api.open-meteo.com https://air-quality-api.open-meteo.com https://geocoding-api.open-meteo.com"
             "manifest-src 'self'"
             "worker-src 'self'"
             "base-uri 'none'"
             "form-action 'none'"]))

(def languages
  "Switcher shown on every page. `:label` is the link text; `:nav` is the
   accessible name of the switcher on that locale's own page."
  [{:lang "en" :label "English" :nav "Language"}
   {:lang "fr" :label "Français" :nav "Langue"}
   {:lang "es" :label "Español" :nav "Idioma"}])

(def pages
  "One map per locale. A block is either a paragraph string or a hiccup
   vector when the paragraph needs an inline element such as `code`."
  [{:lang "en"
    :title "Daymark privacy"
    :heading "Privacy"
    :sections
    [{:blocks
      ["Daymark is a weather app with no Daymark account and no Daymark server. The page you are reading is a static file."]}
     {:heading "What Daymark does not do"
      :blocks
      ["There is no backend, no account, no analytics, no telemetry, no crash reporting, and no cookies. Daymark does not use a content-delivery network or hosted fonts."]}
     {:heading "Location"
      :blocks
      ["The app opens on a fixed place. It asks for location only after you press Use my location. On Android that permission is coarse location. Fine location is not declared, and a merge rule removes it if a library tries to add it."
       "Before any weather request, coordinates are rounded on the device. The latitude step is at least 0.025°, and the cell is widened in longitude when needed so the area is at least 3 km². The raw position is not stored and is not sent."]}
     {:heading "Weather data"
      :blocks
      ["Open-Meteo is the only external data source, for the forecast, air quality, and place search. Those responses are not stored as a history."]}
     {:heading "Voice, Android only"
      :blocks
      ["The web app has no voice controls and does not use browser speech. On Android, Hear Today and Ask Daymark run on the device with Kokoro and Parakeet TDT 0.6B. The models arrive once through Play Asset Delivery and then stay on the device. There is no network speech. Audio and transcripts are not written to disk."]}
     {:heading "Home-screen widget"
      :blocks
      ["The Android widget stores a snapshot of the place name, temperature, condition, day cue, time, unit, and language. It does not store coordinates, and it does not fetch weather itself."]}
     {:heading "What stays on the device"
      :blocks
      [[:p "The only browser storage keys are the language (" [:code "daymark.locale"] ") and the temperature unit (" [:code "daymark.unit"] "). Android backup is off, and backup rules exclude the app's files, databases, preferences, and external data."]]}]}
   {:lang "fr"
    :title "Confidentialité — Daymark"
    :heading "Confidentialité"
    :sections
    [{:blocks
      ["Daymark est une application météo sans compte Daymark et sans serveur Daymark. Cette page est un fichier statique."]}
     {:heading "Ce que Daymark ne fait pas"
      :blocks
      ["Pas de backend, pas de compte, pas d'analyse d'audience, pas de télémétrie, pas de rapport de plantage et pas de cookies. Daymark n'utilise ni réseau de diffusion ni police hébergée."]}
     {:heading "Position"
      :blocks
      ["L'application s'ouvre sur un lieu fixe. Elle demande la position seulement après un appui sur Utiliser ma position. Sur Android, cette permission est la position approximative. La position précise n'est pas déclarée, et une règle de fusion la retire si une bibliothèque tente de l'ajouter."
       "Avant toute requête météo, les coordonnées sont arrondies sur l'appareil. Le pas de latitude est d'au moins 0,025°, et la cellule s'élargit en longitude si besoin pour couvrir au moins 3 km². La position brute n'est ni stockée ni envoyée."]}
     {:heading "Données météo"
      :blocks
      ["Open-Meteo est la seule source externe, pour la prévision, la qualité de l'air et la recherche de lieu. Ces réponses ne sont pas conservées comme historique."]}
     {:heading "Voix, seulement sur Android"
      :blocks
      ["Le site n'a pas de commandes vocales et n'utilise pas la voix du navigateur. Sur Android, Écouter aujourd'hui et Demander à Daymark tournent sur l'appareil avec Kokoro et Parakeet TDT 0.6B. Les modèles arrivent une fois par Play Asset Delivery, puis restent sur l'appareil. Il n'y a pas de voix en réseau. L'audio et les transcriptions ne sont pas écrits sur le disque."]}
     {:heading "Widget d'écran d'accueil"
      :blocks
      ["Le widget Android conserve le nom du lieu, la température, la condition, l'indication du jour, l'heure, l'unité et la langue. Il ne conserve pas de coordonnées et ne télécharge pas la météo lui-même."]}
     {:heading "Ce qui reste sur l'appareil"
      :blocks
      [[:p "Les seules clés du navigateur sont la langue (" [:code "daymark.locale"] ") et l'unité de température (" [:code "daymark.unit"] "). La sauvegarde Android est désactivée, et les règles excluent les fichiers, bases, préférences et données externes de l'application."]]}]}
   {:lang "es"
    :title "Privacidad — Daymark"
    :heading "Privacidad"
    :sections
    [{:blocks
      ["Daymark es una aplicación del tiempo sin cuenta de Daymark y sin servidor de Daymark. Esta página es un archivo estático."]}
     {:heading "Lo que Daymark no hace"
      :blocks
      ["No hay backend, ni cuenta, ni analítica, ni telemetría, ni informes de fallos, ni cookies. Daymark no usa una red de distribución ni tipografías alojadas fuera."]}
     {:heading "Ubicación"
      :blocks
      ["La aplicación se abre en un lugar fijo. Pide la ubicación solo después de pulsar Usar mi ubicación. En Android ese permiso es la ubicación aproximada. La ubicación precisa no se declara, y una regla de fusión la quita si una biblioteca intenta añadirla."
       "Antes de cualquier petición del tiempo, las coordenadas se redondean en el dispositivo. El paso de latitud es de al menos 0,025°, y la celda se ensancha en longitud cuando hace falta para cubrir al menos 3 km². La posición sin redondear no se guarda ni se envía."]}
     {:heading "Datos del tiempo"
      :blocks
      ["Open-Meteo es la única fuente externa, para el pronóstico, la calidad del aire y la búsqueda de lugares. Esas respuestas no se guardan como historial."]}
     {:heading "Voz, solo en Android"
      :blocks
      ["La web no tiene controles de voz ni usa la voz del navegador. En Android, Escuchar hoy y Preguntar a Daymark se ejecutan en el dispositivo con Kokoro y Parakeet TDT 0.6B. Los modelos llegan una vez por Play Asset Delivery y después se quedan en el dispositivo. No hay voz por red. El audio y las transcripciones no se escriben en el disco."]}
     {:heading "Widget de la pantalla de inicio"
      :blocks
      ["El widget de Android guarda el nombre del lugar, la temperatura, la condición, la pista del día, la hora, la unidad y el idioma. No guarda coordenadas y no descarga el tiempo por su cuenta."]}
     {:heading "Lo que permanece en el dispositivo"
      :blocks
      [[:p "Las únicas claves del navegador son el idioma (" [:code "daymark.locale"] ") y la unidad de temperatura (" [:code "daymark.unit"] "). La copia de seguridad de Android está desactivada, y las reglas excluyen los archivos, bases de datos, preferencias y datos externos de la aplicación."]]}]}])

(defn page
  "The page map for `lang` (`\"en\"`, `\"fr\"`, or `\"es\"`), or nil."
  [lang]
  (first (filter #(= lang (:lang %)) pages)))
