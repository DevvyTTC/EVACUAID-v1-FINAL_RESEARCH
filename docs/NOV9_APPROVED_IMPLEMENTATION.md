# Approved implementation — November 9, 2026

Base 47d0caa2d2f492a8047c208db76dc6531bd1e72d. User approved revised plan and documentation.

Both variants select FOSSGIS routed-foot without a car fallback and display walking wording. Optimized MapScreen prepares one geometry list on Dispatchers.Default and lazily creates Polyline on main. Cancellation is handled by the effect and withContext. Existing lazy alert rows retained. Optional LL3 deferred. Optimized pilot-config coverage restored.

Executed: optimized runner 10 passed; unoptimized runner 10 passed; backend 7 passed with two dependency deprecation warnings. Live pedestrian request for existing fixed coordinates returned Ok, 398 metres, 29 points.

Android builds, unit tests, lint, device tests and Apptim remain unexecuted. Formal experiment remains blocked. Existing coordinates are a transport smoke-test fixture; selected evacuation center requires verification before pilot. FOSSGIS policy requires identifying User-Agent, attribution/fix-map link, maximum one request per second and light usage. Attribution/link and normal location-triggered request-rate compliance require completion before device use. Reference https://routing.openstreetmap.de/about.html . Provider instance routed-foot controls mode despite the API suffix driving.

Emergency Contacts is out of scope. Preserve previous driving results and use a new walking pilot output folder. Record provider/profile, coordinates, APK hash, commit and all failures. Existing report supplies Windows build/pilot commands.

## Exact changes

### UnoptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/core/Routing.kt

~~~diff
--- UnoptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/core/Routing.kt
+++ UnoptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/core/Routing.kt
@@ -55,8 +55,8 @@
 
 class OsrmRouteSource(private val transport: RouteTransport,
                       private val endpoints: List<String> = listOf(
-                          "https://router.project-osrm.org/route/v1/driving/",
-                          "https://routing.openstreetmap.de/routed-car/route/v1/driving/"
+                          // The routed-foot instance selects pedestrian data; driving is the OSRM API label.
+                          "https://routing.openstreetmap.de/routed-foot/route/v1/driving/"
                       )) : RouteSource {
     override suspend fun fetch(start: Coordinate, end: Coordinate): RouteResult = withContext(Dispatchers.IO) {
         if (!start.valid || !end.valid) return@withContext RouteResult.Unavailable

~~~

### UnoptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt

~~~diff
--- UnoptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt
+++ UnoptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt
@@ -32,7 +32,7 @@
 fun Coordinate.geoPoint() = GeoPoint(latitude, longitude)
 fun GeoPoint.coordinate() = Coordinate(latitude, longitude)
 fun distanceLabel(origin: Coordinate?, end: Coordinate, road: Double? = null): String {
-    if (road != null) return String.format(Locale.US, "Road distance: %.2f km (last route)", road / 1000)
+    if (road != null) return String.format(Locale.US, "Walking distance: %.2f km (last route)", road / 1000)
     if (origin == null) return "Distance unavailable — no current location"
     return String.format(Locale.US, "Straight-line distance: %.2f km", origin.distanceTo(end) / 1000)
 }
@@ -173,7 +173,7 @@
     Box(modifier.fillMaxSize()) {
         AndroidView(factory = { map }, modifier = Modifier.fillMaxSize())
         if (fixture) {
-            Text(if (fixtureFailure) "Route unavailable — no route displayed" else if (liveDiagnostic)
+            Text(if (fixtureFailure) "Walking route unavailable — no route displayed" else if (liveDiagnostic)
                 diagnosticRoute?.let { "Route Display · " + distanceLabel(null, it.points.last(), it.distanceMeters) +
                     " · Fixed test origin; safety unverified" } ?: "Fixed test location ready — tap Route Display"
                 else if (renderTiles) "Evacuation Map Display · OpenStreetMap contributors"
@@ -209,9 +209,9 @@
                     Text(when (routeState) {
                         RouteState.Hidden -> "Route hidden"
                         RouteState.NeedsLocation -> "Route needs a recent location and a selected center"
-                        RouteState.Loading -> "Requesting road route…"
-                        RouteState.Unavailable -> "Road route unavailable. Check connectivity or try again."
-                        is RouteState.Ready -> "Road route received; road safety and access are not verified."
+                        RouteState.Loading -> "Requesting walking route…"
+                        RouteState.Unavailable -> "Walking route unavailable. Check connectivity or try again."
+                        is RouteState.Ready -> "Walking route received; road safety and access are not verified."
                     })
                     Text("Prototype center data. Opening status is unverified.", style = MaterialTheme.typography.bodySmall)
                 }

~~~

### OptimizedEVACUAID/benchmarks/test_runner.py

~~~diff
--- OptimizedEVACUAID/benchmarks/test_runner.py
+++ OptimizedEVACUAID/benchmarks/test_runner.py
@@ -48,6 +48,25 @@
                 rows = list(csv.DictReader(handle))
             self.assertEqual(20, len(rows))
             self.assertTrue(all(r["status"] == "setup_error" and r["elapsed_ms"] == "" for r in rows))
+
+    def test_phase3_pilot_has_four_provisional_tasks_and_eight_attempts(self):
+        pilot = load_config(Path(__file__).with_name("phase3-pilot.json"))
+        self.assertEqual(["sos", "alerts", "route_display", "map_readiness"], pilot["tasks"])
+        self.assertEqual(1, pilot["planning_device_count"])
+        self.assertEqual(2, pilot["trials_per_task"])
+        self.assertIn("PILOT ONLY", pilot["approval_status"])
+        self.assertIn("NOT VALIDATED", pilot["primary_map_outcome"])
+        self.assertNotIn("contacts", pilot["tasks"])
+        self.assertIn("NOT VALIDATED", pilot["primary_route_outcome"])
+        self.assertEqual("evacuaid-visible-tasks-v3", pilot["protocol_version"])
+        self.assertNotIn("map_failure", pilot["tasks"])
+        attempts = schedule(pilot, "temporary-phone-1")
+        self.assertEqual(8, len(attempts))
+        self.assertEqual(attempts, schedule(pilot, "temporary-phone-1"))
+        for task in pilot["tasks"]:
+            self.assertEqual(2, sum(row["task"] == task for row in attempts))
+        self.assertTrue(all(row["variant"]["name"] == "optimized-candidate" for row in attempts))
+
 
     def test_old_apk_and_wrong_endpoint_cannot_pass(self):
         e = {"task": "map_readiness", "status": "ok", "endpoint": "map_ui_frame_commit"}

~~~

### OptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/core/Routing.kt

~~~diff
--- OptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/core/Routing.kt
+++ OptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/core/Routing.kt
@@ -55,8 +55,8 @@
 
 class OsrmRouteSource(private val transport: RouteTransport,
                       private val endpoints: List<String> = listOf(
-                          "https://router.project-osrm.org/route/v1/driving/",
-                          "https://routing.openstreetmap.de/routed-car/route/v1/driving/"
+                          // The routed-foot instance selects pedestrian data; driving is the OSRM API label.
+                          "https://routing.openstreetmap.de/routed-foot/route/v1/driving/"
                       )) : RouteSource {
     override suspend fun fetch(start: Coordinate, end: Coordinate): RouteResult = withContext(Dispatchers.IO) {
         if (!start.valid || !end.valid) return@withContext RouteResult.Unavailable

~~~

### OptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/core/RouteGeometry.kt

~~~diff
--- OptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/core/RouteGeometry.kt
+++ OptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/core/RouteGeometry.kt
@@ -0,0 +1,26 @@
+package com.application.optimizedevacuaid.core
+
+import kotlinx.coroutines.CoroutineDispatcher
+import kotlinx.coroutines.Dispatchers
+import kotlinx.coroutines.currentCoroutineContext
+import kotlinx.coroutines.ensureActive
+import kotlinx.coroutines.withContext
+import org.osmdroid.util.BoundingBox
+import org.osmdroid.util.GeoPoint
+
+/** Worker-owned preparation. Callers publish the returned data to the map on main. */
+data class RouteGeometry(val points: List<GeoPoint>, val bounds: BoundingBox?)
+
+suspend fun prepareRouteGeometry(
+    coordinates: List<Coordinate>,
+    includeBounds: Boolean,
+    dispatcher: CoroutineDispatcher = Dispatchers.Default
+): RouteGeometry = withContext(dispatcher) {
+    val points = coordinates.map { coordinate ->
+        currentCoroutineContext().ensureActive()
+        GeoPoint(coordinate.latitude, coordinate.longitude)
+    }
+    val bounds = if (includeBounds) BoundingBox.fromGeoPoints(points) else null
+    currentCoroutineContext().ensureActive()
+    RouteGeometry(points, bounds)
+}

~~~

### OptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt

~~~diff
--- OptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt
+++ OptimizedEVACUAID/app/src/main/java/com/application/optimizedevacuaid/ui/screens/MapScreen.kt
@@ -32,7 +32,7 @@
 fun Coordinate.geoPoint() = GeoPoint(latitude, longitude)
 fun GeoPoint.coordinate() = Coordinate(latitude, longitude)
 fun distanceLabel(origin: Coordinate?, end: Coordinate, road: Double? = null): String {
-    if (road != null) return String.format(Locale.US, "Road distance: %.2f km (last route)", road / 1000)
+    if (road != null) return String.format(Locale.US, "Walking distance: %.2f km (last route)", road / 1000)
     if (origin == null) return "Distance unavailable — no current location"
     return String.format(Locale.US, "Straight-line distance: %.2f km", origin.distanceTo(end) / 1000)
 }
@@ -91,10 +91,7 @@
         }
     }
     val userMarker = remember(map) { Marker(map).apply { setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM) } }
-    val line = remember(map) { Polyline().apply {
-        outlinePaint.color = 0xFF00C853.toInt(); outlinePaint.strokeWidth = 12f
-        outlinePaint.strokeCap = Paint.Cap.ROUND
-    } }
+    var line by remember(map) { mutableStateOf<Polyline?>(null) }
     val selectCenter by rememberUpdatedState<(EvacuationCenter) -> Unit>({
         selectedId = it.id; map.controller.animateTo(it.location)
     })
@@ -156,13 +153,21 @@
     LaunchedEffect(currentRoad, fixtureToken, fixtureFailure, diagnosticRoute) {
         val road = if (fixture && fixtureToken != 0 && !fixtureFailure) diagnosticRoute ?: if (!liveDiagnostic) TaskFixtures.route else null
             else currentRoad
-        if (road == null) map.overlays.remove(line)
+        // Clear any callback belonging to the preceding route before suspending.
+        map.afterNextDraw = null
+        if (road == null) line?.let { map.overlays.remove(it) }
         else {
-            line.setPoints(road.points.map { it.geoPoint() })
-            if (!map.overlays.contains(line)) map.overlays.add(line)
-            if (fixture && map.width > 0 && map.height > 0) {
-                map.zoomToBoundingBox(org.osmdroid.util.BoundingBox.fromGeoPoints(road.points.map { it.geoPoint() }), false, 64)
-            }
+            val fitViewport = fixture && map.width > 0 && map.height > 0
+            val geometry = prepareRouteGeometry(road.points, fitViewport)
+            // withContext rejects cancelled effects before resuming on main.
+            val overlay = line ?: Polyline().apply {
+                outlinePaint.color = 0xFF00C853.toInt()
+                outlinePaint.strokeWidth = 12f
+                outlinePaint.strokeCap = Paint.Cap.ROUND
+            }.also { line = it }
+            overlay.setPoints(geometry.points)
+            if (!map.overlays.contains(overlay)) map.overlays.add(overlay)
+            geometry.bounds?.let { map.zoomToBoundingBox(it, false, 64) }
         }
         if (fixtureToken != 0 && (road != null || fixtureFailure)) map.afterNextDraw = {
             events?.afterDraw(map, fixtureToken, if (fixtureFailure) "unavailable" else "ok",
@@ -173,7 +178,7 @@
     Box(modifier.fillMaxSize()) {
         AndroidView(factory = { map }, modifier = Modifier.fillMaxSize())
         if (fixture) {
-            Text(if (fixtureFailure) "Route unavailable — no route displayed" else if (liveDiagnostic)
+            Text(if (fixtureFailure) "Walking route unavailable — no route displayed" else if (liveDiagnostic)
                 diagnosticRoute?.let { "Route Display · " + distanceLabel(null, it.points.last(), it.distanceMeters) +
                     " · Fixed test origin; safety unverified" } ?: "Fixed test location ready — tap Route Display"
                 else if (renderTiles) "Evacuation Map Display · OpenStreetMap contributors"
@@ -209,9 +214,9 @@
                     Text(when (routeState) {
                         RouteState.Hidden -> "Route hidden"
                         RouteState.NeedsLocation -> "Route needs a recent location and a selected center"
-                        RouteState.Loading -> "Requesting road route…"
-                        RouteState.Unavailable -> "Road route unavailable. Check connectivity or try again."
-                        is RouteState.Ready -> "Road route received; road safety and access are not verified."
+                        RouteState.Loading -> "Requesting walking route…"
+                        RouteState.Unavailable -> "Walking route unavailable. Check connectivity or try again."
+                        is RouteState.Ready -> "Walking route received; road safety and access are not verified."
                     })
                     Text("Prototype center data. Opening status is unverified.", style = MaterialTheme.typography.bodySmall)
                 }

~~~

## Windows build follow-up

The first local build used the health-check path in the Gradle property. Set the property to the server origin, such as http://192.168.1.6:8000. Use /health in the browser to check reachability.

After the URL correction, unoptimized Kotlin compilation succeeded and the Android unit test task reported 25 passing tests and one failure. The previous secondaryServiceCanRecover test used a fake transport and assumed two default endpoints. The walking change configured a single pedestrian endpoint.

Updated both RoutingTest.kt files to exercise explicitly supplied fallback endpoints with a fake transport and verify that the default pedestrian configuration returns Unavailable after a single failed request. Production routing code is unaffected by this follow-up. Both test files were checked for identical content. The corrected Android tests and APK builds still need to run on Windows.
