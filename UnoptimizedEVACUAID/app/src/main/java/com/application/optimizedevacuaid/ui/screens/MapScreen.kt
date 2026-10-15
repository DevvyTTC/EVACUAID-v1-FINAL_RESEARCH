package com.application.optimizedevacuaid.ui.screens

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Paint
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.application.optimizedevacuaid.ui.theme.UnoptimizedEVACUAIDTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

data class EvacuationCenter(
    val id: String,
    val name: String,
    val location: GeoPoint,
    val address: String = ""
)

// Extensible list of Evacuation Centers in Muntinlupa City
val MUNTINLUPA_EVACUATION_CENTERS = listOf(
    EvacuationCenter(
        id = "1",
        // 14.383257000150186, 121.05268195864382
        name = "Muntinlupa Sports Complex",
        location = GeoPoint(14.383257000150186, 121.05268195864382),
        address = "Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "2",
        // 14.383994869923994, 121.05227694510569
        name = "Muntinlupa Science High School Gym",
        location = GeoPoint(14.383994869923994, 121.05227694510569),
        address = "999 Buendia St, Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "3",
        // 14.390597617191357, 121.05019099270976
        name = "Poblacion Barangay Hall Center",
        location = GeoPoint(14.390597617191357, 121.05019099270976),
        address = "Poblacion, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "4",
        // 14.420905012611978, 121.04916177408185
        name = "Alabang Elementary School Gym",
        location = GeoPoint(14.420905012611978, 121.04916177408185),
        address = "Alabang, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "5",
        // 14.3800400856, 121.0513122004
        name = "Tunasan Pavilion",
        location = GeoPoint(14.3800400856, 121.0513122004),
        address = "93J2+2G7, Arandia St, Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "6",
        // 14.3811606315, 121.0516687629
        name = "Alabang Elementary School Gym",
        location = GeoPoint(14.3811606315, 121.0516687629),
        address = "207 Buendia St, Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "7",
        // 14.3802890564, 121.0518961388
        name = "Tunasan Covered Court",
        location = GeoPoint(14.3802890564, 121.0518961388),
        address = "199 Buendia St, Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "8",
        name = "JRF Covered Court Victoria Homes",
        location = GeoPoint(14.3625060496, 121.0142122776),
        address = "9267+XJM, Don P. Reyes Ave., Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "9",
        // 14.360106616, 121.0113217029
        name = "Victoria Homes Elementary School",
        location = GeoPoint(14.360106616, 121.0113217029),
        address = "Don P. Reyes Ave., Victoria Homes Subd., Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "10",
        // 14.3874719485, 121.0485729066
        name = "Laguerta Covered Court",
        location = GeoPoint(14.3874719485, 121.0485729066),
        address = "92PX+W69, Laguerta Centennial Avenue, Tunasan, Muntinlupa City"
    ),
)

suspend fun fetchOsrmRoadRoute(
    start: GeoPoint,
    end: GeoPoint
): Pair<List<GeoPoint>, Double?> = withContext(Dispatchers.IO) {
    val endpoints = listOf(
        "https://router.project-osrm.org/route/v1/driving/",
        "https://routing.openstreetmap.de/routed-car/route/v1/driving/"
    )

    for (baseUrl in endpoints) {
        try {
            val urlString = "$baseUrl${start.longitude},${start.latitude};${end.longitude},${end.latitude}?overview=full&geometries=geojson"
            val url = URL(urlString)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "EVACUAID/1.0 (com.application.optimizedevacuaid; Android DRR App)")
            connection.setRequestProperty("Accept", "application/json")
            connection.connectTimeout = 8000
            connection.readTimeout = 8000

            if (connection.responseCode == 200) {
                val jsonText = connection.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(jsonText)
                val routes = root.optJSONArray("routes")
                if (routes != null && routes.length() > 0) {
                    val route0 = routes.getJSONObject(0)
                    val distanceMeters = route0.optDouble("distance", -1.0)
                    val geometry = route0.optJSONObject("geometry")
                    val coordinates = geometry?.optJSONArray("coordinates")
                    if (coordinates != null && coordinates.length() > 0) {
                        val points = mutableListOf<GeoPoint>()
                        for (i in 0 until coordinates.length()) {
                            val coord = coordinates.getJSONArray(i)
                            val lng = coord.getDouble(0)
                            val lat = coord.getDouble(1)
                            points.add(GeoPoint(lat, lng))
                        }
                        val validDist = if (distanceMeters > 0) distanceMeters else null
                        return@withContext Pair(points, validDist)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // direct line if OSRM is unreachable or offline
    return@withContext Pair(listOf(start, end), null)
}

fun calculateDistanceFormatted(from: GeoPoint?, to: GeoPoint, roadMeters: Double? = null): String {
    if (roadMeters != null && roadMeters > 0) {
        return if (roadMeters >= 1000) {
            val km = (roadMeters / 100.0).roundToInt() / 10.0
            "$km km away"
        } else {
            "${roadMeters.roundToInt()} m away"
        }
    }
    if (from == null) return "Waiting for GPS..."
    val meters = from.distanceToAsDouble(to)
    return if (meters >= 1000) {
        val km = (meters / 100.0).roundToInt() / 10.0
        "$km km away"
    } else {
        "${meters.roundToInt()} m away"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    // Default map center
    val defaultMapCenter = remember { GeoPoint(14.3900, 121.0430) }
    
    // User location & road routing states
    var userLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var selectedCenter by remember { mutableStateOf<EvacuationCenter?>(MUNTINLUPA_EVACUATION_CENTERS.first()) }
    var showCenterListSheet by remember { mutableStateOf(false) }
    var isRouteVisible by remember { mutableStateOf(false) }

    var routePoints by remember { mutableStateOf<List<GeoPoint>>(emptyList()) }
    var roadDistanceMeters by remember { mutableStateOf<Double?>(null) }
    var hasCenteredOnUser by remember { mutableStateOf(false) }

    // MapView instance - defaults to regional map center until user GPS fix arrives
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.5)
            controller.setCenter(defaultMapCenter)
        }
    }

    // Native OSMDroid MyLocationOverlay
    val myLocationOverlay = remember {
        MyLocationNewOverlay(GpsMyLocationProvider(context), mapView).apply {
            enableMyLocation()
            runOnFirstFix {
                val fix = myLocation
                if (fix != null) {
                    Handler(Looper.getMainLooper()).post {
                        userLocation = fix
                        if (!hasCenteredOnUser) {
                            mapView.controller.animateTo(fix)
                            mapView.controller.setZoom(16.5)
                            hasCenteredOnUser = true
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        myLocationOverlay.enableMyLocation()
        onDispose {
            myLocationOverlay.disableMyLocation()
            mapView.onPause()
            mapView.onDetach()
        }
    }

    // Register active LocationListener
    DisposableEffect(context) {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val locationListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (location.latitude != 0.0 || location.longitude != 0.0) {
                    val loc = GeoPoint(location.latitude, location.longitude)
                    userLocation = loc
                    if (!hasCenteredOnUser) {
                        mapView.controller.animateTo(loc)
                        mapView.controller.setZoom(16.5)
                        hasCenteredOnUser = true
                    }
                }
            }
        }

        val hasFine = context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (locationManager != null && (hasFine || hasCoarse)) {
            // Check immediate last known position
            val providers = locationManager.getProviders(true)
            var bestLoc: Location? = null
            for (provider in providers) {
                val l = locationManager.getLastKnownLocation(provider) ?: continue
                if (bestLoc == null || l.accuracy < bestLoc.accuracy) {
                    bestLoc = l
                }
            }
            if (bestLoc != null && (bestLoc.latitude != 0.0 || bestLoc.longitude != 0.0)) {
                val loc = GeoPoint(bestLoc.latitude, bestLoc.longitude)
                userLocation = loc
                if (!hasCenteredOnUser) {
                    mapView.controller.setCenter(loc)
                    mapView.controller.setZoom(16.5)
                    hasCenteredOnUser = true
                }
            }

            // Request continuous location updates
            try {
                if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        1000L,
                        1f,
                        locationListener,
                        Looper.getMainLooper()
                    )
                }
                if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        1000L,
                        1f,
                        locationListener,
                        Looper.getMainLooper()
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        onDispose {
            try {
                locationManager?.removeUpdates(locationListener)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    LaunchedEffect(userLocation, selectedCenter) {
        val start = userLocation
        val end = selectedCenter?.location
        if (start != null && end != null) {
            val (points, dist) = fetchOsrmRoadRoute(start, end)
            routePoints = points
            roadDistanceMeters = dist
        } else {
            routePoints = emptyList()
            roadDistanceMeters = null
        }
    }

    // Action handler
    val locateUserAction: () -> Unit = {
        val hasFine = context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            Toast.makeText(context, "Location permission not granted. Please enable in Settings.", Toast.LENGTH_SHORT).show()
        } else {
            val overlayFix = myLocationOverlay.myLocation
            if (overlayFix != null) {
                userLocation = overlayFix
                mapView.controller.animateTo(overlayFix)
                mapView.controller.setZoom(17.0)
                Toast.makeText(context, "Centered on current GPS location", Toast.LENGTH_SHORT).show()
            } else {
                val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                val providers = locationManager?.getProviders(true) ?: emptyList()
                var bestLoc: Location? = null
                for (provider in providers) {
                    val l = locationManager?.getLastKnownLocation(provider) ?: continue
                    if (bestLoc == null || l.accuracy < bestLoc.accuracy) {
                        bestLoc = l
                    }
                }

                if (bestLoc != null && (bestLoc.latitude != 0.0 || bestLoc.longitude != 0.0)) {
                    val loc = GeoPoint(bestLoc.latitude, bestLoc.longitude)
                    userLocation = loc
                    mapView.controller.animateTo(loc)
                    mapView.controller.setZoom(17.0)
                    Toast.makeText(context, "Centered on current location", Toast.LENGTH_SHORT).show()
                } else if (userLocation != null) {
                    mapView.controller.animateTo(userLocation)
                    mapView.controller.setZoom(17.0)
                    Toast.makeText(context, "Centered on location", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Waiting for GPS signal... Ensure GPS is enabled.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Sync Map Overlay
    LaunchedEffect(userLocation, selectedCenter, routePoints, isRouteVisible) {
        mapView.overlays.clear()

        //My Location Overlay
        mapView.overlays.add(myLocationOverlay)

        //Custom User Location Pin Marker (when real GPS fix acquired)

        /*
        CHANGE MARKER
        */
        userLocation?.let { location ->
            val userMarker = Marker(mapView).apply {
                position = location
                title = "Your Location"
                snippet = "Current GPS Position"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            mapView.overlays.add(userMarker)
        }

        //Evacuation Center Markers

        /*
      CHANGE MARKER
      */
        MUNTINLUPA_EVACUATION_CENTERS.forEach { center ->
            val centerMarker = Marker(mapView).apply {
                position = center.location
                title = center.name
                snippet = center.address
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                setOnMarkerClickListener { _, _ ->
                    selectedCenter = center
                    mapView.controller.animateTo(center.location)
                    true
                }
            }
            mapView.overlays.add(centerMarker)
        }

        // Road Navigation Route Polyline
        if (isRouteVisible && routePoints.isNotEmpty()) {
            val polyline = Polyline().apply {
                setPoints(routePoints)
                outlinePaint.color = 0xFF00E676.toInt()
                outlinePaint.strokeWidth = 14f
                outlinePaint.strokeCap = Paint.Cap.ROUND
            }
            mapView.overlays.add(polyline)
        }

        mapView.invalidate()
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { /* Overlays updated in LaunchedEffect */ }
        )

        // Floating Control Buttons (Top-Right / Right side)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Evacuation Centers List FAB
            ExtendedFloatingActionButton(
                onClick = { showCenterListSheet = true },
                containerColor = Color(0xFF00E676),
                contentColor = Color.Black,
                icon = { Icon(Icons.Default.Place, contentDescription = "Centers") },
                text = { Text("Evacuation Centers", fontWeight = FontWeight.Bold) }
            )

            // Recenter GPS Button
            FloatingActionButton(
                onClick = locateUserAction,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Icon(Icons.Default.LocationOn, contentDescription = "My Location")
            }

            // Route Overlay Toggle Button
            FloatingActionButton(
                onClick = { isRouteVisible = !isRouteVisible },
                containerColor = if (isRouteVisible) Color(0xFF00E676) else MaterialTheme.colorScheme.surface,
                contentColor = if (isRouteVisible) Color.Black else MaterialTheme.colorScheme.onSurface
            ) {
                Icon(Icons.Default.Send, contentDescription = "Toggle Route")
            }
        }

        // Info Card
        selectedCenter?.let { center ->
            val distanceStr = calculateDistanceFormatted(userLocation, center.location, roadDistanceMeters)
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF00E676).copy(alpha = 0.2f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = null,
                                    tint = Color(0xFF00C853),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = center.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Distance: $distanceStr",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            mapView.controller.animateTo(center.location)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "Center Map",
                            tint = Color(0xFF00C853)
                        )
                    }
                }
            }
        }

        // Modal Bottom Sheet for Evacuation Centers List
        if (showCenterListSheet) {
            ModalBottomSheet(
                onDismissRequest = { showCenterListSheet = false },
                sheetState = rememberModalBottomSheetState()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Evacuation Centers",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    Text(
                        text = "Select a location to view details and route",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    val refLocation = userLocation ?: defaultMapCenter
                    val sortedCenters = remember(userLocation, defaultMapCenter) {
                        MUNTINLUPA_EVACUATION_CENTERS.sortedBy { center ->
                            refLocation.distanceToAsDouble(center.location)
                        }
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp)
                    ) {
                        items(sortedCenters) { center ->
                            val dist = calculateDistanceFormatted(
                                userLocation ?: defaultMapCenter,
                                center.location
                            )
                            val isSelected = selectedCenter?.id == center.id

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) Color(0xFF00E676).copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedCenter = center
                                        mapView.controller.animateTo(center.location)
                                        showCenterListSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Place,
                                            contentDescription = null,
                                            tint = if (isSelected) Color(0xFF00C853) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = center.name,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (center.address.isNotEmpty()) {
                                                Text(
                                                    text = center.address,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color(0xFF00E676).copy(alpha = 0.2f),
                                        modifier = Modifier.padding(start = 8.dp)
                                    ) {
                                        Text(
                                            text = dist,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF007E33),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
