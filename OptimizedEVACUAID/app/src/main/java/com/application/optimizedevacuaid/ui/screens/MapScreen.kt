package com.application.optimizedevacuaid.ui.screens

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.ViewTreeObserver
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.application.optimizedevacuaid.benchmark.TaskEvents
import com.application.optimizedevacuaid.benchmark.MapTileSnapshot
import com.application.optimizedevacuaid.core.*
import com.application.optimizedevacuaid.data.*
import com.application.optimizedevacuaid.location.rememberLocationState
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.util.Locale

fun Coordinate.geoPoint() = GeoPoint(latitude, longitude)
fun GeoPoint.coordinate() = Coordinate(latitude, longitude)
fun distanceLabel(origin: Coordinate?, end: Coordinate, road: Double? = null): String {
    if (road != null) return String.format(Locale.US, "Walking distance: %.2f km (last route)", road / 1000)
    if (origin == null) return "Distance unavailable — no current location"
    return String.format(Locale.US, "Straight-line distance: %.2f km", origin.distanceTo(end) / 1000)
}

/** osmdroid renders overlays in dispatchDraw, not View.onDraw. */
class DiagnosticMapView(context: Context) : MapView(context) {
    var afterNextDraw: (() -> Unit)? = null
    private class TileFrame {
        var viewport: Pair<Int, Int>? = null
        var tiles: MapTileSnapshot? = null
    }

    private var readyToken = 0
    private var tileCompletion: ((Pair<Int, Int>?, MapTileSnapshot) -> Unit)? = null
    private var tileObserver: ViewTreeObserver? = null
    private var pendingTileFrame: TileFrame? = null

    // Register before Android captures commit callbacks for this frame.
    private val beforeTileDraw = ViewTreeObserver.OnPreDrawListener {
        val complete = tileCompletion
        if (complete != null) {
            val frame = TileFrame()
            pendingTileFrame = frame
            if (isHardwareAccelerated) {
                viewTreeObserver.registerFrameCommitCallback {
                    val viewport = frame.viewport
                    val tiles = frame.tiles
                    if (viewport != null && tiles != null && tileCompletion === complete) {
                        stopObservingTiles()
                        complete(viewport, tiles)
                    }
                }
            }
        }
        true
    }

    fun observeTiles(token: Int, completion: (Pair<Int, Int>?, MapTileSnapshot) -> Unit) {
        if (readyToken == token) return
        stopObservingTiles()
        readyToken = token
        if (token == 0) return
        tileCompletion = completion
        attachTileObserver()
        invalidate()
    }

    private fun attachTileObserver() {
        if (!isAttachedToWindow || tileCompletion == null || tileObserver != null) return
        tileObserver = viewTreeObserver.also { it.addOnPreDrawListener(beforeTileDraw) }
    }

    fun stopObservingTiles() {
        tileCompletion = null
        pendingTileFrame = null
        tileObserver?.takeIf { it.isAlive }?.removeOnPreDrawListener(beforeTileDraw)
        tileObserver = null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attachTileObserver()
    }

    override fun onDetachedFromWindow() {
        stopObservingTiles()
        super.onDetachedFromWindow()
    }

    override fun dispatchDraw(canvas: Canvas) {
        val frame = pendingTileFrame
        pendingTileFrame = null
        // Do not accept counts left over from an earlier frame if drawing fails.
        if (frame != null) overlayManager.tilesOverlay?.tileStates?.initialiseLoop()
        super.dispatchDraw(canvas)
        afterNextDraw?.let { callback -> afterNextDraw = null; callback() }
        if (frame == null) return
        val tiles = overlayManager.tilesOverlay
        val states = tiles?.tileStates
        if (width > 0 && height > 0 && tiles?.isEnabled == true && states != null && states.isDone &&
            tilesReady(states.total, states.upToDate)) {
            val snapshot = MapTileSnapshot.from(states)
            if (isHardwareAccelerated) {
                frame.viewport = width to height
                frame.tiles = snapshot
            } else tileCompletion?.let { complete -> stopObservingTiles(); complete(null, snapshot) }
        }
    }
}

/** The map overlay and the Compose distance label can draw in either order. */
private class RouteDrawCompletion(private val onComplete: () -> Unit) {
    private var routeDrawn = false
    private var distanceDrawn = false
    private var reported = false

    fun routeDrawn() {
        routeDrawn = true
        completeIfReady()
    }

    fun distanceDrawn() {
        distanceDrawn = true
        completeIfReady()
    }

    private fun completeIfReady() {
        if (!reported && routeDrawn && distanceDrawn) {
            reported = true
            onComplete()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(modifier: Modifier = Modifier, permission: LocationPermission = LocationPermission.DENIED,
              requestPermission: () -> Unit = {}, events: TaskEvents? = null, readyToken: Int = 0,
              fixture: Boolean = false, fixtureFailure: Boolean = false, fixtureToken: Int = 0,
              routeSource: RouteSource? = null, diagnosticRoute: RouteResult.Success? = null,
              liveDiagnostic: Boolean = false, renderTiles: Boolean = !fixture,
              timeoutMillis: Long = 25_000L, fixedViewport: Boolean = false, cacheOnly: Boolean = false) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val location = if (fixture || fixedViewport) LocationState(LocationStatus.UNAVAILABLE)
        else rememberLocationState(context, permission)
    val origin = location.usable?.coordinate
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val center = MUNTINLUPA_EVACUATION_CENTERS.firstOrNull { it.id == selectedId && !it.identityPending }
    var sheet by remember { mutableStateOf(false) }
    var visible by rememberSaveable { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var hasCentered by remember { mutableStateOf(false) }
    val source = remember(routeSource) { routeSource ?: OsrmRouteSource(UrlConnectionTransport("EVACUAID/1.0 (${context.packageName})")) }
    val routing = remember(source) { RouteController(scope, source) }
    val routeState by routing.state.collectAsState()
    val currentRoad = (routeState as? RouteState.Ready)?.takeIf {
        visible && resumed && origin != null && it.destinationId == center?.id
    }?.route
    val map = remember(context) {
        DiagnosticMapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.5)
            controller.setCenter(GeoPoint(14.380530141422021, 121.0480944576717)) // Viewport only, never a user fix.
            if (cacheOnly || !renderTiles) setUseDataConnection(false)
            if (!renderTiles) overlayManager.tilesOverlay?.isEnabled = false
        }
    }
    val userMarker = remember(map) { Marker(map).apply { setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM) } }
    var line by remember(map) { mutableStateOf<Polyline?>(null) }
    val selectCenter by rememberUpdatedState<(EvacuationCenter) -> Unit>({
        selectedId = it.id; map.controller.animateTo(it.location)
    })
    DisposableEffect(map, lifecycle) {
        if (!fixture) MUNTINLUPA_EVACUATION_CENTERS.filterNot { it.identityPending }.forEach { entry ->
            map.overlays.add(Marker(map).apply {
                position = entry.location; title = entry.name
                snippet = "Prototype record — operating status unverified. ${entry.address}"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                setOnMarkerClickListener { _, _ -> selectCenter(entry); true }
            })
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { resumed = true; routing.close(); map.onResume() }
                Lifecycle.Event.ON_PAUSE -> { resumed = false; routing.close(); map.onPause() }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (resumed) map.onResume()
        onDispose {
            routing.close(); lifecycle.removeObserver(observer)
            map.afterNextDraw = null; map.stopObservingTiles(); map.onPause(); map.onDetach()
        }
    }
    LaunchedEffect(map, readyToken) {
        if (readyToken == 0) return@LaunchedEffect
        val elapsedSinceProcessStart = if (fixedViewport) {
            android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime()
        } else 0L
        kotlinx.coroutines.delay((timeoutMillis - elapsedSinceProcessStart).coerceAtLeast(0L))
        map.stopObservingTiles()
        val states = map.overlayManager.tilesOverlay?.tileStates
        events?.recordMapTileState(readyToken, states?.let { MapTileSnapshot.from(it) })
        events?.finish(readyToken,
            if (states != null && tilesReady(states.total, states.upToDate)) "timeout_frame_commit"
            else if ((states?.upToDate ?: 0) == 0) "timeout_blank_map" else "timeout_incomplete_map",
            "map_tiles_timeout")
    }
    LaunchedEffect(origin, center?.id, visible, resumed) {
        if (!fixture) {
            val input = RouteInput(visible && resumed, origin, center?.id, center?.location?.coordinate())
            routing.update(input)
        }
    }
    LaunchedEffect(origin, location.status) {
        if (origin == null) map.overlays.remove(userMarker)
        else {
            userMarker.position = origin.geoPoint()
            userMarker.title = if (location.status == LocationStatus.APPROXIMATE) "Approximate location" else "Recent location"
            userMarker.snippet = "Accuracy ±${location.usable?.accuracyMeters?.toInt()} m"
            if (!map.overlays.contains(userMarker)) map.overlays.add(userMarker)
            if (!hasCentered) { map.controller.animateTo(origin.geoPoint()); hasCentered = true }
        }
        map.invalidate()
    }
    val routeDrawCompletion = remember(map, events, fixture, fixtureToken, fixtureFailure, liveDiagnostic, diagnosticRoute) {
        if (fixture && liveDiagnostic && fixtureToken != 0 && !fixtureFailure && diagnosticRoute != null) {
            RouteDrawCompletion { events?.afterDraw(map, fixtureToken, endpoint = "route_display_frame_commit") }
        } else null
    }

    LaunchedEffect(currentRoad, fixtureToken, fixtureFailure, diagnosticRoute, routeDrawCompletion) {
        val road = if (fixture && fixtureToken != 0 && !fixtureFailure) diagnosticRoute ?: if (!liveDiagnostic) TaskFixtures.route else null
            else currentRoad
        // Clear any callback belonging to the preceding route before suspending.
        map.afterNextDraw = null
        if (road == null) line?.let { map.overlays.remove(it) }
        else {
            val fitViewport = fixture && map.width > 0 && map.height > 0
            val geometry = prepareRouteGeometry(road.points, fitViewport)
            // withContext rejects cancelled effects before resuming on main.
            val overlay = line ?: Polyline().apply {
                outlinePaint.color = 0xFF00C853.toInt()
                outlinePaint.strokeWidth = 12f
                outlinePaint.strokeCap = Paint.Cap.ROUND
            }.also { line = it }
            overlay.setPoints(geometry.points)
            if (!map.overlays.contains(overlay)) map.overlays.add(overlay)
            geometry.bounds?.let { map.zoomToBoundingBox(it, false, 64) }
        }
        if (fixtureToken != 0 && (fixtureFailure || (!liveDiagnostic && road != null))) map.afterNextDraw = {
            events?.afterDraw(map, fixtureToken, if (fixtureFailure) "unavailable" else "ok",
                if (fixtureFailure) "map_failure_frame_commit" else "fixture_overlay_frame_commit")
        }
        if (routeDrawCompletion != null) map.afterNextDraw = {
            routeDrawCompletion.routeDrawn()
        }
        map.invalidate()
    }
    Box(modifier.fillMaxSize()) {
        AndroidView(factory = { map }, modifier = Modifier.fillMaxSize(), update = { view ->
            view.observeTiles(readyToken) { viewport, snapshot ->
                events?.recordMapTileState(readyToken, snapshot)
                if (viewport == null) {
                    events?.finish(readyToken, "unsupported_software_rendering", "draw_callback")
                } else {
                    events?.finishCommittedMap(readyToken, viewport)
                }
            }
        })
        if (fixture) {
            Text(if (fixtureFailure) "Walking route unavailable — no route displayed" else if (liveDiagnostic)
                diagnosticRoute?.let { "Route Display · " + distanceLabel(null, it.points.last(), it.distanceMeters) +
                    " · Fixed test origin; safety unverified" } ?: "Fixed test location ready — tap Route Display"
                else if (renderTiles) "Evacuation Map Display · OpenStreetMap contributors"
                else "Synthetic drawing fixture — not a road route",
                modifier = Modifier.align(Alignment.TopCenter).padding(12.dp).then(
                    if (routeDrawCompletion == null) Modifier else Modifier.drawWithContent {
                        drawContent()
                        routeDrawCompletion.distanceDrawn()
                    }
                ))
        } else {
            Column(Modifier.align(Alignment.TopEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { sheet = true }) { Text("Evacuation centers") }
                Button(onClick = {
                    if (permission == LocationPermission.DENIED) requestPermission()
                    else origin?.let { map.controller.animateTo(it.geoPoint()) }
                }) { Text(if (permission == LocationPermission.DENIED) "Allow location" else "My location") }
                Button(onClick = { visible = !visible }, enabled = center != null) {
                    Text(if (visible) "Hide route" else "Show route")
                }
                if (visible && origin != null && center != null) TextButton(onClick = {
                    routing.update(RouteInput(true, origin, center.id, center.location.coordinate()))
                }) { Text("Refresh route") }
            }
            Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(when (location.status) {
                        LocationStatus.DENIED -> "Location permission required for distances and routing"
                        LocationStatus.PROVIDER_DISABLED -> "Location provider unavailable — enable location in device settings"
                        LocationStatus.STALE -> "Last location is stale — waiting for a recent fix"
                        LocationStatus.UNAVAILABLE -> "Waiting for a usable location"
                        LocationStatus.APPROXIMATE -> "Approximate location (±${location.usable?.accuracyMeters?.toInt()} m)"
                        LocationStatus.PRECISE -> "Recent location (±${location.usable?.accuracyMeters?.toInt()} m)"
                    })
                    Text(center?.name ?: "Choose a prototype center")
                    center?.let { Text(distanceLabel(origin, it.location.coordinate(),
                        currentRoad?.distanceMeters)) }
                    Text(when (routeState) {
                        RouteState.Hidden -> "Route hidden"
                        RouteState.NeedsLocation -> "Route needs a recent location and a selected center"
                        RouteState.Loading -> "Requesting walking route…"
                        RouteState.Unavailable -> "Walking route unavailable. Check connectivity or try again."
                        is RouteState.Ready -> "Walking route received; road safety and access are not verified."
                    })
                    Text("Prototype center data. Opening status is unverified.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (sheet) ModalBottomSheet(onDismissRequest = { sheet = false }) {
            val centers = remember(origin) {
                if (origin == null) MUNTINLUPA_EVACUATION_CENTERS
                else MUNTINLUPA_EVACUATION_CENTERS.sortedBy { origin.distanceTo(it.location.coordinate()) }
            }
            Text(if (origin == null) "Original list order — location unavailable" else "Sorted by straight-line distance",
                Modifier.padding(16.dp))
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                centers.forEach { entry ->
                    Column(Modifier.fillMaxWidth().clickable(enabled = !entry.identityPending) {
                        selectCenter(entry); sheet = false
                    }.padding(16.dp)) {
                        Text((if (entry.id == selectedId) "Selected: " else "") + entry.name)
                        Text(entry.address)
                        Text(if (entry.identityPending) "Conflicting identity — verification pending; routing disabled"
                            else distanceLabel(origin, entry.location.coordinate()))
                    }
                }
            }
        }
    }
}

