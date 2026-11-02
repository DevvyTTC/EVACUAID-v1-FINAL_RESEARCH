package com.application.optimizedevacuaid.ui.screens

import androidx.compose.foundation.layout.*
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
import com.application.optimizedevacuaid.core.TaskFixtures
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun HelpScreen(modifier: Modifier = Modifier, events: TaskEvents? = null) {
    var task by remember { mutableStateOf<String?>(null) }
    var token by remember { mutableIntStateOf(0) }
    var pendingToken by remember { mutableIntStateOf(0) }
    val drawScheduled = remember(token) { AtomicBoolean(false) }
    val view = LocalView.current
    val alertEntries = TaskFixtures.alerts()
    val contactEntries = TaskFixtures.contacts()
    fun start(name: String) {
        if (pendingToken != 0) events?.finish(pendingToken, "cancelled", "superseded")
        pendingToken = events?.begin(name) ?: 0
    }
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Services", style = MaterialTheme.typography.headlineSmall)
        Text("Research simulation — no messages, calls or emergency alerts are sent.")
        listOf("sos" to "Simulate SOS", "alerts" to "Test alerts", "contacts" to "Test contacts").forEach { (id, title) ->
            Button(onClick = {
                if (pendingToken == 0) start("${id}_activation")
                token = pendingToken
                pendingToken = 0
                task = id
            }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "task_$id" }
                .taskTouch { start(id) }) { Text(title) }
        }
        val currentTask = task
        if (currentTask != null) {
            val entries = when (currentTask) {
                "alerts" -> alertEntries
                "contacts" -> contactEntries
                else -> emptyList()
            }
            // Eager row composition does not prove offscreen rows were displayed.
            // The endpoint remains the first committed result viewport frame.
            val resultModifier = Modifier.fillMaxWidth().weight(1f).drawWithContent {
                drawContent()
                if (drawScheduled.compareAndSet(false, true)) {
                    events?.afterDraw(view, token, endpoint = "result_viewport_frame_commit")
                }
            }.semantics { contentDescription = "result_$currentTask" }
            if (currentTask == "sos") Box(resultModifier) { Text(TaskFixtures.SOS_MESSAGE) }
            else Column(resultModifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.forEach { entry ->
                    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                        Text(entry.title, style = MaterialTheme.typography.titleMedium)
                        Text(entry.detail)
                    } }
                }
            }
        }
    }
}
