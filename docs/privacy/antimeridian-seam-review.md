# Antimeridian seam review

**Status:** The implementation was published as PR #25 and merged into `main` as `922786e4d56a27e850b93d8534b13d90cb22ec11` (head `1982e4d5095cbcd4f6bf5024b26593885e5c5639`, base `7b881e26e451a1f1f2c2a969ed95390532eec132`).

**Recorded:** 2026-12-14

This note preserves an investigation and the seam-only longitude adjustment for `src/daymark/privacy/grid.cljs`. The implementation was published as PR #25 and merged into `main` as `922786e4d56a27e850b93d8534b13d90cb22ec11` (head `1982e4d5095cbcd4f6bf5024b26593885e5c5639`, base `7b881e26e451a1f1f2c2a969ed95390532eec132`). `main` now contains `round-longitude`.

The 3 km² floor is **not** claimed to hold for every cell this change would emit. The two pole cells at ±89.975° remain about 1.67 km². That exception is intentional.

## Three separate facts

1. **Implementation was completed locally, then published.** Commit `573fa35b461178afa2238c377c846f99699830cd` is on branch `cursor/antimeridian-seam-ae1b`. `git cat-file -t 573fa35` returns `commit`. It was published as PR #25 and merged into `main` as `922786e4d56a27e850b93d8534b13d90cb22ec11` (head `1982e4d5095cbcd4f6bf5024b26593885e5c5639`, base `7b881e26e451a1f1f2c2a969ed95390532eec132`).
2. **Verification was completed locally** on 2026-12-14, against that working tree, before the commit was created at 01:44:55Z. It is not a GitHub Actions result.
3. **Integration.** The implementation was published as PR #25 and merged into `main` as `922786e4d56a27e850b93d8534b13d90cb22ec11` (head `1982e4d5095cbcd4f6bf5024b26593885e5c5639`, base `7b881e26e451a1f1f2c2a969ed95390532eec132`).

## Provenance

| Item | Value |
|---|---|
| Full implementation SHA | `573fa35b461178afa2238c377c846f99699830cd` |
| Parent / base SHA | `3ae20569cdae5f5da8d9390a363d413ee6e974ef` (merge of PR #12). The published pull request used base `7b881e26e451a1f1f2c2a969ed95390532eec132` and merged as `922786e4d56a27e850b93d8534b13d90cb22ec11`. |
| Author date | 2026-12-14T01:44:55Z |
| Subject | `fix: keep dateline cells at least 3 km²` |
| Files in the commit | `src/daymark/privacy/grid.cljs` (+100/−6), `test/daymark/privacy/grid_test.cljs` (+175) |
| Local branch | `cursor/antimeridian-seam-ae1b`, published as PR #25 and merged into `main` |

`git show --stat 573fa35` reports `2 files changed, 269 insertions(+), 6 deletions(-)`.

New tests in that commit, all in `test/daymark/privacy/grid_test.cljs`:

- `seam-boundaries`
- `preimage-width-stays-at-least-three-square-kilometres`
- `ordinary-longitudes-match-the-parent-clamp`

Production helpers added in `src/daymark/privacy/grid.cljs`: `index-centre`, `toward-zero`, `basin-clipped?`, `in-domain-width`, `reaches-ordinary-longitude?`, `seam-halves-below-floor?`, `clipped-preimage-below-floor?`, `round-longitude`. `round-to-grid` calls `round-longitude` instead of clamping.

## Behaviour before the merge

Before PR #25, on the parent revision and on `origin/main` at `7b881e26e451a1f1f2c2a969ed95390532eec132`, `round-to-grid` rounds longitude with `Math.round` and six-decimal `toFixed`, then forces the result into range:

```clojure
:longitude (max -180 (min 180 rounded-lon))
```

The longitude step is at least 0.025° and widens only so a full step stays at or above 3 km². It does not divide 180° or 360°. When `Math.round(lon / step) * step` lands just outside `[-180, 180]`, the clamp replaces that lattice centre with exactly `180` or `-180`.

At latitude 67.25° the step is `0.025053845006529248`°. `180 / step` is `7184.525966`, which rounds to index 7185. The unclamped centre is `180.011876`. The clamp emits `180`. The in-domain piece of that basin is `(179.999349, 180]`, about `0.000651`° wide. The full cell at that latitude is `3.0000000000000004` km², so the sliver is about **0.078 km²**. The mirror input `-180` clamps to `-180`. At 85.75° the same kind of sliver is about **0.00073 km²**.

`+180` and `-180` are mirrors under the clamp, not one string. Open-Meteo receives `(str longitude)`, so the two endpoints are different query values even though they are the same meridian.

Where the centre is exactly ±180 (`step` 0.025°, roughly `|latitude|` below 67.2°), each side of the dateline cell is half a step. That half drops below 3 km² from about **39.211°** upward. The clamp is the extreme of this split, not a different mechanism. Away from the seam the clamp does nothing. The pinned poles stay `(90, 180) → {89.975, 177.544599}` and `(-90, -180) → {-89.975, -177.544599}`, because that large step rounds inward.

## Behaviour after the merge

After `922786e4d56a27e850b93d8534b13d90cb22ec11`, `main` has the behaviour below. `573fa35` keeps latitude rounding, the longitude-step formula, and six-decimal centres. It does not add a global circular lattice and it does not wrap centres by ±360°.

`round-longitude` does this:

1. `k = Math.round(longitude / step)`. The centre is `toFixed` of `k * step`, not of an already-rounded centre plus or minus the step. Subtracting the step from `180.011876` produced `179.986822`, which is not a fixed point: `7184 * step` is `179.9868225269` and prints as **179.986823**.
2. If that centre is outside `[-180, 180]`, `k` moves one step toward zero and the centre is recomputed.
3. If the centre is exactly `180` or `-180` and half the full cell is under 3 km², both halves are labelled `180`.
4. If the basin is clipped by ±180, its in-domain area is still under 3 km², and the basin does not meet `|longitude| ≤ 170`, `k` moves one more step toward zero.

City pins checked in the new test are `(51.5, -0.125)`, `(-33.875, 151.2)`, and `(0, 0)`. The pole pins above are asserted unchanged.

At 67.25° the old sliver (about 0.078 km², clamped to `180`) is emitted as `179.986823`. An independent reimplementation measured that grouped basin as width `0.025704°` and area **3.078 km²**. At 67.2° the old in-range centre `179.987902` covers only about 2.95 km² because the basin is clipped; the local change moves input `180` to `179.962900` (and `-180` to `-179.962900`). `|longitude| ≤ 170` is not in that basin.

## Pole limitation

The cells at **±89.975°** remain about **1.67 km²** (measured **1.665957 km²**). Each basin runs from about ±155.35° through the dateline and is labelled `±177.544599`.

This is an intentional exception. Those basins already contain ordinary longitudes (`|longitude| ≤ 170`). Widening them, or merging the east and west pole cells, would change those ordinary coordinates and the existing pinned pole values `(90, 180) → 177.544599` and `(-90, -180) → -177.544599`. Pole behaviour was deliberately left unchanged.

The 3 km² figure is therefore **not** a universal guarantee of this local implementation. The new test `preimage-width-stays-at-least-three-square-kilometres` requires at least 3 km² on every other latitude grain, and only checks that the pole preimage stays between 1.6 and 1.7 km².

A second, smaller gap is pre-existing and was not closed: some unclipped basins are a fraction of a step short of the nominal step in float, so the area product can sit about `2e−12` km² under 3 (example: latitude 67.25°, index 7183, measured area `2.999999999997786`). The test credits an unclipped basin with one nominal step. Closing that gap would also move `|longitude| ≤ 170`, which this change forbids. The seam edit does not create it.

## Independent reimplementation

Recovered scripts, written during the review and left outside the repository:

- `/tmp/seam-review.js` (2026-12-14 01:31:27Z)
- `/tmp/seam-review2.js` (2026-12-14 01:39:28Z)

They reimplement `round-longitude` and the area formula in Node and compare `Math.round` basin edges with a binary search. Findings from that review, checked against those scripts and against `573fa35`:

- No blocker. Clipped dateline slivers are merged into a preimage of at least 3 km² except the pole cells.
- No `|longitude| ≤ 170` mismatch against the old clamp on any grain. The only step larger than 20° is the pole step, and those centres are already inside the range, so the unguarded moves do not reach the ordinary band.
- Idempotence held for every emitted in-domain index. `179.986822` is rewritten to `179.986823` and stays there.
- The first grain where both dateline halves collapse to `180` is **39.225°** (half-area `2.999404`). Snapped **39.2°** stays split (`180` and `-180`), half-area `3.000473`.

## Local checks

These are local results from 2026-12-14. They are not GitHub Actions results for this change. No workflow run exists for `573fa35`, because that commit was never pushed.

| Check | Evidence | Result |
|---|---|---|
| `bb test:unit` | Implementation-session stdout, 2026-12-14, immediately before the commit. A copy of that stdout was **not** found on disk. | `Ran 38 tests containing 29355 assertions.` `0 failures, 0 errors.` |
| `bb check:privacy` | `/tmp/ci-audit/seam-verify.log` (mtime 2026-12-14 01:20:57Z), sections `privacy` and `privacy merged` | `OK: All Daymark privacy and security invariants verified.` |
| `bb check:css` | Same log, section `css`. The following section started, so the task exited 0. | Garden `abs` redefinition warning only. No CSS diff failure. |
| `bb check:models` | Same log, section `models` | `OK: Voice model allow-list and SHA-256 pins verified.` |
| `bb build:web` | Same log, section `build web` | `[:app] Build completed.` |
| `bb test:e2e:pwa` | Same log, section `e2e` | `Ran 17 tests containing 291 assertions.` `0 failures, 0 errors.` |
| Android compile | Same log, section `android`: `bb sync-static`, `bb render:privacy`, `npx cap sync android`, then `./gradlew :app:processReleaseMainManifest :app:compileReleaseKotlin --no-daemon` | `BUILD SUCCESSFUL in 10s` |

The log's shell used `set -e`. A failing privacy, CSS, model, build, Playwright, or Gradle command would have stopped the log before `ALL_OK`. The log ends with `ALL_OK` and `EXIT:0`.

## Evidence not recovered

- A saved file containing the `bb test:unit` line `Ran 38 tests containing 29355 assertions` was not found. That count is from the implementation session's command output, not from `seam-verify.log`.
- The shell script that wrote `seam-verify.log` was not saved as its own file. The stage names and results are in the log.
- No GitHub Actions log exists for this commit.

No check was re-run on a later date for this note. Numbers above are from the 2026-12-14 local run and the recovered review scripts, matched to commit `573fa35`.

## GitHub Actions

This run is separate from the 2026-12-14 local evidence and from the list above. [Daymark CLJS CI run 49415879664](https://github.com/Sami-Gor/daymark-cljs/actions/runs/49415879664) passed `privacy-and-cljs` and `android` on `1982e4d5095cbcd4f6bf5024b26593885e5c5639`.
