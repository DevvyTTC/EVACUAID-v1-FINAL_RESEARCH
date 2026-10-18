package com.application.optimizedevacuaid

import com.application.optimizedevacuaid.core.*
import org.junit.Assert.*
import org.junit.Test

class BenchmarkTaskTest {
    @Test fun sosIsExplicitlyLocalSimulation() {
        assertTrue(TaskFixtures.SOS_MESSAGE.contains("simulation"))
        assertTrue(TaskFixtures.SOS_MESSAGE.contains("Nothing was sent"))
    }
    @Test fun fixturesHaveStableUniqueIdentitiesAndNoCallableNumbers() {
        assertEquals(TaskFixtures.alerts(), TaskFixtures.alerts())
        assertEquals(3, TaskFixtures.alerts().map { it.id }.distinct().size)
        assertEquals(3, TaskFixtures.contacts().map { it.id }.distinct().size)
        assertTrue(TaskFixtures.contacts().all { it.detail.contains("no callable number") })
    }
    @Test fun timingUsesInjectedClockAndFinishesOnlyOnce() {
        var now = 1_000_000L
        val output = mutableListOf<TaskMeasurement>()
        val timer = TaskTimer({ now }, output::add)
        val id = timer.begin("sos")
        now += 2_500_000
        timer.finish(id, "ok", "frame_commit"); timer.finish(id, "ok", "frame_commit")
        assertEquals(1, output.size); assertEquals(2.5, output.single().elapsedMillis, 0.0)
    }
    @Test fun cancelledTrialsRetainedWithoutCompletingNewerOne() {
        var now = 0L
        val output = mutableListOf<TaskMeasurement>()
        val timer = TaskTimer({ now++ }, output::add)
        val old = timer.begin("map"); val newer = timer.begin("map")
        timer.finish(old, "cancelled", "switch")
        assertEquals(1, output.size)
        timer.finish(newer, "unavailable", "request_complete")
        assertEquals(listOf("cancelled", "unavailable"), output.map { it.status })
    }
    @Test fun oldFrameAfterCancellationCannotFinishANewerAttemptAndMetadataIsFrozen() {
        var now = 10L
        val output = mutableListOf<TaskMeasurement>()
        val timer = TaskTimer({ now++ }, output::add)
        val old = timer.begin("alerts", TaskContext(scenario = "old"))
        timer.finish(old, "cancelled", "navigation_disposed")
        val fresh = timer.begin("alerts", TaskContext(scenario = "fresh", dataSource = "injected", attemptId = "visit-2"))
        timer.finish(old, "ok", "obsolete_frame")
        assertEquals(1, output.size)
        timer.finish(fresh, "ok", "alerts_populated_viewport_frame_commit_v2")
        timer.finish(fresh, "ok", "recomposition"); timer.cancelAll()
        assertEquals(2, output.size)
        assertEquals("fresh", output.last().context.scenario)
        assertEquals("injected", output.last().context.dataSource)
        assertEquals("visit-2", output.last().context.attemptId)
    }
    @Test fun incompatibleTimestampIsRejectedWithoutLosingCancellationRecord() {
        val output = mutableListOf<TaskMeasurement>()
        val timer = TaskTimer({ 100L }, output::add)
        val token = timer.begin("sos")
        assertThrows(IllegalArgumentException::class.java) { timer.finish(token, "ok", "wrong_clock", 10L) }
        timer.cancelAll()
        assertEquals("cancelled", output.single().status)
    }
}
