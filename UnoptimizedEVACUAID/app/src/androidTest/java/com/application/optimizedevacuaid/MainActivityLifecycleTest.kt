package com.application.optimizedevacuaid

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityLifecycleTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun mapSurvivesPauseResumeNavigationAndActivityRecreation() {
        compose.waitUntil(10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("Choose a prototype center"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("Choose a prototype center").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("Choose a prototype center"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Help").performClick()
        compose.onNodeWithText("SOS simulation").assertIsDisplayed()
        compose.onNodeWithText("Map").performClick()
        compose.onNodeWithText("Choose a prototype center").assertIsDisplayed()
        // Registration ownership is unit-tested; this test verifies actual lifecycle
        // transitions do not crash. Memory retention still needs device profiling.
    }
}
