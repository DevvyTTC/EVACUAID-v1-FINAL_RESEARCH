package com.application.optimizedevacuaid

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.application.optimizedevacuaid.benchmark.TaskEvents
import com.application.optimizedevacuaid.core.LocationPermission
import com.application.optimizedevacuaid.ui.screens.*
import com.application.optimizedevacuaid.ui.theme.UnoptimizedEVACUAIDTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Never place calls or submit messages in device QA. External actions are replaced below. */
@RunWith(AndroidJUnit4::class)
class HelpNavigationTest {
    @get:Rule val compose = createComposeRule()
    private fun click(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()

    @Test fun hotlineRequiresConfirmationAndFailureKeepsNumberAvailable() {
        val numbers = mutableListOf<String>()
        compose.setContent { UnoptimizedEVACUAIDTheme {
            HotlinesScreen({}, { numbers.add(it); false }, { error("Unexpected browser") })
        } }
        compose.runOnIdle { assertTrue(numbers.isEmpty()) }
        click("dial_national")
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertTrue(numbers.isEmpty()) }
        click("dial_national"); compose.onNodeWithTag("confirm_dialer").performClick()
        compose.onNodeWithText("The phone dialer could not open. You can copy the number and use your phone app.").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf("911"), numbers) }
        val intent = hotlineDialIntent("137-175")
        assertEquals(Intent.ACTION_DIAL, intent.action)
        assertEquals("tel:137175", intent.data.toString())
    }

    @Test fun referenceDestinationsHaveBackNavigationAndDoNotStartBenchmarkAttempts() {
        val measurements = mutableListOf<com.application.optimizedevacuaid.core.TaskMeasurement>()
        compose.setContent { UnoptimizedEVACUAIDTheme {
            ServicesNavigation(events = TaskEvents(onMeasurement = measurements::add), allowExternalActions = false)
        } }
        click("open_safety")
        compose.onNodeWithText("During shaking and aftershocks").performScrollTo().assertIsDisplayed()
        Espresso.pressBack()
        click("open_hotlines"); compose.onNodeWithText("911").assertIsDisplayed()
        click("back_to_help"); click("open_facilities")
        compose.onNodeWithText("Muntinlupa Sports Complex").performScrollTo().assertIsDisplayed()
        click("back_to_help")
        compose.runOnIdle { assertTrue(measurements.isEmpty()) }
    }

    @Test fun conflictingFacilitiesCannotOpenTheMapAndValidSelectionIsExplicit() {
        val selected = mutableListOf<String>()
        compose.setContent { UnoptimizedEVACUAIDTheme { FacilitiesScreen({}, selected::add, {}) } }
        compose.onNodeWithTag("facility_map_4").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("facility_map_6").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle { assertTrue(selected.isEmpty()) }
        click("facility_map_1")
        compose.runOnIdle { assertEquals(listOf("1"), selected) }
    }

    @Test fun facilitiesSelectMapPinAndReturnToTheSameListWithoutRequestingPermission() {
        compose.setContent { UnoptimizedEVACUAIDTheme {
            EvacuaidApp(LocationPermission.DENIED, { error("Unrequested permission") }, "Light", {}, TaskEvents(),
                initialDestination = AppDestinations.HELP)
        } }
        click("open_facilities"); click("facility_map_1")
        compose.onNodeWithTag("selected_center").assertTextEquals("Muntinlupa Sports Complex")
        compose.onNodeWithText("Route hidden").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithTag("facility_map_1").assertExists()
        click("facility_map_2")
        compose.onNodeWithTag("selected_center").assertTextEquals("Muntinlupa Science High School Gym")
        compose.onNodeWithText("Back to facilities").performClick()
        compose.onNodeWithTag("facility_map_2").assertExists()
    }
}
