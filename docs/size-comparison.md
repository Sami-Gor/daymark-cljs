# Size comparison

`daymark-cljs` figures below are the output of `bb check:size` for version 3.0.0
after the visual-parity change (self-hosted fonts, original type scale). Original `Sami-Gor/daymark` React/Vite and APK numbers are not copied here, because they were not measured in this workspace.

## daymark-cljs web shell

| Artifact | Raw | Gzip | Brotli |
|---|---:|---:|---:|
| `dist/public/js/main.js` | 765118 | 203326 | 168583 |
| `dist/public/styles.css` | 40712 | 8866 | 7774 |
| `dist/public` | 7971349 | 7078359 | 6679783 |

`dist/public` now includes the `store-assets/` promo PNGs copied from `assets/public`; those images account for roughly 6.6 MB of the raw total. If the web host does not need them, exclude that directory from `sync-static`/deployment; the table reports the current `bb check:size` output unchanged.

The web shell now self-hosts the original Daymark typefaces (`assets/public/fonts/`,
110 KB of woff2: Fraunces, Plus Jakarta Sans and two DM Mono weights). The
`dist/public` totals rise accordingly; woff2 is already compressed, so it adds
almost nothing to the gzip/brotli columns but does add to the raw column.

The `dist/public` gzip and brotli columns compress the files concatenated in sorted path order. They are not a zip of the directory.

## Original baseline and Android packages

| Artifact | daymark-cljs | Original Sami-Gor/daymark |
|---|---|---|
| Production web shell | See the table above | Pending local Android SDK / original baseline measurement |
| Release AAB | Pending local Android SDK / original baseline measurement | Pending local Android SDK / original baseline measurement |
| Base APK | Pending local Android SDK / original baseline measurement | Pending local Android SDK / original baseline measurement |
| `:voice_models` asset pack | Pending local Android SDK / original baseline measurement | Pending local Android SDK / original baseline measurement |

`bb check:size` prints `Android packages: not built` until `bb build:android` writes outputs under `android/app/build/outputs/`.

## Commands for the missing cells

Web shell, after `bb build:web`:

```bash
bb check:size
```

Android, after `bb build:android` and a local-testing APK set:

```bash
bb check:size
bundletool build-apks \
  --bundle=android/app/build/outputs/bundle/release/app-release.aab \
  --output=daymark.apks \
  --local-testing
bundletool get-size total --apks=daymark.apks
```

Put the measured original web bundle and the `bundletool get-size total` rows next to the tables above. Do not estimate them.
