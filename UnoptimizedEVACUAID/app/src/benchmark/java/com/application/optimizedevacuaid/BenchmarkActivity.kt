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

/** Present ONLY in the profileable benchmark build. Never triggers an emergency action. */
class BenchmarkActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val task = intent.getStringExtra("task") ?: "sos"
        setContent {
            val events = remember { TaskEvents() }
            var ready by remember { mutableStateOf(false) }
            DisposableEffect(events) { onDispose { events.close() } }
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) { configureMap(applicationContext) }
                ready = true
            }
            UnoptimizedEVACUAIDTheme(themeMode = "Light", dynamicColor = false) {
                Surface(Modifier.fillMaxSize()) {
                    if (!ready) Text("Preparing diagnostic", Modifier.padding(24.dp))
                    else if (task in listOf("sos", "alerts", "contacts")) HelpScreen(events = events)
                    else MapDiagnostic(task, events)
                }
            }
        }
    }
}

@Composable
private fun MapDiagnostic(task: String, events: TaskEvents) {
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
                            .fetch(TaskFixtures.route.points.first(), TaskFixtures.route.points.last())
                        events.finish(request, if (result is RouteResult.Success) "ok" else "unavailable", "request_complete")
                        road = result as? RouteResult.Success
                        failure = road == null
                        token = events.begin("live_route_overlay")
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
            fixtureFailure = failure, diagnosticRoute = road, liveDiagnostic = task == "live_routing")
    }
}
