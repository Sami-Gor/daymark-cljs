# Daymark

**Weather without the noise.**

A calm, privacy-conscious weather app for the web (PWA) and Android. Current conditions, the next few hours, rain, UV, air quality and daylight — in one readable page, with no account, ads or tracking.

<p>
  <a href="LICENSE"><img alt="Licence: MIT" src="https://img.shields.io/github/license/Sami-Gor/daymark-cljs"></a>
  <a href="https://github.com/Sami-Gor/daymark-cljs/releases/tag/v3.0.0"><img alt="Latest release" src="https://img.shields.io/github/v/release/Sami-Gor/daymark-cljs"></a>
  <a href="https://github.com/Sami-Gor/daymark-cljs/commits/main"><img alt="Last commit" src="https://img.shields.io/github/last-commit/Sami-Gor/daymark-cljs?branch=main"></a>
  <a href="https://github.com/Sami-Gor/daymark-cljs/actions/workflows/ci.yml"><img alt="CI status" src="https://github.com/Sami-Gor/daymark-cljs/actions/workflows/ci.yml/badge.svg?branch=main"></a>
  <a href="https://ko-fi.com/skylinelab"><img alt="Sponsor Daymark on Ko-fi" src="https://img.shields.io/badge/Sponsor-Daymark-FF5E5B?logo=kofi&logoColor=white"></a>
</p>

**Latest:** [v3.0.0](https://github.com/Sami-Gor/daymark-cljs/releases/tag/v3.0.0) — the ClojureScript rewrite, `versionName 3.0.0` / `versionCode 6`.
**Source:** https://github.com/Sami-Gor/daymark-cljs · **Previous tree:** https://github.com/Sami-Gor/daymark

**Live app:** [`https://daymark-weather.pages.dev`](https://daymark-weather.pages.dev) is the Cloudflare Pages project (`daymark-weather`) this repository deploys to. Until the first deploy from this tree lands, that host still serves the previous React build from [Sami-Gor/daymark](https://github.com/Sami-Gor/daymark). Run this one locally with `bb dev` (port 5173), build it with `bb build:web` into `dist/public`, or publish it with `bb deploy:web` — see [Deploy to Cloudflare Pages](#deploy-to-cloudflare-pages).

[![Daymark on desktop and mobile](docs/images/daymark-hero.jpg)](docs/images/daymark-desktop.png)

## Why Daymark?

- **One question, answered well.** Current conditions, feels-like, a plain-English day cue and the next five hours — without dashboards or clutter.
- **The details that change your day.** Rain chance and rainfall, UV with a protection window, air quality, sunrise and sunset, humidity and dew point.
- **Private by architecture.** No accounts, ads, analytics or telemetry; geolocation is requested only when you tap *Use my location*, and weather and place search go directly to Open-Meteo.
- **One codebase, two surfaces.** An installable PWA, plus a Capacitor Android app with the full feature set: on-device Ask Daymark, on-device narration, and a coordinate-free home-screen widget.
- **Rebuilt to last.** Version 3.0.0 is a clean rewrite in ClojureScript (re-frame + Reagent) that keeps the privacy guarantees and reduces what has to be maintained by hand.

## Overview

Daymark is a client-side app on the web and in the Android WebView, with no Daymark-operated backend or database. It calls Open-Meteo directly for weather and place search; Open-Meteo's own handling is governed by its policies. Device location is only requested when you ask for it, and it is rounded on the device before it leaves.

This repository is the third generation of the app, written in ClojureScript and compiled with `shadow-cljs`. The interface is a single 42rem column: the temperature and condition come first, then search, then the day's detail cards.

## Features

- **Current weather** — temperature, feels-like, condition, and a day cue (umbrella / sunglasses / mixed / neutral) in the hero
- **Hourly trend** — a compact five-hour temperature trend with the peak marked; **Chance of rain** — a peak-first droplet timeline for the next five hours
- **3-day forecast** — highs, lows, and precipitation per day
- **Sun on your skin** — current UV index with a protection range gauge, an hourly UV strip and a 3-day outlook
- **Sun & daylight** — sunrise, sunset, solar noon and daylight length with a sun-path arc
- **Air around you** — live US AQI with a plain-English band, plus PM2.5, PM10, ozone and NO₂ readings
- **A look ahead + Regional comparison** — a higher-resolution Open-Meteo model (UKMO 2 km, Météo-France AROME, ICON-D2, HRRR) compared against the wider forecast, hidden wherever no regional model covers the cell
- **Dew point & comfort** — alongside humidity, because dew point is what your skin actually feels
- **Location search** — switch to any city or town using Open-Meteo geocoding, with region/country disambiguation
- **Severe weather risk** — forecast-derived wind, rain, snow, thunderstorm, heat and cold risks, clearly labelled as *not* official warnings
- **Voice (Android only)** — the web/PWA bundle has no voice controls and does not invoke browser speech APIs. On Android, *Hear today* narrates with the bundled Kokoro voice and *Ask Daymark* recognises speech with the bundled Parakeet TDT 0.6B v3 model through sherpa-onnx. Both run on the device; there is no system-TTS, browser-speech or network-voice fallback. The models are an on-demand Play Asset Delivery pack, so the buttons stay disabled until you download them once.
- **English, French and Spanish** — locale-aware interface, guidance and alerts, with a key-parity test across the three dictionaries, defaulting to the browser language
- **°C / °F toggle**, graceful offline shell, and installable as an app (PWA)

## Interface

The design is editorial rather than dashboard-like — a serif-led hero with a plain-English day cue, matched cards, and compact sections that each keep their own personality. These are the ClojureScript page after a London forecast, at desktop and mobile widths.

**The full page at desktop width:**

<details>
<summary><strong>View the full desktop page</strong></summary>

<p align="center"><img src="docs/images/daymark-desktop.png" width="640" alt="Daymark's full page at desktop width"></p>

</details>

**Responsive, mobile-first** — the full page at 390px:

<details>
<summary><strong>View the full mobile page</strong></summary>

<p align="center"><img src="docs/images/daymark-mobile.png" width="320" alt="Daymark's full mobile layout at 390px"></p>

</details>

**The next three days:**

![Forecast cards](docs/images/daymark-forecast.png)

**Sun on your skin** — current UV, the hourly strip and the protection window:

![UV section](docs/images/daymark-uv.png)

**Air around you** — US AQI with the pollutant breakdown:

![Air quality section](docs/images/daymark-air-quality.png)

## Platform scope

| | Android | Web / PWA |
|---|---|---|
| Forecast, air quality, place search | Yes | Yes |
| On-device grid rounding before Open-Meteo | Yes | Yes |
| Language and °C / °F | Yes | Yes |
| Hear today and Ask Daymark | Yes, after the voice pack is installed | No |
| Home-screen widget | Yes, coordinate-free snapshot | No |
| Native ABI | `arm64-v8a` only | — |

## Privacy approach

- **Geolocation is never requested on load.** The app opens on a default location and only touches the Geolocation API when you press *Use my location*.
- **Device coordinates are rounded to a latitude-aware grid on the device before leaving it** — a 0.025° minimum latitude step, with longitude widening only where needed to keep the represented cell at least 3 km². The rounding lives in `daymark.privacy.grid` and runs before any Open-Meteo call. Coordinates are sent only to Open-Meteo endpoints.
- **Approximate location only on Android.** The manifest declares `ACCESS_COARSE_LOCATION` and removes `ACCESS_FINE_LOCATION` with a manifest merge rule, so a merged dependency cannot reintroduce a precise fix.
- **No user history is persisted.** Browser storage is `daymark.locale` (`en`, `fr`, `es`) and `daymark.unit` (`c`, `f`) and nothing else. This client does not keep a list of places, a location history, a search history or transcripts.
- **No analytics or third-party trackers.** Open-Meteo is the only data origin, and the CSP pins `connect-src` to its three hosts with `default-src 'none'`.
- **Speech stays on the device.** Microphone audio is captured only during an Ask Daymark session and recognised in-process; the buffer is zeroed afterwards and the transcript is never written to disk. The one speech-derived network request is the place name in a spoken question, sent as text to Open-Meteo geocoding — the same route as typed search. That is a source-and-test statement, not a packet capture of the shipped build.
- **Android backup is off by declaration** — `android:allowBackup="false"`, with `backup_rules.xml` and `data_extraction_rules.xml` excluding app data from cloud backup and device-to-device transfer.
- **Public privacy policy** — the policy is part of the app at `assets/public/privacy/en.html`, `fr.html` and `es.html`, served at `/privacy/en.html`, `/privacy/fr.html` and `/privacy/es.html`, and the footer links to the version matching the interface language. The Play Console data-safety statement is reconciled in [docs/play-data-safety.md](docs/play-data-safety.md).
- Fonts are self-hosted; no CDN font requests.

## Weather data source

Live forecasts, air-quality data and place-search suggestions come from [Open-Meteo](https://open-meteo.com) — free for non-commercial use, no API key required. Every response is validated at the network boundary with Malli before the UI sees it. The service worker caches the app shell only and never caches Open-Meteo responses.

Device-location labels are resolved locally from bundled GeoNames data; the lookup does not call a geocoder.

## Voice (Android only)

`daymark.voice.bridge/supported?` is true only when Capacitor reports the `android` platform and the `DaymarkVoice` plugin is present, so the web bundle never renders the voice card.

- **Download voice models.** The Kokoro and Parakeet bytes are an on-demand Play Asset Delivery pack (`:voice_models`) and are not in git. Progress moves through `not_installed`, `downloading`, `installed` and `error`. When a local copy exists under `android/voice_models/src/main/assets/`, `bb check:models` verifies it against `assets/voice-models.lock.json`.
- **Hear today.** Builds one paragraph from the forecast already on screen and synthesises it with the single pinned Kokoro voice `bm_fable` at 24 kHz mono. There is no second French or Spanish voice file and no Android `TextToSpeech` call.
- **Ask Daymark.** The tap is what requests `RECORD_AUDIO`. `ParakeetEngine` records up to 8 seconds of 16 kHz mono PCM, transcribes it with sherpa-onnx, and then zeroes the buffer. `daymark.voice.intent` answers UV, air, wind, rain, sun, outlook and temperature questions in English, French and Spanish, and says so plainly when it does not understand.

## Android widget

The home-screen widget is Android-only and coordinate-free by construction.

- Provider `DaymarkWidgetProvider`, layout `daymark_widget.xml`, minimum 180×80 dp, resizable, `updatePeriodMillis="0"` — the widget never polls.
- The app pushes a snapshot through the `DaymarkWidget` plugin. Allowed fields are `placeLabel`, `tempFormatted`, `conditionLabel`, `dayCue`, `updatedAtIso`, `unit` and `locale`; the plugin rejects `lat`, `lon`, `latitude` and `longitude`.
- One snapshot lives in SharedPreferences under `daymark_widget_snapshot`. Freshness reads "Updated HH:mm", and "Out of date · HH:mm" after three hours.
- A tap opens `MainActivity`. The widget does not call Open-Meteo and does not request location.

## PWA / offline behaviour

Daymark installs as a standalone app (manifest and icons included). A minimal service worker caches the **app shell only** — HTML, hashed JS/CSS and fonts — so the app opens offline. Live weather always comes from the network: Open-Meteo responses are never cached, and a cold network shows a friendly error with retry rather than stale data. Updates follow network-first navigation with a versioned cache, so users are never trapped on an old build.

## Architecture

Daymark is a **client-side single-page app + PWA** compiled from ClojureScript.

- **No backend, no database, no server code** — the repository ships static files only
- **No user accounts, no ads, no analytics or telemetry, no cookies**
- Re-frame for state and events, Reagent for views, `shadow-cljs` for the build (`:advanced` in release), Capacitor 8 for the Android shell

All network access goes through one module, [`src/daymark/weather/schema.cljs`](src/daymark/weather/schema.cljs): three Open-Meteo URLs, Malli schemas for forecast, air-quality and geocoding responses, and typed failures at the boundary. [`src/daymark/weather/domain.cljs`](src/daymark/weather/domain.cljs) is pure presentation logic — day cue, hourly trend, rain timeline, UV report, sun path, air summary, dew comfort, severe risks and regional comparison. [`src/daymark/weather/regional.cljs`](src/daymark/weather/regional.cljs) decides which high-resolution model, if any, covers an already-rounded cell.

Privacy is a module, not a habit: [`src/daymark/privacy/grid.cljs`](src/daymark/privacy/grid.cljs) rounds coordinates, and [`src/daymark/privacy/storage.cljs`](src/daymark/privacy/storage.cljs) is the only writer of browser storage. `bb check:privacy` fails the build if the manifest, CSP, speech APIs or storage boundary drift.

## Tech stack

- Clojure 1.12.0 and ClojureScript 1.11.132, compiled with `shadow-cljs` 2.28.18
- Reagent 1.2.0 and re-frame 1.4.3 for views and state
- Malli 0.16.4 at the network boundary
- Capacitor 8 (`@capacitor/core`, `@capacitor/android` 8.0.0), web dir `dist/public`
- Babashka tasks in `bb.edn`; `npx shadow-cljs` and Playwright 1.51 for the PWA
- Android `minSdkVersion` 24, `targetSdkVersion`/`compileSdkVersion` 36, `arm64-v8a` native ABI only, JDK 21
- Weather data: Open-Meteo

## Local development

Requires JDK 21, Clojure CLI 1.12, Babashka 1.4 and Node.js 24. Set `JAVA_HOME` and `ANDROID_HOME`; `android/local.properties` is gitignored and should point `sdk.dir` at the SDK on a release machine.

```bash
bb dev            # shadow-cljs watch on port 5173
bb test:unit      # grid, weather, i18n, voice and widget tests
bb test:e2e:pwa   # production bundle, then Playwright
```

`version.edn` is the only version to edit. `bb sync:version` copies it into `package.json`, Gradle, the service-worker cache name and the shadow-cljs default, and `bb check:version` fails if those copies drift.

## Build

```bash
bb build:web      # dist/public
```

Output lands in `dist/public` — deploy it to any static host. `assets/public/_headers` ships a production security-header set (CSP, HSTS and friends) for hosts that honour it (Cloudflare Pages, Netlify); configure the same headers manually on hosts that don't.

### Deploy to Cloudflare Pages

Production is the Cloudflare Pages project **`daymark-weather`** at <https://daymark-weather.pages.dev>. The deploy uploads exactly what `bb build:web` produces — `dist/public`, including `_headers`, `sw.js`, the self-hosted fonts and the three privacy pages — and never a hand-edited bundle.

Deployment never relaxes a gate. `bb deploy:web` runs `check:version`, `check:privacy`, `check:models`, `test:unit`, `test:e2e:pwa` and `build:web` first, then refuses to upload unless `dist/public/_headers` and `dist/public/index.html` exist. Wrangler's own telemetry is disabled for the command (`WRANGLER_SEND_METRICS=false`); no analytics, cookie or third-party script is added to the app.

**One-off manual deploy** (a machine with Node 24, JDK 21, Babashka and Playwright browsers):

```bash
npx wrangler login      # once per machine, opens the browser
bb deploy:web           # gates → build → upload to daymark-weather, branch main
```

`wrangler` is pinned in `devDependencies` (`3.114.17`) so the uploader is the same version locally and in CI. If you prefer not to install it, the equivalent is `npx --yes wrangler@3.114.17 pages deploy dist/public --project-name=daymark-weather --branch=main` after `bb build:web`.

**Automatic deploy from CI.** On every push to `main`, the `deploy-pages` job in `.github/workflows/ci.yml` runs after `privacy-and-cljs` (version, privacy, model pins, unit tests, production build, Playwright PWA tests) and deploys with `cloudflare/wrangler-action@v3`. It is skipped on pull requests. Two repository secrets are required:

| Secret | Value |
|---|---|
| `CLOUDFLARE_API_TOKEN` | API token with **Cloudflare Pages: Edit** (My Profile → API Tokens → Create Token → Custom token → Account → *Cloudflare Pages* → *Edit*; scope it to the account that owns `daymark-weather`). |
| `CLOUDFLARE_ACCOUNT_ID` | The account ID from the Cloudflare dashboard (Workers & Pages → Overview, right-hand column). |

Add them under **Settings → Secrets and variables → Actions → New repository secret**. Until both exist the job stops before building and fails with an explicit `Missing CLOUDFLARE_API_TOKEN` / `Missing CLOUDFLARE_ACCOUNT_ID` annotation — it never uploads a partial or unverified bundle, and it never falls back to an unauthenticated deploy.

**One-time Cloudflare step: disconnect the old build.** The `daymark-weather` project was previously connected to the React repository. In **Cloudflare Pages → daymark-weather → Settings → Build & deployments**, disconnect that Git integration (or remove the `Sami-Gor/daymark` connection) and confirm the production branch is `main`. Otherwise a push to the old repository can deploy over this one, because both would target the same project and the same production branch. After the switch, deploys arrive only from `Sami-Gor/daymark-cljs` (CI or `bb deploy:web`).

**Verify a deploy.** The security headers come from `dist/public/_headers`; if they are missing, the upload was made from the wrong directory or the file was not copied.

```bash
# Strict CSP and the rest of the header set must be served by Pages itself.
curl -sI https://daymark-weather.pages.dev | tr -d '\r' | grep -iE '^(HTTP/|content-security-policy|strict-transport-security|x-content-type-options|referrer-policy|permissions-policy)'

# The CSP line must start with default-src 'none' and scripts must be self-only.
curl -sI https://daymark-weather.pages.dev | tr -d '\r' \
  | grep -qi "content-security-policy: default-src 'none'; script-src 'self'" \
  && echo "CSP ok" || echo "CSP MISSING - do not treat this deploy as live"

# The three localized privacy pages must return 200.
for page in en fr es; do
  printf 'privacy/%s.html ' "$page"
  curl -s -o /dev/null -w '%{http_code}\n' "https://daymark-weather.pages.dev/privacy/$page.html"
done

# The bundle itself must load, and the service worker must report this version
# (CACHE_NAME is written from version.edn by bb sync:version).
curl -s -o /dev/null -w 'js/main.js %{http_code}\n' https://daymark-weather.pages.dev/js/main.js
curl -s https://daymark-weather.pages.dev/sw.js | grep -o "daymark-shell-v[0-9.]*"
# expect: daymark-shell-v3.0.0
```

A deploy is good only when the CSP line above is present, all three privacy pages answer `200`, and the service worker reports the expected `daymark-shell-v…` version.

## Android app

The Android build wraps the same web bundle in a Capacitor 8 shell (`android/`) with the native `DaymarkVoice` plugin and the coordinate-free widget. Native voice libraries are `arm64-v8a` only.

```bash
bb build:android  # signed release AAB; see android/keystore.properties.example
bb release        # version, privacy, models, tests, PWA, Playwright, AAB, size
```

`bb release` is the single release command. Package `io.github.sami_gor.daymark`, prepared as `3.0.0` / `versionCode 6`; the Play listing currently serves the previous tree's 2.5.0 build, and this repository's 3.0.0 release has no store binary attached.

To exercise the on-demand voice pack without Play, build the bundle and install it with bundletool in local-testing mode:

```bash
bundletool build-apks \
  --bundle=android/app/build/outputs/bundle/release/app-release.aab \
  --output=daymark.apks \
  --local-testing
bundletool install-apks --apks=daymark.apks
```

## Testing

```bash
bb check:privacy  # manifests, CSP, speech APIs, storage boundary
bb check:version  # version.edn drift across package.json, Gradle, service worker
bb check:models   # Kokoro and Parakeet allow-list and SHA-256 pins
bb test:unit      # ClojureScript unit tests on the shadow-cljs :node-test target
bb test:e2e:pwa   # Playwright against the production bundle
bb check:size     # raw, gzip and brotli sizes
```

The unit suite covers the coordinate grid, storage boundary, weather schemas and domain logic, voice intent and narration, widget snapshots, and i18n key parity. The Playwright suite runs against a production build with Open-Meteo traffic mocked. Android flows under `flows/android/` are Maestro scripts and are run on a device rather than in CI.

## Security

Minimal attack surface: no backend, no secrets in the client, a strict CSP for the hosted web/PWA (`default-src 'none'`, `script-src 'self'`), and runtime-validated API responses at the single network boundary. `bb check:privacy` is the CI gate that keeps manifests, CSP, speech APIs and storage in the documented shape. The installed Android WebView does not inherit the hosted site's HTTP security headers.

## Project structure

```
src/daymark/
  core.cljs            entry point (shadow-cljs :init-fn)
  ui/                  re-frame db, events, subs and Reagent views
  weather/schema.cljs  the only network boundary: Open-Meteo URLs + Malli schemas
  weather/domain.cljs  day cue, trend, rain, outlook, UV, sun, air, dew, risks
  weather/regional.cljs  regional-model coverage for a rounded cell
  privacy/grid.cljs    on-device coordinate rounding
  privacy/storage.cljs the only browser-storage writer
  voice/               bridge, intent, narration, widget snapshot
  i18n/                en / fr / es dictionaries + key-parity helpers
assets/public/         index.html, styles.css, sw.js, manifest, fonts, privacy pages
android/
  app/                 Capacitor application module, widget, voice plugin
  voice_models/        on-demand Play Asset Delivery pack (models not in git)
docs/                  ADR, Play data safety, size comparison
flows/                 Maestro scripts for Android
test/                  ClojureScript unit tests
scripts/               Babashka build and verification scripts
```

## Documentation

- [ADR-001: ClojureScript + Maestro rewrite foundation](docs/ADR-001-cljs-maestro-rewrite.md) — the decisions and non-negotiable invariants behind this tree
- [Play data safety](docs/play-data-safety.md) — the Play Console statement, reconciled against this codebase
- [Size comparison](docs/size-comparison.md) — measured web-shell sizes, with the still-open original baseline called out rather than estimated
- Privacy policy in the app: `/privacy/en.html`, `/privacy/fr.html`, `/privacy/es.html`
- The previous tree and its release record: [Sami-Gor/daymark](https://github.com/Sami-Gor/daymark)

## Releases & what's next

**v3.0.0 — ClojureScript rewrite.** Published on this repository as a source release with no store binary attached: the rewrite keeps every original feature and the same privacy guarantees in a smaller, easier-to-maintain codebase. The Android build is prepared as `versionCode 6`, but the Play listing still serves the previous tree's 2.5.0 build. The web app deploys to the existing Cloudflare Pages project `daymark-weather` — see [Deploy to Cloudflare Pages](#deploy-to-cloudflare-pages); the first deploy from this tree replaces the previous React build behind the same URL.

## Known limitations

- **The hosted build is gated on two repository secrets.** `deploy-pages` fails on `main` with an explicit message until `CLOUDFLARE_API_TOKEN` and `CLOUDFLARE_ACCOUNT_ID` are configured, and the old Git-connected build must be disconnected in Cloudflare Pages first — otherwise `Sami-Gor/daymark` can still deploy over the same project.
- **Android only for voice and the widget.** The web/PWA bundle has no speech controls and does not invoke browser speech APIs; there is no browser widget.
- **The voice pack is a download.** Hear today and Ask Daymark stay disabled until the on-demand asset pack is installed, and a sideloaded APK without Play cannot fetch it.
- **`arm64-v8a` only** for the native voice libraries, so voice is unavailable on 32-bit and x86 devices.
- **Regional comparison is model-dependent** and hidden wherever no regional model covers the cell.
- **Severe-weather risks are forecast-derived Daymark estimates, not official warnings.**

## Licence

Daymark is licensed under the [MIT License](LICENSE). Copyright (c) 2026 Sami Belhadj.

The MIT licence covers this repository's own source. Bundled and downloaded third-party components keep their own upstream terms and are **not** relicensed by it:

- **GeoNames** locality data — CC BY 4.0, credited in the in-app privacy policy
- **Kokoro** runtime, model and the `bm_fable` voice — their own licences, listed with the assets; the model bytes are delivered as a Play asset pack and are not in git
- **sherpa-onnx** and the **Parakeet TDT 0.6B v3** model — their own upstream licences
- **Self-hosted fonts** — SIL Open Font License 1.1
- **Clojure and npm dependencies** — declared in [`deps.edn`](deps.edn) and [`package.json`](package.json); each keeps its own licence

Weather data by [Open-Meteo](https://open-meteo.com), under its own terms.

## Contributing

Issues and pull requests are welcome.

- Keep the client-only architecture: no backend, no tracking, and no new third-party network origins without discussion.
- Network, location, voice or storage changes must keep `bb check:privacy` and `bb check:models` green; both encode the invariants this project is built around.
- Follow the existing boundary discipline: Open-Meteo access belongs in `src/daymark/weather/schema.cljs`, coordinate rounding in `src/daymark/privacy/grid.cljs`, and browser storage in `src/daymark/privacy/storage.cljs`.
- Run the same checks as CI before opening a PR:

  ```bash
  bb check:version
  bb check:privacy
  bb check:models
  bb test:unit
  bb test:e2e:pwa
  ```

## Support

Daymark is free, with no account, no ads and no paid tier. Sponsorship is optional and does not unlock anything.

<a href="https://ko-fi.com/skylinelab"><img alt="Sponsor Daymark on Ko-fi" src="https://img.shields.io/badge/Sponsor-Daymark-FF5E5B?logo=kofi&logoColor=white"></a>

[ko-fi.com/skylinelab](https://ko-fi.com/skylinelab) · `.github/FUNDING.yml` declares `ko_fi: skylinelab` and names no other platform.
