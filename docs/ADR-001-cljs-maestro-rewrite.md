# ADR-001: ClojureScript + Maestro Rewrite Foundation

- **Status:** Accepted
- **Date:** 2026-12-12
- **Target Version:** 3.0.0 (`versionCode 6`)

## Context
Daymark (`Sami-Gor/daymark`) is a privacy-first weather PWA and Capacitor Android app built around zero backend, zero telemetry, on-device coordinate grid rounding, and on-device Android speech/narration. To optimize for multi-year solo-maintainer longevity and reduced base install size without dropping features or relaxing privacy controls, Daymark is being rebuilt in a clean repository.

## Decisions
- **D1 — Voice model delivery:** Use Play Asset Delivery (`:voice_models`, `deliveryType = "on-demand"`) so the base Android APK/AAB stays lean (target ~15–30 MB; Android package measurements remain pending in `docs/size-comparison.md`), while Kokoro and Parakeet TDT 0.6B models download once on explicit user opt-in and execute 100% on-device afterward.
- **D2 — ABI support:** Target `arm64-v8a` only for native voice libraries (`libkokoro_jni.so` and `sherpa-onnx`), documented explicitly.
- **D3 — Platform posture:** Android-primary for full voice + widget capability; Web/PWA remains a lean, installable, offline-shell weather client with zero speech controls or browser speech APIs.
- **D4 — State management:** Use Re-frame + Reagent compiled with `shadow-cljs` (`:advanced` optimization).
- **D5 — Boundary validation:** Use Malli to validate all Open-Meteo weather, air-quality, and geocoding responses at the network boundary.

## Non-Negotiable Invariants
1. Zero backend, zero accounts, zero analytics/crash reporting, zero cookies.
2. Location requested only on explicit user action; coordinates rounded on-device (`>= 0.025°` latitude step, `>= 3 km²` area) before any Open-Meteo request.
3. Android declares `ACCESS_COARSE_LOCATION` only (never `ACCESS_FINE_LOCATION`).
4. Android sets `android:allowBackup="false"` plus `backup_rules.xml` and `data_extraction_rules.xml` excluding all data.
5. Speech remains 100% on-device with zero fallback to Android system TTS, browser speech APIs, or cloud speech.
