package com.application.optimizedevacuaid.core

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.IOException
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

sealed interface RouteResult {
    data class Success(val points: List<Coordinate>, val distanceMeters: Double) : RouteResult
    data object Unavailable : RouteResult
}

data class HttpResponse(val status: Int, val body: String)
fun interface RouteTransport { suspend fun get(url: String): HttpResponse }
fun interface RouteSource { suspend fun fetch(start: Coordinate, end: Coordinate): RouteResult }

class UrlConnectionTransport(private val userAgent: String) : RouteTransport {
    override suspend fun get(url: String): HttpResponse = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        // Cancellation closes the socket; timeouts also bound an unresponsive provider.
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { connection.disconnect() }
            try {
                if (!continuation.isActive) return@suspendCancellableCoroutine
                connection.requestMethod = "GET"
                connection.connectTimeout = 8_000
                connection.readTimeout = 8_000
                connection.setRequestProperty("User-Agent", userAgent)
                connection.setRequestProperty("Accept", "application/json")
                if (!continuation.isActive) return@suspendCancellableCoroutine
                val status = connection.responseCode
                val body = if (status == 200) connection.inputStream.use { input ->
                    val bytes = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (bytes.size() + count > 2_000_000) throw IOException("Route response too large")
                        bytes.write(buffer, 0, count)
                    }
                    bytes.toString("UTF-8")
                } else ""
                if (continuation.isActive) continuation.resume(HttpResponse(status, body))
            } catch (e: Exception) {
                if (continuation.isActive) continuation.resumeWith(Result.failure(e))
            } finally { connection.disconnect() }
        }
    }
}

class OsrmRouteSource(private val transport: RouteTransport,
                      private val endpoints: List<String> = listOf(
                          "https://router.project-osrm.org/route/v1/driving/",
                          "https://routing.openstreetmap.de/routed-car/route/v1/driving/"
                      )) : RouteSource {
    override suspend fun fetch(start: Coordinate, end: Coordinate): RouteResult = withContext(Dispatchers.IO) {
        if (!start.valid || !end.valid) return@withContext RouteResult.Unavailable
        for (base in endpoints) {
            currentCoroutineContext().ensureActive()
            try {
                val response = transport.get("$base${start.longitude},${start.latitude};" +
                    "${end.longitude},${end.latitude}?overview=full&geometries=geojson")
                currentCoroutineContext().ensureActive()
                if (response.status == 200) {
                    val result = parseOsrm(response.body)
                    if (result is RouteResult.Success) return@withContext result
                }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: IOException) {
                // Try the next configured provider, without fabricating geometry.
            } catch (_: IllegalArgumentException) { }
            catch (_: SecurityException) { }
        }
        RouteResult.Unavailable
    }
}

fun parseOsrm(body: String): RouteResult = try {
    val root = JSONObject(body)
    require(root.optString("code") == "Ok")
    val route = root.getJSONArray("routes").getJSONObject(0)
    val rawDistance = route.get("distance")
    require(rawDistance is Number)
    val distance = rawDistance.toDouble()
    require(distance.isFinite() && distance > 0)
    val geometry = route.getJSONObject("geometry")
    require(geometry.getString("type") == "LineString")
    val coordinates = geometry.getJSONArray("coordinates")
    require(coordinates.length() in 2..50_000)
    val points = List(coordinates.length()) { index ->
        val pair = coordinates.getJSONArray(index)
        require(pair.length() >= 2)
        val longitude = pair.get(0)
        val latitude = pair.get(1)
        require(latitude is Number && longitude is Number)
        Coordinate(latitude.toDouble(), longitude.toDouble()).also { require(it.valid) }
    }
    require(points.any { it != points.first() })
    RouteResult.Success(points, distance)
} catch (_: Exception) { RouteResult.Unavailable }

data class RouteInput(val visible: Boolean, val origin: Coordinate?,
                      val destinationId: String?, val destination: Coordinate?) {
    val enabled get() = visible && origin?.valid == true && destination?.valid == true && destinationId != null
}

data class RoutingPolicy(val movementMeters: Double = 30.0, val maxAgeMillis: Long = 60_000,
                         val retryMillis: Long = 15_000) {
    fun reusable(previous: RouteInput, next: RouteInput, ageMillis: Long, succeeded: Boolean): Boolean =
        previous.destinationId == next.destinationId && previous.destination == next.destination &&
            previous.origin != null && next.origin != null &&
            previous.origin.distanceTo(next.origin) < movementMeters &&
            ageMillis in 0 until (if (succeeded) maxAgeMillis else retryMillis)
}

sealed interface RouteState {
    data object Hidden : RouteState
    data object NeedsLocation : RouteState
    data object Loading : RouteState
    data class Ready(val route: RouteResult.Success, val destinationId: String) : RouteState
    data object Unavailable : RouteState
}

/** Main-thread owner. A generation check also rejects transports that ignore cancellation. */
class RouteController(private val scope: CoroutineScope, private val source: RouteSource,
                      private val nowMillis: () -> Long, private val policy: RoutingPolicy = RoutingPolicy()) {
    private val mutableState = MutableStateFlow<RouteState>(RouteState.Hidden)
    val state: StateFlow<RouteState> = mutableState
    private var generation = 0L
    private var job: Job? = null
    private var previous: RouteInput? = null
    private var requestedAt = 0L
    var requestCount = 0
        private set

    fun update(input: RouteInput, refresh: Boolean = false) {
        val now = nowMillis()
        if (!input.enabled) {
            generation++; job?.cancel(); job = null; previous = null
            mutableState.value = if (input.visible) RouteState.NeedsLocation else RouteState.Hidden
            return
        }
        val old = previous
        val success = mutableState.value is RouteState.Ready || mutableState.value == RouteState.Loading
        if (!refresh && old != null && policy.reusable(old, input, now - requestedAt, success)) return
        generation++
        val ticket = generation
        job?.cancel()
        previous = input; requestedAt = now; requestCount++
        mutableState.value = RouteState.Loading // Old geometry is removed immediately.
        job = scope.launch {
            val result = source.fetch(requireNotNull(input.origin), requireNotNull(input.destination))
            ensureActive()
            if (ticket == generation) mutableState.value = when (result) {
                is RouteResult.Success -> RouteState.Ready(result, requireNotNull(input.destinationId))
                RouteResult.Unavailable -> RouteState.Unavailable
            }
        }
    }
    fun close() { generation++; job?.cancel(); previous = null; mutableState.value = RouteState.Hidden }
}
