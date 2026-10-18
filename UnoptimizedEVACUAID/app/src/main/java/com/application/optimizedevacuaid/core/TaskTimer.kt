package com.application.optimizedevacuaid.core

data class TaskContext(val scenario: String = "unspecified", val dataSource: String = "unspecified",
                       val dataVersion: String = "unspecified", val inputBoundary: String = "unspecified",
                       val trigger: String = "unspecified", val attemptId: String = "manual",
                       val contractVersion: String = "evacuaid-diagnostics-v2")

data class TaskMeasurement(val id: Int, val task: String, val startNanos: Long,
                           val endNanos: Long, val status: String, val endpoint: String,
                           val context: TaskContext) {
    val elapsedMillis get() = (endNanos - startNanos) / 1_000_000.0
}

/** Injected monotonic clock; finishing a stale token cannot finish a newer trial. */
class TaskTimer(private val now: () -> Long, private val emit: (TaskMeasurement) -> Unit) {
    private data class Pending(val task: String, val start: Long, val context: TaskContext)
    private var sequence = 0
    private val pending = mutableMapOf<Int, Pending>()
    @Synchronized fun begin(task: String, context: TaskContext = TaskContext()): Int = (++sequence).also {
        pending[it] = Pending(task, now(), context)
    }
    @Synchronized fun finish(id: Int, status: String, endpoint: String, endNanos: Long = now()) {
        val start = pending[id] ?: return
        require(endNanos >= start.start) { "End timestamp precedes start; use the same monotonic clock" }
        pending.remove(id)
        emit(TaskMeasurement(id, start.task, start.start, endNanos, status, endpoint, start.context))
    }
    @Synchronized fun cancelAll() { pending.keys.toList().forEach { finish(it, "cancelled", "disposed") } }
}
