package com.application.optimizedevacuaid

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.application.optimizedevacuaid.benchmark.TaskEvents
import com.application.optimizedevacuaid.core.*
import com.application.optimizedevacuaid.data.MUNTINLUPA_EVACUATION_CENTERS
import com.application.optimizedevacuaid.ui.screens.*
import com.application.optimizedevacuaid.ui.theme.UnoptimizedEVACUAIDTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrototypeUiTest {
    @get:Rule val compose = createComposeRule()

    private fun awaitText(text: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    @Test fun sosAlertsAndContactsRenderTheirSimulationResults() {
        compose.setContent { UnoptimizedEVACUAIDTheme { ServicesNavigation() } }
        compose.onNodeWithTag("open_sos").performClick()
        compose.onNodeWithTag("task_sos").performClick()
        awaitText("Local SOS simulation completed. Nothing was sent to emergency services or a server.")
        compose.onNodeWithTag("back_to_help").performClick()
        compose.onNodeWithTag("task_alerts").performClick()
        awaitText(TaskFixtures.alerts().first().title)
        compose.onNodeWithTag("back_to_help").performClick()
        compose.onNodeWithTag("task_contacts").performClick()
        awaitText(TaskFixtures.contacts().first().title)
        compose.onNodeWithTag("back_to_help").performClick()
        compose.onNodeWithTag("open_sos").performClick()
        compose.onNodeWithTag("task_sos").performClick()
        awaitText("Local SOS simulation completed. Nothing was sent to emergency services or a server.")
    }

    @Test fun themeChangeReachesRootWithoutActivityRestart() {
        val theme = mutableStateOf("Light")
        var background = Color.Unspecified
        compose.setContent { UnoptimizedEVACUAIDTheme(themeMode = theme.value, dynamicColor = false) {
            background = MaterialTheme.colorScheme.background
            SettingsScreen(selectedTheme = theme.value, onThemeSelected = { theme.value = it })
        } }
        compose.waitForIdle()
        val before = background
        compose.onNodeWithText("Theme color").performClick()
        compose.onNodeWithText("Dark").performClick()
        compose.runOnIdle { assertEquals("Dark", theme.value); assertNotEquals(before, background) }
    }

    @Test fun selectionAndDistanceRemainExplicitWithoutLocation() {
        compose.setContent { MapScreen(routeSource = RouteSource { _, _ -> error("hidden route fetched") }) }
        compose.onNodeWithText("Evacuation centers").performClick()
        compose.onNodeWithText("Original list order — location unavailable").assertIsDisplayed()
        compose.onNodeWithText(MUNTINLUPA_EVACUATION_CENTERS.first().name).performClick()
        compose.onNodeWithText("Distance unavailable — no current location").assertIsDisplayed()
        compose.onNodeWithText("Show route").performClick()
        compose.onNodeWithText("Route needs a recent location and a selected center").assertIsDisplayed()
    }

    @Test fun fixtureMapSuccessAndFailureRemainLabeled() {
        val failure = mutableStateOf(false)
        compose.setContent { MapScreen(fixture = true, fixtureToken = 1, fixtureFailure = failure.value,
            diagnosticRoute = TaskFixtures.route) }
        compose.onNodeWithText("Synthetic drawing fixture — not a road route").assertIsDisplayed()
        compose.runOnIdle { failure.value = true }
        compose.onNodeWithText("Route unavailable — diagnostic fixture").assertIsDisplayed()
    }

    @Test fun permissionGrantUpdatesMapWithoutRestart() {
        val permission = mutableStateOf(LocationPermission.DENIED)
        compose.setContent { MapScreen(permission = permission.value, requestPermission = {
            permission.value = LocationPermission.APPROXIMATE
        }) }
        compose.onNodeWithText("Allow location").performClick()
        compose.onNodeWithText("My location").assertIsDisplayed()
        // OS permission dialogs and actual provider behavior are separate device checklist cases.
    }

    @Test fun conflictRecordsAreRetainedAndDistancesIdentifyTheirMetric() {
        assertEquals(setOf("4", "6"), MUNTINLUPA_EVACUATION_CENTERS.filter { it.identityPending }.map { it.id }.toSet())
        assertTrue(distanceLabel(Coordinate(14.0, 121.0), Coordinate(14.1, 121.1)).startsWith("Straight-line"))
        assertTrue(distanceLabel(null, Coordinate(14.1, 121.1), 300.0).startsWith("Road distance"))
    }
}
