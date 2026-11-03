# Phase 3 — EVACUAID benchmark pilot (provisional)

**Date:** November 3, 2026. **Status:** pilot preparation only. Not approved for formal data gathering.  
**Repository:** `mikumikudayoo/test`, branch `codex/evacuaid-shared-server-variants`. `main` and the original manuscript are unchanged.

## Purpose and present evidence

The user reported passing **nine of nine functional checks** on one non-experimental Android phone. This verifies the reported user-visible functions on that development setup, not the accuracy of timing boundaries, device-to-device consistency, feature completeness, or iRespond equivalence. An earlier GitHub Actions build verified `testDebugUnitTest`, both APK builds, and lint. It did **not** execute five-device research measurements.

The existing benchmark collector offers six default diagnostics: `sos`, `alerts`, `contacts`, `map_readiness`, `route_overlay`, and `map_failure`. These **six diagnostics are not six approved research outcomes**. A separate file, `benchmarks/phase3-pilot.json`, selects four **candidate** tasks with two attempts each on one temporary test phone, giving **8 pilot attempts**. This config does not replace `benchmarks/config.json` or authorize data collection.

## Candidate tasks and actual current timing markers

| Candidate | Start | End currently implemented | Critical limits / validation required |
| --- | --- | --- | --- |
| **1. Simulated SOS response** (`sos`) | Initial pointer-down on the *Simulate SOS* button in the benchmark Services screen | First committed frame displaying the server's simulated SOS acknowledgment (or an unavailable result) | **Includes** network/server delay; synthetic coordinates only, not true phone GPS or actual dispatch. Pilot must verify the result is drawn, the server receives exactly one report, and errors are counted separately. |
| **2. Emergency Alert Feed response** (`alerts`) | Initial pointer-down on *Fetch test alerts* | First committed frame showing the result viewport after HTTP retrieval | Before each timed trial, host resets server and pre-creates **one** simulated SOS, producing exactly three records. Verify all three records visible according to approved viewport/font size; do not equate successful HTTP fetch with visible completion. |
| **3. Emergency Contacts display** (`contacts`) | Initial pointer-down on *Test contacts* | First committed frame displaying the local test-contact list | Three **non-callable sample** contacts only; no network or real call. May differ materially from iRespond contacts. Need adviser approval of workload and visibility rule. |
| **4. Map and Location display** (currently `map_readiness` **proxy only**) | Initial pointer-down on *Run map_readiness diagnostic* | First `MapView` frame committed after the map is shown | **DOES NOT establish** GPS permission/current-location marker readiness, map-tile completion, or a comparable iRespond map. It is only a client-side initial-map diagnostic. Do not label or analyze it as the final fourth research task without redesign and pilot approval. |

The map route-overlay and map-failure probes remain **supplementary diagnostic tasks**, not new primary study tasks. The route feature remains in the app, but its direct comparison to iRespond has not been validated. The public service's implementation and safety rules are outside this experiment.

### How to identify valid events

For each benchmark action the app writes an `EVACUAID_BENCH` record with the task, monotonic start/end times, elapsed milliseconds, status, endpoint, build ID, app ID, variant and fixture version. The host collector keeps **one row for every planned attempt**, including errors, timeouts, missing events, cancellations, and unavailable results. Save the raw events and log; **never** convert a failure to a measured success. The frame-commit callback is a buffer submission boundary and does not prove photons appeared on the screen. Cross-check with a screen recording or trace on the chosen test device before approving a marker.

For `sos` and `alerts`, the observed interval includes network and backend time, so use the same Wi-Fi and server setup for both future variants. Record HTTP failures and server logs outside the Android event timer. App startup and ADB poll times are not automatically part of this task duration.

## Run only the temporary-phone pilot

1. Set up the same restricted research server on the test PC, verify `/health`, verify two alert fixtures, and set `EVACUAID_RESET_KEY` only on the host computer. No external port forwarding. Keep the phone and PC on trusted Wi-Fi.
2. Build `UnoptimizedEVACUAID` **benchmark** variant using the actual PC IP, not the debug APK you used for manual functional checks: `gradlew.bat "-PresearchServerUrl=http://PC_IP:8000" "-PbuildId=GIT_COMMIT" assembleBenchmark`. Verify this is the current development-branch code and save its APK SHA-256.
3. Install `app/build/outputs/apk/benchmark/app-benchmark.apk` with `adb install -r`. This APK contains `BenchmarkActivity`; the ordinary debug APK is not a substitute. If signatures conflict, first investigate and preserve existing app data; do not silently uninstall.
4. Verify `adb devices -l`, keep the phone unlocked, and record Android version, refresh rate, brightness, Wi-Fi, time, battery and temperature. Hold them constant within a pilot session.
5. In `UnoptimizedEVACUAID` run `python benchmarks/run.py plan --config benchmarks/phase3-pilot.json --device DEVICE_SERIAL` to review the eight planned attempts. This **plans only**; it does not send SOS.
6. Only after reviewing the plan and confirming permissions/test data: `python benchmarks/run.py run --config benchmarks/phase3-pilot.json --device DEVICE_SERIAL --out benchmark-results/phase3-pilot-01`. Requires the local research host at `127.0.0.1:8000` for protected resets, and `EVACUAID_RESET_KEY` in that host PowerShell session. Keep `--out` unique; the collector refuses overwrites.
7. Inspect `trials.csv`, `*-events.json`, raw logcat, `device.txt`, and package/compilation evidence. Compare 1–2 trial recordings with their event boundaries. Stop and correct the protocol if timestamps, three-alert inputs, or final frames disagree with observed behavior. **Do not calculate comparative speed claims** using this one-version pilot.

## Adviser approval gate (required before the five-device study)

- [ ] Confirm four final task names, exact initiating actions and visible-completion endpoints.
- [ ] Decide whether the fourth task truly measures **map AND location**; implement and validate GPS/map-tile readiness if included, or retitle the fourth task honestly and obtain approval.
- [ ] Decide how real phone GPS sharing will be handled; current SOS reports use synthetic coordinates.
- [ ] Approve emergency-contact entries/workload and any call restrictions. Placeholder display is not iRespond equivalence.
- [ ] Obtain iRespond permission and verify each external workflow is safe, available and comparable; never automate a real emergency SOS.
- [ ] Approve two functionally equivalent Android versions with documented treatment difference; baseline is currently a candidate, not frozen.
- [ ] Approve five phones, five trials per task/version/phone, variant-order control, handling failed trials, and statistical plan. **200 planned primary attempts** = 5 × 2 × 4 × 5 only **if** the four tasks and both versions are approved.
- [ ] Verify instrumentation using real device traces, screen recording and (if desired) separately validated Apptim events; the current log markers are not automatically Apptim measurements.
- [ ] Freeze test data, app commit hashes, package settings, server version, dataset/reset rules, warm-up/cache/network policy and output recording forms before actual data collection.

## What this Phase 3 preparation changed

Added a separate provisional four-task pilot config and this plan, with an automated host-level test for count/reproducibility. No Kotlin runtime behavior, map renderer, server endpoint, unoptimized treatment or original manuscript was changed. Keep the existing six-task diagnostic config available for engineering.

**Next actual implementation after the pilot:** build a defensible map-and-location end marker (or receive approval to measure only map initialization), instrument exactly the intended screen/task endpoints, and verify the resulting app on the actual experimental hardware.