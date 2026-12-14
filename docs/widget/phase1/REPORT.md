# Phase 1 — production implementation and verification

> **Historical (Phase 1).** This report captures the pre-cutover state. Current `main` registers
> only `CljsWidgetProvider`; `DaymarkWidgetProvider` and the `:widget-es6` measurement build have
> been removed. The two-provider and ES6 notes below are retained as historical evidence.

**Branch:** `poc/widget-phase0` (base `fd2dc24`, uncommitted)
**Date:** 2026-12-13
**Scope:** Rhino retained; ES5 bundle; frozen Phase 0 visual specification as the rendering authority.
**Verdict:** Phase 1 requirements pass. Both performance criteria are met on the R8 release build
(warm 52 ms median, cold 312 ms median against 200 ms / 1 000 ms limits), parity is unchanged,
and R8 makes the release **smaller** than the pre-widget baseline.

---

## 1. Implementation changes

### Decision layer (ClojureScript)

| File | Change |
|---|---|
| `src/daymark/widget/core.cljs` | Missing-snapshot handling corrected: `current`, every statistic cell, every row and the hourly strip are now forced invisible when no snapshot exists (previously they rendered `—` placeholders). All other decisions unchanged. |
| `test/daymark/widget/core_test.cljs` | New: capacity tiers, compact/wide/large layouts, stale and missing states, every formatting rule, statistic selection and ordering, JSON entry point. |
| `shadow-cljs.edn` | `:widget` build (node-library, advanced, ES5) plus a retained `:widget-es6` measurement build. |

### Android layer

| File | Change |
|---|---|
| `widget/cljs/CljsWidgetProvider.kt` | Production data path: reads the saved snapshot through `WidgetSnapshotStore`; falls back to a deterministic fixture only when a test scenario is set. `onDeleted` now removes the per-instance configuration and clears the snapshot when the last widget goes. Companion `update`/`updateAll`/`ids` for the configuration Activity and the harness. |
| `widget/cljs/WidgetSnapshotStore.kt` | New. Reads the released v2.5 contract (`daymark_widget_data` → `weather`), never fetches, never stores coordinates. |
| `widget/cljs/WidgetConfigStore.kt` | New. Twelve statistics, released order and keys, `stats_<appWidgetId>` persistence. |
| `widget/cljs/WidgetConfigureActivity.kt` | New. Ported configuration screen: same layout, same copy, checkbox + priority arrows, save without fetching. |
| `widget/cljs/CljsWidgetEngine.kt` | Timeout raised to 1 000 ms so the guard covers the accepted cold budget instead of aborting first renders. |
| `widget/cljs/WidgetPocHarnessActivity.kt` | `perf` action added for in-process warm benchmarking; `size`, `scenario`, `stats`, `pin`, `report` retained. |
| `res/layout/widget_configure.xml`, `widget_configure_row.xml`, `drawable/widget_arrow_{up,down}.xml` | Copied byte-identical from `c43b6d6`. |
| `res/values/styles.xml` | New `WidgetConfigTheme` (flat white, `#FF111827` type, `#FF0F766E` accent) so the configuration screen matches the released palette instead of inheriting the app's current accent. |
| `res/values/strings.xml` | Configuration copy and the released statistic labels (`Hourly forecast`, not `Hourly`). |
| `AndroidManifest.xml` | Configuration Activity registered for `APPWIDGET_CONFIGURE`; provider labelled `Daymark CLJS PoC` in this phase (now `Daymark`). |
| `build.gradle` | `implementation org.mozilla:rhino:1.7.15`; `testImplementation org.json:json:20240303`; `minifyEnabled`/`shrinkResources` driven by `-Pdaymark.minify` (default on) so the shrunk and unshrunk builds come from one source state. |
| `proguard-rules.pro` | Keep rules for Rhino (reflection + generated script objects) and for the widget package. |
| `app/src/test/.../CljsWidgetBundleTest.kt` | New JVM suite: ES5 syntax, absence of `Intl`/`toLocaleString`, every fixture's rendered values, runaway-script timeout, broken-bundle exception. |
| `.maestro/04-config-activity.yaml` | Retargeted at this app's configuration Activity (previously the v2.5 build). |

Nothing was redesigned. `widget_weather.xml`, `widget_background.xml` and every dimension, colour and
text style are the frozen Phase 0 assets.

---

## 2. Test results

| Test | Result |
|---|---|
| ClojureScript compile (`bb test:unit`) | **34 tests, 383 assertions, 0 failures** |
| ES5 bundle verification | 0 `const`/`let` declarations, 0 `Intl`, 0 `toLocaleString` — asserted in JVM tests and by inspection of the shipped asset |
| Rhino execution (JVM, shipped bundle) | **7 tests, 0 failures** |
| Formatting fixture comparisons | exact: `10°`, `7°`, `71%`, `12 km/h W`, `0%`, `0.1`, `07:57 / 15:51`, `Updated 14:12`, `May be out of date · 11:12`, `—`, `Weather unavailable` |
| Rendering parity (2×2, 4×2, 4×3, missing) | **PASS** — see §3 |
| Cold performance | **PASS** — 312 ms median, 345 ms worst, limit 1 000 ms (R8 release) |
| Warm performance | **PASS** — 52 ms median, 92 ms worst steady, limit 200 ms (R8 release) |
| Missing-data | **PASS** — place defaults to `Daymark`, status `Open Daymark to load weather`, all content hidden, pixel-parity with the baseline missing state |
| Stale-data | **PASS** — `May be out of date · 11:12`, visible even at 2×2 |
| Timeout fallback | **PASS** — instruction observer aborts at the budget; provider binds the fallback RemoteViews |
| Engine-failure fallback | **PASS** — syntax/compile failures return no model and bind the fallback; no exception escapes the receiver |
| Maestro | **5 flows PASS** (display, tap-to-open, stale, config Activity, size tier). Removal flow is manual — see §6 |
| Manual widget removal | **PASS** — widget deleted through the launcher; `stats_3` removed by `onDeleted`; snapshot key cleared when no widgets remained |
| Actual launcher footprints | **PASS** — 2×2 → 176×124 dp (capacity 2), 4×2 → 368×124 (6), 4×3 → 368×262 (6), 4×5 at the top of a page → 368×330 (8) |
| Release APK/AAB builds | **PASS** — three builds measured (§4) |

### Defect found and fixed

The Phase 0 proof only compared the **live** state. Phase 1's missing-state test showed the widget
rendering `—` placeholders with visible statistic rows where the released widget shows an empty
card. `render-model` now gates `current`, cells, rows and hourly on the presence of a snapshot.
Covered by both the CLJS and JVM suites and by pixel parity against the baseline missing capture.

---

## 3. Rendering parity

Same fixture, same geometry, cropped by each widget's own bounds. Composite images are in
`docs/widget/phase1/parity-*.png` (baseline | rewrite side by side).

| State | Geometry | Max channel delta | Mean | Pixels > 20 |
|---|---|---:|---:|---:|
| 2 × 2 live | 462 × 586 | 15 | 2.78 | **0** |
| 4 × 2 live | 966 × 586 | 18 | 1.82 | **0** |
| 4 × 3 live | 966 × 1214 | 18 | 0.86 | **0** |
| 2 × 2 missing | 462 × 586 | 15 | 2.82 | **0** |

The 4 × 2 text tree is identical to the baseline node for node — all 16 nodes match in text and
pixel bounds (`London`, `Updated 14:12`, `10°`, `Overcast`, six statistic labels and six values).

The residual ≤ 18/255 is the 7.8 % wallpaper show-through of the `#EB111827` surface: the two
widgets are captured over different wallpaper regions. The card fill sampled inside both crops is
identical `(17, 23, 38)`. No pixel exceeds the theoretical bleed bound.

**Configuration screen:** `docs/widget/phase1/config-screen.png` — same layout, copy, ordering
arrows and teal accents as `docs/widget/baseline/widget-config.png`.

---

## 4. Release sizes (same SDK, same toolchain, unsigned)

| Build | APK | AAB |
|---|---:|---:|
| Baseline `fd2dc24` (no widget runtime) | 4,186,682 | 4,031,359 |
| New release, **without** R8 (diagnostic) | 4,809,984 | 4,645,795 |
| New release, **with** R8 | **2,413,140** | **3,168,655** |

| Comparison | APK delta | AAB delta |
|---|---:|---:|
| No R8 vs baseline | +623,302 (+0.59 MiB) | +614,436 |
| **R8 vs baseline** | **−1,773,542 (−42.4 %)** | **−862,704 (−21.4 %)** |

Added dependencies: `org.mozilla:rhino:1.7.15` (jar 1,407,735 B) at runtime; `org.json:json:20240303`
in unit tests only. No native libraries were added.

The previously assumed 2 MB overhead does not apply to a shrunk release: the widget runtime costs
about 0.6 MB before shrinking and R8 more than absorbs it, because the baseline build ships code the
widget path never needs. The 4.1 MB figure quoted in Phase 0 was a **debug** delta and should not be
used for release planning.

R8 does not break the runtime: the signed R8 APK installs, pins, renders and benchmarks on device.

---

## 5. Performance

Measured on the fixed AVD, in-process (`perf` action), so Activity-start overhead is excluded.

| Build | Cold total (ms) | Warm total (ms) |
|---|---|---|
| Debug (5–6 samples) | 606, 607, 617, 707, 863, 962 | 76, 84, 90, 95, 97, 105, 117, 124, 184 |
| **R8 release** | **265, 282, 342, 345** | **16, 33, 51, 53, 54, 64, 92, 211\*** |

\* first render in a fresh process; steady state ≤ 92 ms.

Cold compile drops from 400–900 ms (debug) to 154–239 ms (R8), which is what brings the total
comfortably inside 1 000 ms.

---

## 6. Known limitations (preserved, not concealed)

1. **Removal cannot be automated.** Pixel Launcher exposes no shell API (`cmd appwidget` has no
   implementation on API 34) and the drop target is a `content-desc` node that only exists while a
   drag is in progress. Maestro's `longPressOn` + `swipe` does not reproduce it. Removal was accepted
   manually: long-press → drag to the top → tap `Remove`.
2. **Maestro cannot read Capacitor WebView copy.** The app surface is a single native WebView node,
   so tap-to-open is asserted by the absence of the launcher surface, not by web text.
3. **Injected size options do not change the launcher's footprint.** They change the decision input,
   so content can be clipped by the host. Tier tests assert content, not layout.
4. **Original v2.5 capacity defect retained.** Because the launcher reports landscape minima, tiers
   8 and 12 remain unreachable at most footprints. On this device the largest real footprint is five
   rows (368 × 330 → tier 8); tier 12 was only observable with injected options. This is the released
   behaviour and was not "fixed", per the frozen baseline.
5. **Test surface ships in the build.** `WidgetPocHarnessActivity` and the `scenario` preference are
   present in the release artefact. They must be gated or removed before store distribution.
6. **Two widget providers were registered at this phase.** The existing v3.0 placeholder widget was untouched then; the ClojureScript widget was additive. The legacy provider was retired later, leaving `CljsWidgetProvider` as the sole provider.

---

## 7. Deviations from Phase 0 acceptance criteria

| Phase 0 criterion | Phase 1 status |
|---|---|
| Cold start < 200 ms | Superseded by the approved 200 ms warm / 1 000 ms cold split. Debug build reaches 962 ms cold; R8 release 345 ms. |
| Bundle ~125 KB | 125,810 B (bug fix added 125 B). |
| "No commits" evidence only | Phase 1 adds a production data path, configuration Activity and release measurements; still no commits. |

---

## 8. Outstanding defects

None blocking. Open items:

* Gate the harness Activity and `scenario` preference behind `BuildConfig.DEBUG`.
* Decide whether to fix the inherited landscape-minimum capacity rule (needs a separate, justified
  change, not a silent baseline edit).
* Automated removal remains impossible; keep it on the manual acceptance checklist.
* Attribution of the release delta to individual Rhino classes was not itemised; the aggregate
  measurements above are the evidence.

---

## 9. Evidence index

| Path | Contents |
|---|---|
| `docs/widget/SPEC.md` | frozen visual and behavioural specification |
| `docs/widget/baseline/` | Phase 0 baseline captures |
| `docs/widget/phase1/measurements.json` | machine-readable timings, sizes, parity, footprints |
| `docs/widget/phase1/parity-2x2.png`, `parity-4x2.png`, `parity-4x3.png`, `parity-missing.png` | baseline vs rewrite, side by side |
| `docs/widget/phase1/config-screen.png` | ported configuration Activity |
| `.maestro/0*.yaml` | automation flows |
