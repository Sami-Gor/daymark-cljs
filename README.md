# Daymark

Privacy-first weather. Version 3.0.0 is a ClojureScript client with a Capacitor Android shell. There is no Daymark server, account, analytics, or cookie.

## Platform scope

| | Android | Web / PWA |
|---|---|---|
| Forecast, air quality, place search | Yes | Yes |
| On-device grid rounding before Open-Meteo | Yes | Yes |
| Language and °C / °F | Yes | Yes |
| Hear Today and Ask Daymark | Yes, after the voice pack is installed | No |
| Home-screen widget | Yes, coordinate-free snapshot | No |
| Native ABI | `arm64-v8a` only | — |

Voice models are an on-demand Play Asset Delivery pack (`:voice_models`). They are not in git. The web bundle does not show voice controls.

## Prerequisites

- JDK 21
- Clojure CLI 1.12
- Babashka 1.4
- Node.js 24
- Android SDK platform 36, plus the Android SDK command-line tools, for `bb build:android` and `bb release`

Set `JAVA_HOME` and `ANDROID_HOME`. `android/local.properties` is gitignored and should point `sdk.dir` at the SDK on a release machine.

## Tasks

```bash
bb dev            # shadow-cljs watch on port 5173
bb test:unit      # grid, weather, i18n, voice, and widget tests
bb test:e2e:pwa   # production bundle, then Playwright
bb check:privacy  # manifests, CSP, speech APIs, storage boundary
bb check:models   # Kokoro and Parakeet allow-list and SHA-256 pins
bb check:size     # raw, gzip, and brotli sizes
bb build:web      # dist/public
bb build:android  # web bundle, then the release AAB
bb release        # the checks above, Playwright, AAB, then the size report
```

`bb release` is the single release command. It runs privacy and model checks, unit tests, the PWA build, Playwright, the Android bundle, and the size report.

## Play Asset Delivery on a device

Build the bundle, then install it with bundletool in local-testing mode so the on-demand pack can be fetched without Play:

```bash
bb build:android
bundletool build-apks \
  --bundle=android/app/build/outputs/bundle/release/app-release.aab \
  --output=daymark.apks \
  --local-testing
bundletool install-apks --apks=daymark.apks
```

In the app, Download voice models requests the pack. Hear Today and Ask Daymark stay disabled until that pack is on the device. Ask Daymark is what requests the microphone.

Model bytes are checked against `assets/voice-models.lock.json` when they are present under `android/voice_models/src/main/assets/`. That directory is gitignored.

## Privacy

Location is requested only from Use my location, then rounded on the device (at least 0.025° of latitude and at least 3 km²) before Open-Meteo. Open-Meteo is the only network data source. Browser storage is `daymark.locale` and `daymark.unit`. Android backup is off.

The policy pages are `/privacy/en.html`, `/privacy/fr.html`, and `/privacy/es.html`.
