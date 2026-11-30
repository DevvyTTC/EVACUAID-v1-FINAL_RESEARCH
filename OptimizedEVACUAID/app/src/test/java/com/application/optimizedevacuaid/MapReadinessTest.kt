package com.application.optimizedevacuaid

import com.application.optimizedevacuaid.core.tilesReady
import org.junit.Assert.*
import org.junit.Test

class MapReadinessTest {
    @Test fun emptyAndPartialFramesNeverPass() {
        assertFalse(tilesReady(0, 0))
        assertFalse(tilesReady(12, 0))
        assertFalse(tilesReady(12, 11))
    }
    @Test fun allCurrentTilesAreRequired() {
        assertTrue(tilesReady(12, 12))
        assertFalse(tilesReady(12, 13))
    }
}
