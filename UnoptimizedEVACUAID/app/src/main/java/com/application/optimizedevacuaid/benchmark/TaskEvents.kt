package com.application.optimizedevacuaid.benchmark

import android.os.SystemClock
import android.os.Trace
import android.util.Log
import android.view.View
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.application.optimizedevacuaid.BuildConfig
import com.application.optimizedevacuaid.core.TaskTimer
import org.json.JSONObject
import org.osmdroid.tileprovider.TileStates
import java.util.UUID

/** Immutable counts from one OSMDroid tile draw; no per-frame log writes. */
data class MapTileSnapshot(val total: Int, val upToDate: Int, val expired: Int,
                           val scaled: Int, val notFound: Int, val done: Boolean) {
    fun json(): JSONObject = JSONObject().put("total", total).put("up_to_date", upToDate)
        .put("expired", expired).put("scaled", scaled).put("not_found", notFound).put("done", done)

    companion object {
        fun from(states: TileStates) = MapTileSnapshot(states.total, states.upToDate,
            states.expired, states.scaled, states.notFound, states.isDone)
    }
}

/** Diagnostic builds only. Logging ends AFTER the measured timestamp is captured. */
class TaskEvents(
    private val sessionId: String = "manual",
    private val apptimMarks: Boolean = false,
    private val cacheOnly: Boolean = false
) {
    private val apptimSession = if (apptimMarks && sessionId == "manual") UUID.randomUUID().toString()
        else sessionId.replace(',', '_')
    private val markedTasks = setOf("sos", "alerts", "route_display", "map_readiness")

    private fun mark(task: String, token: Int, phase: String) {
        if (apptimMarks && task in markedTasks) {
            Log.i("{APPTIM_EVENT}:", "$task-$apptimSession-$token, $phase")
        }
    }

    // Process launch precedes app code. Record the instant immediately before the Apptim START.
    private data class Start(val basis: String, val markNanos: Long)
    private val starts = mutableMapOf<Int, Start>()
    private val viewports = mutableMapOf<Int, Pair<Int, Int>>()
    private val names = mutableMapOf<Int, String>()
    private val mapTileStates = mutableMapOf<Int, MapTileSnapshot>()
    private val timer = TaskTimer(SystemClock::elapsedRealtimeNanos) { m ->
        if (m.status == "ok") mark(m.task, m.id, "STOP")
        names.remove(m.id)?.let { Trace.endAsyncSection(it, m.id) }
        val start = starts.remove(m.id)
        val viewport = viewports.remove(m.id)
        val tiles = mapTileStates.remove(m.id)
        Log.i("EVACUAID_BENCH", JSONObject().put("session_id", sessionId).put("protocol", 4).put("event_id", m.id).put("task", m.task)
            .put("start_basis", start?.basis).put("mark_start_ns", start?.markNanos)
            .put("cache_only", cacheOnly).put("viewport_width_px", viewport?.first)
            .put("viewport_height_px", viewport?.second)
            .put("start_ns", m.startNanos).put("end_ns", m.endNanos).put("elapsed_ms", m.elapsedMillis)
            .put("status", m.status).put("endpoint", m.endpoint)
            .put("tile_states", tiles?.json())
            .put("application_id", BuildConfig.APPLICATION_ID).put("build_id", BuildConfig.BUILD_ID)
            .put("variant", BuildConfig.VARIANT_LABEL).put("fixture", "evacuaid-simulation-v1").toString())
    }
    @Synchronized fun begin(task: String, basis: String = "touch_down",
                            startNanos: Long = SystemClock.elapsedRealtimeNanos()): Int {
        if (!BuildConfig.BENCHMARK_EVENTS) return 0
        val token = timer.begin(task, startNanos)
        starts[token] = Start(basis, SystemClock.elapsedRealtimeNanos())
        mark(task, token, "START")
        val name = "evacuaid.$task"
        names[token] = name
        Trace.beginAsyncSection(name, token)
        return token
    }
    @Synchronized fun finish(token: Int, status: String = "ok", endpoint: String,
                             endNanos: Long = SystemClock.elapsedRealtimeNanos()) {
        if (token != 0) timer.finish(token, status, endpoint, endNanos)
    }
    @Synchronized fun recordMapTileState(token: Int, snapshot: MapTileSnapshot?) {
        if (token in starts && snapshot != null) mapTileStates[token] = snapshot
    }
    @Synchronized fun finishCommittedMap(token: Int, viewport: Pair<Int, Int>,
                                        endNanos: Long = SystemClock.elapsedRealtimeNanos()) {
        if (token !in starts) return
        viewports[token] = viewport
        finish(token, endpoint = "map_tiles_frame_commit", endNanos = endNanos)
    }
    fun afterDraw(view: View, token: Int, status: String = "ok", endpoint: String = "frame_commit") {
        if (token == 0) return
        if (view.isHardwareAccelerated) {
            view.viewTreeObserver.registerFrameCommitCallback {
                val committedAt = SystemClock.elapsedRealtimeNanos()
                finish(token, status, endpoint, committedAt)
            }
        } else finish(token, "unsupported_software_rendering", "draw_callback")
    }
    @Synchronized fun close() = timer.cancelAll()
}

/** Includes gesture duration; click/accessibility start is separately identified by the caller. */
fun Modifier.taskTouch(onDown: () -> Unit): Modifier = composed {
    val latestOnDown by rememberUpdatedState(onDown)
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            latestOnDown()
        }
    }
}
