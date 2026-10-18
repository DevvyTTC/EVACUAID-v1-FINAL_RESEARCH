package com.application.optimizedevacuaid

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.application.optimizedevacuaid.benchmark.TaskEvents
import com.application.optimizedevacuaid.core.*
import com.application.optimizedevacuaid.data.*
import com.application.optimizedevacuaid.ui.screens.ServicesNavigation
import com.application.optimizedevacuaid.ui.theme.UnoptimizedEVACUAIDTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class FeatureNavigationTest {
    @get:Rule val compose = createComposeRule()
    private fun click(description: String) = compose.onNodeWithTag(description).performClick()
    private fun awaitText(text: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    @Test fun controlledAppUsesNormalNavigationChromeAndASyntheticMap() {
        val events = TaskEvents()
        compose.setContent { UnoptimizedEVACUAIDTheme {
            EvacuaidApp(LocationPermission.DENIED, { error("Controlled map requested permission") },
                "Light", {}, events, initialDestination = AppDestinations.HELP, controlledMap = true)
        } }
        awaitText("Services")
        click("open_sos"); click("back_to_help"); awaitText("Services")
        compose.onNodeWithText("Map").performClick()
        awaitText("Synthetic drawing fixture — not a road route")
        compose.onNodeWithText("Allow location").assertDoesNotExist()
        compose.onNodeWithText("Help").performClick(); awaitText("Services")
    }

    @Test fun eachDestinationHasAWorkingBackPathAndOpeningSosDoesNotSubmit() {
        var submissions = 0
        val local = fixtureFeatureSources()
        val sources = local.copy(sos = object : SosDataSource {
            override val metadata = local.sos.metadata
            override suspend fun submit(request: TestSosRequest): SosResult { submissions++; return SosResult.LocalCompleted }
        })
        compose.setContent { UnoptimizedEVACUAIDTheme { ServicesNavigation(sources = sources) } }
        click("open_sos"); awaitText("Use the button to run a local SOS simulation.")
        compose.runOnIdle { assertEquals(0, submissions) }
        click("back_to_help"); awaitText("Services")
        click("task_alerts"); awaitText("Earthquake drill — simulation")
        Espresso.pressBack(); awaitText("Services")
        click("task_contacts"); awaitText("Sample emergency coordinator")
        click("back_to_help"); awaitText("Services")
    }

    @Test fun cancelledGestureDoesNotStartSubmissionAndProcessingDisablesDuplicates() {
        var calls = 0
        val result = CompletableDeferred<SosResult>()
        val measurements = CopyOnWriteArrayList<TaskMeasurement>()
        val events = TaskEvents(onMeasurement = measurements::add)
        val local = fixtureFeatureSources()
        val sources = local.copy(sos = object : SosDataSource {
            override val metadata = local.sos.metadata
            override suspend fun submit(request: TestSosRequest): SosResult { calls++; return result.await() }
        })
        compose.setContent { UnoptimizedEVACUAIDTheme { ServicesNavigation(sources = sources, events = events) } }
        click("open_sos")
        compose.onNodeWithTag("task_sos").performTouchInput { down(center); cancel() }
        compose.runOnIdle { assertEquals(0, calls); assertTrue(measurements.isEmpty()) }
        click("task_sos"); awaitText("Processing test content…")
        compose.onNodeWithTag("task_sos").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(1, calls); assertTrue(measurements.isEmpty()) }
        compose.runOnIdle { result.complete(SosResult.LocalCompleted) }
        awaitText("Local SOS simulation completed. Nothing was sent to emergency services or a server.")
        compose.waitUntil(5_000) { measurements.isNotEmpty() }
        assertEquals("sos_submit", measurements.single().context.trigger)
        assertEquals("activation_callback_elapsed_realtime_ns", measurements.single().context.inputBoundary)
    }

    @Test fun loadingFrameDoesNotFinishAlertAttemptAndRepeatedVisitsHaveFreshTokens() {
        val result = CompletableDeferred<List<FeatureEntry>>()
        var loads = 0
        val measurements = CopyOnWriteArrayList<TaskMeasurement>()
        val events = TaskEvents(onMeasurement = measurements::add)
        val local = fixtureFeatureSources()
        val sources = local.copy(alerts = object : AlertsDataSource {
            override val metadata = SourceMetadata("injected-local-test", "test-1", SourceKind.LOCAL_FIXTURE)
            override suspend fun load(): List<FeatureEntry> { loads++; return result.await() }
        })
        compose.setContent { UnoptimizedEVACUAIDTheme { ServicesNavigation(sources = sources, events = events) } }
        compose.runOnIdle { assertEquals(0, loads) }
        click("task_alerts"); awaitText("Processing test content…")
        compose.runOnIdle { assertTrue(measurements.isEmpty()) }
        compose.runOnIdle { result.complete(listOf(FeatureEntry("id", "Designated result", "Local test content"))) }
        awaitText("Designated result")
        compose.waitUntil(5_000) { measurements.size == 1 }
        click("back_to_help"); click("task_alerts"); awaitText("Designated result")
        compose.waitUntil(5_000) { measurements.size == 2 }
        assertEquals(2, loads)
        assertNotEquals(measurements[0].id, measurements[1].id)
        assertTrue(measurements.all { it.context.dataSource == "injected-local-test" })
        assertTrue(measurements.all { it.endpoint == "alerts_populated_viewport_frame_commit_v2" })
    }

    @Test fun emptySourcesRenderEmptyDestinationsWithoutInventedContent() {
        val sources = fixtureFeatureSources(FixtureScenario.EMPTY)
        compose.setContent { UnoptimizedEVACUAIDTheme { ServicesNavigation(sources = sources) } }
        click("task_alerts"); awaitText("No test alerts are available.")
        compose.onNodeWithText("Earthquake drill — simulation").assertDoesNotExist()
        click("back_to_help"); click("task_contacts"); awaitText("No test contacts are available.")
        compose.onNodeWithText("Sample emergency coordinator").assertDoesNotExist()
    }

    @Test fun errorSourceShowsRetryAndNoPopulatedResult() {
        val sources = fixtureFeatureSources(FixtureScenario.ERROR)
        compose.setContent { UnoptimizedEVACUAIDTheme { ServicesNavigation(sources = sources) } }
        click("task_alerts"); awaitText("Unable to load this test content. Try again.")
        compose.onNodeWithTag("retry_alerts").assertIsEnabled()
        compose.onNodeWithText("Earthquake drill — simulation").assertDoesNotExist()
    }

    @Test fun backCancelsInflightLoadAndLateResultDoesNotBecomeANewAttempt() {
        val result = CompletableDeferred<List<FeatureEntry>>()
        val measurements = CopyOnWriteArrayList<TaskMeasurement>()
        val local = fixtureFeatureSources()
        val sources = local.copy(alerts = object : AlertsDataSource {
            override val metadata = local.alerts.metadata
            override suspend fun load() = result.await()
        })
        val events = TaskEvents(onMeasurement = measurements::add)
        compose.setContent { UnoptimizedEVACUAIDTheme { ServicesNavigation(sources = sources, events = events) } }
        click("task_alerts"); awaitText("Processing test content…")
        Espresso.pressBack(); awaitText("Services")
        compose.runOnIdle { result.complete(listOf(FeatureEntry("old", "Obsolete result", "test"))) }
        compose.waitForIdle()
        compose.onNodeWithText("Obsolete result").assertDoesNotExist()
        assertEquals("cancelled", measurements.single().status)
    }

    @Test fun restoredDestinationLoadsThroughSameSourceWithoutInventingAFreshMeasurement() {
        var loads = 0
        val measurements = CopyOnWriteArrayList<TaskMeasurement>()
        val local = fixtureFeatureSources()
        val sources = local.copy(alerts = object : AlertsDataSource {
            override val metadata = local.alerts.metadata
            override suspend fun load(): List<FeatureEntry> { loads++; return listOf(FeatureEntry("one", "Restored content", "test")) }
        })
        val events = TaskEvents(onMeasurement = measurements::add)
        val restoration = StateRestorationTester(compose)
        restoration.setContent { UnoptimizedEVACUAIDTheme { ServicesNavigation(sources = sources, events = events) } }
        click("task_alerts"); awaitText("Restored content")
        compose.waitUntil(5_000) { measurements.size == 1 }
        restoration.emulateSavedInstanceStateRestore()
        awaitText("Restored content")
        compose.runOnIdle { assertEquals(2, loads); assertEquals(1, measurements.size) }
    }
}
