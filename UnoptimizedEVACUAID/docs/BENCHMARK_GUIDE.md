# Reproducible diagnostic collection

**Not ready for formal research collection.** Counts, a valid baseline, analysis
and the primary map outcome still require confirmation. Five devices/five trials
are provisional planning values. The current build is named `remediated`; neither
the old directory name nor the application ID makes it a valid unoptimized baseline.

## Build and local checks

Project root: `UnoptimizedEVACUAID/`. Keep its existing Gradle 9.5.0, AGP 9.3.2,
Compose compiler 2.2.10, daemon JDK 21, min SDK 29, compile SDK 37.1, target SDK 37.
The SDK can live outside the repo; set ANDROID_HOME or ignored local.properties.
For this workspace's downloaded tools in PowerShell:

```powershell
$env:GRADLE_USER_HOME = "$PWD\.gradle-user"
$env:ANDROID_HOME = "$PWD\.tools\android-sdk"
$env:ANDROID_USER_HOME = "$PWD\.tools\android-user"
.\gradlew.bat testDebugUnitTest assembleDebug assembleBenchmark assembleDebugAndroidTest lintDebug lintBenchmark --no-configuration-cache --console=plain
python -m unittest discover -s benchmarks -v
```

In a restricted Windows session, a reused daemon can retain unsuitable directory
permissions. If Kotlin cannot write its default daemon marker, add
`-Pkotlin.compiler.execution.strategy=in-process` and `--no-daemon`; these are
build-environment workarounds, not experimental application optimizations.

The benchmark build inherits release settings, is non-debuggable and shell
profileable, and is signed with the local debug key **only for local installation**.
Both eventual variants must use the same settings. Do not compare debug to release.
No R8 speedup is claimed: existing release optimization configuration is retained.
Use a specific source revision and clean working tree for actual measurement:

```powershell
$revision = git rev-parse --short=12 HEAD
.\gradlew.bat assembleBenchmark "-PbuildId=$revision" --console=plain
adb -s DEVICE_SERIAL install -r app\build\outputs\apk\benchmark\app-benchmark.apk
```

APK SHA-256, source revision, Gradle/dependency versions and the APK itself should
be archived with each session. The collector flags `local-unversioned` event data.
Main ID: `com.application.unoptimizedevacuaid`; activity class/namespace:
`com.application.optimizedevacuaid`. BenchmarkActivity exists only in benchmark APKs.
Installing a differently signed APK over an existing app can fail; do not uninstall
or erase user data to bypass that without the owner's approval.

## Implemented tasks and exact diagnostic boundaries (v2)

All timers use Android elapsed realtime nanoseconds; log writing occurs after
the end timestamp. `Trace.beginAsyncSection/endAsyncSection` provide matching
Perfetto slices. Hardware frame-commit callbacks measure buffer submission, **not
physical display presentation**. A software-rendered surface produces an explicit
unsupported status. Callbacks and trace integration still need device verification.

| Task | Start | End | Included / excluded |
|---|---|---|---|
| SOS simulation | Activation callback on explicit Simulate SOS button, after opening the SOS screen | Frame commitment after local result text draws | UUID/request construction + local source call + state/UI; no dispatch/server; screen opening excluded |
| Alerts | Accepted activation callback on Help's Test alerts destination button | Frame commitment after the first designated populated card draws | Navigation + on-demand fixed list construction/mapping + UI; no network/parsing; offscreen rows excluded |
| Contacts | Accepted activation callback on Help's Emergency contacts destination button | Frame commitment after first designated contact card draws | Same path with non-callable test contacts; no calls |
| Map readiness | Pointer-down on diagnostic button | First MapView draw's committed frame | Map UI construction; tiles/GPS/routes excluded |
| Route overlay | Pointer-down on diagnostic button on an already initialized map | First committed MapView frame after synthetic fixture polyline is installed/drawn | Geometry-to-overlay client work; no map tiles/network/location |
| Map failure | Pointer-down on diagnostic button | First committed frame of explicitly unavailable fixture state | No invented route geometry |
| Live routing (opt-in) | Pointer-down on Run live_routing | Route source finishes validated parse or reports unavailable | Both provider attempts, HTTP and parsing; not client-only latency |
| Live overlay (extra diagnostic) | Immediately after live request completion | First committed frame after returned road geometry/failure update | Separate `live_route_overlay` event; never merged into fixture metric |

Feature v2 uses `onClick` callback handling time for pointer, keyboard and
accessibility activation, labeled `activation_callback_elapsed_realtime_ns`.
It does not capture hardware input timestamps or touch-down/gesture duration.
The start sample is taken by `TaskTimer.begin` inside the accepted callback,
after its eligibility/context preparation and before navigation/source work;
it is not a measurement of the first instruction of the callback itself.
An abandoned gesture before activation starts no app attempt. A committed action
starts a token; navigation/background cancel it, and disposal/recomposition/old
callbacks cannot complete a newer token. Restored destinations may reload through
the same source but receive no restored timing token. SOS opening is unmeasured
setup, not an implicit submission. Duplicate submissions while loading are rejected.
A killed process can leave no event; the collector retains a timeout/error row.

Map probes retain the earlier pointer-observer boundary (not hardware input).
The v2 envelope records their actual input/source metadata. Their metrics remain
separate from the paper's combined endpoint. Empty/error/source-cancelled feature
states have their own status and content-frame endpoint; they are not populated
viewport successes. Backend-unavailable and future test-server acknowledgment
are distinct SOS result values; fixtures only return local completion.

Ordinary map-tab activation emits `map_readiness_activation`, a different start
boundary from the diagnostic pointer event. Initial app startup is **not** measured
by this timer. The collector saves `am start -W` output separately as a coarse launch
diagnostic; use Macrobenchmark `StartupTimingMetric` for formal startup measures.
Map tiles are disabled in client-only map diagnostics. No tile-availability metric
is implemented or claimed; add a defined viewport/tile completion policy only if approved.

Fixture coordinates are invented drawing-test data and labeled as such. Live routes
use fixed test coordinates, not a device's private GPS position. Normal map routing
uses current permitted location and does not assume a route is safe or a shelter open.

## Run the collector

Edit `benchmarks/config.json` to choose task/trial counts, seed, start and compilation
conditions. `planning_device_count` documents the provisional study plan; runs
require an explicit physical serial and do not silently invent devices. Default
six diagnostic cases include separate map readiness, overlay and failure probes;
they are not six newly approved research outcomes. There is one current candidate.

The app and benchmark use the same app bar/top-level navigation layout,
`ServicesNavigation`, screens and request holders. The feature harness starts on
Help and constructs no MapView while a feature is active. Its optional Map tab
is configured as a synthetic drawing with tiles/GPS/routes disabled; normal app
demonstrations retain live routing. No feature scenario requests reverse geocoding
or backend work. Map configuration runs as untimed setup; datasets are not preloaded.
Sources are injected; `TaskFixtures` supplies versioned external input through
adapters, with list construction/mapping after activation. There is no file parse
or network fetch in local mode and no artificial sleep/workload inflation.

```powershell
adb devices -l
python benchmarks\run.py plan --device DEVICE_SERIAL
python benchmarks\run.py run --device DEVICE_SERIAL --out benchmark-results\device01-session01
```

The output directory must not already exist. Save config, seeded schedule, device
properties/battery, installed package metadata, compilation-command output, launch
diagnostics, raw event logs and `trials.csv`. Each planned attempt gets a row,
including missing-device, setup-error, timeout, unavailable, cancellation, mismatched
variant and ambiguous-event cases. No host polling duration is substituted for app
latency. UIAutomator locates buttons by accessibility description, not fixed screen
coordinates. Test scripts have passed host tests; their real-device execution is pending.

Feature controls expose test tags as UIAutomator resource IDs, while their visible
resource strings supply accessible labels. Legacy map probes still expose their
existing content descriptions. For SOS the collector taps `open_sos` as setup,
then `task_sos`; alerts/contacts activate their Help destination directly.

`evacuaid-diagnostics-v2` replaces the old feature event semantics and CSV schema.
Do not pool/relabel historical v1 inline pointer timings. Each event now includes
`contract_version`, `scenario`, `data_source`, `data_version`, `input_boundary`,
`trigger` and `attempt_id`, plus existing timing/build/variant fields. The old
unconditional `fixture` field is removed. The collector validates these fields,
the successful endpoint and monotonic duration, rejects unidentified/v1 events,
and ignores completions from older host attempt IDs while saving raw logs.
Source/build/scenario mismatches remain rows with explicit failure status.

Set `feature_scenario` to `populated`, `empty` or `error` in a copied config.
The local scenario IDs are `feature-fixtures-v2`, `feature-fixtures-empty-v2`
and `feature-fixtures-error-v2`; all retain the unchanged fixture input version.
Empty feeds are valid empty results. These scenarios do not implement a live
feed or server expiry. Live-routing events instead identify `osrm-live` and
`live-unversioned`; they are never labeled as static-fixture results.

The collector explicitly resets package compilation once per session, then requests
`speed` (ahead-of-time compiled) or `verify` (no requested speed compilation).
Subsequent JIT/profile behavior and filesystem caches are not guaranteed absent.
`cold_process` force-stops before each trial and launches before the measured action;
`warm_process` keeps the process and recreates the diagnostic activity. These are
task-preparation conditions, not a claim that UI timing includes app launch.
No factory reset, app-data clear or system-wide cache trim is performed.

Unlock the device, dismiss overlays, use a fixed orientation/refresh rate/brightness,
record battery/thermal state, connectivity, animation settings and other background
work. Keep dataset, viewport, display settings and compilation identical within
paired comparisons. Choose a cooldown policy before formal collection. Run one
physical device at a time and record departures from the protocol. A seeded order
reduces fixed-order bias but requires adviser approval for the formal study.

To inspect live routing, copy the config and replace tasks with `["live_routing"]`;
do not include it in an offline client-only comparison. Request completion is in
CSV; all secondary overlay events are retained in each `*-events.json` and raw log.
The public providers can fail or change. No formal live measurements were collected.
Collector v2 rejects configs mixing `live_routing` with feature tasks; collect
those online provider probes in a separate session.

## Trace and Apptim cross-check

The benchmark APK is profileable. Capture a 15-second trace in another terminal,
then trigger one diagnostic action during that interval:

```powershell
adb -s DEVICE_SERIAL push benchmarks\perfetto.cfg /data/local/tmp/evacuaid-perfetto.cfg
adb -s DEVICE_SERIAL shell perfetto --txt -c /data/local/tmp/evacuaid-perfetto.cfg -o /data/misc/perfetto-traces/evacuaid.perfetto-trace
adb -s DEVICE_SERIAL pull /data/misc/perfetto-traces/evacuaid.perfetto-trace benchmark-results\evacuaid.perfetto-trace
```

Inspect `evacuaid.*` async slices and frame timeline in Perfetto. FrameTimeline
availability depends on Android version; API 29 supports frame commit callbacks but
not every modern frame metric. Compare callback boundaries with the relevant drawn
frame; do not equate tracing timestamps with photons on the screen. Measure real
allocations/frame timing on matching devices before claiming marker-reuse speed gains.

Apptim's documented CPU/memory/render/network metrics do not automatically identify
these four task boundaries. Its Events feature requires explicit integration;
this patch's Android trace/log events are **not automatically Apptim Events**.
No Apptim SDK/integration was installed or verified. Validate the installed Apptim
version, supported event API and export format before using it as the primary
instrument. Android network totals documented by Apptim are device-wide. Keep
Apptim/version reports alongside raw traces; do not assert absence of refresh
quantization or zero observer overhead.

Sources: [Apptim metrics](https://docs.apptim.com/guides/metrics),
[Apptim Events](https://docs.apptim.com/guides/apptim-events),
[Android metrics](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics),
[Android frame commitment](https://developer.android.com/reference/android/view/ViewTreeObserver#registerFrameCommitCallback(java.lang.Runnable)).

## Device QA before collection

1. Run `gradlew.bat connectedDebugAndroidTest` on an emulator/authorized device.
2. Test precise, approximate, denial then grant, revoke from settings, provider off/on,
   silent provider/stale fix, foreground/background, tab switching and recreation.
   Inspect registrations and memory with profiler; host ownership tests are not proof of no Android leak.
3. Select centers rapidly during slow/offline routing; old road geometry must not
   reappear. Hidden routes must stop requests; explicit refresh must remove old geometry.
4. Confirm conflict IDs 4/6 are labeled and unselectable; no-user-location lists
   must show original order and no fabricated distance/nearest designation.
5. Repeat SOS/alerts/contacts and verify callbacks follow the newly selected output.
   Check small displays and font scaling; the metric is the visible viewport.
6. Verify theme updates immediately and supported navigation labels change with
   language on API 29–32 and 33+. Full translated simulation content is deferred.
7. Collect fixture failures as well as successes. Review collector raw logs and
   trace alignment before approving formal data collection. Do not automate a real
   iRespond SOS; external-app equivalence must be defined independently.
8. The existing text-assertion UI suite assumes English. New control strings are
   provided in the existing Filipino/Japanese/Chinese resources; fixture input
   text remains unchanged English test data. Review translations and large-font
   layouts on devices before claiming multilingual UI validation.
