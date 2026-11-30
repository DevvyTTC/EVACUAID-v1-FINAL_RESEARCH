<!-- Historical remediation handoff; baseline status superseded by docs/BASELINE_CHANGELOG.md on 2026-11-02. -->

# EVACUAID implementation handoff — 16 October 2026

**Assessment: functional/diagnostic candidate built and locally tested; NOT ready
for formal data collection.** The repository lacks a genuine earlier Android
baseline. The experimental pair, adviser-approved protocol and device validation
are still missing. No performance improvement, successful emergency delivery,
official shelter verification or statistical finding is claimed.

Work is isolated on `codex/evacuaid-remediation`, based on `579b3c7`. The user
authorized a local commit and GitHub push after the initial brief, and requested
computer shutdown when the independent work is finished. No PR or merge is authorized.

## Implemented changes and source map

Paths below are relative to `UnoptimizedEVACUAID/`; links point to exact source lines.

| Finding | Actual fix / evidence | Source |
|---|---|---|
| Failed OSRM calls produced a straight line | Typed success/unavailable; HTTP status, JSON/code, geometry/ranges/distances, size bounds, IO exceptions and cancellation handled; no operational synthetic fallback | [core/Routing.kt:13](../app/src/main/java/com/application/optimizedevacuaid/core/Routing.kt#L13), [parser:83](../app/src/main/java/com/application/optimizedevacuaid/core/Routing.kt#L83) |
| Late routes could describe an older choice | Cancellation plus generation guard; ready state carries destination identity; old geometry removed when new work begins | [RouteController:130](../app/src/main/java/com/application/optimizedevacuaid/core/Routing.kt#L130), [MapScreen:53](../app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt#L53) |
| Permission callback did not update Compose | Observable precise/approximate/denied state, result callback and resume refresh; grant applies without restarting app | [MainActivity:30](../app/src/main/java/com/application/optimizedevacuaid/MainActivity.kt#L30) |
| Duplicate location sources and stale fixes | One lifecycle-owned native listener; provider-change handling, cleanup, configurable 30-second monotonic age and accuracy policy; no osmdroid second GPS source | [location/LocationTracking.kt:29](../app/src/main/java/com/application/optimizedevacuaid/location/LocationTracking.kt#L29), [LocationPolicy:38](../app/src/main/java/com/application/optimizedevacuaid/core/LocationPolicy.kt#L38) |
| Default regional viewport treated as user position | No user fix is invented; selection is explicit; list stays in original order without a usable fix; straight-line and road distances labeled | [MapScreen:36](../app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt#L36) |
| Duplicate school identities (IDs 4/6) | Original coordinates/addresses retained, flagged pending; conflicting entries cannot be routed to; no replacement coordinate invented | [data/EvacuationCenters.kt:6](../app/src/main/java/com/application/optimizedevacuaid/data/EvacuationCenters.kt#L6) |
| Hidden route and small movements caused work | Visible-only dispatch, 30 m reuse threshold, 60 s maximum reuse, 15 s failure retry, manual refresh, hidden/pause invalidation | [RoutingPolicy:112](../app/src/main/java/com/application/optimizedevacuaid/core/Routing.kt#L112) |
| Map/listeners outlived intended lifecycle | Map resume/pause/detach follows screen/activity lifecycle; location stops on pause and disposal | [MapScreen:53](../app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt#L53), [LocationTracking:82](../app/src/main/java/com/application/optimizedevacuaid/location/LocationTracking.kt#L82) |
| All markers recreated on ordinary fixes | Center markers, user marker and polyline have stable screen-owned instances; only affected position/geometry/membership changes | [MapScreen:53](../app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt#L53) |
| Startup/cache I/O directly on UI path | Map configuration and cache traversal/deletion run on IO dispatcher; MapView stays on UI thread; cache report counts successful deletes and failures | [MainActivity:39](../app/src/main/java/com/application/optimizedevacuaid/MainActivity.kt#L39), [CacheManager:13](../app/src/main/java/com/application/optimizedevacuaid/util/CacheManager.kt#L13), [SettingsScreen](../app/src/main/java/com/application/optimizedevacuaid/ui/screens/SettingsScreen.kt#L128) |
| Theme preference lacked root observation; deprecated locale mutation | Root theme state updates immediately; API 33 LocaleManager and pre-33 localized context/recreation; Android resource navigation labels | [MainActivity:39](../app/src/main/java/com/application/optimizedevacuaid/MainActivity.kt#L39), [LanguageManager:48](../app/src/main/java/com/application/optimizedevacuaid/util/LanguageManager.kt#L48) |
| Three benchmark workflows were placeholders | SOS local confirmation, alert list and contact list, fixed versioned local fixtures, no real phone/message operation | [HelpScreen:20](../app/src/main/java/com/application/optimizedevacuaid/ui/screens/HelpScreen.kt#L20), [TaskFixtures:4](../app/src/main/java/com/application/optimizedevacuaid/core/TaskFixtures.kt#L4) |
| Timing boundaries conflated startup/network/draw | Pointer events, monotonic timestamps, async traces, committed-frame diagnostics and separate live request timing | [TaskEvents:20](../app/src/main/java/com/application/optimizedevacuaid/benchmark/TaskEvents.kt#L20), [BenchmarkActivity:20](../app/src/benchmark/java/com/application/optimizedevacuaid/BenchmarkActivity.kt#L20) |
| No reproducible collection/failure record | Seeded adjustable schedule; compilation/preparation metadata; one row per attempt, raw events and failures retained | [benchmarks/run.py:83](../benchmarks/run.py#L83), [config](../benchmarks/config.json), [guide](BENCHMARK_GUIDE.md) |
| Manuscript/report technical contradictions | Explicit provisional counts, external comparator, repeated observations, corrected reset/package/null wording; substantial revisions remain marked proposals | [manuscript](../msc/Team-Pythagoras-Santiago%20%28NEW%20TEMPLATE%29.txt#L992), [alignment table](RESEARCH_ALIGNMENT.md) |

## Optimization status and variant comparison

Identifiable resource changes are configuration/cache work on `Dispatchers.IO`,
on-demand simulation datasets and lazy visible list rows, stable map overlays,
and the explicit routing reuse policy. Original code already used IO for routing,
lazy layouts and viewport-dependent map tiles, so those pre-existing behaviors
cannot be presented as newly introduced experimental techniques.

The deterministic 40-location-update replay (first 20 hidden; all movement below
30 m) observed **1 dispatch** from the remediated controller. The original effect
would dispatch **40** times under the same state stream. The original count is
derived from its trigger logic, not captured live HTTP traffic. This demonstrates
policy behavior only; it is not a device response-time, allocation or battery gain.
Raw test output is retained in [local-validation.json](evidence/local-validation.json).

| Comparison item | Historical `579b3c7` | Current remediated candidate |
|---|---|---|
| Provenance | Only committed Android snapshot | Local correctness/diagnostic implementation |
| Four workflows | Primarily map; service placeholders | Map + three labeled local simulations |
| Correctness | Fake-line fallback, permission/staleness/lifecycle problems | Shared fixes implemented and host-tested |
| Optimizations | Already mixes IO, lazy layouts and synchronous config | Explicit IO config/cache, lazy task content, stable overlays and route policy |
| Experimental role | Cannot serve as equivalent valid baseline | Cannot yet be designated the approved optimized treatment |
| Comparable measured outcomes | None | None |

No synthetic baseline or separate drifting app was created without approval.
The eventual two variants must share all correctness fixes, fixtures, layouts,
assets, endpoints and build settings. Hold non-manuscript changes constant unless
the adviser explicitly includes them as experimental factors. See
[baseline alternatives](RESEARCH_ALIGNMENT.md#baseline-options-and-comparability).

## Validation results

Commands were run from the Android project root with local GRADLE_USER_HOME and
ANDROID_HOME. Final accessible command:

```text
gradlew.bat testDebugUnitTest assembleDebug assembleBenchmark assembleDebugAndroidTest lintDebug lintBenchmark --no-configuration-cache --console=plain --stacktrace
```

- **Passed:** 24 JUnit tests (23 new behavioral tests plus 1 existing arithmetic template).
  Routing covers valid/malformed/HTTP/timeout/offline/missing geometry/invalid
  distance/cancellation/stale response/reuse/expiry/hidden/cleanup/replay. Location
  covers permission transitions, age/accuracy, unavailable providers and ownership.
  Fixture/timer tests cover simulation wording, stable content and exact clock boundaries.
- **Passed:** 5 Python collector tests, including retaining all 30 planned failed
  attempts when ADB is missing. This is a mocked failure test, not a device dataset.
- **Built:** debug APK, benchmark APK and debug instrumentation-test APK.
- **Lint:** debug and benchmark each report **0 errors, 11 warnings**. Remaining
  warnings concern existing large vector declarations, redundant label, unused
  resource and newer dependency versions. No dependency upgrade was made solely
  to silence a warning.
- **Not executed on device:** 8 instrumentation tests (7 new, 1 existing package
  check). `connectedDebugAndroidTest` failed with
  `com.android.builder.testing.api.DeviceException: No connected devices!`.
  ADB's device list was empty. No emulator, Apptim session, live route trial,
  allocation profiling or device UI screenshot validation occurred.
- An attempted `testBenchmarkUnitTest` command failed because that task is not
  registered in this AGP configuration; it is not reported as a passing check.
  The supported debug JVM task tests shared logic. The supported build/lint suite
  was then run successfully.
- Initial pre-edit build attempts failed on wrapper cache permissions
  (`C:\.gradle`), restricted dependency download (`SocketException: Permission
  denied: getsockopt`), then missing Android SDK. Those environment obstacles were
  resolved using ignored project-local caches, JDK 21 and SDK packages. Build tools
  36.0.0 were selected by AGP; SDK 37.1 and downloaded tools remain local only.
  A later fresh-daemon run also failed on unwritable `C:\.android`; the final
  command sets ANDROID_USER_HOME explicitly and disables configuration-cache reuse
  as in the guide. Kotlin also logged a default daemon-marker access error and
  used its documented non-daemon compiler fallback; this is a build-environment
  issue, not an application test failure or a performance observation.

Machine-readable suite totals, warning totals, policy output and built-APK hashes
are in [local-validation.json](evidence/local-validation.json). The APKs were built
with `local-unversioned`; rebuild with the actual commit ID before collecting data.

## Confirmed but pending

1. Obtain genuine pre-optimization source or explicitly approve a documented
   reconstruction. Without this, causal functional equivalence cannot be established.
2. Confirm five devices/five trials. They are provisional values authorized for
   planning by the user; the six-device and six-trial historical conflicts remain visible.
3. Approve the primary map endpoint, viewport/list completion policy and input
   boundary. Separate readiness, fixed-overlay and live-routing instrumentation
   exists; it does not approve a change to the official primary outcome.
4. Approve a device-aware paired/repeated-measures analysis, multiplicity/failure
   policy, uncertainty reporting and any change to the original hypothesis.
5. Verify center identities/coordinates and operating status before operational
   use. The prototype does not claim any center is open or any route safe.
6. Verify full academic citations and repair the duplicated literature paragraph.
   Chapters 4/5 remain untouched placeholders; no findings were manufactured.

## Unverified or environment-blocked

Actual permission dialogs, approximate/fine provider behavior, Activity recreation,
resource retention, small-screen layouts, translations, frame-commit alignment,
collector/Perfetto operation and Apptim event integration require device QA.
The single selected location provider can be unavailable indoors; the UI reports
unavailable/stale instead of inventing a fix. Cached road geometry is only a recent
provider result, expires within 60 seconds, and carries no road-validity guarantee.
Socket cancellation requests disconnection; platform behavior still needs device testing.

No main-thread stall duration or before/after allocation/frame result was measured.
Moving visible disk calls to IO is source-verifiable; its performance benefit is not.
Cache clearing retains the osmdroid tile directory to avoid deleting a potentially
open SQLite file during rapid navigation. osmdroid's internal worker shutdown and
resource retention still require device profiling.

## GitHub publishing

**Published to [codex/evacuaid-remediation](https://github.com/DevvyTTC/test/tree/codex/evacuaid-remediation).**
The first successful push on 16 October 2026 included implementation commit
`102a669` and handoff commit `24ecdcf`; the branch tracks the matching origin branch.
This follow-up handoff records the resolved authentication blocker. No PR or merge
was created.

The earlier noninteractive push failed because Git had no usable credentials;
the connected GitHub app also returned HTTP 404 for `DevvyTTC/test`. The user then
requested authorization from mobile, completed Git Credential Manager's GitHub
device sign-in, and the HTTPS Git push succeeded. Local Git authentication was
restored; this does not establish that the separate connector's access was repaired.
No access token or device code is stored in this repository.

The user requested immediate computer shutdown after the final push and verification.

## Out of scope

Offline routing, live traffic/closures, other-hazard modeling, real SOS delivery,
emergency dispatch, live shelter operations, production deployment and iRespond
implementation changes. Complete translations and cosmetic redesign are deferred.

## Continue from this handoff

1. Continue from the published `codex/evacuaid-remediation` branch. Do not force-push
   or merge implicitly.
2. Complete the decisions above and create an equivalent shared-code pair.
3. Follow [BENCHMARK_GUIDE.md](BENCHMARK_GUIDE.md) for exact build, device QA,
   provisional diagnostic collection and trace cross-check commands.
4. Approve/freeze the final protocol and prerecord analysis decisions before formal
   data collection. Successful compilation alone does not establish research readiness.
