# EVACUAID historical progress log vs current main — 2 November 2026

**Evidence:** User-authored **LOG FOR PROGRESS** (September 8–October 18 development log, including a pasted October 16 remediation handoff) and `mikumikudayoo/test` main checked on November 2, 2026. These are different evidentiary types: the log records work and experiments, while GitHub provides the present source; a screenshot or narrative does not prove current behavior. The original progress log was retained and given a dated appendix in Google Docs.

**Historical reference:** `579b3c74a4376ab70099ae1ae75b8bce5e786774` (older prototype cited in handoff).
**Before Nov 2 conversion:** `9013201955ab85c6050c40fd38ad063b6c45f01a`.
**Conversion documentation:** [BASELINE_CHANGELOG.md](BASELINE_CHANGELOG.md) — exact patches for eight source/build/test files and four existing docs.

## Dated comparison matrix

| Historical date / log location | Earlier development evidence | Current `main` source | Character of change |
| --- | --- | --- | --- |
| Sep 8 / pp. 1–3 | Android navigation template, permissions, initial unoptimized project name | `MainActivity.kt`, Gradle and manifest retain Compose-based app shell; permissions now handled through activity result with observable state | Foundation matured; naming is not a performance measurement |
| Sep 10–12 / pp. 5–13 | Home/Favorite/Profile placeholders renamed toward Help/Map/Settings, green header, OSMDroid introduction | `NavigationSuiteScaffold` + Help/Map/Settings, `CenterAlignedTopAppBar`, OSMDroid `MapView` | UI feature implementation |
| Sep 12–14 / pp. 14–19 | Preview fixes, proposed bulk municipality tile download, progress dialog, reported crash, early Help and Settings | Standard OSMDroid tile system and preserved tile cache; no automatic bulk municipality preload/progress workflow in current `MapScreen.kt`; Settings contains functioning guarded cache-delete flow | Experimental tile download not retained; feature and safety changes |
| Sep 19–Oct 1 / pp. 28–44 | Permission requests, duplicate `MyLocationNewOverlay` and native GPS sources, overlay search loops, repeated failures, later 3-s/3-m throttling described | One lifecycle-managed native `LocationManager` listener in `location/LocationTracking.kt`, permission and fix-age checks; current provider request 1,000 ms / 1 m, not 3,000 ms / 3 m | Correctness/lifecycle reconstruction; previous GPS failures do not prove current device behavior |
| Oct 3 / pp. 45–61 | Large `MapScreen.kt` rewrite, center list `LazyColumn`, OSRM API `Dispatchers.IO`, default straight-line fallback, dual location mechanisms, overlay redraw | OSRM response validation in `core/Routing.kt`; route unavailable state instead of fake road; stable overlays; conflicting shelter identities flagged; Nov 2 list changed to eager `Column` | Mixed correctness, data validation, and later baseline de-optimization |
| Oct 16–18 / pp. 61–65 | Remediation handoff reporting host test/build/lint success, but no connected Android device or valid baseline; uploaded source to GitHub | Current source has simulations, diagnostics and timestamps; no approved optimized partner or device-level empirical performance evidence | Historically dated local verification; previous test success does not validate later baseline |
| Nov 2 / [BASELINE_CHANGELOG.md](BASELINE_CHANGELOG.md) | Remediated candidate formerly contained deferred app startup, lazy rows and task fixture, route reuse/backoff | Eager map setup and theme load; eager alert/contacts/center lists; route fixture not `by lazy`; repeated route results not reused; test expectations updated; `VARIANT_LABEL` now `unoptimized-candidate` | Explicit reconstructed baseline candidate, not authentic pre-optimization snapshot |

## Detailed current file correspondence

- **`app/src/main/java/com/application/optimizedevacuaid/MainActivity.kt`** — retained Help/Map/Settings navigation from early layout; location permission now uses activity-result callback and resume refresh. Nov 2 removed deferred startup `LaunchedEffect`, loading placeholder, explicit background theme-save coroutine.
- **`ui/screens/MapScreen.kt`** — retains OSMDroid, center selection, map pins, line, distances and permission-based recenter. Stable overlay objects and map lifecycle correct older repeated overlay work; Nov 2 replaced `LazyColumn` with eager scrolling `Column` and removed periodic one-second route age polling. OSMDroid may still lazily download visible tiles; this was not removed.
- **`location/LocationTracking.kt` and `core/LocationPolicy.kt`** — replace the older multiple location providers, manual overlay searches and ad hoc freshness assumptions with one lifecycle-owned provider and policy-based fix validation. Current native callback configuration uses 1-second/1-meter requests; the log's 3-second/3-meter change is historical only.
- **`core/Routing.kt`** — original October 3 code used network I/O already (not newly introduced in November) and fabricated a direct line on provider failure. Remediated source validates route geometry/distance and rejects invalid responses. Nov 2 removed the movement-threshold reuse cache (30 m, 60 s) and failure backoff (15 s), retaining cancellation, stale request protection, timeout and safe background socket I/O.
- **`ui/screens/HelpScreen.kt` and `core/TaskFixtures.kt`** — service placeholders became clearly labeled local simulation outputs; SOS never transmits, alerts are synthetic local entries, contacts have no dialable numbers. Nov 2 converted alert/contacts `LazyColumn` to eager `Column`, loaded fixtures at composition and removed `by lazy` route geometry.
- **`ui/screens/SettingsScreen.kt`, `util/CacheManager.kt`, `util/ThemeManager.kt` and `util/LanguageManager.kt`** — early theme/language dialogs and Manage Data placeholder now have persistence/locale handling and bounded safe cache deletion (preserving map tile cache); experimental login remains disabled. Disk cache delete remains on `Dispatchers.IO` to avoid UI blockage.
- **`benchmark/TaskEvents.kt`, `core/TaskTimer.kt`, `app/src/benchmark/.../BenchmarkActivity.kt`** — diagnostic event timing, monotonic clock, per-build labels and synthetic benchmarks were added after early development. Nov 2 removed delayed benchmark map setup; frame-commit is not the same as full map tile availability.
- **`app/build.gradle.kts` and `app/src/test/.../RoutingTest.kt`** — Nov 2 build label changed from `remediated` to `unoptimized-candidate`, while unit tests were rewritten to expect fresh route requests instead of reuse.
- **`README.md`, `docs/BENCHMARK_GUIDE.md`, `docs/RESEARCH_ALIGNMENT.md`, `docs/HANDOFF.md`** — these were updated on Nov 2 to mark the prior remediation handoff as historical and link to the exact patch ledger.

## Research interpretation: do not conflate distinct changes

1. **Optimization-related treatment candidates:** deferred / on-demand data and UI work, lazy row composition, and route-result reuse/backoff are present in some earlier revisions and removed in the Nov 2 eager candidate. Route reuse is a policy change beyond the two named optimization treatments (*lazy loading and thread management*): the adviser must decide whether to exclude it from the experimental treatment or explicitly define a bundled intervention.
2. **Correctness and safety fixes retained:** no fake roads, safe socket I/O, permission/fix checks, map lifecycle cleanup, cancellation of stale routes, explicit simulation labels, shelter identity flags. These must be identical across both eventual experimental variants.
3. **Thread-management limitation:** Android and OSMDroid inherently require asynchronous or background operations; this candidate does **not** have all threads removed. Blocking network and disk I/O remains off the UI thread to avoid incorrect/unsafe behavior.
4. **Unverified claims:** the October handoff's 24 tests, APK builds and lint results pertain to the older snapshot, not the Nov 2 candidate. No fresh Gradle run, connected device UI/permission test, Apptim validation or real performance comparison has been reported. The current map event marks a committed frame, not complete tile delivery; alerts are local simulation fixtures, not a server fetch.
5. **Comparability:** the filename, directory name and `applicationId` cannot establish an unoptimized control; a frozen version with identical observable outcomes and differing only by approved optimization factors is required.

## Next verification milestones

- [ ] Rebuild and run unit tests/lint on the new eager candidate; capture exact source SHA, APK hash, SDK and device properties.
- [ ] Test end-user workflows on intended Android devices without sending actual emergency requests.
- [ ] Resolve alert list server-fetch vs local-fixture and full-map-tile rendering endpoint contradictions in Chapter 3.
- [ ] Agree on route reuse/backoff as either a controlled shared behavior or a separately declared optimization factor.
- [ ] Freeze the unoptimized baseline revision; construct optimized variant from the same correctness, UI output, fixtures, assets and instrumentation.
- [ ] Verify iRespond Muntinlupa comparability via pilot; only matching endpoints enter the secondary analysis.
- [ ] Report failures/timeouts separately; do not manufacture numerical response-time findings.

**Documentation update (Nov 2, 2026):** The original development log remains unchanged except for a new dated historical-to-current comparison appendix; this companion repository document is an analytical summary. For *every individual line edit* in the Nov 2 conversion, see [BASELINE_CHANGELOG.md](BASELINE_CHANGELOG.md).
