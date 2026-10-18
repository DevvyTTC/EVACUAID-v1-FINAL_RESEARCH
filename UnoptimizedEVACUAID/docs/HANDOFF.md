# EVACUAID functional prototype handoff — 18 October 2026

Current branch: `codex/evacuaid-feature-screens`, original base `058149c`.
The prior uncommitted feature work was preserved and reviewed. The continuation
brief authorizes committing it with the Help completion and publishing a draft
PR to `mikumikudayoo/test:main`. Never merge automatically. Earlier publication
restrictions below describe the previous task and are superseded for this milestone.

## Working functionality

- Help has separate SOS, test alerts and test contacts destinations, with shared
  injectable sources, request states, retry, cancellation, duplicate protection
  and back navigation. SOS stays a local simulation; contacts remain non-callable
  research samples. These are implemented behaviors, not device-validated claims.
- Practical help adds emergency hotlines, earthquake safety guidelines and
  evacuation facilities as separate, scrollable destinations. Published numbers
  and English reference guidance are stored offline with source links/date.
  Interface labels support the existing English/Filipino/Japanese/Chinese locales;
  the reference body content is explicitly labeled English.
- Hotline action requires confirmation and uses `ACTION_DIAL`, never `ACTION_CALL`.
  There is no automatic call, SMS, SOS delivery, dispatch or location upload.
  Dialer/browser failures show an error and numbers remain selectable. Do not
  place calls to emergency numbers during QA. Controlled diagnostics disable
  these external actions.
- Facilities retain the existing ten prototype records and coordinates. Every
  record is labeled unverified. Conflicting IDs 4/6 cannot open the map. Other
  entries select the existing map pin, leave routing hidden and return to the
  saved facilities list through system Back or the visible return action.
  Selection, GPS/permission/lifecycle and OSRM validation guards are preserved.
- Help and reference pages scroll; SOS can scroll on small screens/large text;
  headings and loading announcements have accessibility semantics. Tab navigation
  saves each tab's destination state. No new backend is required by independently
  confirmed requirements, so no server was added.

## Source verification and unavailable requirements

Verified government publications on 18 October 2026:

- [PH emergency directory](https://ehotlines.e.gov.ph/): national hotline 911.
- [Muntinlupa DDRM](https://ddrm.muntinlupacity.gov.ph/awareness-and-training/):
  137-175, 0921-542-7123, 0927-257-9322 and preparedness/evacuation guidance.
- [PIA reporting PHIVOLCS guidance](https://pia.gov.ph/features/phivolcs-shares-tips-on-how-to-deal-with-aftershocks-2/):
  protective action during shaking/aftershocks and damage assessment.
- [Published city facility directory](https://ddrm.muntinlupacity.gov.ph/wp-content/uploads/2025/05/evacuation-centers-and-locations_.pdf):
  provided as a reference link only. It does not verify the inherited coordinates,
  reconcile names or establish current opening status/capacity/earthquake suitability.

Source verification means the numbers/content are published there, not that a
call connected or a facility is operational. The two flowcharts, original tester
screenshots and full feedback report remain unavailable. The current brief's
summary that only the map worked is addressed by functional service/reference
journeys; exact unprovided screen transitions cannot be certified. Alert-to-map
branches or additional backend/expiry requirements must be confirmed from those
sources. No real-time alerts or 24-hour server feed was implemented or claimed.

## Readiness and research approvals

Ready for a device QA session after the checks recorded below; **not yet device
validated or experimentally ready**. The January 2027 researcher-supplied PDF is
unchanged (SHA-256 `42fe134a4f8b2ed4786777a2fea47ab4dc02d6aef0982b216f41ef4cb7b0d601`).
The tracked manuscript and unrelated school documents are unchanged. Main already
contains earlier text edits; restoration still requires a verified researcher
source/version, not a checkout from main.

The four controlled tasks remain independent of optional network/server services.
V2 feature measurements start inside the accepted activation callback and end at
result/first visible-card frame commitment; these are neither touch-down nor
physical pixel-presentation timestamps. Separate map-readiness, synthetic overlay
and live-routing probes do not establish the paper's complete-tiles-plus-route
endpoint. No Apptim validation, performance gain or experimental result is claimed.

Researcher/adviser decisions remain: genuine baseline provenance and controlled
thread-management/lazy-loading treatment; official map endpoint and input/frame
boundaries; iRespond task equivalence; device inventory and provisional five
Android 16 devices/five trials (300 proposed observations across four tasks/three
apps); fixed order versus counterbalancing, force-stop/cache/compilation policy,
failures, repeated measurements and independence versus one-way ANOVA/Tukey.

Next experimental step: run manual QA on an authorized phone, obtain the missing
feedback/flowcharts and verified facility coordinates, then agree and version a
scientifically defensible baseline/treatment protocol before any formal collection.
Do not manufacture an unoptimized build by adding delays or unsafe main-thread work.

## Manual device QA (no emergency calls or messages)

1. Install the debug APK on an authorized test device. Visit Help → SOS. Opening
   must not submit. Simulate, repeat, navigate Back, cancel a gesture, leave during
   loading, background/resume and rotate/recreate; check local-only wording.
2. Open alerts/contacts repeatedly and switch tabs. Back must return to Help;
   samples must remain separate from hotlines. Run the compiled instrumentation
   suite for injected empty/error/delayed/cancelled source paths.
3. Visit hotlines offline. Cancel the confirmation; verify no phone app opens.
   For dialer inspection use an emulator or test handler and never press Call.
   Check graceful no-handler errors. Guidelines and facilities must read offline;
   source links require internet and should fail clearly without a browser.
4. In facilities, IDs 4/6 must be disabled. Select another pin, verify the selected
   name and hidden route, return through both Back paths, then select a second
   facility. Confirm no automatic location request or route fetch.
5. On the normal map, test denied/approximate/precise permission, disabled/stale
   provider, pause/resume, center changes, route hide/refresh, offline/failed and
   cancelled OSRM responses. No synthetic straight-line road fallback is permitted.
6. Check small screens, large fonts, TalkBack, dark mode and all four locales.
   Run the benchmark APK separately; feature fixtures must not request GPS, tiles,
   routing, backend operations, a browser or a dialer. Do not collect formal results yet.

## Validation and exact changed files

Current source-identified validation: `058149c-prototype-7c41e51da3ea`.

| Check | Actual result |
|---|---|
| Initial recheck of preserved work | 41 Kotlin/JUnit + 15 Python passed |
| Final Kotlin/JUnit | 43 passed, 0 failed/errors/skipped |
| Final Python collector suite | 15 passed |
| Debug / benchmark / device-test APKs | All assembled successfully |
| Debug / benchmark lint | 0 errors; 17 / 15 warnings |
| Device tests | 20 compiled; 0 executed — no device connected, no SDK emulator |
| Final diff and scope review | Passed; no generated artifacts or obvious embedded secrets found |

Warnings: four existing feature marker Modifier naming conventions, inherited
vector/dependency/plugin/label notices, unused favorite icon and two debug-only
benchmark strings. These are disclosed, not suppressed. Full results, source
manifest and APK SHA-256 values: [prototype-help-validation.json](evidence/prototype-help-validation.json).
Historical `feature-screens-validation.json` describes the earlier source snapshot.

Reproduce using the environment in [BENCHMARK_GUIDE.md](BENCHMARK_GUIDE.md) and:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug assembleBenchmark assembleDebugAndroidTest lintDebug lintBenchmark "-PbuildId=058149c-prototype-7c41e51da3ea" --offline --no-configuration-cache --no-daemon '-Pkotlin.compiler.execution.strategy=in-process' --console=plain
python -B -m unittest discover -s benchmarks -v
# Only after an authorized device is connected:
.\gradlew.bat connectedDebugAndroidTest "-PbuildId=058149c-prototype-7c41e51da3ea" --offline --no-configuration-cache --no-daemon '-Pkotlin.compiler.execution.strategy=in-process' --console=plain
```

Exact 41 changed/new files relative to `UnoptimizedEVACUAID/` (includes
preserved prior work and this continuation):

```text
app/build.gradle.kts
app/src/androidTest/java/com/application/optimizedevacuaid/FeatureNavigationTest.kt
app/src/androidTest/java/com/application/optimizedevacuaid/HelpNavigationTest.kt
app/src/androidTest/java/com/application/optimizedevacuaid/MainActivityLifecycleTest.kt
app/src/androidTest/java/com/application/optimizedevacuaid/PrototypeUiTest.kt
app/src/benchmark/java/com/application/optimizedevacuaid/BenchmarkActivity.kt
app/src/main/java/com/application/optimizedevacuaid/MainActivity.kt
app/src/main/java/com/application/optimizedevacuaid/benchmark/TaskEvents.kt
app/src/main/java/com/application/optimizedevacuaid/core/FeatureData.kt
app/src/main/java/com/application/optimizedevacuaid/core/FeatureRequest.kt
app/src/main/java/com/application/optimizedevacuaid/core/TaskTimer.kt
app/src/main/java/com/application/optimizedevacuaid/data/EvacuationCenters.kt
app/src/main/java/com/application/optimizedevacuaid/data/FixtureFeatureSources.kt
app/src/main/java/com/application/optimizedevacuaid/data/HelpResources.kt
app/src/main/java/com/application/optimizedevacuaid/ui/screens/AlertsScreen.kt
app/src/main/java/com/application/optimizedevacuaid/ui/screens/ContactsScreen.kt
app/src/main/java/com/application/optimizedevacuaid/ui/screens/FeatureScreenContent.kt
app/src/main/java/com/application/optimizedevacuaid/ui/screens/HelpReferenceScreens.kt
app/src/main/java/com/application/optimizedevacuaid/ui/screens/HelpScreen.kt
app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt
app/src/main/java/com/application/optimizedevacuaid/ui/screens/ServicesNavigation.kt
app/src/main/java/com/application/optimizedevacuaid/ui/screens/SosScreen.kt
app/src/main/res/values-fil/strings.xml
app/src/main/res/values-ja/strings.xml
app/src/main/res/values-zh/strings.xml
app/src/main/res/values/strings.xml
app/src/test/java/com/application/optimizedevacuaid/BenchmarkTaskTest.kt
app/src/test/java/com/application/optimizedevacuaid/FeatureRequestTest.kt
app/src/test/java/com/application/optimizedevacuaid/FeatureSourcesTest.kt
app/src/test/java/com/application/optimizedevacuaid/HelpResourcesTest.kt
app/src/test/java/com/application/optimizedevacuaid/RoutingTest.kt
benchmarks/config.json
benchmarks/run.py
benchmarks/test_runner.py
docs/BENCHMARK_CONTRACT.md
docs/BENCHMARK_GUIDE.md
docs/HANDOFF.md
docs/RESEARCH_ALIGNMENT.md
docs/evidence/feature-screens-validation.json
docs/evidence/prototype-help-validation.json
gradle/libs.versions.toml
```

---

## Historical feature-screen handoff (prior local task; superseded status)

# EVACUAID feature-screen handoff - 18 October 2026

Current task: local branch `codex/evacuaid-feature-screens`, based on private fork
`mikumikudayoo/test` main `058149c12359b40ec2e082cf8385d0166d20d81d` (verified by
fetch, unchanged from the supplied starting SHA). The old remediation branch was
not used as the starting branch. Initial working tree was clean. Existing `origin`
remains the upstream URL; the fork was fetched by explicit URL.

**Local edits only. No commit, push, merge, PR, issue, deployment or shutdown is
authorized in this task.** Publication/shutdown statements in the historical
record below belong to the earlier task and are not current instructions.

Assessment: dedicated local simulation journeys and diagnostic candidate;
experimental readiness still requires baseline, endpoint, instrument, comparator
and analysis decisions. No new treatment pair or performance finding is claimed.

## Current source authority and scope

Latest researcher PDF: January 2027 draft, SHA-256
`42fe134a4f8b2ed4786777a2fea47ab4dc02d6aef0982b216f41ef4cb7b0d601`.
It specifies five Android 16 phones/five trials and three application groups,
with four tasks and 300 planned recordings. This wording is distinct from old
count conflicts and does not establish adviser approval. The two flowcharts and
tester feedback were not supplied in accessible attachments; their specific
requirements remain unverified. [BENCHMARK_CONTRACT.md](BENCHMARK_CONTRACT.md)
records phase 0. The PDF, tracked manuscript text and unrelated school documents
are unchanged. Restoring from today's main cannot recover unedited text: that
main already contains the implementation-era edits.

## Screens and dependencies to own

| Category | Component / path under app/src/main/java/com/application/optimizedevacuaid | Responsibility |
|---|---|---|
| Essential feature UI | `ui/screens/HelpScreen.kt`, `SosScreen.kt`, `AlertsScreen.kt`, `ContactsScreen.kt`, `FeatureScreenContent.kt` | Menu plus distinct destinations, clear local/test scope, ready/loading/result/empty/error states; no calls or emergency operations |
| Essential navigation/state | `ui/screens/ServicesNavigation.kt`, `core/FeatureRequest.kt` | Navigation Compose back stack, feature-owned cancellation/generation checks and duplicate-submission guard; Back returns to Help |
| Essential data boundary | `core/FeatureData.kt`, `data/FixtureFeatureSources.kt` | Narrow injected SOS/alerts/contacts sources, source metadata, deterministic populated/empty/error scenarios; existing fixture identities retained |
| Essential inherited correctness | `core/Routing.kt`, `core/LocationPolicy.kt`, `location/LocationTracking.kt`, `ui/screens/MapScreen.kt` | Preserve routing validation/unavailable states, location ownership/freshness, thresholds and overlay lifecycle; map fixture now passed explicitly |
| Diagnostic-only | `benchmark/TaskEvents.kt`, `core/TaskTimer.kt`, benchmark-source-set `BenchmarkActivity.kt`, `benchmarks/run.py` | Versioned per-attempt source/scenario/input metadata; exactly-once event completion; shared feature paths; retain failed attempts |
| Optional to four-task study | Theme/locale/cache Settings, live-routing probe | Existing product settings and opt-in online demonstration; not evidence of the selected treatment's effect |
| Deferred | Safety tips, facilities, facility-to-map and alert-to-map journeys | Follow up when flowchart/feedback sources are available; no enabled placeholder actions |
| Research-blocked | Baseline variants, combined map endpoint, iRespond equivalence, formal protocol/analysis | Team/adviser decision; ordinary correctness/screen work can proceed |

Only Navigation Compose was added, using the already-declared Navigation 2.10.2
version. It supplies the actual back stack; no new DI framework or Gradle module.
`MainActivity` retains Map/Help/Settings. Both normal Help and the harness use
`ServicesNavigation` and the same screen/state/source pipeline. Sources are
constructed without loading content. Lists are constructed/mapped on demand
after activation; there is no file/network parsing or artificial loading delay.
Local content and the synthetic map fixture remain versioned by TaskFixtures v1.

Opening SOS is setup. Its explicit button submits a local test request with a
fresh idempotency key; processing rejects duplicates. Local completion is distinct
from backend-unavailable and future test-server-recorded model values. No server
adapter exists. Alerts/contacts use fixed samples, including valid empty/error
test scenarios. They never manufacture an alert or operational contact number.

## Diagnostic operation

See [BENCHMARK_GUIDE.md](BENCHMARK_GUIDE.md) for build/ADB commands and exact
boundaries. Feature v2 uses activation-callback elapsed-realtime timestamps,
not touch-down timestamps. SOS starts on the prepared screen's action; lists
start on accepted Help destination activation. Only designated result text/first
visible card schedules completion; empty/error/cancelled results stay distinct.
Frame commitment is not physical presentation. Restored screen loads are
unmeasured, and tokens are not restored. Old callbacks cannot finish new tokens.

Events carry contract/scenario/source/version/input/trigger/attempt identifiers.
Collector v2 rejects incompatible v1 data and mismatched metadata, prepares SOS
before the action, and correlates each run with a unique host attempt ID.
Feature harness scenarios use the same app bar/navigation viewport as the app,
starting on Help. They never construct a live MapView or request GPS/routes;
their optional Map tab is a synthetic, tile-disabled drawing. No MapView exists
while the feature destination is active. Map configuration is untimed setup.
Existing map probe semantics are preserved separately from feature v2 boundaries;
the paper's complete tiles-and-route endpoint remains unresolved. Apptim event
capture and physical frame alignment have not been cross-validated.

## Future optional test-backend contract - not implemented

- Authenticated, explicitly test-only SOS recording; no operational recipient or dispatch.
- Permit only pre-approved test coordinates/address if that payload is later authorized;
  current request model contains an idempotency key and no location/address upload.
- Server acknowledgment means a test record was accepted/persisted; transport failure,
  backend-unavailable and local completion remain distinguishable.
- Idempotency keys protect retry/double-submit behavior server-side; current client
  only prevents concurrent local submissions. Persistence and retry policy need approval.
- Alert feed starts empty when no events exist. Server-owned issued/expiry timestamps
  enforce a 24-hour lifetime. Static fixtures do not implement expiry or a live feed.
- Specify bounded retention, minimal logs, authorized test access and failure semantics
  before implementation. No credentials, backend traffic or personal location history
  were introduced by this slice.

## Current validation

Pre-edit source baseline: 24 JUnit / 5 Python tests passed; debug, benchmark and
instrumentation-test APKs built; both lint tasks passed. BuildConfig was generated
in the configured namespace with the actual custom fields, and both Kotlin
variants compiled. No handwritten class or metadata workaround was needed.
One initial command failed because PowerShell split an unquoted `-P` option;
the corrected quoted command passed. A restricted daemon attempt stalled before
compilation; the authorized local-daemon invocation completed. These are command/
environment events, not pre-existing application defects.

Final results and working-tree identity are recorded separately in
`docs/evidence/feature-screens-validation.json`; the old local-validation.json
below remains historical. Manual/device checks still include actual back/input
behavior, small screens/font scaling, background/recreation, populated-card frame
alignment, map regression, source isolation and Apptim integration. No connected
physical phone or authorized running emulator was available at initial discovery.

### Executed results for the feature-screen working tree

Build ID: `058149c-feature-dafab50d4ca7`. Its full source manifest/digest is in
[feature-screens-validation.json](evidence/feature-screens-validation.json).
This identifies uncommitted app/test/collector/build inputs, not a new Git commit;
documentation/evidence is excluded from that digest to avoid self-reference.

- **41 JUnit tests passed** (0 failures/errors/skips), including request/source
  success/empty/error/cancellation, duplicate suppression, frozen event metadata,
  stale-token rejection and four new in-flight routing transition tests.
- **15 Python tests passed**, including full mocked collector flow, SOS setup,
  resource-tag lookup, event/scenario/source/clock validation, old-attempt isolation,
  candidate/build checks, failure retention and rejecting mixed live/feature sessions.
- Debug APK, benchmark APK and instrumentation APK built. **16 device tests compiled
  but none executed**. `connectedDebugAndroidTest` was attempted with the same
  build ID and failed with `com.android.builder.testing.api.DeviceException:
  No connected devices!`; ADB listed no devices. No emulator/phone/Apptim result.
- Both lint tasks passed: **debug 0 errors / 17 warnings; benchmark 0 errors /
  15 warnings**. This includes inherited resource/dependency advisories, four new
  modifier-parameter naming warnings, and two debug-only unused diagnostic strings.
  No lint baseline/suppression was added. New labels have keys in the existing
  Filipino/Japanese/Chinese resources; linguistic/device layout QA remains pending.
- Both BuildConfig variants contain the real generated namespace/custom fields
  and the above build ID. There is no handwritten BuildConfig or metadata bypass.
- The first post-edit offline run could not resolve new Navigation-transitive
  `ui-test-junit4:1.11.2` artifacts; online dependency resolution fixed that setup
  failure. Initial missing-translation lint errors were fixed in the resource
  files. Final offline validation passed in 1m 24s.
- Historical evidence and all manuscript/school files remain unchanged. No
  performance observations, formal protocol approval or operational verification.

The full command was run from `UnoptimizedEVACUAID/` with the local environment
paths in the benchmark guide:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug assembleBenchmark assembleDebugAndroidTest lintDebug lintBenchmark '-PbuildId=058149c-feature-dafab50d4ca7' --offline --no-configuration-cache --no-daemon '-Pkotlin.compiler.execution.strategy=in-process' --console=plain
python -B -m unittest discover -s benchmarks -v
```

### Run and review locally

The normal launcher is `com.application.unoptimizedevacuaid/com.application.optimizedevacuaid.MainActivity`.
Open Help, choose a feature, and use Back to Help/system Back. SOS needs an
explicit second action. The benchmark launcher is present only in the benchmark
APK. On an authorized test device, use the build/install commands in the guide,
then `python benchmarks/run.py plan --device DEVICE_SERIAL` and the documented
`run --out ...` command. The collector prepares the full app shell on Help;
empty/error local scenarios are selected in a copied config. Never relabel v1 data.

Pending research decisions: baseline provenance and selected technique operations,
official four-task input/end boundaries (including combined map tiles/route),
iRespond equivalence, Apptim mapping, final device/trial approvals, preparation/
ordering and repeated-device statistical analysis. Missing flowcharts/feedback
and deferred safety/facilities/map-link content remain researcher follow-ups.

### Draft PR - not published

Title: **Add dedicated simulation screens and injectable feature data**

Services previously rendered test results inline and read fixtures directly.
Add SOS, alerts and contacts destinations with Back navigation, cancellable
request state and injected deterministic sources. Share the app layout and
feature pipeline with the harness, preserve routing policies, and version the
diagnostics/collector so incompatible input, source and result semantics are
explicit. The manuscript and experimental group definitions remain unchanged.

Validation: 41 JUnit and 15 Python tests passed; three APKs built; lint has zero
errors. Sixteen instrumentation tests await a device. No backend, publication,
performance gain or formal experimental readiness is claimed.

## Historical remediation record - 16 October 2026

The following is retained for provenance. Its branch context, commands, counts,
publication and shutdown actions describe that historical revision only.

### EVACUAID implementation handoff — 16 October 2026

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
