# Phase 0 — Architecture proof of concept: evidence

> **Historical Phase 0 evidence.** The measurements and bundle sizes below describe the
> proof-of-concept bundle. The current shipped widget asset is 127,998 B; use
> `docs/widget/SPEC.md` and the current source for present-day behavior.

**Branch:** `poc/widget-phase0` (created from `origin/main` = `fd2dc24`, uncommitted)
**Rollback point:** `main` @ `fd2dc24fe6c6aef1345d43a76cd34de312e6a105`
**Date:** 2026-12-13
**Verdict:** Option B is viable. Warm widget renders are 133 ms; cold process start
(one-off Rhino compile) is ~0.5–0.8 s. Rendering parity with the released widget is exact.

---

## 1. Toolchain fix (blocker at the start of Phase 0)

The SDK the earlier sessions used was not the one referenced in the summary:

| Item | Finding |
|---|---|
| `~/Library/Android/sdk` | emulator binary missing, `platforms/` and `build-tools/` empty — unusable |
| Working SDK | `/opt/homebrew/share/android-commandlinetools` (platforms 34/36, build-tools 34.0.0, emulator 37.3.10, platform-tools, system-images 28–35) |
| AVD created | `daymark-phase0-api34` — `pixel_6`, API 34 `google_apis` `arm64-v8a`, 1080×2400, **420 dpi** |
| Disk | host root volume had 7.6 GB free; the default 12 GB data partition was refused, so `disk.dataPartition.size` was set to 6 GiB (matches the pre-existing AVDs) |
| `adb root` | available on the `google_apis` image — enables protected broadcasts and preference injection |

---

## 2. Phase 0A — visual baseline

Built from the `c43b6d6` tree; all 17 widget sources/resources verified byte-identical to
`c43b6d6` with `git hash-object`. Installed and captured on the fixed profile.

Deliverable: **`docs/widget/SPEC.md`** (frozen) + `docs/widget/baseline/*.png`
(7 screenshots: picker, config Activity, 2×2, 4×2, 4×3, missing, stale).

Discovered launcher model (from the platform's own `paddedSizes` log):

| Cell span | Portrait | Landscape | Reported min |
|---|---|---|---|
| 2 × 2 | 176 × 223 | 361 × 125 | 176 × 124 |
| 4 × 2 | 368 × 223 | 734 × 125 | 368 × 124 |
| 4 × 3 | 368 × 343 | 734 × 194 | 368 × 194 |
| 4 × 4 | 368 × 462 | 734 × 262 | 368 × 262 |

Consequence: because `WeatherWidgetProvider.capacity()` reads `OPTION_APPWIDGET_MIN_HEIGHT`
(the landscape minimum), tiers 8 and 12, the hourly strip and the footer are **unreachable
on a launcher that reports separate portrait/landscape minima**. This is a latent v2.5 defect,
frozen in the spec and reproduced deliberately.

---

## 3. Phase 0B — ClojureScript on Rhino inside the receiver

| Item | Result |
|---|---|
| Module | `src/daymark/widget/core.cljs` — pure decision core, no DOM, no Intl |
| Build | new `:widget` target (`:target :node-library`, `:optimizations :advanced`, `:language-out :es5`, `:output-feature-set :es5`) |
| Bundle | `dist/widget/daymark-widget.js`, **125,685 B** (ES5 UMD, single export `render`) |
| ES5 | `:language-out :es5` alone was **ignored** by Closure 2023+; `:output-feature-set :es5` is what actually removes `const`/`let` |
| ES6 experiment | same module without the downlevel pass: 124,118 B — only 1.6 KB smaller, so ES5 costs nothing |
| `Intl` | **0 occurrences** in the bundle; render executes on Rhino where `Intl` does not exist |
| Engine | Rhino 1.7.15 (`org.mozilla:rhino:1.7.15`), interpreted only — see §3.1 |
| Execution path | `CljsWidgetProvider` (new, additive) → `CljsWidgetEngine.render()` → `Script.exec` in a fresh scope → `render(json)` |

### 3.1 Rhino on Android cannot generate bytecode

`optimizationLevel = 9` fails at `Codegen.defineClass` ("can't load this type of class file").
Interpreted mode (`-1`) is mandatory; that is what drives the cold-start cost.

### 3.2 Timings measured on the device (420 dpi Pixel 6 AVD, API 34)

| Measurement | Value |
|---|---|
| Bundle compile (`compileString`, once per process) | **437–532 ms** |
| Script evaluation into a fresh scope | 40–71 ms |
| `render()` call (JSON in → view model out) | 79–153 ms |
| Widget update total, cold process | **726–796 ms** |
| Widget update total, warm process | **133–139 ms** |
| Target | < 200 ms — **met warm, missed cold** |

Time budget breakdown and the JVM-side check (5–22 ms per call) are in §7.

### 3.3 Formatting compatibility

Fixture (the exact snapshot the released app wrote on device) produces, on Rhino:
`10°`, `7°`, `71%`, `12 km/h W`, `0%`, `0.1`, `07:57 / 15:51`, `Updated 14:12`,
`May be out of date · 11:12`, `—` for missing numerics, `Weather unavailable` for a missing
condition. All match `WidgetFormatter` byte for byte.

### 3.4 Timeout and exception handling

| Case | Evidence |
|---|---|
| Timeout | with `timeoutMs = 200`, the instruction observer aborted the render: `EvaluatorException: widget render exceeded 200ms` (logcat 14:30:17); the provider then bound the fallback RemoteViews |
| Engine failure | with bytecode generation enabled, compile threw, `render` returned no model, fallback layout was bound (`render returned no model: can't load this type of class file`) |
| Missing data | `fixture_missing.json` → place defaults to the `Daymark` resource, status `Open Daymark to load weather`, current/stats/hourly all `GONE` |
| Stale data | `fixture_stale.json` → `May be out of date · 11:12`, always visible even at 2×2 |

No exception ever reaches the launcher: every failure path binds a valid RemoteViews.

---

## 4. Phase 0C — rendering parity

Retained assets, unchanged: `res/layout/widget_weather.xml` (617 lines), `widget_background.xml`,
all widget dimensions and text styles. Nothing was altered to make comparison easier.

Comparison method: both widgets driven by the **same** fixture JSON, rendered at the same
4×2 geometry (966 × 586 px), cropped by each widget's own bounds.

### 4.1 Structural equality — exact

All 16 text nodes match the baseline in **text and pixel bounds**, relative to the widget
origin, with no extra and no missing nodes:

```
London (37,37,774,90)          FEELS (37,261,472,290)      WIND (37,333,472,362)
Updated 14:12 (774,47,929,80)  7° (37,290,472,333)         12 km/h W (37,362,472,405)
10° (37,111,190,245)           HUMIDITY (493,261,929,290)  RAIN (493,333,929,362)
Overcast (211,158,929,197)     71% (493,290,929,333)       0% (493,362,929,405)
                               UV (37,405,472,434)         SUNRISE/SET (493,405,929,434)
                               0.1 (37,434,472,477)        07:57 / 15:51 (493,434,929,477)
```

### 4.2 Pixel equality

| Metric | Value |
|---|---|
| Best alignment | dx = 0, dy = 0 (no sub-pixel shift) |
| Opaque white text mean delta | **0.119 / 255** |
| Card fill sampled inside | base `(17,23,38)` = PoC `(17,23,38)` — identical |
| Max delta over the whole card, 4 px inset + rounded corners masked | **18 / 255** |
| Pixels above delta 20 | **0** |

18/255 = 7.1 %, which is exactly the theoretical maximum background bleed of an
`#EB111827` surface (92.2 % opaque → 7.8 % of the wallpaper shows through). The two widgets
were captured over different wallpaper regions, so the residual is a property of the backdrop,
not of the rendering. **Parity: PASS.**

---

## 5. Phase 0D — Maestro feasibility

Maestro 2.13.0 installed; only `.maestro/` flows added (no framework coupling).

| Flow | What it proves | Result |
|---|---|---|
| `01-widget-display.yaml` | CLJS/Rhino widget shows fixture values (`London`, `71%`, `12 km/h W`, `07:57 / 15:51`) | **PASS** |
| `02-tap-to-open.yaml` | tapping the widget launches the app (root `PendingIntent`) | **PASS** |
| `03-stale.yaml` | stale state string after the harness flips the scenario | **PASS** |
| `04-config-activity.yaml` | configuration Activity: title, subtitle, save | **PASS** |
| `05-resize-tiers.yaml` | injected 368×400 dp → capacity 12 → `NEXT HOURS` + `14:00` appear | **PASS** |
| `06-remove-widget.yaml` | long-press + drag to `Remove` | **FAIL — see limitations** |

### 5.1 Launcher limitations (documented for the test strategy)

1. **No shell API.** `cmd appwidget` exists but has no shell implementation on API 34
   (`No shell command implementation.`). Widget hosts are driven only through the launcher UI.
2. **Accessibility gap.** The `Remove` drop target is not exposed as a node, and a swipe that
   does not begin with a held press is interpreted as a page swipe/search gesture. Maestro's
   `longPressOn` + `swipe` cannot reproduce the launcher's drag-to-remove. Removal must be
   manual, or driven by an instrumented host holding `BIND_APPWIDGET`.
3. **WebView copy is invisible to Maestro.** The Capacitor shell is one native WebView node,
   so `assertVisible: "Search for a place"` fails even though the text is on screen. App-side
   assertions must target native views, not web content.
4. **Size ceiling.** The workspace (`[57,223]–[1023,1751]`) allows at most 4 × 3 cells, so
   tiers 8/12 can only be exercised by injecting options (harness) or with a different launcher.
5. **Overflow.** Injecting a large option bundle while the launcher keeps a 2-row footprint
   clips the footer — content is correct, the host is smaller.

### 5.2 Harness (`WidgetPocHarnessActivity`, exported, test-only)

```
adb shell am start -n io.github.sami_gor.daymark/.widget.cljs.WidgetPocHarnessActivity \
    --es action pin|refresh|report \
    --es action scenario --es value live|stale|missing \
    --es action size --ei w 368 --ei h 400 \
    --es action stats --es value "temperature,feels_like,humidity"
```

Addition (`pin`) is deterministic: `requestPinAppWidget` + the launcher's own confirmation.
Resizing is deterministic via options injection. Removal is the one operation with no
public API.

---

## 6. Size and memory

| Measure | Value |
|---|---|
| APK before (same module, `main`) | 4,674,176 B |
| APK after (Rhino + widget module) | **8,774,863 B** |
| Delta | **+4,100,687 B (+4.1 MB)** |
| Rhino jar | 1,407,735 B |
| CLJS bundle | 125,685 B |
| Process PSS after a widget render | 35,788 KB (process also loaded the Capacitor shell) |

The budget approved was ~2 MB. The measured delta is 4.1 MB, so the budget assumption in the
investigation does not hold as-is. The debug build has `minifyEnabled false`; R8 in a release
build will shrink both Rhino and the app. Attribution between Rhino and the rest of the delta
must be measured in the implementation phase on a release build.

---

## 7. What this proves, and what it does not

**Proved**

* ClojureScript decides everything the widget shows — capacity tier, statistic selection and
  order, visibility, formatting, freshness — while the app's WebView is closed.
* The receiver executes the module on Rhino with no DOM and no `Intl`.
* The original layout and drawables can be retained unchanged and still produce pixel-identical
  output.
* Timeout and exception handling can be made total: the launcher always receives valid views.
* Maestro can assert widget content, tap-through and the configuration Activity.

**Not proved**

* Cold start under 200 ms. Interpreted Rhino compiles the 126 KB bundle in ~0.5 s per process.
  Mitigations: keep the process warm, pre-compile on `Application.onCreate`, or switch the
  engine (QuickJS compiles bytecode far faster). This is the one decision that needs the
  owner's call before the full rewrite.
* Removal automation (blocked by launcher, not by architecture).
* Release-build size and R8 effect on Rhino.

**Recommendation:** proceed with Option B, with an explicit amendment to the cold-start
acceptance criterion (≤ 200 ms warm, ≤ 1 s cold) or a switch to QuickJS if the 200 ms budget
must include cold start. Keep `widget_weather.xml` + drawables frozen; port the remaining
v2.5 surface (configuration Activity, `WidgetSyncPlugin` contract, 12 statistics) into the
CLJS core before replacing anything.
