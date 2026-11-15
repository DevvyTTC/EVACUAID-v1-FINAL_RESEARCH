package com.application.optimizedevacuaid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.application.optimizedevacuaid.benchmark.*
import com.application.optimizedevacuaid.core.*
import com.application.optimizedevacuaid.ui.screens.*
import com.application.optimizedevacuaid.ui.theme.UnoptimizedEVACUAIDTheme
import kotlinx.coroutines.*

/** Present only in the benchmark build. Uses fixed test coordinates; never dispatches SOS. */
class BenchmarkActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val task = intent.getStringExtra("task") ?: "sos"
        val sessionId = intent.getStringExtra("session_id") ?: "manual"
        val timeoutMillis = intent.getLongExtra("timeout_ms", 25_000L).coerceIn(1_000L, 120_000L)
        configureMap(applicationContext)
        setContent {
            val events = remember { TaskEvents(sessionId, apptimMarks = true) }
            DisposableEffect(events) { onDispose { events.close() } }
            UnoptimizedEVACUAIDTheme(themeMode = "Light", dynamicColor = false) {
                Surface(Modifier.fillMaxSize()) {
                    when (task) {
                        "sos", "alerts" -> HelpScreen(events = events, sessionId = sessionId)
                        "map_readiness", "route_display", "route_overlay", "map_failure" ->
                            MapDiagnostic(task, events, timeoutMillis)
                        else -> Text("Unsupported benchmark task: $task. Update the runner/configuration.")
                    }
                }
            }
        }
    }
}

@Composable
private fun MapDiagnostic(task: String, events: TaskEvents, timeoutMillis: Long) {
    val scope = rememberCoroutineScope()
    var token by remember { mutableIntStateOf(0) }
    var pending by remember { mutableIntStateOf(0) }
    // For Map Display, mount the map only after the timed action. Activity startup is outside the interval.
    var showMap by remember { mutableStateOf(task != "map_readiness") }
    var busy by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    var road by remember { mutableStateOf<RouteResult.Success?>(null) }
    val routeDisplay = task == "route_display"
    fun begin() {
        if (pending != 0) events.finish(pending, "cancelled", "superseded")
        pending = events.begin(task)
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Research benchmark · fixed test location · no emergency dispatch")
        Button(enabled = !busy && !started, onClick = {
            if (pending == 0) begin()
            val request = pending
            pending = 0
            started = true // One attempt per activity; relaunch for the next trial.
            if (routeDisplay) {
                busy = true
                scope.launch {
                    delay(timeoutMillis)
                    events.finish(request, "timeout", "route_display_timeout")
                }
                scope.launch {
                    try {
                        val result = withTimeout(timeoutMillis) {
                            OsrmRouteSource(UrlConnectionTransport("EVACUAID-benchmark/1.0"))
                                .fetch(TaskFixtures.walkingOrigin, TaskFixtures.walkingDestination)
                        }
                        road = result as? RouteResult.Success
                        failure = road == null
                        token = request // Keep ONE token from tap through returned route + rendered information.
                        if (failure) events.finish(request, "unavailable", "route_unavailable")
                    } catch (_: TimeoutCancellationException) {
                        failure = true
                        events.finish(request, "timeout", "route_request_timeout")
                    } catch (cancelled: CancellationException) {
                        events.finish(request, "cancelled", "request_cancelled")
                        throw cancelled
                    } catch (_: Exception) {
                        failure = true
                        events.finish(request, "unavailable", "route_request_failed")
                    } finally { busy = false }
                }
            } else {
                token = request; showMap = true; failure = task == "map_failure"
            }
        }, modifier = Modifier.semantics { contentDescription = "task_$task" }
            .taskTouch { if (!busy && !started) begin() }) {
            Text(when (task) {
                "route_display" -> "Route Display"
                "map_readiness" -> "Evacuation Map Display"
                else -> "Run $task diagnostic"
            })
        }
        if (busy) Text("Retrieving route…")
        if (showMap) MapScreen(Modifier.weight(1f), events = events, fixture = true,
            readyToken = if (task == "map_readiness") token else 0,
            fixtureToken = if (task == "map_readiness") 0 else token,
            fixtureFailure = failure, diagnosticRoute = road, liveDiagnostic = routeDisplay,
            renderTiles = task == "map_readiness" || routeDisplay, timeoutMillis = timeoutMillis)
    }
}
