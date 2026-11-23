package com.application.optimizedevacuaid.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.application.optimizedevacuaid.benchmark.TaskEvents
import com.application.optimizedevacuaid.benchmark.taskTouch
import com.application.optimizedevacuaid.core.ResearchBackend
import com.application.optimizedevacuaid.core.TaskFixtures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

private data class ResearchResult(
    val task: String, val message: String, val entries: List<TaskFixtures.Entry>,
    val status: String, val token: Int
)

/** SOS and alerts use the shared test backend; routes are displayed on the map. */
@Composable
fun HelpScreen(modifier: Modifier = Modifier, events: TaskEvents? = null, sessionId: String = "manual",
               openRoute: (() -> Unit)? = null, expectedAlertId: String? = null, benchmarkAlerts: Boolean = false) {
    val backend = remember { ResearchBackend() }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var result by remember { mutableStateOf<ResearchResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingToken by remember { mutableIntStateOf(0) }
    val visible = result
    val drawScheduled = remember(visible?.token) { AtomicBoolean(false) }

    fun launchTask(task: String) {
        if (busy) return
        val token = if (pendingToken != 0) pendingToken else (events?.begin(task, "activation") ?: 0)
        pendingToken = 0
        busy = true
        result = null
        scope.launch {
            try {
                result = when (task) {
                    "sos" -> ResearchResult(task, backend.submitSimulatedSos(sessionId), emptyList(), "ok", token)
                    "alerts" -> ResearchResult(task, "Latest research alerts from test server", backend.fetchAlerts(sessionId, if (benchmarkAlerts) expectedAlertId.orEmpty() else null), "ok", token)
                    else -> error("Unsupported service task: $task")
                }
            } catch (cancelled: CancellationException) {
                events?.finish(token, "cancelled", "request_cancelled")
                throw cancelled
            } catch (_: Exception) {
                result = ResearchResult(task, "Research server unavailable. Check address and connection; no message was sent.",
                    emptyList(), "unavailable", token)
            } finally {
                busy = false
            }
        }
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Services", style = MaterialTheme.typography.headlineSmall)
        Text("Research simulation only. Synthetic coordinates are sent to the test backend for SOS. No emergency services are notified.")
        listOf("sos" to "Simulate SOS", "alerts" to "Fetch test alerts").forEach { (id, title) ->
            Button(
                enabled = !busy,
                onClick = { launchTask(id) },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "task_$id" }
                    .taskTouch {
                        if (!busy) {
                            if (pendingToken != 0) events?.finish(pendingToken, "cancelled", "superseded")
                            pendingToken = events?.begin(id) ?: 0
                        }
                    }
            ) { Text(title) }
        }
        openRoute?.let { navigate ->
            Button(onClick = navigate, modifier = Modifier.fillMaxWidth()) { Text("Route Display") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (visible != null) {
            val outputMarker = Modifier.drawWithContent {
                drawContent()
                if (drawScheduled.compareAndSet(false, true)) {
                    val endpoint = when {
                        visible.status != "ok" -> "error_message_frame_commit"
                        visible.task == "sos" -> "sos_confirmation_frame_commit"
                        else -> "alerts_result_frame_commit"
                    }
                    events?.afterDraw(view, visible.token, visible.status, endpoint)
                }
            }
            val frameModifier = Modifier.fillMaxWidth().weight(1f).semantics { contentDescription = "result_" + visible.task }
            val messageMarker = if (visible.task == "sos" || visible.status != "ok") outputMarker else Modifier
            // Optimized candidate: only compose rows in the visible list viewport.
            LazyColumn(frameModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text(visible.message, modifier = messageMarker) }
                items(visible.entries, key = { it.id }) { entry ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(entry.title, style = MaterialTheme.typography.titleMedium,
                                modifier = if (entry.id == visible.entries.firstOrNull()?.id) outputMarker else Modifier)
                            Text(entry.detail)
                        }
                    }
                }
            }
        }
    }
}
