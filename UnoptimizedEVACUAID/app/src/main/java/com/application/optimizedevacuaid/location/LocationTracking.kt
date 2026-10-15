package com.application.optimizedevacuaid.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.*
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.application.optimizedevacuaid.core.*
import kotlinx.coroutines.delay

fun readLocationPermission(context: Context) = LocationPermission.from(
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED,
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)

private fun Location.toFix() = LocationFix(Coordinate(latitude, longitude),
    if (hasAccuracy()) accuracy else Float.NaN, elapsedRealtimeNanos)

@SuppressLint("MissingPermission") // Permission is checked at registration; races are caught below.
@Composable
fun rememberLocationState(context: Context, permission: LocationPermission,
                          policy: LocationPolicy = LocationPolicy()): LocationState {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var state by remember { mutableStateOf(LocationState(LocationStatus.UNAVAILABLE)) }
    var refresh by remember { mutableStateOf<() -> Unit>({}) }
    DisposableEffect(context, permission, lifecycle, policy) {
        val manager = context.getSystemService(LocationManager::class.java)
        val fixes = mutableMapOf<String, LocationFix>()
        var selectedProvider: String? = null
        var registered = false
        fun publish() {
            state = policy.evaluate(permission, selectedProvider != null,
                fixes.values.toList(), SystemClock.elapsedRealtimeNanos())
        }
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                fixes[location.provider ?: "unknown"] = location.toFix()
                publish()
            }
            override fun onProviderDisabled(provider: String) { selectedProvider = null; publish() }
            override fun onProviderEnabled(provider: String) { publish() }
        }
        fun stop() {
            if (registered) {
                registered = false
                try { manager?.removeUpdates(listener) } catch (_: SecurityException) { }
            }
        }
        fun start() {
            stop()
            selectedProvider = null
            fixes.clear()
            if (permission != LocationPermission.DENIED && manager != null) {
                try {
                    val allowed = if (permission == LocationPermission.PRECISE)
                        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                    else listOf(LocationManager.NETWORK_PROVIDER)
                    val enabled = allowed.filter { manager.isProviderEnabled(it) }
                    selectedProvider = enabled.firstOrNull()
                    enabled.forEach { provider -> manager.getLastKnownLocation(provider)?.let { fixes[provider] = it.toFix() } }
                    selectedProvider?.let {
                        manager.requestLocationUpdates(it, 1_000L, 1f, listener, Looper.getMainLooper())
                        registered = true
                    }
                } catch (_: SecurityException) {
                    stop(); fixes.clear(); selectedProvider = null
                    state = LocationState(LocationStatus.DENIED)
                    return
                } catch (_: IllegalArgumentException) { stop(); selectedProvider = null }
            }
            publish()
        }
        val session = TrackingSession(::start, ::stop)
        fun sync() = session.update(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED), permission)
        val observer = LifecycleEventObserver { _, event ->
            sync()
            if (event == Lifecycle.Event.ON_PAUSE) {
                fixes.clear(); state = LocationState(LocationStatus.UNAVAILABLE)
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (session.active) start()
            }
        }
        ContextCompat.registerReceiver(context, receiver,
            IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        lifecycle.addObserver(observer)
        refresh = { if (session.active) publish() }
        sync()
        if (permission == LocationPermission.DENIED) state = LocationState(LocationStatus.DENIED)
        onDispose {
            refresh = {}; session.close(); stop()
            lifecycle.removeObserver(observer)
            context.unregisterReceiver(receiver)
        }
    }
    LaunchedEffect(lifecycle) {
        while (true) { delay(1_000); refresh() } // Expire positions even when the provider goes silent.
    }
    return state
}
