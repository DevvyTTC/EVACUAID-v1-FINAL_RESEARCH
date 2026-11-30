> Current benchmark instructions: [Visible tasks v3](../../docs/BENCHMARK_VISIBLE_TASKS_V3.md). Contacts and earlier map/route proxy instructions below are superseded. Rebuild and reinstall the benchmark APK.

# Reproducible diagnostic collection

**Not ready for formal research collection.** Counts, a valid baseline, analysis
and the primary map outcome still require confirmation. For the November 3 pilot,
see [PHASE3_BENCHMARK_PILOT.md](PHASE3_BENCHMARK_PILOT.md) and
[`benchmarks/phase3-pilot.json`](../benchmarks/phase3-pilot.json). The temporary
one-phone pilot is distinct from the five-device formal experiment. Five devices/five trials
are provisional planning values. The current build is labeled `unoptimized-candidate`; these source changes alone
do not establish a historically authentic pre-optimization baseline.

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

## Implemented tasks and exact diagnostic boundaries

All timers use Android elapsed realtime nanoseconds; log writing occurs after
the end timestamp. `Trace.beginAsyncSection/endAsyncSection` provide matching
Perfetto slices. Hardware frame-commit callbacks measure buffer submission, **not
physical display presentation**. A software-rendered surface produces an explicit
unsupported status. Callbacks and trace integration still need device verification.

| Task | Start | End | Included / excluded |
|---|---|---|---|
| SOS simulation | Pointer-down observed by task button | First committed result viewport frame containing the server's simulated acknowledgment or failure | Includes the HTTP request, backend delay and client render; no real dispatch, SMS, contacts or real GPS. |
| Alerts | Pointer-down on Fetch test alerts | First committed result viewport frame | Retrieves up to three server records. Collector resets to two and creates one simulated SOS before timing; verify correct three-record viewport. |
| Contacts | Pointer-down on Test contacts | First committed result viewport frame | Three local non-callable test contacts; no calls. iRespond feature equivalence unverified. |
| Map readiness | Pointer-down on diagnostic button | First MapView draw's committed frame | **Only a proxy** for the proposed Map and Location outcome: map tiles, user GPS marker readiness and routes are excluded. Do not claim equivalence. |
| Route overlay | Pointer-down on diagnostic button on an already initialized map | First committed MapView frame after synthetic fixture polyline is installed/drawn | Geometry-to-overlay client work; no map tiles/network/location |
| Map failure | Pointer-down on diagnostic button | First committed frame of explicitly unavailable fixture state | No invented route geometry |
| Live routing (opt-in) | Pointer-down on Run live_routing | Route source finishes validated parse or reports unavailable | Both provider attempts, HTTP and parsing; not client-only latency |
| Live overlay (extra diagnostic) | Immediately after live request completion | First committed frame after returned road geometry/failure update | Separate `live_route_overlay` event; never merged into fixture metric |

Touch-down is the app's pointer observer time, not a hardware input interrupt.
Keyboard/accessibility activation is labeled with `_activation` in Services and
must not be pooled with pointer-down trials. Button gesture cancellation produces
no successful completion; it is retained as cancellation/timeout. App events also
record cancellation at disposal. A killed process can leave no event; the host
collector retains a timeout/error row.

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
they are not six newly approved research outcomes. A separate Phase 3 pilot config
contains SOS, alerts, a route-overlay PROXY and a map-readiness PROXY, with two trials
each on one temporary phone (eight attempts), not the formal five-phone protocol. There is one unoptimized candidate and no approved optimized counterpart.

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


## Phase 3 provisional four-task pilot (November 3, 2026)

The reported nine successful **functional** checks on one development phone are
not timestamp validation. The current ADB collector has no approved measure of
GPS-marker availability or complete map tiles; `map_readiness` is a **first-frame
proxy only**, not a validated Map and Location outcome. No iRespond SOS may be
triggered or timed without a separate authorized and safe protocol.

Preview the plan without running tests:

```powershell
python benchmarks\run.py plan --config benchmarks\phase3-pilot.json --device TEMP_PHONE_SERIAL
```

Expected schedule: **8** attempts (four tasks × two repetitions × one candidate
variant). This is a single-phone **pilot**, not the planned 200-attempt study. The
researcher-only reset key must be set on the host PC if running a pilot, and the
server must be available at `http://127.0.0.1:8000` to the collector. For an
actual physical phone, build the benchmark APK with that phone's reachable LAN
server address; the normal debug APK does not contain `BenchmarkActivity`.

See [PHASE3_BENCHMARK_PILOT.md](PHASE3_BENCHMARK_PILOT.md) for each start/end
marker, interpretation limitations, device evidence checklist, and adviser
approval gates. Do not modify the original manuscript before explicit approval.

### November 5 correction: route is third research task

The original study's task order is **SOS → Emergency Alert Feed → Evacuation Route Display → Evacuation Map Display**. An earlier Phase 3 config mistakenly substituted local `contacts` for route, but that was never an approved task replacement. The corrected `phase3-pilot.json` is now protocol `evacuaid-phase3-pilot-v2`, with `["sos", "alerts", "route_overlay", "map_readiness"]`. Keep the original six-task `config.json` as a separate engineering diagnostic plan.

**Route caveat:** `route_overlay` currently times drawing an already supplied **synthetic line** on a map, not a destination selection or a real route network request. Therefore its elapsed time must be labeled **route-overlay proxy** and must not be reported as the final evacuation route generation-and-display result. Similarly, `map_readiness` is first-map-frame-only and is not proof of completed map tiles or GPS. Both endpoints require adviser approval and device validation. A contact-list display remains an additional feature test, not a primary research task. Results from v1 contacts cannot be relabeled as route results, and v1/v2 pilots must not be pooled.
