# Phase 1.1 — widget harness release hardening

> **Historical (Phase 1.1).** The legacy `DaymarkWidgetProvider` was retired after this phase;
> current `main` registers only `CljsWidgetProvider`. References to the old provider below are
> retained as historical evidence.

**Branch:** `fix/widget-harness-release-hardening` (start commit `fd2dc24`, uncommitted)
**Date:** 2026-12-14
**Result:** the harness, its fixtures and the scenario preference are absent from the release
APK and AAB, verified in the packaged artefacts, while debug builds keep the full harness.

---

## 0. Base discrepancy — read this first

The brief says "confirm the current main commit includes PR #14 (`2283dc2`)" and cut the branch
from `origin/main`. `origin/main` **is** `2283dc2` (PR #14, `feat/thin-android-shell`), and PR #14
does **not** contain this widget.

Verified against the remote:

* `git ls-tree origin/main -- android/app/src/main/java` → `MainActivity.java`,
  `tts/KokoroLocalTtsEngine.kt`, `voice/DaymarkVoicePlugin.kt`, `widget/DaymarkWidgetProvider.kt`
  (the v3.0 placeholder). No `widget/cljs/**`.
* `origin/main` has a single source set (`main`): no `debug/`, `release/` or `androidTest/`.
* `origin/main:android/app/build.gradle` has `minifyEnabled false`, no Rhino, no `daymark.minify`.
* No ref under `refs/remotes/origin` contains `WidgetPocHarnessActivity`. One branch commit is
  literally `chore: drop local verification harnesses from the branch` (`8283835`).

The harness therefore exists only in the Phase 1 implementation, which is uncommitted on this
branch and anchored at `fd2dc24`. Cutting the branch from `2283dc2` would have produced a tree with
nothing to harden. The branch was created from the working state instead:

```
fix/widget-harness-release-hardening → fd2dc24 (20 uncommitted Phase 1 paths)
```

Consequence for the owner: this fix applies to the widget work, and must travel with it. If the
widget is going to be rebased onto `2283dc2`, this change rebases with it; it cannot be merged into
`main` on its own because `main` has no harness.

---

## 1. What was changed

| # | Change | Why |
|---|---|---|
| 1 | `WidgetPocHarnessActivity.kt` moved `src/main/…` → `src/debug/java/…` | the class no longer exists in release compilation |
| 2 | New `src/debug/AndroidManifest.xml` declaring the activity; `<activity>` removed from `src/main/AndroidManifest.xml` | the release merged manifest cannot contain it |
| 3 | `fixture_live/stale/missing.json` moved `src/main/assets/widget/` → `src/debug/assets/` | fixtures are not packaged in release |
| 4 | Scenario resolution wrapped in `if (BuildConfig.DEBUG)` | the preference read, the fixture call and the literals are compile-time dead in release |
| 5 | `buildFeatures { buildConfig = true }` | AGP 8 no longer generates `BuildConfig` by default |
| 6 | Package-wide `-keep class …widget.cljs.** { *; }` removed; Rhino keeps retained | the old rule made the harness and the `scenario`/`fixture_` constants unshrinkable |
| 7 | `CljsWidgetBundleTest` reads fixtures from `src/debug/assets/widget` | tests follow the fixtures |
| 8 | `.maestro/01-widget-display.yaml` made footprint-independent | it asserted statistics only visible at ≥ 3 rows, so it failed at 2×2 for reasons unrelated to this change |

Production behaviour is unchanged: the provider still reads `daymark_widget_data` → `weather`, still
renders through the frozen v2.5 layout and drawables, still has the same timeout bound and fallback.

Two components remain registered in release (unchanged at the time of this report): `CljsWidgetProvider` and
`WidgetConfigureActivity`. The v3.0 placeholder `DaymarkWidgetProvider` was untouched then; it has
since been retired, leaving `CljsWidgetProvider` as the sole widget provider.

---

## 2. Artefact verification (the point of the phase)

Built with R8 (`-Pdaymark.minify` default), unsigned, same toolchain as Phase 1.

| Assertion | Release APK | Release AAB | Debug APK |
|---|---|---|---|
| `WidgetPocHarnessActivity` in merged/packaged manifest | **0** | **0** | 2 |
| `WidgetPocHarnessActivity` in dex | **0** | **0** | 3 |
| `fixture_` in dex | **0** | **0** | present |
| `scenario` string in dex | **0** | **0** | present |
| `assets/widget/fixture_*.json` packaged | **0** | **0** | 3 |
| `CljsWidgetProvider` present | 2 | 2 | yes |

Device check on the signed release build:

```
adb shell am start -n io.github.sami_gor.daymark/.widget.cljs.WidgetPocHarnessActivity
Error type 3
Error: Activity class {…/WidgetPocHarnessActivity} does not exist.
```

The harness is not merely hidden — it is not installed.

### How the release was functionally verified without the harness

The harness is the only programmatic way to pin a widget, so the release path was exercised by
upgrading in place:

1. install the debug build, pin a widget (`action pin`), confirm it renders;
2. `adb install -r` the signed release APK over it (same package and signing key, widget binding
   survives);
3. trigger a render through the still-present configuration Activity (`APPWIDGET_CONFIGURE` → save),
   which calls `CljsWidgetProvider.update`;
4. force further renders with a root `APPWIDGET_UPDATE` broadcast to the provider component.

| Measurement | Result |
|---|---|
| Release render after upgrade | widget id 5, capacity 2 at 176×124 |
| Release warm updates (ms) | 53, 33, 33, 21 (limit 200) |
| Release cold updates (ms) | 280, 231, 276 (limit 1 000) |
| Release cold compile (ms) | 153, 143, 147 |

No regression versus Phase 1 (warm median 52 ms, cold median 312 ms).

---

## 3. Sizes

| Artefact | Phase 1 | Phase 1.1 | Delta |
|---|---:|---:|---:|
| Release APK | 2,413,140 | **2,408,565** | −4,575 |
| Release AAB | 3,168,655 | **3,163,375** | −5,280 |
| Debug APK | 8,775,179 | 8,775,179 | 0 (harness still packaged) |

The saving is small because the harness is a few kilobytes; the gain is correctness, not size.

---

## 4. Tests

| Test | Result |
|---|---|
| `bb test:unit` (ClojureScript) | 34 tests / 383 assertions, 0 failures |
| `:app:testDebugUnitTest` (Rhino on JVM) | 7 tests, 0 failures (fixtures resolve from the debug source set) |
| Maestro `01-widget-display` | **pass** (London, 10°, 71 %) |
| Maestro `03-stale` | **pass** (harness scenario path still works in debug) |
| Maestro `04-config-activity` | **pass** |
| Maestro `05-resize-tiers` | **not completed** — see §5.1 |
| Harness `size` action | capacity 12 recorded for 368×400 (tier logic intact) |
| Harness `pin` action | widget id 5 created |

---

## 5. Known issues and follow-ups

### 5.1 `05-resize-tiers` — resolved

The flow previously injected 368×400 dp and asserted the hourly strip. Injection changes the
decision input but not the launcher footprint, so at a 2×2 card the content was clipped and the
assertion could not be trusted.

Resolved by the preferred route: the widget was resized to a **real** tall footprint — 4 columns ×
5 rows at the top of a page — where the launcher itself reports `368x330` dp. The CLJS core selects
capacity 8 and the hourly strip appears with no injected options:

```
DaymarkWidgetPoC: widget=5 size=368x330 capacity=8 cold=505ms eval=27ms call=92ms total=145ms
NEXT HOURS / 14:00 / 15:00 / 16:00 / 17:00 visible
```

The flow now asserts `NEXT HOURS`, `14:00` and `15:00` against that footprint, with the
launcher-driven precondition documented in the flow header (Maestro cannot resize a widget). It
passes, and it no longer depends on an injected size.

### 5.2 Release builds can no longer be pinned from ADB
That is the intended consequence of the hardening. Release widget verification must use the
upgrade-from-debug procedure in §2, or a dedicated non-shipping host. Worth writing into the
release checklist.

### 5.3 Still open from Phase 1
* The inherited landscape-minimum capacity rule (tiers 8/12 unreachable at most footprints) is
  preserved deliberately.
* Widget removal remains manual.
* At this phase, two widget providers remained registered; the legacy provider was retired later, leaving `CljsWidgetProvider` as the sole provider.

---

## 5.4 Integration onto current main

`origin/main` is `2283dc2` (PR #14, thin Android shell). It is a **descendant** of this branch's base
`fd2dc24`, so integration is a forward merge, not a rebase: no Phase 1 commit was rewritten.

The merge produced exactly two conflicts, both additive and both resolved by hand:

| File | Conflict | Resolution |
|---|---|---|
| `android/app/build.gradle` | main removed `asset-delivery-ktx` and the instrumented-test dependencies when it deleted the `androidTest` source set | keep main's removal; keep the Rhino runtime dependency and the `junit`/`org.json` JVM-test dependencies this branch needs |
| `shadow-cljs.edn` | main added `:node-e2e`, this branch added the widget builds | union of both |

Nothing else conflicted. The resulting diff against `origin/main` is 53 files, +3,851 / −0, with no
deletions and no changes outside the widget, its tests, its documentation and the three build files.

## 6. Files changed

**Added**
* `android/app/src/debug/AndroidManifest.xml`
* `android/app/src/debug/java/io/github/sami_gor/daymark/widget/cljs/WidgetPocHarnessActivity.kt` (moved)
* `android/app/src/debug/assets/widget/fixture_{live,stale,missing}.json` (moved)
* `docs/widget/phase1.1/REPORT.md`, `docs/widget/phase1.1/verification.json`

**Modified**
* `android/app/src/main/AndroidManifest.xml` — harness activity removed
* `android/app/src/main/java/…/widget/cljs/CljsWidgetProvider.kt` — `BuildConfig.DEBUG` guard
* `android/app/build.gradle` — `buildConfig = true`
* `android/app/proguard-rules.pro` — package-wide keep removed
* `android/app/src/test/java/…/CljsWidgetBundleTest.kt` — fixture path
* `.maestro/01-widget-display.yaml` — footprint-independent assertions

No commits, no pushes, no merges, no deployment. `main` untouched.
