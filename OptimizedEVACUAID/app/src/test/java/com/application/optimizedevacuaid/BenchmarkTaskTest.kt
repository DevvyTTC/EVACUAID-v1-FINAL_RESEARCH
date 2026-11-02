package com.application.optimizedevacuaid

import com.application.optimizedevacuaid.core.*
import org.junit.Assert.*
import org.junit.Test

class BenchmarkTaskTest {
    @Test fun sosIsExplicitlyResearchSimulation() {
        assertTrue(TaskFixtures.SOS_MESSAGE.contains("simulation"))
        assertTrue(TaskFixtures.SOS_MESSAGE.contains("no emergency dispatch"))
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
}
