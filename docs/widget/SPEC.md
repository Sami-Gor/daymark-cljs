# Daymark Android widget — frozen visual & behavioural specification

**Status:** FROZEN baseline for the ClojureScript rewrite (Phase 0A).
**Authority:** the released v2.5 widget sources at historical commit `c43b6d6`.
**Captured:** 2026-12-13 on a fixed emulator profile (below).
**Rule:** any visual or behavioural difference from this document is a defect in the rewrite,
unless this document is amended first, with evidence.

> **Historical baseline (v2.5).** This file records the frozen v2.5 behavior used for parity work.
> Current Daymark 3.0 differs: the active staleness threshold is 3 hours (not 2), the legacy
> `DaymarkWidgetProvider` is retired, and `CljsWidgetProvider` is the sole registered provider.
> The 2.2.0 / versionCode 4 APK identity below is the historical capture, not the current
> 3.0.0 / versionCode 6 app.

---

## 1. Provenance of the baseline

| Item | Value |
|---|---|
| Source repository | Historical v2.5 widget baseline (read-only reference) |
| Source commit | `c43b6d6cf6fc9cf7ab2a10b9e4e5b125536a8fdd` |
| Widget package | `io.github.sami_gor.daymark.widget` |
| Baseline APK | built from the `c43b6d6` tree, `android/app/build/outputs/apk/debug/app-debug.apk` (179,142,332 B) |
| APK identity | `io.github.sami_gor.daymark.v25finalvalidate`, versionCode 4, versionName 2.2.0 |
| Widget sources verified | all 17 widget source/resource files byte-identical to `c43b6d6` (`git hash-object` = `git rev-parse c43b6d6:<path>`) |

The captured APK was produced from a working tree whose widget sources and resources are
byte-identical to `c43b6d6`, so the screenshots below are the authoritative v2.5 rendering.

## 2. Capture device (fixed profile — must not drift)

| Property | Value |
|---|---|
| AVD name | `daymark-phase0-api34` |
| Device profile | Pixel 6 (`pixel_6`) |
| Android | API 34, `google_apis`, `arm64-v8a` |
| Density | **420 dpi** (density factor 2.625) |
| Display | 1080 × 2400 px |
| Launcher | `com.google.android.apps.nexuslauncher` (Pixel Launcher) |
| Workspace bounds | `[57,223] – [1023,1751]` |
| Capture command | `adb exec-out screencap -p` (no scaling, no rotation) |

All pixel figures in this document are **device pixels at 420 dpi**.
dp = px ÷ 2.625.

---

## 3. Screenshots

Stored in `docs/widget/baseline/` (full-screen 1080×2400 captures; the widget rect is listed
so a comparison can crop exactly).

| File | Widget rect (px) | dp | State |
|---|---|---|---|
| `widget-picker-preview.png` | n/a | n/a | Widget browser entry + collapsed preview |
| `widget-config.png` | n/a | n/a | Configuration Activity (defaults) |
| `widget-2x2-live.png` | `[57,537]–[519,1123]` | 176 × 223 | Fresh data, compact |
| `widget-4x2-live.png` | `[57,537]–[1023,1123]` | 368 × 223 | Fresh data, wide |
| `widget-4x3-live.png` | `[57,537]–[1023,1751]` | 368 × 343 | Fresh data, wide + tall |
| `widget-2x2-missing.png` | `[57,537]–[519,1123]` | 176 × 223 | No snapshot stored |
| `widget-2x2-stale.png` | `[57,537]–[519,1123]` | 176 × 223 | Snapshot older than 2 h |

Live fixture (the snapshot actually rendered):

```json
{"unit":"celsius","placeName":"London","fetchedAt":1797171172062,
 "condition":"Overcast","aqiLabel":"Good","temperatureC":9.8,"feelsLikeC":6.9,
 "humidity":71,"windKmh":11.9,"windDirectionDegrees":268,"rainProbability":0,
 "rainfallMm":0,"uvIndex":0.1,"aqi":29,"pressureHpa":1019.3,"visibilityKm":13.08,
 "weatherCode":3,"sunrise":"2026-12-13T07:57","sunset":"2026-12-13T15:51",
 "hourly":[{"time":"2026-12-13T14:00","temperatureC":9.8,"precipitationProbability":0},
           {"time":"2026-12-13T15:00","temperatureC":9.5,"precipitationProbability":0},
           {"time":"2026-12-13T16:00","temperatureC":9.1,"precipitationProbability":0},
           {"time":"2026-12-13T17:00","temperatureC":8.6,"precipitationProbability":0}]}
```

Defaults selected for every capture:
`temperature,feels_like,humidity,wind,rain_probability,hourly,uv_index,sun`
(stored per instance as `stats_<appWidgetId>` in SharedPreferences `daymark_widgets`).

---

## 4. Layout anatomy (`res/layout/widget_weather.xml`)

Root: `LinearLayout` `@id/widget_root`, vertical, `match_parent` × `match_parent`,
**padding 14dp** (overridden to **8dp** when `capacity == 2`), background
`@drawable/widget_background`.

`widget_background` = `<solid #EB111827>` (92 % opaque near-black navy),
`<corners radius 18dp>`, `<stroke width 1dp color #33FFFFFF>`.

```
widget_root (padding 14dp | 8dp compact)
├─ header row (horizontal, center_vertical)
│   ├─ widget_place      w=0dp weight=1, 15sp bold  #FFFFFFFF, maxLines 1, ellipsize end
│   └─ widget_updated    wrap,            9sp        #99FFFFFF, maxLines 1, ellipsize end
├─ widget_current (horizontal, center_vertical, marginTop 8dp)
│   ├─ widget_temp       wrap, 38sp bold #FFFFFFFF (30sp compact)
│   └─ widget_condition  w=0dp weight=1, 11sp #CCFFFFFF, marginStart 8dp,
│                        maxLines 3, ellipsize end   (GONE when compact)
├─ widget_stats (vertical, marginTop 6dp)
│   └─ 6 rows × 2 cells; cell = w=0dp weight=1, marginEnd 8dp on the left cell
│       ├─ label  8sp, #99FFFFFF, allCaps, maxLines 2, ellipsize end
│       └─ value 12sp bold, #FFFFFFFF, maxLines 2, ellipsize end
├─ widget_hourly (vertical, marginTop 6dp)
│   ├─ caption "NEXT HOURS" 8sp #99FFFFFF allCaps
│   └─ 4 columns (weight 1): time 9sp #CCFFFFFF / temp 11sp bold #FFFFFFFF / rain 9sp #99FFFFFF
└─ widget_footer (marginTop 4dp) 8sp #80FFFFFF, maxLines 1, ellipsize end
```

### Spacing / size summary

| Element | dp | px @420 |
|---|---|---|
| Root padding (normal) | 14 | 36.75 |
| Root padding (compact) | 8 | 21 |
| Corner radius | 18 | 47.25 |
| Stroke | 1 | 2.625 |
| Header → current | 8 | 21 |
| Current → stats | 6 | 15.75 |
| Stats → hourly | 6 | 15.75 |
| Hourly → footer | 4 | 10.5 |
| Inter-cell gap | 8 | 21 |
| Min widget size | 110 × 110 | 288.75 × 288.75 |

### Typography

| Role | Size | Weight | Colour |
|---|---|---|---|
| Place | 15sp | bold | `#FFFFFFFF` |
| Updated / stale | 9sp | regular | `#99FFFFFF` |
| Temperature | 38sp (30sp compact) | bold | `#FFFFFFFF` |
| Condition | 11sp | regular | `#CCFFFFFF` |
| Stat label | 8sp | regular, allCaps | `#99FFFFFF` |
| Stat value | 12sp | bold | `#FFFFFFFF` |
| Hourly caption | 8sp | regular, allCaps | `#99FFFFFF` |
| Hourly time | 9sp | regular | `#CCFFFFFF` |
| Hourly temp | 11sp | bold | `#FFFFFFFF` |
| Hourly rain | 9sp | regular | `#99FFFFFF` |
| Footer | 8sp | regular | `#80FFFFFF` |

Font family: platform default (`sans-serif` → Roboto). No custom typeface.

### Colour tokens

| Token | Value | Use |
|---|---|---|
| Widget surface | `#111827` @ 92 % (`#EB111827`) | card background |
| Border | `#33FFFFFF` (20 % white), 1dp | card outline |
| Primary text | `#FFFFFFFF` | place, temp, values |
| Secondary text | `#CCFFFFFF` (80 %) | condition, hourly time |
| Muted text | `#99FFFFFF` (60 %) | updated, labels, caption, hourly rain |
| Faint text | `#80FFFFFF` (50 %) | footer |

---

## 5. Launcher size model and capacity tiers

The launcher passes padded portrait/landscape sizes; the provider reads
`OPTION_APPWIDGET_MIN_WIDTH` / `OPTION_APPWIDGET_MIN_HEIGHT`. Observed on the fixed profile:

| Cell span | Portrait px | Landscape px | Reported min (w × h) |
|---|---|---|---|
| 2 × 2 | 176 × 223 | 361 × 125 | 176 × 124 |
| 4 × 2 | 368 × 223 | 734 × 125 | 368 × 124 |
| 4 × 3 | 368 × 343 | 734 × 194 | 368 × 194 |
| 4 × 4 | 368 × 462 | 734 × 262 | 368 × 262 |

Capacity rule (`WeatherWidgetProvider.capacity`), evaluated on the reported min sizes:

```java
if (width > 0 && height > 0 && width < 220 && height < 220) return 2;
if ((width > 0 && width < 340) || (height > 0 && height < 300)) return 6;
if (height > 0 && height < 380) return 8;
return 12;
```

Consequences on this launcher (because `MIN_HEIGHT` is the **landscape** height):

| Cell span | capacity | stat rows shown | hourly | footer |
|---|---|---|---|---|
| 2 × 2 (176×124) | 2 | 1 | hidden | hidden |
| 4 × 2 (368×124) | 6 | 3 | hidden | hidden |
| 4 × 3 (368×194) | 6 | 3 | hidden | hidden |
| 4 × 4 (368×262) | 6 | 3 | hidden | hidden |

**Latent defect carried from v2.5:** with a launcher that reports separate portrait/landscape
minima, tiers 8 and 12, the hourly strip and the footer are unreachable, because
`MIN_HEIGHT < 300` always holds (landscape height ≤ 262 for every reachable span).
The rewrite must reproduce this behaviour exactly for parity; the defect must be fixed only
as a separate, explicitly approved change.

**Launcher ceiling:** the workspace is `[57,223]–[1023,1751]`, so the home screen can host at
most 4 columns × 3 rows of this widget. Tiers 8 and 12 must be exercised through a host
harness (instrumentation with `AppWidgetManager.updateAppWidgetOptions`), not the launcher.

---

## 6. Behavioural states

### 6.1 Fresh

* `fetchedAt > 0` and `now − fetchedAt ≤ 2 h`.
* Header right shows `Updated HH:mm` (24-hour, `Locale.getDefault()`).
* Hidden when `compact || narrow`, where `narrow = width > 0 && width < 300`.

### 6.2 Stale

* `now − fetchedAt > 2 h` (`WidgetFormatter.STALE_AFTER_MS = 7,200,000 ms`).
* Header right shows `May be out of date · HH:mm` — **always visible**, including compact
  and narrow. Verified in `widget-2x2-stale.png`.

### 6.3 Missing

* No snapshot, or `fetchedAt ≤ 0`.
* `widget_place` = `"Daymark"`, rendered truncated to `"Da…"` by the weighted header at 2×2.
* Header right = `"Open Daymark to load weather"`.
* `widget_current`, `widget_stats`, `widget_hourly` all GONE; only the surface remains.
  Verified in `widget-2x2-missing.png`.
* Footer text is still bound (`Daymark · Open-Meteo`) but its visibility follows the normal rule.

### 6.4 Interaction

* Whole widget (root) carries a `PendingIntent` to `MainActivity`
  (`FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP`, request code = appWidgetId,
  `FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE`).
* `android:widgetFeatures="reconfigurable"` → the launcher's edit affordance opens the
  configuration Activity.

---

## 7. Configuration screen

`WeatherWidgetConfigureActivity` — `res/layout/widget_configure.xml`, light theme.

* Title: `Widget statistics`.
* Subtitle: `Choose statistics. Use the arrows to prioritise; higher items appear first when
  the widget is small.`
* List of all 12 statistics with checkbox + up/down arrows; first item's up arrow and last
  item's down arrow are disabled (grey `#CCCCCC`-class tint); checkboxes use the app accent
  (`#0F766E`-class teal).
* Actions: `CANCEL` and `SAVE WIDGET` (teal, allCaps).
* Statistics, in default order: Temperature, Feels, Humidity, Wind, Rain, Hourly forecast,
  UV, Sunrise/set, Rainfall, Air, Pressure, Visibility.
* Defaults checked: the first eight (Temperature … Sunrise/set).
* Saving writes `stats_<appWidgetId>` and re-renders the widget without fetching weather.

---

## 8. Formatting rules (must be reproduced exactly)

| Statistic | Rule | Example |
|---|---|---|
| Temperature | `round(c or c*9/5+32)` + `°` | `10°` |
| Feels like | same | `7°` |
| Humidity / rain probability | `round(v)` + `%` | `71%` |
| Wind | `round(km/h or mph)` + ` km/h`/` mph` + compass point | `12 km/h W` |
| Rainfall | `%.1f mm` (Locale.US) | `0.0 mm` |
| UV | `%.1f` (Locale.US) | `0.1` |
| AQI | `round(v)` + ` ` + label (snapshot label, else band label) | `29 Good` |
| Pressure | `round(hpa)` + ` hPa` | `1019 hPa` |
| Visibility | `≥10 → round + " km"`, else `%.1f km` | `13 km` |
| Sunrise/set | `HH:mm / HH:mm` extracted from ISO minute strings | `07:57 / 15:51` |
| Hourly time | `HH:mm` extracted from `time` | `14:00` |
| Missing numeric | `—` (em dash) | `—` |
| Condition | snapshot `condition`, else WMO code table, else `Weather unavailable` | `Overcast` |
| Compass | 8-point, `round(((deg % 360) + 360) % 360 / 45) % 8` | `268 → W` |

AQI fallback bands (only when the snapshot carries no label):
`≤50 Good`, `≤100 Moderate`, `≤150 Sensitive`, `≤200 Unhealthy`, `≤300 Very unhealthy`,
else `Hazardous`.

---

## 9. Data contract (snapshot)

SharedPreferences file `daymark_widget_data.xml`, single key `weather`, JSON:

| Key | Type | Notes |
|---|---|---|
| `unit` | `"celsius"` \| `"fahrenheit"` | anything else normalises to celsius |
| `placeName` | string | empty → `"Daymark"` |
| `fetchedAt` | epoch ms | drives freshness |
| `condition` | string | optional |
| `weatherCode` | int | WMO fallback |
| `aqiLabel` | string | optional |
| `temperatureC`, `feelsLikeC`, `humidity`, `windKmh`, `windDirectionDegrees`, `rainProbability`, `rainfallMm`, `uvIndex`, `aqi`, `pressureHpa`, `visibilityKm` | number | nullable |
| `sunrise`, `sunset` | `yyyy-MM-ddTHH:mm` | nullable |
| `hourly[0..3]` | `{time, temperatureC, precipitationProbability}` | up to 4 rendered |

Hard constraints enforced by `WidgetSyncPlugin` on write:
no coordinates, no forbidden keys, payload ≤ 16,384 characters.

---

## 10. Parity acceptance criteria (Phase 0C)

For each of the three reachable configurations plus the missing/stale states:

1. Same widget rect (px) and same root padding.
2. Identical visible element set (place, updated, current, stats rows, footer).
3. Identical text strings, glyph for glyph.
4. Identical text sizes (sp → px) and colours.
5. Pixel comparison inside the card, inset 24 px from each edge (excludes launcher-rounded
   corners and wallpaper bleed): **0 differing pixels** tolerated for text/background,
   ≤ 0.05 % for anti-aliasing noise.
6. Structural equality of the generated `RemoteViews` action list (same `setTextViewText`,
   `setViewVisibility`, `setViewPadding`, `setTextViewTextSize` calls with equal arguments).

Any deviation requires amending this document with evidence before the rewrite continues.
