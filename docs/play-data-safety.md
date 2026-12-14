# Play Console Data Safety

Answers below match the Daymark 3.0.0 codebase. They are the form responses for Google Play Console's Data Safety section. The public policy pages are `privacy/en.html`, `privacy/fr.html`, and `privacy/es.html`, plus the static aliases `privacy/index.html`, `fr/privacy/index.html`, and `es/privacy/index.html` (and clean-URL `privacy.html`, `fr/privacy.html`, `es/privacy.html`), rendered from `src/daymark/privacy/policy.cljc` into `dist/public/` by `bb build:web`. The canonical Play Console privacy policy URL is `https://daymark-weather.pages.dev/privacy/en` (served directly, without the `.html` 308 redirect); `/privacy`, `/fr/privacy`, and `/es/privacy` are preserved as static aliases.

## Data collection and sharing

Daymark does not collect user data for Daymark, and it does not share user data with a Daymark server. There is no Daymark backend, no account, no analytics, no telemetry, no crash reporting, and no third-party advertising or tracking SDK.

The only network data source is Open-Meteo, over HTTPS, for the forecast, air quality, and place search. Those requests are not tied to an account.

## Approximate location

| Play question | Answer |
|---|---|
| Collected? | Yes, approximate location only, and only after the user presses Use my location |
| Shared? | Sent to Open-Meteo to fetch the forecast and air quality. Not sold, not used for ads, not linked to an identity |
| Processed | Ephemeral. The device snaps the fix to a latitude-aware grid of at least 0.025° and at least 3 km² before the request |
| Stored on device? | No coordinates are written to browser storage or to the widget snapshot |
| Optional? | Yes. The app opens on a fixed place and works without the permission |

Android declares `ACCESS_COARSE_LOCATION` only. The manifest removes `ACCESS_FINE_LOCATION` with `tools:node="remove"` so a dependency cannot merge fine location in.

## Audio (microphone)

| Play question | Answer |
|---|---|
| Collected? | Yes, only after the user taps Ask Daymark on Android |
| Shared? | No. Audio is not transmitted off the device |
| Processed | 100% on device with Parakeet TDT 0.6B through sherpa-onnx. The PCM buffer is zeroed in memory immediately after transcription |
| Stored? | No. Audio and transcripts are not written to disk |
| Optional? | Yes. Hear Today does not use the microphone. The web app has no voice controls |

`RECORD_AUDIO` is the manifest permission. The prompt is the Ask Daymark tap, not app startup.

## Files and docs (voice models)

Kokoro and Parakeet TDT 0.6B are an on-demand Play Asset Delivery pack named `:voice_models`. The user downloads them once; after that they stay on the device. The app ships `arm64-v8a` only. The model bytes are not a user-data type collected by Daymark.

Hear Today uses Kokoro on device. There is no network speech and no Android system speech fallback.

## App activity, device IDs, and diagnostics

Not collected. There is no analytics SDK, no crash SDK, and no advertising ID.

## Personal info, financial info, photos, contacts, calendar, messages

Not collected.

## Local storage and backup

Browser storage is limited to `daymark.locale` (`en`, `fr`, or `es`) and `daymark.unit` (`c` or `f`).

The home-screen widget keeps one coordinate-free snapshot in SharedPreferences named `daymark_widget_snapshot`: place label, formatted temperature, condition, day cue, timestamp, unit, and locale, plus coordinate-free readings (feels-like, humidity, wind, rain, UV, AQI, sunrise/sunset) and hourly slots. It does not fetch weather.

`android:allowBackup="false"`. `backup_rules.xml` and `data_extraction_rules.xml` exclude `root`, `file`, `database`, `sharedpref`, and `external`, and they contain no `<include` rules. Cloud backup and device-to-device transfer are both excluded.

## Security practices

| Practice | Answer |
|---|---|
| Data encrypted in transit | Yes. Open-Meteo is requested over HTTPS. The content-security policy allows only those Open-Meteo hosts |
| Users can request deletion | Nothing account-linked is stored. Clearing app storage removes the locale, the unit, and the widget snapshot |
| Independent security review | No |

## Data types to declare

Declare approximate location and microphone audio as collected, optional, not shared with third parties for advertising, and not linked to identity. Location is shared only with Open-Meteo for the weather response. Audio is not shared. Do not declare analytics, crash logs, device IDs, or precise location.
