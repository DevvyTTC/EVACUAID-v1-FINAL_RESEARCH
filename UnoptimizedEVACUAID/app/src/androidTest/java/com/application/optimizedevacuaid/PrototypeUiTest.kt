package com.application.optimizedevacuaid

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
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

    @Test fun routeReplacesContactsAndOpensMapWithoutBackend() {
        var opened = false
        compose.setContent { UnoptimizedEVACUAIDTheme { HelpScreen(openRoute = { opened = true }) } }
        compose.onNodeWithContentDescription("task_contacts").assertDoesNotExist()
        compose.onNodeWithText("Route Display").performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test fun mapDrawCallbackFiresButDisabledTilesDoNotReportReady() {
        lateinit var map: DiagnosticMapView
        val drawn = java.util.concurrent.atomic.AtomicBoolean(false)
        val ready = java.util.concurrent.atomic.AtomicBoolean(false)
        compose.setContent {
            val context = androidx.compose.ui.platform.LocalContext.current
            androidx.compose.ui.viewinterop.AndroidView(factory = {
                DiagnosticMapView(context).also {
                    map = it
                    it.setUseDataConnection(false)
                    it.overlayManager.tilesOverlay?.isEnabled = false
                }
            }, modifier = Modifier.fillMaxSize())
        }
        compose.runOnIdle {
            map.afterNextDraw = { drawn.set(true) }
            map.afterTilesDraw = { ready.set(true) }
            map.invalidate()
        }
        compose.waitUntil(5000) { drawn.get() }
        compose.runOnIdle {
            assertFalse(ready.get())
            map.afterTilesDraw = null
            map.onDetach()
        }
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
        compose.setContent { MapScreen(fixture = true, fixtureToken = 1, fixtureFailure = failure.value) }
        compose.onNodeWithText("Synthetic drawing fixture — not a road route").assertIsDisplayed()
        compose.runOnIdle { failure.value = true }
        compose.onNodeWithText("Route unavailable — no route displayed").assertIsDisplayed()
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
