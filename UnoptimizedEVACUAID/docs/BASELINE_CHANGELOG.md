# EVACUAID Unoptimized Baseline Conversion — Exhaustive Change Ledger

**Date:** 2026-11-02  
**Repository:** `mikumikudayoo/test` · **Target branch:** `main`  
**Original main revision:** `9013201955ab85c6050c40fd38ad063b6c45f01a`  
**Code-revision snapshot before documentation:** `5342e8a19cb1c3e6cfb255b6d0e733f6e4f75f55`

## Scope and research cautions

This work converts the then-current remediated candidate into a **reconstructed eager/unoptimized candidate**, NOT an authenticated pre-optimization historical snapshot. No optimized variant was built and no performance or causal improvement is claimed.

Eliminated **explicit lazy-loading/deferred user-interface preparation** and **nonessential route reuse, suppression and retry policies**. However, removing *every* thread in an Android app would make blocking HTTP work illegal on the main thread or cause frozen UI. The following safeguards were intentionally retained unchanged: routing network I/O via `Dispatchers.IO`, safe disk cache cleaning via `Dispatchers.IO`, OS/location/MapView lifecycle callbacks, coroutine cancellation of stale/outdated route responses, map tiles' asynchronous library internals, and benchmark timestamps. These are correctness and safety measures, not evidence of an optimization gain.

**Timing and feature mismatches still unresolved:** research draft says server-fetched alerts and fully rendered map tiles, but existing prototype alerts are local simulated fixtures and MapView frame commit does not confirm all tiles downloaded. Force-stop does not clear persistent map tile caches or Android compilation artifacts. No Android device was connected; this GitHub edit is not a Gradle build, device test, Apptim test, or empirical benchmark. DO NOT run formal comparison until the baseline and corresponding optimized condition share functionality and endpoint definitions.

## File-by-file edit inventory

### app/build.gradle.kts

**Summary:** Changed research variant label from remediated to unoptimized-candidate; clarified candidate status in build comment.

**Git diff:** 2 added lines, 2 removed lines. The unified patch below documents *every line changed*, including imports, punctuation, comments and test expectations.

```diff
@@ -48,8 +48,8 @@ android {
         buildConfig = true
     }
     defaultConfig {
-        // Shared candidate; an experimental baseline/optimized pair is not yet approved.
-        buildConfigField("String", "VARIANT_LABEL", "\"remediated\"")
+        // Eager baseline candidate; an equivalent optimized treatment has not yet been developed.
+        buildConfigField("String", "VARIANT_LABEL", "\"unoptimized-candidate\"")
         val buildId = providers.gradleProperty("buildId").orElse("local-unversioned").get()
         require(buildId.matches(Regex("[A-Za-z0-9._-]+")))
         buildConfigField("String", "BUILD_ID", "\"$buildId\"")
```

### app/src/benchmark/java/com/application/optimizedevacuaid/BenchmarkActivity.kt

**Summary:** Moved map configuration before setContent; removed LaunchedEffect/Dispatchers.IO preparation, ready state and waiting screen.

**Git diff:** 2 added lines, 7 removed lines. The unified patch below documents *every line changed*, including imports, punctuation, comments and test expectations.

```diff
@@ -21,18 +21,13 @@ class BenchmarkActivity : ComponentActivity() {
     override fun onCreate(savedInstanceState: Bundle?) {
         super.onCreate(savedInstanceState)
         val task = intent.getStringExtra("task") ?: "sos"
+        configureMap(applicationContext)
         setContent {
             val events = remember { TaskEvents() }
-            var ready by remember { mutableStateOf(false) }
             DisposableEffect(events) { onDispose { events.close() } }
-            LaunchedEffect(Unit) {
-                withContext(Dispatchers.IO) { configureMap(applicationContext) }
-                ready = true
-            }
             UnoptimizedEVACUAIDTheme(themeMode = "Light", dynamicColor = false) {
                 Surface(Modifier.fillMaxSize()) {
-                    if (!ready) Text("Preparing diagnostic", Modifier.padding(24.dp))
-                    else if (task in listOf("sos", "alerts", "contacts")) HelpScreen(events = events)
+                    if (task in listOf("sos", "alerts", "contacts")) HelpScreen(events = events)
                     else MapDiagnostic(task, events)
                 }
             }
```

### app/src/main/java/com/application/optimizedevacuaid/MainActivity.kt

**Summary:** Removed lifecycleScope/dispatcher imports and delayed preparation coroutine; initialized map synchronously before composition, loaded saved theme eagerly; removed ready gate/Loading UI; saved theme through existing direct preference API.

**Git diff:** 4 added lines, 16 removed lines. The unified patch below documents *every line changed*, including imports, punctuation, comments and test expectations.

```diff
@@ -15,16 +15,12 @@ import androidx.compose.ui.Modifier
 import androidx.compose.ui.res.painterResource
 import androidx.compose.ui.res.stringResource
 import androidx.compose.ui.unit.dp
-import androidx.lifecycle.lifecycleScope
 import com.application.optimizedevacuaid.benchmark.TaskEvents
 import com.application.optimizedevacuaid.core.LocationPermission
 import com.application.optimizedevacuaid.location.readLocationPermission
 import com.application.optimizedevacuaid.ui.screens.*
 import com.application.optimizedevacuaid.ui.theme.UnoptimizedEVACUAIDTheme
 import com.application.optimizedevacuaid.util.*
-import kotlinx.coroutines.Dispatchers
-import kotlinx.coroutines.launch
-import kotlinx.coroutines.withContext
 import org.osmdroid.config.Configuration
 
 class MainActivity : ComponentActivity() {
@@ -40,27 +36,19 @@ class MainActivity : ComponentActivity() {
         super.onCreate(savedInstanceState)
         enableEdgeToEdge()
         permission = readLocationPermission(this)
+        configureMap(applicationContext)
         setContent {
-            var theme by rememberSaveable { mutableStateOf("System") }
-            var ready by remember { mutableStateOf(false) }
+            var theme by rememberSaveable { mutableStateOf(ThemeManager.getSavedTheme(applicationContext)) }
             val events = remember { TaskEvents() }
             DisposableEffect(events) { onDispose { events.close() } }
-            LaunchedEffect(Unit) {
-                theme = withContext(Dispatchers.IO) {
-                    configureMap(applicationContext)
-                    ThemeManager.getSavedTheme(applicationContext)
-                }
-                ready = true
-            }
             UnoptimizedEVACUAIDTheme(themeMode = theme) {
-                if (ready) EvacuaidApp(permission, {
+                EvacuaidApp(permission, {
                     permissionLauncher.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION,
                         android.Manifest.permission.ACCESS_COARSE_LOCATION))
                 }, theme, { value ->
                     theme = value
-                    lifecycleScope.launch(Dispatchers.IO) { ThemeManager.saveTheme(applicationContext, value) }
+                    ThemeManager.saveTheme(applicationContext, value)
                 }, events)
-                else Surface(Modifier.fillMaxSize()) { Text("Loading EVACUAID…", Modifier.padding(24.dp)) }
             }
         }
     }
```

### app/src/main/java/com/application/optimizedevacuaid/core/Routing.kt

**Summary:** Removed 30-meter/60-second/15-second reuse/backoff policy, cached input and request clock, and reusable-result condition; simplified update and close while preserving route cancellation and HTTP background work.

**Git diff:** 5 added lines, 21 removed lines. The unified patch below documents *every line changed*, including imports, punctuation, comments and test expectations.

```diff
@@ -109,15 +109,6 @@ data class RouteInput(val visible: Boolean, val origin: Coordinate?,
     val enabled get() = visible && origin?.valid == true && destination?.valid == true && destinationId != null
 }
 
-data class RoutingPolicy(val movementMeters: Double = 30.0, val maxAgeMillis: Long = 60_000,
-                         val retryMillis: Long = 15_000) {
-    fun reusable(previous: RouteInput, next: RouteInput, ageMillis: Long, succeeded: Boolean): Boolean =
-        previous.destinationId == next.destinationId && previous.destination == next.destination &&
-            previous.origin != null && next.origin != null &&
-            previous.origin.distanceTo(next.origin) < movementMeters &&
-            ageMillis in 0 until (if (succeeded) maxAgeMillis else retryMillis)
-}
-
 sealed interface RouteState {
     data object Hidden : RouteState
     data object NeedsLocation : RouteState
@@ -127,31 +118,24 @@ sealed interface RouteState {
 }
 
 /** Main-thread owner. A generation check also rejects transports that ignore cancellation. */
-class RouteController(private val scope: CoroutineScope, private val source: RouteSource,
-                      private val nowMillis: () -> Long, private val policy: RoutingPolicy = RoutingPolicy()) {
+class RouteController(private val scope: CoroutineScope, private val source: RouteSource) {
     private val mutableState = MutableStateFlow<RouteState>(RouteState.Hidden)
     val state: StateFlow<RouteState> = mutableState
     private var generation = 0L
     private var job: Job? = null
-    private var previous: RouteInput? = null
-    private var requestedAt = 0L
     var requestCount = 0
         private set
 
-    fun update(input: RouteInput, refresh: Boolean = false) {
-        val now = nowMillis()
+    fun update(input: RouteInput) {
         if (!input.enabled) {
-            generation++; job?.cancel(); job = null; previous = null
+            generation++; job?.cancel(); job = null
             mutableState.value = if (input.visible) RouteState.NeedsLocation else RouteState.Hidden
             return
         }
-        val old = previous
-        val success = mutableState.value is RouteState.Ready || mutableState.value == RouteState.Loading
-        if (!refresh && old != null && policy.reusable(old, input, now - requestedAt, success)) return
         generation++
         val ticket = generation
         job?.cancel()
-        previous = input; requestedAt = now; requestCount++
+        requestCount++
         mutableState.value = RouteState.Loading // Old geometry is removed immediately.
         job = scope.launch {
             val result = source.fetch(requireNotNull(input.origin), requireNotNull(input.destination))
@@ -162,5 +146,5 @@ class RouteController(private val scope: CoroutineScope, private val source: Rou
             }
         }
     }
-    fun close() { generation++; job?.cancel(); previous = null; mutableState.value = RouteState.Hidden }
+    fun close() { generation++; job?.cancel(); mutableState.value = RouteState.Hidden }
 }
```

### app/src/main/java/com/application/optimizedevacuaid/core/TaskFixtures.kt

**Summary:** Replaced Kotlin by lazy route fixture construction with eager route value; test geometry unchanged.

**Git diff:** 2 added lines, 2 removed lines. The unified patch below documents *every line changed*, including imports, punctuation, comments and test expectations.

```diff
@@ -14,7 +14,7 @@ object TaskFixtures {
         Entry("contact-2", "Sample family contact", "TEST CONTACT — no callable number"),
         Entry("contact-3", "Sample school contact", "TEST CONTACT — no callable number"))
     // Synthetic geometry for drawing tests, NEVER used as an operational road route.
-    val route by lazy { RouteResult.Success(listOf(Coordinate(14.3900, 121.0430),
+    val route = RouteResult.Success(listOf(Coordinate(14.3900, 121.0430),
         Coordinate(14.3910, 121.0430), Coordinate(14.3910, 121.0440),
-        Coordinate(14.3920, 121.0440)), 441.0) }
+        Coordinate(14.3920, 121.0440)), 441.0)
 }
```

### app/src/main/java/com/application/optimizedevacuaid/ui/screens/HelpScreen.kt

**Summary:** Replaced LazyColumn/`items` with scrolling Column and eager foreach rows; pre-prepared alerts and contacts fixtures; corrected visible-frame endpoint comment.

**Git diff:** 12 added lines, 10 removed lines. The unified patch below documents *every line changed*, including imports, punctuation, comments and test expectations.

```diff
@@ -1,8 +1,8 @@
 package com.application.optimizedevacuaid.ui.screens
 
 import androidx.compose.foundation.layout.*
-import androidx.compose.foundation.lazy.LazyColumn
-import androidx.compose.foundation.lazy.items
+import androidx.compose.foundation.rememberScrollState
+import androidx.compose.foundation.verticalScroll
 import androidx.compose.material3.*
 import androidx.compose.runtime.*
 import androidx.compose.ui.Modifier
@@ -23,6 +23,8 @@ fun HelpScreen(modifier: Modifier = Modifier, events: TaskEvents? = null) {
     var pendingToken by remember { mutableIntStateOf(0) }
     val drawScheduled = remember(token) { AtomicBoolean(false) }
     val view = LocalView.current
+    val alertEntries = TaskFixtures.alerts()
+    val contactEntries = TaskFixtures.contacts()
     fun start(name: String) {
         if (pendingToken != 0) events?.finish(pendingToken, "cancelled", "superseded")
         pendingToken = events?.begin(name) ?: 0
@@ -41,22 +43,22 @@ fun HelpScreen(modifier: Modifier = Modifier, events: TaskEvents? = null) {
         }
         val currentTask = task
         if (currentTask != null) {
-            val entries = remember(currentTask) { when (currentTask) {
-                "alerts" -> TaskFixtures.alerts()
-                "contacts" -> TaskFixtures.contacts()
+            val entries = when (currentTask) {
+                "alerts" -> alertEntries
+                "contacts" -> contactEntries
                 else -> emptyList()
-            } }
-            // Endpoint: first committed frame of the visible result viewport. Offscreen items
-            // in a lazy list are deliberately NOT described as fully rendered.
+            }
+            // Eager row composition does not prove offscreen rows were displayed.
+            // The endpoint remains the first committed result viewport frame.
             val resultModifier = Modifier.fillMaxWidth().weight(1f).drawWithContent {
                 drawContent()
                 if (drawScheduled.compareAndSet(false, true)) {
                     events?.afterDraw(view, token, endpoint = "result_viewport_frame_commit")
                 }
             }.semantics { contentDescription = "result_$currentTask" }
             if (currentTask == "sos") Box(resultModifier) { Text(TaskFixtures.SOS_MESSAGE) }
-            else LazyColumn(resultModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
-                items(entries, key = { it.id }) { entry ->
+            else Column(resultModifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
+                entries.forEach { entry ->
                     Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                         Text(entry.title, style = MaterialTheme.typography.titleMedium)
                         Text(entry.detail)
```

### app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt

**Summary:** Replaced LazyColumn with scrolling Column for evacuation centers; removed repeating 1-second routing polling; adjusted RouteController signature/manual refresh; removed unused clock/delay imports.

**Git diff:** 6 added lines, 9 removed lines. The unified patch below documents *every line changed*, including imports, punctuation, comments and test expectations.

```diff
@@ -3,11 +3,10 @@ package com.application.optimizedevacuaid.ui.screens
 import android.content.Context
 import android.graphics.Canvas
 import android.graphics.Paint
-import android.os.SystemClock
 import androidx.compose.foundation.clickable
 import androidx.compose.foundation.layout.*
-import androidx.compose.foundation.lazy.LazyColumn
-import androidx.compose.foundation.lazy.items
+import androidx.compose.foundation.rememberScrollState
+import androidx.compose.foundation.verticalScroll
 import androidx.compose.material3.*
 import androidx.compose.runtime.*
 import androidx.compose.runtime.saveable.rememberSaveable
@@ -23,7 +22,6 @@ import com.application.optimizedevacuaid.benchmark.TaskEvents
 import com.application.optimizedevacuaid.core.*
 import com.application.optimizedevacuaid.data.*
 import com.application.optimizedevacuaid.location.rememberLocationState
-import kotlinx.coroutines.delay
 import org.osmdroid.tileprovider.tilesource.TileSourceFactory
 import org.osmdroid.util.GeoPoint
 import org.osmdroid.views.MapView
@@ -68,7 +66,7 @@ fun MapScreen(modifier: Modifier = Modifier, permission: LocationPermission = Lo
     var resumed by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
     var hasCentered by remember { mutableStateOf(false) }
     val source = remember(routeSource) { routeSource ?: OsrmRouteSource(UrlConnectionTransport("EVACUAID/1.0 (${context.packageName})")) }
-    val routing = remember(source) { RouteController(scope, source, SystemClock::elapsedRealtime) }
+    val routing = remember(source) { RouteController(scope, source) }
     val routeState by routing.state.collectAsState()
     val currentRoad = (routeState as? RouteState.Ready)?.takeIf {
         visible && resumed && origin != null && it.destinationId == center?.id
@@ -121,7 +119,6 @@ fun MapScreen(modifier: Modifier = Modifier, permission: LocationPermission = Lo
         if (!fixture) {
             val input = RouteInput(visible && resumed, origin, center?.id, center?.location?.coordinate())
             routing.update(input)
-            while (input.enabled) { delay(1_000); routing.update(input) }
         }
     }
     LaunchedEffect(origin, location.status) {
@@ -166,7 +163,7 @@ fun MapScreen(modifier: Modifier = Modifier, permission: LocationPermission = Lo
                     Text(if (visible) "Hide route" else "Show route")
                 }
                 if (visible && origin != null && center != null) TextButton(onClick = {
-                    routing.update(RouteInput(true, origin, center.id, center.location.coordinate()), refresh = true)
+                    routing.update(RouteInput(true, origin, center.id, center.location.coordinate()))
                 }) { Text("Refresh route") }
             }
             Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp)) {
@@ -200,8 +197,8 @@ fun MapScreen(modifier: Modifier = Modifier, permission: LocationPermission = Lo
             }
             Text(if (origin == null) "Original list order — location unavailable" else "Sorted by straight-line distance",
                 Modifier.padding(16.dp))
-            LazyColumn(Modifier.fillMaxWidth()) {
-                items(centers, key = { it.id }) { entry ->
+            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
+                centers.forEach { entry ->
                     Column(Modifier.fillMaxWidth().clickable(enabled = !entry.identityPending) {
                         selectCenter(entry); sheet = false
                     }.padding(16.dp)) {
```

### app/src/test/java/com/application/optimizedevacuaid/RoutingTest.kt

**Summary:** Updated all affected controller constructors; replaced reuse/backoff tests with always-fresh and immediate retry expectations; updated deterministic replay to 20 visible requests.

**Git diff:** 19 added lines, 26 removed lines. The unified patch below documents *every line changed*, including imports, punctuation, comments and test expectations.

```diff
@@ -50,57 +50,50 @@ class RoutingTest {
         } catch (_: CancellationException) { assertEquals(1, calls) }
     }
     @Test fun hiddenRoutesAndMissingPositionsMakeNoRequests() = runTest {
-        val c = RouteController(this, RouteSource { _, _ -> error("must not fetch") }, { 0 })
+        val c = RouteController(this, RouteSource { _, _ -> error("must not fetch") })
         c.update(input(visible = false)); c.update(input(start = null)); runCurrent()
         assertEquals(0, c.requestCount); assertSame(RouteState.NeedsLocation, c.state.value)
     }
-    @Test fun identicalAndSmallMovesReuseButDestinationAndExpiryRefresh() = runTest {
-        var now = 0L
-        val c = RouteController(this, RouteSource { _, _ -> parseOsrm(valid) }, { now })
+    @Test fun repeatedEnabledUpdatesStartFreshRequests() = runTest {
+        val c = RouteController(this, RouteSource { _, _ -> parseOsrm(valid) })
         c.update(input()); runCurrent()
-        repeat(20) { now += 1_000; c.update(input(start = Coordinate(14.39001, 121.043))) }
-        assertEquals(1, c.requestCount)
-        c.update(input("2")); runCurrent(); assertEquals(2, c.requestCount)
-        now += 60_000; c.update(input("2")); runCurrent(); assertEquals(3, c.requestCount)
-        c.update(input("2"), refresh = true); runCurrent(); assertEquals(4, c.requestCount)
-        c.update(input("2", start = Coordinate(14.391, 121.043))); runCurrent()
-        assertEquals(5, c.requestCount)
+        c.update(input()); runCurrent()
+        c.update(input("2")); runCurrent()
+        assertEquals(3, c.requestCount)
     }
-    @Test fun failuresRetryOnlyAfterBackoffAndHideInvalidatesCache() = runTest {
-        var now = 0L
-        val c = RouteController(this, RouteSource { _, _ -> RouteResult.Unavailable }, { now })
+    @Test fun failureRetriesImmediatelyAndHidingClearsRoute() = runTest {
+        val c = RouteController(this, RouteSource { _, _ -> RouteResult.Unavailable })
+        c.update(input()); runCurrent()
+        c.update(input()); runCurrent()
+        assertEquals(2, c.requestCount)
+        c.update(input(visible = false))
+        assertSame(RouteState.Hidden, c.state.value)
         c.update(input()); runCurrent()
-        now = 14_999; c.update(input()); assertEquals(1, c.requestCount)
-        now = 15_000; c.update(input()); runCurrent(); assertEquals(2, c.requestCount)
-        c.update(input(visible = false)); assertSame(RouteState.Hidden, c.state.value)
-        c.update(input()); runCurrent(); assertEquals(3, c.requestCount)
+        assertEquals(3, c.requestCount)
     }
     @Test fun lateNonCooperativeResponseCannotReplaceNewSelection() = runTest {
         var calls = 0
         val c = RouteController(this, RouteSource { _, _ ->
             if (++calls == 1) withContext(NonCancellable) { delay(100); parseOsrm(valid) }
             else RouteResult.Unavailable
-        }, { testScheduler.currentTime })
+        })
         c.update(input()); runCurrent()
         c.update(input("2")); runCurrent()
         advanceUntilIdle()
         assertSame(RouteState.Unavailable, c.state.value)
     }
     @Test fun closingCancelsPendingAndRemovesGeometry() = runTest {
-        val c = RouteController(this, RouteSource { _, _ -> delay(100); parseOsrm(valid) }, { 0 })
+        val c = RouteController(this, RouteSource { _, _ -> delay(100); parseOsrm(valid) })
         c.update(input()); runCurrent(); c.close(); advanceUntilIdle()
         assertSame(RouteState.Hidden, c.state.value)
     }
     @Test fun deterministicRequestReplay() = runTest {
-        var now = 0L
-        val c = RouteController(this, RouteSource { _, _ -> parseOsrm(valid) }, { now })
-        // Original effect calls once for every distinct location update even when hidden.
+        val c = RouteController(this, RouteSource { _, _ -> parseOsrm(valid) })
         val updates = (0 until 40).map { Coordinate(14.39 + it * 0.000001, 121.043) }
         updates.forEachIndexed { i, fix ->
-            now = i * 1_000L
             c.update(input(visible = i >= 20, start = fix)); runCurrent()
         }
-        assertEquals(1, c.requestCount)
-        println("REQUEST_POLICY_REPLAY input_updates=40 original_effect_dispatches=40 remediated_dispatches=${c.requestCount} fixture=40-small-moves-v1")
+        assertEquals(20, c.requestCount)
+        println("BASELINE_ROUTE_REPLAY input_updates=40 hidden_updates=20 visible_requests=${c.requestCount}")
     }
 }
```

## Files intentionally unchanged

- `core/TaskTimer.kt` and `benchmark/TaskEvents.kt`: retain same monotonic timer and event endpoints so future comparisons can use identical instrumentation.
- `location/LocationTracking.kt`, `core/LocationPolicy.kt`: retain permission, location-fix freshness, provider and lifecycle safety.
- `util/CacheManager.kt`, `ui/screens/SettingsScreen.kt`: keep safe background cache clearing and stable Settings interactions.
- `data/EvacuationCenters.kt`: preserve data and identity verification flags.
- `app/src/main/AndroidManifest.xml`: preserve permissions and declared components.
- No directory, package, namespace, application ID, or Android dependency versions were renamed.

## Documentation edits in this change series

- `docs/BASELINE_CHANGELOG.md`: this new file; complete before/after code patches, rationales, preserved safety behavior, unchanged-file listing and verification limitations.
- `README.md`: new status notice and reference to this ledger.
- `docs/BENCHMARK_GUIDE.md`: variant label and list-rendering wording updated; historical benchmark procedures otherwise preserved.
- `docs/RESEARCH_ALIGNMENT.md`: date-stamped note to distinguish historical design notes from the new baseline candidate.
- `docs/HANDOFF.md`: historical remediation report, explicitly flagged as superseded for current baseline status.

## Remaining validation and acceptance criteria

1. Compile `testDebugUnitTest assembleDebug assembleBenchmark lintDebug lintBenchmark` using the repository's supported Android SDK/JDK environment.
2. Verify SOS simulated output, alert/contact list, map UI, destination selection, actual road route line/distance, permission updates and explicit route refresh on Android devices.
3. Repeat functional routing test without a network connection; confirm no fake route is shown.
4. Verify reported timings correspond to manuscript start/end markers; check alert server-fetch vs local-fixture mismatch and full map tile endpoint issue.
5. Freeze SHA of this exact candidate, build paired optimized condition from same functionality and assets, and archive complete subsequent Git diff.
6. Document any remaining change that affects functional equivalence independently of optimization treatment.


## Exact documentation changes (complete unified patches)

These patches record every line changed in existing documentation files, including small label, note and link edits. This ledger is itself a newly added file, so its full contents are its new-file record.

### `UnoptimizedEVACUAID/README.md`

```diff
@@ -1,15 +1,18 @@
 # EVACUAID research prototype
 
-The remediated Android candidate contains explicitly labeled local SOS, alert and
+The eager/unoptimized baseline candidate retains labeled local SOS, alert and
 contact simulations, plus online map routing with unavailable-state handling.
 It is not an operational emergency service or a validated disaster-response system.
 
-- [Handoff and validation](docs/HANDOFF.md)
+- [Complete file-by-file code change ledger](docs/BASELINE_CHANGELOG.md)
+- [Historical handoff and validation](docs/HANDOFF.md)
 - [Build and benchmark execution guide](docs/BENCHMARK_GUIDE.md)
 - [Research corrections and pending decisions](docs/RESEARCH_ALIGNMENT.md)
 - [Initial investigation and plan](docs/IMPLEMENTATION_PLAN.md)
 - [Machine-readable local validation](docs/evidence/local-validation.json)
 
-Five devices/five trials are provisional. A genuine pre-optimization baseline and
-the primary map measurement remain unresolved. Do not begin formal data collection
-or describe performance improvements as established from these local checks.
+Five devices/five trials remain provisional. This reconstructed eager candidate
+is not a verified historical baseline. An equivalent optimized condition and
+the primary map endpoint remain unresolved. Essential network/cache disk I/O
+remains safely off the UI thread. Do not begin formal data collection or claim
+improvements without matching build, device and endpoint verification.
```

### `UnoptimizedEVACUAID/docs/BENCHMARK_GUIDE.md`

```diff
@@ -2,8 +2,8 @@
 
 **Not ready for formal research collection.** Counts, a valid baseline, analysis
 and the primary map outcome still require confirmation. Five devices/five trials
-are provisional planning values. The current build is named `remediated`; neither
-the old directory name nor the application ID makes it a valid unoptimized baseline.
+are provisional planning values. The current build is labeled `unoptimized-candidate`; these source changes alone
+do not establish a historically authentic pre-optimization baseline.
 
 ## Build and local checks
 
@@ -55,7 +55,7 @@ unsupported status. Callbacks and trace integration still need device verificati
 | Task | Start | End | Included / excluded |
 |---|---|---|---|
 | SOS simulation | Pointer-down observed by task button | First committed frame containing local simulation result | Gesture time + client UI; no dispatch, SMS, server or acknowledgment |
-| Alerts | Pointer-down on Test alerts | First committed result viewport frame | Fixed v1 local entries; no network; offscreen lazy rows not counted as rendered |
+| Alerts | Pointer-down on Test alerts | First committed result viewport frame | Fixed v1 local entries; no network; offscreen eager rows not counted as displayed |
 | Contacts | Pointer-down on Test contacts | First committed result viewport frame | Fixed v1 non-callable test contacts; no calls |
 | Map readiness | Pointer-down on diagnostic button | First MapView draw's committed frame | Map UI construction; tiles/GPS/routes excluded |
 | Route overlay | Pointer-down on diagnostic button on an already initialized map | First committed MapView frame after synthetic fixture polyline is installed/drawn | Geometry-to-overlay client work; no map tiles/network/location |
@@ -87,7 +87,7 @@ Edit `benchmarks/config.json` to choose task/trial counts, seed, start and compi
 conditions. `planning_device_count` documents the provisional study plan; runs
 require an explicit physical serial and do not silently invent devices. Default
 six diagnostic cases include separate map readiness, overlay and failure probes;
-they are not six newly approved research outcomes. There is one current candidate.
+they are not six newly approved research outcomes. There is one unoptimized candidate and no approved optimized counterpart.
 
 ```powershell
 adb devices -l
```

### `UnoptimizedEVACUAID/docs/HANDOFF.md`

```diff
@@ -1,3 +1,5 @@
+<!-- Historical remediation handoff; baseline status superseded by docs/BASELINE_CHANGELOG.md on 2026-11-02. -->
+
 # EVACUAID implementation handoff — 16 October 2026
 
 **Assessment: functional/diagnostic candidate built and locally tested; NOT ready
```

### `UnoptimizedEVACUAID/docs/RESEARCH_ALIGNMENT.md`

```diff
@@ -1,5 +1,7 @@
 # Research alignment and approval record
 
+> **2026-11-02 baseline status:** Current `main` is now an eager/unoptimized candidate. See [BASELINE_CHANGELOG.md](BASELINE_CHANGELOG.md) for exact changes. Historical statements below are kept as dated provenance; the new candidate is not an authenticated pre-optimization historical snapshot, and no performance improvement is established.
+
 This is an implementation/review record, not an approved experimental protocol.
 The manuscript remains authoritative for scope. User decisions on 15–16 October
 2026: use **five devices and five trials provisionally**, keep the conflicting
```
