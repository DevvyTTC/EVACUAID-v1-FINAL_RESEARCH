package com.application.optimizedevacuaid

import com.application.optimizedevacuaid.core.*
import org.junit.Assert.*
import org.junit.Test

class LocationPolicyTest {
    private val now = 100_000_000_000L
    private fun fix(ageSeconds: Long, accuracy: Float = 10f) = LocationFix(Coordinate(14.39, 121.043), accuracy, now - ageSeconds * 1_000_000_000L)
    private val policy = LocationPolicy()
    @Test fun permissionsDistinguishAllStates() {
        assertEquals(LocationPermission.PRECISE, LocationPermission.from(true, true))
        assertEquals(LocationPermission.APPROXIMATE, LocationPermission.from(false, true))
        assertEquals(LocationPermission.DENIED, LocationPermission.from(false, false))
    }
    @Test fun recentApproximateBeatsStalePrecise() {
        val recent = fix(1, 600f)
        val state = policy.evaluate(LocationPermission.PRECISE, true, listOf(fix(90, 1f), recent), now)
        assertEquals(recent, state.usable); assertEquals(LocationStatus.APPROXIMATE, state.status)
    }
    @Test fun coarsePermissionRemainsApproximateEvenWithAccurateFix() {
        assertEquals(LocationStatus.APPROXIMATE, policy.evaluate(LocationPermission.APPROXIMATE, true, listOf(fix(1)), now).status)
    }
    @Test fun expiredFixNeverCurrent() {
        val state = policy.evaluate(LocationPermission.PRECISE, true, listOf(fix(31)), now)
        assertEquals(LocationStatus.STALE, state.status); assertNull(state.usable)
    }
    @Test fun noProviderNoPermissionAndNoFixAreDistinct() {
        assertEquals(LocationStatus.DENIED, policy.evaluate(LocationPermission.DENIED, true, listOf(fix(1)), now).status)
        assertEquals(LocationStatus.PROVIDER_DISABLED, policy.evaluate(LocationPermission.PRECISE, false, listOf(fix(1)), now).status)
        assertEquals(LocationStatus.UNAVAILABLE, policy.evaluate(LocationPermission.PRECISE, true, emptyList(), now).status)
    }
    @Test fun invalidAccuracyCoordinatesAndFutureTimestampsRejected() {
        val invalid = listOf(fix(1, Float.NaN), fix(1, -1f), fix(-1), fix(1).copy(coordinate = Coordinate(91.0, 0.0)))
        assertNull(policy.evaluate(LocationPermission.PRECISE, true, invalid, now).usable)
    }
    @Test fun ageThresholdIsConfigurableAndMonotonic() {
        assertEquals(2_000L, policy.ageMillis(fix(2), now))
        assertNull(LocationPolicy(maxAgeMillis = 1_000).evaluate(LocationPermission.PRECISE, true, listOf(fix(2)), now).usable)
    }
    @Test fun denialThenGrantResumePauseAndRecreationOwnOneRegistration() {
        var active = 0
        var starts = 0
        val session = TrackingSession({ active++; starts++ }, { active-- })
        session.update(true, LocationPermission.DENIED); assertEquals(0, active)
        session.update(true, LocationPermission.APPROXIMATE); session.update(true, LocationPermission.APPROXIMATE)
        assertEquals(1, active); assertEquals(1, starts)
        session.update(false, LocationPermission.APPROXIMATE); assertEquals(0, active)
        session.update(true, LocationPermission.PRECISE); assertEquals(1, active)
        session.close(); session.close(); assertEquals(0, active)
        val recreated = TrackingSession({ active++ }, { active-- })
        recreated.update(true, LocationPermission.PRECISE); assertEquals(1, active)
        recreated.close(); assertEquals(0, active)
    }
}
