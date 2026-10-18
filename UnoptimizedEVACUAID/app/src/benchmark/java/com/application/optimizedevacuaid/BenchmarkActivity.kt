package com.application.optimizedevacuaid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.application.optimizedevacuaid.benchmark.*
import com.application.optimizedevacuaid.core.*
import com.application.optimizedevacuaid.data.*
import com.application.optimizedevacuaid.ui.screens.*
import com.application.optimizedevacuaid.ui.theme.UnoptimizedEVACUAIDTheme
import kotlinx.coroutines.*

/** Present ONLY in the profileable benchmark build. Never triggers an emergency action. */
class BenchmarkActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val task = intent.getStringExtra("task") ?: "sos"
        val feature = task in listOf("sos", "alerts", "contacts")
        val scenario = FixtureScenario.from(intent.getStringExtra("scenario") ?: "populated")
        val attemptId = intent.getStringExtra("attempt_id") ?: "manual"
        val context = TaskContext(scenario = if (task == "live_routing") "live-routing-test-v1" else "map-fixtures-v1",
            dataSource = if (task == "live_routing") "osrm-live" else "synthetic-map",
            dataVersion = if (task == "live_routing") "live-unversioned" else DrawingFixture.VERSION,
            inputBoundary = "pointer_observer_elapsed_realtime_ns", trigger = "diagnostic_action", attemptId = attemptId)
        val valid = scenario != null && attemptId.matches(Regex("[A-Za-z0-9._-]{1,100}")) &&
            (feature || task in listOf("map_readiness", "route_overlay", "map_failure", "live_routing"))
        setContent {
            val events = remember { TaskEvents(context) }
            val sources = remember(scenario) { fixtureFeatureSources(scenario ?: FixtureScenario.POPULATED) }
            var ready by remember { mutableStateOf(false) }
            var theme by remember { mutableStateOf("Light") }
            DisposableEffect(events) { onDispose { events.close() } }
            LaunchedEffect(Unit) {
                if (valid) withContext(Dispatchers.IO) { configureMap(applicationContext) }
                ready = true
            }
            UnoptimizedEVACUAIDTheme(themeMode = theme, dynamicColor = false) {
                Surface(Modifier.fillMaxSize()) {
                    if (!valid) Text(stringResource(R.string.diagnostic_invalid), Modifier.padding(24.dp))
                    else if (!ready) Text(stringResource(R.string.diagnostic_preparing), Modifier.padding(24.dp))
                    else if (feature) EvacuaidApp(LocationPermission.DENIED, {}, theme, { theme = it }, events,
                        initialDestination = AppDestinations.HELP, featureSources = sources,
                        controlledMap = true, diagnosticAttemptId = attemptId)
                    else MapDiagnostic(task, events, context)
                }
            }
        }
    }
}

@Composable
private fun MapDiagnostic(task: String, events: TaskEvents, context: TaskContext) {
    val scope = rememberCoroutineScope()
    var token by remember { mutableIntStateOf(0) }
    var pending by remember { mutableIntStateOf(0) }
    var showMap by remember { mutableStateOf(task != "map_readiness") }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    var road by remember { mutableStateOf<RouteResult.Success?>(null) }
    fun begin() {
        if (pending != 0) events.finish(pending, "cancelled", "superseded")
        pending = events.begin(if (task == "live_routing") "live_request" else task)
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Research diagnostics — primary map outcome pending adviser approval")
        Button(enabled = !busy, onClick = {
            if (pending == 0) begin()
            if (task == "live_routing") {
                busy = true
                scope.launch {
                    val request = pending
                    try {
                        val result = OsrmRouteSource(UrlConnectionTransport("EVACUAID-benchmark/1.0"))
                            .fetch(DrawingFixture.route.points.first(), DrawingFixture.route.points.last())
                        events.finish(request, if (result is RouteResult.Success) "ok" else "unavailable", "request_complete")
                        road = result as? RouteResult.Success
                        failure = road == null
                        token = events.begin("live_route_overlay", context.copy(
                            inputBoundary = "request_completion_elapsed_realtime_ns", trigger = "live_overlay"))
                    } catch (cancelled: CancellationException) {
                        events.finish(request, "cancelled", "request_cancelled"); throw cancelled
                    } finally { busy = false; pending = 0 }
                }
            } else {
                token = pending; pending = 0; showMap = true
                failure = task == "map_failure"
            }
        }, modifier = Modifier.semantics { contentDescription = "task_$task" }.taskTouch { if (!busy) begin() }) {
            Text("Run $task diagnostic")
        }
        if (showMap) MapScreen(Modifier.weight(1f), events = events, fixture = true,
            readyToken = if (task == "map_readiness") token else 0,
            fixtureToken = if (task == "map_readiness") 0 else token,
            fixtureFailure = failure,
            diagnosticRoute = road ?: if (token != 0 && !failure && task == "route_overlay") DrawingFixture.route else null,
            liveDiagnostic = task == "live_routing")
    }
}
