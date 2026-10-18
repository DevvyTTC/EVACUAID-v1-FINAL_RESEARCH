package com.application.optimizedevacuaid

import com.application.optimizedevacuaid.core.*
import com.application.optimizedevacuaid.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FeatureSourcesTest {
    @Test fun localSourcesPreserveVersionStableIdsAndNonCallableContent() = runTest {
        val sources = fixtureFeatureSources(dispatcher = StandardTestDispatcher(testScheduler))
        assertEquals(TaskFixtures.alerts().map { FeatureEntry(it.id, it.title, it.detail) }, sources.alerts.load())
        assertEquals(TaskFixtures.contacts().map { FeatureEntry(it.id, it.title, it.detail) }, sources.contacts.load())
        assertTrue(sources.contacts.load().all { it.detail.contains("no callable number") })
        assertSame(SosResult.LocalCompleted, sources.sos.submit(TestSosRequest("test-key")))
        FeatureTask.entries.forEach {
            assertEquals(SourceMetadata("local-fixtures", TaskFixtures.VERSION, SourceKind.LOCAL_FIXTURE), sources.metadata(it))
        }
    }
    @Test fun emptyScenarioDoesNotManufactureAlertsOrContacts() = runTest {
        val sources = fixtureFeatureSources(FixtureScenario.EMPTY, StandardTestDispatcher(testScheduler))
        assertTrue(sources.alerts.load().isEmpty()); assertTrue(sources.contacts.load().isEmpty())
    }
    @Test fun errorScenarioIsAnExplicitSourceFailureForEveryFeature() = runTest {
        val sources = fixtureFeatureSources(FixtureScenario.ERROR, StandardTestDispatcher(testScheduler))
        for (load in listOf<suspend () -> Any>({ sources.sos.submit(TestSosRequest("test")) },
            { sources.alerts.load() }, { sources.contacts.load() })) {
            try { load(); fail("Expected source failure") } catch (_: java.io.IOException) { }
        }
    }
    @Test fun cancellingLocalLoadDoesNotReachAResult() = runTest {
        val sources = fixtureFeatureSources(dispatcher = StandardTestDispatcher(testScheduler))
        var completed = false
        val job = launch { sources.alerts.load(); completed = true }
        job.cancel(); runCurrent()
        assertTrue(job.isCancelled); assertFalse(completed)
    }
    @Test fun eventContextComesFromTheInjectedSourceNotAHardcodedFixture() = runTest {
        val local = fixtureFeatureSources(dispatcher = StandardTestDispatcher(testScheduler))
        val other = object : AlertsDataSource {
            override val metadata = SourceMetadata("injected-test-adapter", "test-version-7", SourceKind.TEST_BACKEND)
            override suspend fun load() = emptyList<FeatureEntry>()
        }
        val sources = local.copy(alerts = other, scenario = "injected-empty-test")
        val context = sources.context(FeatureTask.ALERTS, "destination_activation", "attempt-2")
        assertEquals("injected-test-adapter", context.dataSource)
        assertEquals("test-version-7", context.dataVersion)
        assertEquals("injected-empty-test", context.scenario)
        assertEquals("attempt-2", context.attemptId)
    }
}
