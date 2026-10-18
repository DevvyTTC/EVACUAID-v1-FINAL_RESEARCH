package com.application.optimizedevacuaid

import com.application.optimizedevacuaid.core.*
import com.application.optimizedevacuaid.data.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class HelpResourcesTest {
    @Test fun realHotlinesStayOutsideTheNonCallableResearchContacts() = runTest {
        val fixtures = fixtureFeatureSources()
        val before = fixtures.contacts.load()
        assertTrue(HelpResources.hotlines.isNotEmpty())
        assertTrue(HelpResources.hotlines.all { it.number.matches(Regex("[0-9-]+")) && it.source.url.startsWith("https://") })
        assertTrue(before.all { it.detail.contains("no callable number") })
        assertEquals(before, fixtures.contacts.load())
        assertEquals(TaskFixtures.VERSION, fixtures.contacts.metadata.version)
    }

    @Test fun unknownAndConflictingFacilityIdsCannotBypassMapSelectionGuard() {
        assertNull(prototypeCenterForMap(null))
        assertNull(prototypeCenterForMap("unknown"))
        assertNull(prototypeCenterForMap("4"))
        assertNull(prototypeCenterForMap("6"))
        assertEquals("1", prototypeCenterForMap("1")?.id)
        assertEquals(10, MUNTINLUPA_EVACUATION_CENTERS.size)
    }
}
