package com.application.optimizedevacuaid.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import com.application.optimizedevacuaid.R
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.*
import com.application.optimizedevacuaid.benchmark.TaskEvents
import com.application.optimizedevacuaid.core.*
import com.application.optimizedevacuaid.data.fixtureFeatureSources
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/** The app and harness both use this graph, sources and feature request/render paths. */
@Composable
fun ServicesNavigation(modifier: Modifier = Modifier, sources: FeatureSources? = null,
                       events: TaskEvents? = null, attemptId: String = "manual",
                       onOpenFacility: (String) -> Unit = {}, allowExternalActions: Boolean = true) {
    val actualSources = sources ?: remember { fixtureFeatureSources() }
    val navigation = rememberNavController()
    val context = LocalContext.current
    var sourceError by remember { mutableStateOf(false) }
    val openSource: (String) -> Unit = { url ->
        sourceError = !allowExternalActions || !openHelpIntent(context, Intent(Intent.ACTION_VIEW, url.toUri()))
    }
    var pending by remember { mutableStateOf<Pair<FeatureTask, Int>?>(null) }
    DisposableEffect(events) {
        onDispose { pending?.let { events?.finish(it.second, "cancelled", "navigation_disposed") } }
    }
    Column(modifier) {
        if (sourceError) Text(stringResource(R.string.source_unavailable))
        NavHost(navigation, startDestination = "services", modifier = Modifier.weight(1f).semantics { testTagsAsResourceId = true },
            enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None }, popExitTransition = { ExitTransition.None }) {
            composable("services") {
                HelpScreen(onOpen = { task ->
                    if (navigation.currentDestination?.route == "services") {
                        // SOS opening is setup. Lists start at accepted destination activation.
                        val token = if (task == FeatureTask.SOS) 0 else events?.begin(task.id,
                            actualSources.context(task, "destination_activation", attemptId)) ?: 0
                        pending = task to token
                        navigation.navigate(task.id) { launchSingleTop = true }
                    }
                }, onReference = { section ->
                    if (navigation.currentDestination?.route == "services") {
                        sourceError = false
                        navigation.navigate(section.route) { launchSingleTop = true }
                    }
                })
            }
            HelpSection.entries.forEach { section ->
                composable(section.route) {
                    val back: () -> Unit = { sourceError = false; navigation.popBackStack(); Unit }
                    when (section) {
                        HelpSection.HOTLINES -> HotlinesScreen(back,
                            onDial = { number -> allowExternalActions && openHelpIntent(context, hotlineDialIntent(number)) }, onSource = openSource)
                        HelpSection.SAFETY -> SafetyScreen(back, openSource)
                        HelpSection.FACILITIES -> FacilitiesScreen(back, onOpenFacility, openSource)
                    }
                }
            }
            FeatureTask.entries.forEach { task ->
                composable(task.id) { entry ->
                    val initialToken = remember(entry.id) { pending?.takeIf { it.first == task }?.second ?: 0 }
                    val back: () -> Unit = { navigation.popBackStack("services", inclusive = false); Unit }
                    when (task) {
                        FeatureTask.SOS -> FeatureRoute(entry.id, task, actualSources, initialToken, events, attemptId,
                            load = { actualSources.sos.submit(TestSosRequest(UUID.randomUUID().toString())) },
                            outcome = { when (it) {
                                SosResult.LocalCompleted -> "ok"
                                SosResult.BackendUnavailable -> "backend_unavailable"
                                is SosResult.TestServerRecorded -> "test_server_recorded"
                            } }, onBack = back) { state, action, marker, goBack ->
                            SosScreen(actualSources.sos.metadata, state, action, marker, goBack)
                        }
                        FeatureTask.ALERTS -> FeatureRoute(entry.id, task, actualSources, initialToken, events, attemptId,
                            load = actualSources.alerts::load, outcome = { if (it.isEmpty()) "empty" else "ok" },
                            onBack = back) { state, action, marker, goBack ->
                            AlertsScreen(actualSources.alerts.metadata, state, action, marker, goBack)
                        }
                        FeatureTask.CONTACTS -> FeatureRoute(entry.id, task, actualSources, initialToken, events, attemptId,
                            load = actualSources.contacts::load, outcome = { if (it.isEmpty()) "empty" else "ok" },
                            onBack = back) { state, action, marker, goBack ->
                            ContactsScreen(actualSources.contacts.metadata, state, action, marker, goBack)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> FeatureRoute(visitId: String, task: FeatureTask, sources: FeatureSources, initialToken: Int,
                             events: TaskEvents?, attemptId: String, load: suspend () -> T,
                             outcome: (T) -> String, onBack: () -> Unit,
                             content: @Composable (RequestState<T>, () -> Unit, Modifier, () -> Unit) -> Unit) {
    val scope = rememberCoroutineScope()
    val request = remember(visitId, sources) { FeatureRequest(scope, load) }
    val state by request.state.collectAsState()
    // Timing tokens are deliberately not saveable. Restored content is never a fresh measurement.
    var token by remember(visitId) { mutableIntStateOf(initialToken) }
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    fun cancel() {
        events?.finish(token, "cancelled", "navigation_disposed"); token = 0
        request.cancel()
    }
    DisposableEffect(request, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                events?.finish(token, "cancelled", "backgrounded"); token = 0
                if (request.state.value == RequestState.Loading) request.cancel()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); cancel() }
    }
    LaunchedEffect(request) { if (task != FeatureTask.SOS) request.start() }
    val action: () -> Unit = {
        if (request.state.value != RequestState.Loading) {
            events?.finish(token, "cancelled", "superseded")
            token = events?.begin(task.id, sources.context(task,
                if (task == FeatureTask.SOS) "sos_submit" else "retry_activation", attemptId)) ?: 0
            request.start()
        }
    }
    val status = when (val result = state) {
        is RequestState.Success -> outcome(result.value)
        RequestState.Failure -> "error"
        RequestState.Cancelled -> "cancelled"
        else -> null
    }
    val endpoint = when (status) {
        "ok" -> if (task == FeatureTask.SOS) "sos_local_result_frame_commit_v2"
                else "${task.id}_populated_viewport_frame_commit_v2"
        else -> "${task.id}_${status}_frame_commit_v2"
    }
    val capturedToken = token
    val drawScheduled = remember(capturedToken, state) { AtomicBoolean(false) }
    val marker = Modifier.drawWithContent {
        drawContent()
        if (status != null && drawScheduled.compareAndSet(false, true))
            events?.afterDraw(view, capturedToken, status, endpoint)
    }
    content(state, action, marker) { cancel(); onBack() }
}
