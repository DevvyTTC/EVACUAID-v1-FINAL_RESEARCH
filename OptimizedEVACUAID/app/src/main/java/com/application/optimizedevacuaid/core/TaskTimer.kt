package com.application.optimizedevacuaid.core

data class TaskMeasurement(val id: Int, val task: String, val startNanos: Long,
                           val endNanos: Long, val status: String, val endpoint: String) {
    val elapsedMillis get() = (endNanos - startNanos) / 1_000_000.0
}

/** Injected monotonic clock; finishing a stale token cannot finish a newer trial. */
class TaskTimer(private val now: () -> Long, private val emit: (TaskMeasurement) -> Unit) {
    private data class Pending(val task: String, val start: Long)
    private var sequence = 0
    private val pending = mutableMapOf<Int, Pending>()
    @Synchronized fun begin(task: String, startNanos: Long = now()): Int = (++sequence).also { pending[it] = Pending(task, startNanos) }
    @Synchronized fun finish(id: Int, status: String, endpoint: String, endNanos: Long = now()) {
        val start = pending.remove(id) ?: return
        emit(TaskMeasurement(id, start.task, start.start, endNanos, status, endpoint))
    }
    @Synchronized fun cancelAll() { pending.keys.toList().forEach { finish(it, "cancelled", "disposed") } }
}
