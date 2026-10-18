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
import com.application.optimizedevacuaid.core.TaskContext
import com.application.optimizedevacuaid.core.TaskMeasurement
import org.json.JSONObject

/** Diagnostic builds only. Logging ends AFTER the measured timestamp is captured. */
class TaskEvents(private val defaultContext: TaskContext = TaskContext(),
                 private val onMeasurement: (TaskMeasurement) -> Unit = {}) {
    private val names = mutableMapOf<Int, String>()
    private val timer = TaskTimer(SystemClock::elapsedRealtimeNanos) { m ->
        names.remove(m.id)?.let { Trace.endAsyncSection(it, m.id) }
        Log.i("EVACUAID_BENCH", JSONObject().put("event_id", m.id).put("task", m.task)
            .put("start_ns", m.startNanos).put("end_ns", m.endNanos).put("elapsed_ms", m.elapsedMillis)
            .put("status", m.status).put("endpoint", m.endpoint)
            .put("application_id", BuildConfig.APPLICATION_ID).put("build_id", BuildConfig.BUILD_ID)
            .put("variant", BuildConfig.VARIANT_LABEL)
            .put("contract_version", m.context.contractVersion).put("scenario", m.context.scenario)
            .put("data_source", m.context.dataSource).put("data_version", m.context.dataVersion)
            .put("input_boundary", m.context.inputBoundary).put("trigger", m.context.trigger)
            .put("attempt_id", m.context.attemptId).toString())
        onMeasurement(m)
    }
    @Synchronized fun begin(task: String, context: TaskContext = defaultContext): Int {
        if (!BuildConfig.BENCHMARK_EVENTS) return 0
        val token = timer.begin(task, context)
        val name = "evacuaid.$task"
        names[token] = name
        Trace.beginAsyncSection(name, token)
        return token
    }
    @Synchronized fun finish(token: Int, status: String = "ok", endpoint: String,
                             endNanos: Long = SystemClock.elapsedRealtimeNanos()) {
        if (token != 0) timer.finish(token, status, endpoint, endNanos)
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
