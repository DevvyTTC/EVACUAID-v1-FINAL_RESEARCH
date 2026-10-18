package com.application.optimizedevacuaid.ui.screens

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.application.optimizedevacuaid.benchmark.TaskEvents
import com.application.optimizedevacuaid.R
import com.application.optimizedevacuaid.core.*
import com.application.optimizedevacuaid.data.*
import com.application.optimizedevacuaid.location.rememberLocationState
import kotlinx.coroutines.delay
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.util.Locale

fun Coordinate.geoPoint() = GeoPoint(latitude, longitude)
fun GeoPoint.coordinate() = Coordinate(latitude, longitude)
fun distanceLabel(origin: Coordinate?, end: Coordinate, road: Double? = null): String {
    if (road != null) return String.format(Locale.US, "Road distance: %.2f km (last route)", road / 1000)
    if (origin == null) return "Distance unavailable — no current location"
    return String.format(Locale.US, "Straight-line distance: %.2f km", origin.distanceTo(end) / 1000)
}

/** A draw callback is NOT proof that tiles arrived or that pixels reached the display. */
class DiagnosticMapView(context: Context) : MapView(context) {
    var afterNextDraw: (() -> Unit)? = null
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        afterNextDraw?.let { callback -> afterNextDraw = null; callback() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(modifier: Modifier = Modifier, permission: LocationPermission = LocationPermission.DENIED,
              requestPermission: () -> Unit = {}, events: TaskEvents? = null, readyToken: Int = 0,
              fixture: Boolean = false, fixtureFailure: Boolean = false, fixtureToken: Int = 0,
              routeSource: RouteSource? = null, diagnosticRoute: RouteResult.Success? = null,
              liveDiagnostic: Boolean = false, requestedCenterId: String? = null,
              onCenterRequestConsumed: () -> Unit = {}, onBackToFacilities: (() -> Unit)? = null) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val location = if (fixture) LocationState(LocationStatus.UNAVAILABLE)
        else rememberLocationState(context, permission)
    val origin = location.usable?.coordinate
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val center = prototypeCenterForMap(selectedId)
    var sheet by remember { mutableStateOf(false) }
    var visible by rememberSaveable { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var hasCentered by remember { mutableStateOf(false) }
    val source = remember(routeSource) { routeSource ?: OsrmRouteSource(UrlConnectionTransport("EVACUAID/1.0 (${context.packageName})")) }
    val routing = remember(source) { RouteController(scope, source, SystemClock::elapsedRealtime) }
    val routeState by routing.state.collectAsState()
    val currentRoad = (routeState as? RouteState.Ready)?.takeIf {
        visible && resumed && origin != null && it.destinationId == center?.id
    }?.route
    val map = remember(context) {
        DiagnosticMapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.5)
            controller.setCenter(GeoPoint(14.3900, 121.0430)) // Viewport only, never a user fix.
            if (fixture) { setUseDataConnection(false); overlayManager.tilesOverlay?.isEnabled = false }
        }
    }
    val userMarker = remember(map) { Marker(map).apply { setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM) } }
    val line = remember(map) { Polyline().apply {
        outlinePaint.color = 0xFF00C853.toInt(); outlinePaint.strokeWidth = 12f
        outlinePaint.strokeCap = Paint.Cap.ROUND
    } }
    val selectCenter by rememberUpdatedState<(EvacuationCenter) -> Unit>({
        selectedId = it.id; map.controller.animateTo(it.location)
    })
    LaunchedEffect(requestedCenterId) {
        if (requestedCenterId != null) {
            if (!fixture) prototypeCenterForMap(requestedCenterId)?.let {
                visible = false // Selecting a facility does not automatically contact the routing service.
                selectCenter(it)
            }
            onCenterRequestConsumed()
        }
    }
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
            map.afterNextDraw = null; map.onPause(); map.onDetach()
        }
    }
    LaunchedEffect(map, readyToken) {
        map.afterNextDraw = { events?.afterDraw(map, readyToken, endpoint = "map_ui_frame_commit") }
        map.invalidate()
    }
    LaunchedEffect(origin, center?.id, visible, resumed) {
        if (!fixture) {
            val input = RouteInput(visible && resumed, origin, center?.id, center?.location?.coordinate())
            routing.update(input)
            while (input.enabled) { delay(1_000); routing.update(input) }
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
    LaunchedEffect(currentRoad, fixtureToken, fixtureFailure, diagnosticRoute) {
        val road = if (fixture && fixtureToken != 0 && !fixtureFailure) diagnosticRoute
            else currentRoad
        if (road == null) map.overlays.remove(line)
        else {
            line.setPoints(road.points.map { it.geoPoint() })
            if (!map.overlays.contains(line)) map.overlays.add(line)
        }
        if (fixtureToken != 0) map.afterNextDraw = {
            events?.afterDraw(map, fixtureToken, if (fixtureFailure) "unavailable" else "ok",
                if (fixtureFailure) "map_failure_frame_commit" else if (liveDiagnostic) "live_overlay_frame_commit" else "fixture_overlay_frame_commit")
        }
        map.invalidate()
    }
    Box(modifier.fillMaxSize()) {
        AndroidView(factory = { map }, modifier = Modifier.fillMaxSize())
        if (fixture) {
            Text(if (fixtureFailure) "Route unavailable — diagnostic fixture" else if (liveDiagnostic)
                "Live routing diagnostic — road access and safety unverified" else "Synthetic drawing fixture — not a road route",
                modifier = Modifier.align(Alignment.TopCenter).padding(12.dp))
        } else {
            onBackToFacilities?.let { back ->
                TextButton(onClick = back, modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) {
                    Text(stringResource(R.string.back_to_facilities))
                }
            }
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
                    routing.update(RouteInput(true, origin, center.id, center.location.coordinate()), refresh = true)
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
                    Text(center?.name ?: "Choose a prototype center", Modifier.testTag("selected_center"))
                    center?.let { Text(distanceLabel(origin, it.location.coordinate(),
                        currentRoad?.distanceMeters)) }
                    Text(when (routeState) {
                        RouteState.Hidden -> "Route hidden"
                        RouteState.NeedsLocation -> "Route needs a recent location and a selected center"
                        RouteState.Loading -> "Requesting road route…"
                        RouteState.Unavailable -> "Road route unavailable. Check connectivity or try again."
                        is RouteState.Ready -> "Road route received; road safety and access are not verified."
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
            LazyColumn(Modifier.fillMaxWidth()) {
                items(centers, key = { it.id }) { entry ->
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
