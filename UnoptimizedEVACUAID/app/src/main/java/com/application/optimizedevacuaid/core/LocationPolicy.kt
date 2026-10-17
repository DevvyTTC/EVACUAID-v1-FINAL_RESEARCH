package com.application.optimizedevacuaid.core

import kotlin.math.*

data class Coordinate(val latitude: Double, val longitude: Double) {
    val valid: Boolean get() = latitude.isFinite() && longitude.isFinite() &&
        latitude in -90.0..90.0 && longitude in -180.0..180.0

    fun distanceTo(other: Coordinate): Double {
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(other.latitude)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(other.longitude - longitude)
        val a = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 6_371_000.0 * 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}

enum class LocationPermission {
    DENIED, APPROXIMATE, PRECISE;
    companion object {
        fun from(fine: Boolean, coarse: Boolean) = when {
            fine -> PRECISE
            coarse -> APPROXIMATE
            else -> DENIED
        }
    }
}

data class LocationFix(val coordinate: Coordinate, val accuracyMeters: Float, val elapsedNanos: Long)
enum class LocationStatus { DENIED, PROVIDER_DISABLED, UNAVAILABLE, STALE, APPROXIMATE, PRECISE }
data class LocationState(val status: LocationStatus, val fix: LocationFix? = null) {
    val usable: LocationFix? get() = fix.takeIf {
        status == LocationStatus.PRECISE || status == LocationStatus.APPROXIMATE
    }
}

data class LocationPolicy(val maxAgeMillis: Long = 30_000, val maxAccuracyMeters: Float = 5_000f) {
    fun ageMillis(fix: LocationFix, nowNanos: Long): Long =
        if (fix.elapsedNanos <= 0 || fix.elapsedNanos > nowNanos) Long.MAX_VALUE
        else (nowNanos - fix.elapsedNanos) / 1_000_000

    fun evaluate(permission: LocationPermission, providerEnabled: Boolean,
                 fixes: List<LocationFix>, nowNanos: Long): LocationState {
        if (permission == LocationPermission.DENIED) return LocationState(LocationStatus.DENIED)
        if (!providerEnabled) return LocationState(LocationStatus.PROVIDER_DISABLED)
        val valid = fixes.filter { it.coordinate.valid && it.accuracyMeters.isFinite() &&
            it.accuracyMeters > 0 && it.accuracyMeters <= maxAccuracyMeters &&
            it.elapsedNanos > 0 && it.elapsedNanos <= nowNanos }
        // Freshness first: old precision must not displace a usable recent position.
        val recent = valid.filter { ageMillis(it, nowNanos) <= maxAgeMillis }
        val best = recent.minWithOrNull(compareBy<LocationFix> { it.accuracyMeters }
            .thenByDescending { it.elapsedNanos })
        if (best == null) return LocationState(
            if (valid.isEmpty()) LocationStatus.UNAVAILABLE else LocationStatus.STALE,
            valid.maxByOrNull { it.elapsedNanos })
        return LocationState(if (permission == LocationPermission.PRECISE && best.accuracyMeters <= 100f)
            LocationStatus.PRECISE else LocationStatus.APPROXIMATE, best)
    }
}

/** Exactly one registration is owned by this screen, even across repeated resume events. */
class TrackingSession(private val register: () -> Unit, private val unregister: () -> Unit) {
    var active = false
        private set
    fun update(resumed: Boolean, permission: LocationPermission) {
        val needed = resumed && permission != LocationPermission.DENIED
        if (needed == active) return
        if (needed) { register(); active = true } else close()
    }
    fun close() {
        if (active) { active = false; unregister() }
    }
}
