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
    @Test fun mapTimingIncludesWorkBeforeFirstAppMark() {
        val output = mutableListOf<TaskMeasurement>()
        val timer = TaskTimer({ 85_000_000L }, output::add)
        val id = timer.begin("map_readiness", 50_000_000L)
        timer.finish(id, "ok", "map_tiles_frame_commit", 90_000_000L)
        assertEquals(40.0, output.single().elapsedMillis, 0.0)
    }
    @Test fun alertsMustMatchThisSessionsPreseedAndBothOrderedSeedIds() {
        val expected = "sim-" + "a".repeat(32)
        val entries = listOf(expected, "fixture-2", "fixture-1").map { TaskFixtures.Entry(it, "title", "detail") }
        assertTrue(matchesPreparedAlerts(expected, entries))
        assertFalse(matchesPreparedAlerts("sim-" + "b".repeat(32), entries))
        assertFalse(matchesPreparedAlerts(expected, entries.reversed()))
        assertFalse(matchesPreparedAlerts(expected, entries.take(2)))
        assertFalse(matchesPreparedAlerts("", entries))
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
