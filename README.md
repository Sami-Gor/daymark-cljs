# Daymark

**Weather without the noise.**

A calm weather page for the web and for Android. Current conditions, the next hours, rain, UV, air, daylight, and a three-day outlook — no account, no ads, no Daymark server.

**Latest:** [v3.0.0](https://github.com/Sami-Gor/daymark-cljs/releases/tag/v3.0.0) — full ClojureScript rewrite with on-demand voice models. **3.0.0** is this repository: a ClojureScript client and a Capacitor Android shell (versionCode 6). The previous tree is [Sami-Gor/daymark](https://github.com/Sami-Gor/daymark), whose latest GitHub release is v2.5.0.

<p>
  <a href="https://github.com/Sami-Gor/daymark-cljs/releases/tag/v3.0.0"><img alt="Release v3.0.0" src="https://img.shields.io/github/v/release/Sami-Gor/daymark-cljs"></a>
  <a href="https://github.com/Sami-Gor/daymark-cljs/actions/workflows/ci.yml"><img alt="Daymark CLJS CI, jobs privacy-and-cljs and android" src="https://github.com/Sami-Gor/daymark-cljs/actions/workflows/ci.yml/badge.svg?branch=main"></a>
  <a href="https://ko-fi.com/skylinelab"><img alt="Sponsor Daymark on Ko-fi" src="https://img.shields.io/badge/Sponsor-Daymark-FF5E5B?logo=kofi&logoColor=white"></a>
</p>

Privacy notes: [Play data safety](docs/play-data-safety.md) · [English](assets/public/privacy/en.html) · [French](assets/public/privacy/fr.html) · [Spanish](assets/public/privacy/es.html).

A licence file is not in this repository yet. The previous tree is MIT: https://github.com/Sami-Gor/daymark/blob/main/LICENSE

**Android, on the store today:** [Daymark on Google Play](https://play.google.com/store/apps/details?id=io.github.sami_gor.daymark). That listing is version 2.5.0 (updated 10 Dec 2026), package `io.github.sami_gor.daymark`. A re-read of the listing HTML on 12 Dec 2026 still showed 2.5.0 and no occurrence of 3.0.0. This repository’s 3.0.0 release has no store binary attached.

**Web, hosted today:** [https://daymark-weather.pages.dev](https://daymark-weather.pages.dev). That deployment is the previous UI (`Daymark — weather, simply`). It is not this repository’s PWA. Local web is `bb dev` on port 5173 and `bb build:web` into `dist/public`.

[![Daymark](docs/images/daymark-hero.jpg)](https://github.com/Sami-Gor/daymark-cljs/releases/tag/v3.0.0)

## Interface

The shots below are the ClojureScript page after a London forecast. The web bundle has no voice bar.

Full page at desktop width:

![Daymark on a desktop width](docs/images/daymark-desktop.png)

<details>
<summary><strong>Full page at 390px</strong></summary>

<p align="center"><img src="docs/images/daymark-mobile.png" width="320" alt="Daymark at 390 CSS pixels"></p>

</details>

Three days:

![Three-day outlook](docs/images/daymark-forecast.png)

Sun on your skin:

![UV](docs/images/daymark-uv.png)

Air around you:

![Air quality](docs/images/daymark-air-quality.png)

## Weather

| UI heading | What it does |
|---|---|
| Masthead | Wordmark “Daymark”, tagline, EN / FR / ES, °C / °F. Preferences persist as `daymark.locale` and `daymark.unit`. |
| Location | Place search (Open-Meteo geocoding) and **Use my location**. The app opens on London. Empty search copy: “No matching places.” |
| Hero | Place name, temperature, condition, “Feels like”, and a day cue (sun, umbrella, mixed, cloud, fog, snow). |
| Next hours | Up to five hours, with the warmest marked Peak. |
| Chance of rain | Hourly probability, and one sentence for the highest chance in that window. |
| Three days | High / low, condition, rain percent, gusts when present. |
| Sun on your skin | Current UV, guidance, coming hours, coming days, protection window. |
| Sun and daylight | Arc, sunrise, solar noon, sunset, daylight length. |
| Air around you | US AQI, plain-language band, PM2.5, PM10, ozone, NO₂ in µg/m³. |
| Regional model | Shown only inside a regional box. Models in code: UK Met Office 2 km (`ukmo_uk_deterministic_2km`), Météo-France AROME, DWD ICON-D2, NOAA HRRR. Compared warmer, cooler, or in line with the main forecast. London’s rounded cell is inside the UK box. The card is omitted outside the four boxes. |
| Dew point and humidity | Dew point plus humidity percent, or an unavailable line. |
| Forecast risks | Wind, thunder, rain, snow, heat, cold. The disclaimer in the UI is: “Not an official weather warning. These are Daymark's own indicators from the forecast.” |

## Platform scope

| | Android | Web / PWA |
|---|---|---|
| Forecast, air quality, place search | Yes | Yes |
| On-device grid rounding before Open-Meteo | Yes | Yes |
| Language and °C / °F | Yes | Yes |
| Hear Today and Ask Daymark | Yes, after the voice pack is installed | No |
| Home-screen widget | Yes, coordinate-free snapshot | No |
| Native ABI | `arm64-v8a` only | — |

## Privacy

No Daymark server, account, analytics, telemetry, crash reporting, or cookies. [docs/play-data-safety.md](docs/play-data-safety.md) states the same boundary.

Open-Meteo is the only data origin. CSP `connect-src` in `assets/public/index.html` allows only `https://api.open-meteo.com`, `https://air-quality-api.open-meteo.com`, and `https://geocoding-api.open-meteo.com`. `default-src` is `'none'`.

Location is requested only from **Use my location**. Android declares coarse location; `ACCESS_FINE_LOCATION` is removed with a manifest merge rule ([docs/play-data-safety.md](docs/play-data-safety.md)).

Before any Open-Meteo call, `daymark.privacy.grid` snaps the fix on the device: latitude step at least **0.025°**, cell at least **3 km²**. Raw coordinates are not stored.

Browser storage keys are only `daymark.locale` (`en`, `fr`, `es`) and `daymark.unit` (`c`, `f`). This client does not store a list of places.

The service worker `assets/public/sw.js` caches the app shell (`daymark-shell-v3.0.0`) and does not cache `open-meteo.com` responses. Navigations fall back to `/index.html` when offline.

Android sets `android:allowBackup="false"`, with `backup_rules.xml` and `data_extraction_rules.xml` excluding app data.

> Location is requested only from Use my location, then rounded on the device (at least 0.025° of latitude and at least 3 km²) before Open-Meteo. Open-Meteo is the only network data source. Browser storage is `daymark.locale` and `daymark.unit`. Android backup is off.
>
> The policy pages are `/privacy/en.html`, `/privacy/fr.html`, and `/privacy/es.html`.

## Voice

`daymark.voice.bridge/supported?` is true only when Capacitor’s platform is `android` and the `DaymarkVoice` plugin is available. The web bundle does not render the voice card. The card’s heading is “On-device voice”. Buttons are **Hear today** and **Ask Daymark**. Both stay disabled until model status is `installed`.

Voice models are an on-demand Play Asset Delivery pack (`:voice_models`). They are not in git. The user presses **Download voice models**. Progress events use status `not_installed`, `downloading`, `installed`, or `error`. When a local copy exists under `android/voice_models/src/main/assets/`, `bb check:models` checks it against `assets/voice-models.lock.json`. The pinned paths are `kokoro/model_quantized.onnx`, `kokoro/bm_fable.bin`, `parakeet/encoder.int8.onnx`, `parakeet/decoder.int8.onnx`, `parakeet/joiner.int8.onnx`, and `parakeet/tokens.txt`.

**Hear today.** `daymark.voice.narration/hear-today` builds one paragraph from the forecast already on screen: temperature, feels-like, and condition; the day cue; a rain sentence only when the peak probability is finite and at least 40; a UV sentence only when UV is finite and at least 3; an air-quality sentence when US AQI is finite. Narration text follows the interface language. English, French, and Spanish dictionaries share keys. Synthesis uses the one pinned Kokoro voice `bm_fable` (`nativeSynth(text, locale, "bm_fable")`, then 24 kHz mono PCM). There is no second French or Spanish Kokoro file, no Android `TextToSpeech` call, and no browser speech API.

**Ask Daymark.** The tap is what requests `RECORD_AUDIO`. `ParakeetEngine` records up to 8 seconds of 16 kHz mono PCM, transcribes with sherpa-onnx, then zeroes the buffer. The transcript is not written to disk. `daymark.voice.intent/answer` picks the first matching topic, in this order: UV, air, wind, rain, sun, outlook (tomorrow), temperature. Phrases exist for `en`, `fr`, and `es`. Anything else gets the unknown line, which in English is: “I can talk about temperature, rain, UV, air, wind, the sun, or tomorrow.”

## Android widget

The home-screen widget is Android-only. This README does not include a widget screenshot.

- Provider `DaymarkWidgetProvider`, layout `daymark_widget.xml`, minimum **180×80 dp**, resizable, `updatePeriodMillis` **0** (the widget does not poll).
- The app pushes a snapshot through `DaymarkWidget`. Allowed fields (`daymark.voice.widget/snapshot-keys`): `placeLabel`, `tempFormatted`, `conditionLabel`, `dayCue`, `updatedAtIso`, `unit`, `locale`.
- The plugin rejects `lat`, `lon`, `latitude`, and `longitude`.
- Stored in SharedPreferences `daymark_widget_snapshot`.
- Freshness: “Updated HH:mm”, or “Out of date · HH:mm” after **3 hours**. Empty snapshot: place “Daymark”, temperature “—”, line “Open Daymark”.
- A tap opens `MainActivity`. The widget does not call Open-Meteo.

## Support

Daymark is free, with no account and no ads. Ko-fi is optional.

<a href="https://ko-fi.com/skylinelab"><img alt="Sponsor Daymark on Ko-fi" src="https://img.shields.io/badge/Sponsor-Daymark-FF5E5B?logo=kofi&logoColor=white"></a>

The link is the project’s published URL, `https://ko-fi.com/skylinelab`. A fetch on 12 Dec 2026 returned a Cloudflare challenge, so that page’s uptime was not reconfirmed. `.github/FUNDING.yml` is `ko_fi: skylinelab` and names no other platform. The app footer uses a translated text link to the same URL. It does not load this badge.

## Stack

- Clojure 1.12.0, ClojureScript 1.11.132, shadow-cljs 2.28.18 (`:advanced` for the release build)
- Reagent 1.2.0, re-frame 1.4.3, Malli 0.16.4 for the Open-Meteo boundary
- Capacitor 8 (`@capacitor/core` and `@capacitor/android` 8.0.0), web dir `dist/public`
- Babashka tasks in `bb.edn`
- Playwright 1.51 for the PWA
- Android `minSdkVersion` 24, `targetSdkVersion` 36, ABI `arm64-v8a` only, JDK 21
- Weather data: Open-Meteo

## Prerequisites

- JDK 21
- Clojure CLI 1.12
- Babashka 1.4
- Node.js 24
- Android SDK platform 36, plus the Android SDK command-line tools, for `bb build:android` and `bb release`

Set `JAVA_HOME` and `ANDROID_HOME`. `android/local.properties` is gitignored and should point `sdk.dir` at the SDK on a release machine.

## Tasks

`version.edn` is the only version to edit. `bb sync:version` copies it into `package.json`, Gradle, the service worker cache name, and the shadow-cljs default. `bb check:version` fails if those copies drift. The footer reads the same version from the production build.

```bash
bb sync:version   # write version.edn into the other version fields
bb check:version  # fail if those fields drift
bb dev            # shadow-cljs watch on port 5173
bb test:unit      # grid, weather, i18n, voice, and widget tests
bb test:e2e:pwa   # production bundle, then Playwright
bb check:privacy  # manifests, CSP, speech APIs, storage boundary
bb check:models   # Kokoro and Parakeet allow-list and SHA-256 pins
bb check:size     # raw, gzip, and brotli sizes
bb build:web      # dist/public
bb build:android  # signed release AAB; see android/keystore.properties.example
bb release        # version, privacy, models, tests, PWA, Playwright, AAB, size
```

`bb release` is the single release command. Release notes for Play Console data safety are in [docs/play-data-safety.md](docs/play-data-safety.md). Measured web-shell sizes and the still-open original baseline are in [docs/size-comparison.md](docs/size-comparison.md).

## Play Asset Delivery on a device

Build the bundle, then install it with bundletool in local-testing mode so the on-demand pack can be fetched without Play:

```bash
bb build:android
# unsigned local check, when you do not want to sign:
# bb scripts/build-android-release.bb --unsigned
bundletool build-apks \
  --bundle=android/app/build/outputs/bundle/release/app-release.aab \
  --output=daymark.apks \
  --local-testing
bundletool install-apks --apks=daymark.apks
```

In the app, Download voice models requests the pack. Hear Today and Ask Daymark stay disabled until that pack is on the device. Ask Daymark is what requests the microphone.

Model bytes are checked against `assets/voice-models.lock.json` when they are present under `android/voice_models/src/main/assets/`. That directory is gitignored.

Voice models are an on-demand Play Asset Delivery pack (`:voice_models`). They are not in git. The web bundle does not show voice controls.
