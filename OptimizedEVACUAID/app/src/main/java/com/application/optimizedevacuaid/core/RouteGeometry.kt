package com.application.optimizedevacuaid.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint

/** Worker-owned preparation. Callers publish the returned data to the map on main. */
data class RouteGeometry(val points: List<GeoPoint>, val bounds: BoundingBox?)

suspend fun prepareRouteGeometry(
    coordinates: List<Coordinate>,
    includeBounds: Boolean,
    dispatcher: CoroutineDispatcher = Dispatchers.Default
): RouteGeometry = withContext(dispatcher) {
    val points = coordinates.map { coordinate ->
        currentCoroutineContext().ensureActive()
        GeoPoint(coordinate.latitude, coordinate.longitude)
    }
    val bounds = if (includeBounds) BoundingBox.fromGeoPoints(points) else null
    currentCoroutineContext().ensureActive()
    RouteGeometry(points, bounds)
}
