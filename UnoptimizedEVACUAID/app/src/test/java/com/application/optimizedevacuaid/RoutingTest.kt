package com.application.optimizedevacuaid

import com.application.optimizedevacuaid.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import java.net.SocketTimeoutException

@OptIn(ExperimentalCoroutinesApi::class)
class RoutingTest {
    private val origin = Coordinate(14.39, 121.043)
    private val end = Coordinate(14.392, 121.044)
    private val valid = """{"code":"Ok","routes":[{"distance":300.5,"geometry":{"type":"LineString","coordinates":[[121.043,14.39],[121.043,14.391],[121.044,14.392]]}}]}"""
    private fun input(id: String = "1", visible: Boolean = true, start: Coordinate? = origin) = RouteInput(visible, start, id, end)

    @Test fun validGeometryPreserved() {
        val result = parseOsrm(valid) as RouteResult.Success
        assertEquals(3, result.points.size)
        assertEquals(origin, result.points.first())
        assertEquals(300.5, result.distanceMeters, 0.0)
    }
    @Test fun malformedMissingInvalidAndEmptyGeometryAreUnavailable() {
        listOf("not json", "{}", """{"code":"NoRoute","routes":[]}""",
            valid.replace("LineString", "Point"), valid.replace("300.5", "-1"),
            valid.replace("300.5", "0"), valid.replace("300.5", "\"NaN\""),
            valid.replace("300.5", "\"300.5\""), valid.replace("121.043,14.39", "\"121.043\",14.39"),
            valid.replace("300.5", "1e999"), valid.replace("coordinates", "missing"),
            valid.replace("121.043,14.39", "121.043,91.0"),
            """{"code":"Ok","routes":[{"distance":1,"geometry":{"type":"LineString","coordinates":[[1,1],[1,1]]}}]}"""
        ).forEach { assertSame(it, RouteResult.Unavailable, parseOsrm(it)) }
    }
    @Test fun httpFailureTimeoutAndOfflineNeverFabricateRoutes() = runTest {
        for (transport in listOf(RouteTransport { HttpResponse(503, valid) },
            RouteTransport { throw SocketTimeoutException() }, RouteTransport { throw java.io.IOException("offline") },
            RouteTransport { HttpResponse(200, "{") })) {
            assertSame(RouteResult.Unavailable, OsrmRouteSource(transport).fetch(origin, end))
        }
    }
    @Test fun secondaryServiceCanRecover() = runTest {
        var calls = 0
        val result = OsrmRouteSource(RouteTransport { calls++; HttpResponse(if (calls == 1) 503 else 200, valid) }).fetch(origin, end)
        assertTrue(result is RouteResult.Success); assertEquals(2, calls)
    }
    @Test fun cancellationIsRethrownWithoutFallback() = runTest {
        var calls = 0
        try {
            OsrmRouteSource(RouteTransport { calls++; throw CancellationException("cancel") }).fetch(origin, end)
            fail("Expected cancellation")
        } catch (_: CancellationException) { assertEquals(1, calls) }
    }
    @Test fun hiddenRoutesAndMissingPositionsMakeNoRequests() = runTest {
        val c = RouteController(this, RouteSource { _, _ -> error("must not fetch") }, { 0 })
        c.update(input(visible = false)); c.update(input(start = null)); runCurrent()
        assertEquals(0, c.requestCount); assertSame(RouteState.NeedsLocation, c.state.value)
    }
    @Test fun identicalAndSmallMovesReuseButDestinationAndExpiryRefresh() = runTest {
        var now = 0L
        val c = RouteController(this, RouteSource { _, _ -> parseOsrm(valid) }, { now })
        c.update(input()); runCurrent()
        repeat(20) { now += 1_000; c.update(input(start = Coordinate(14.39001, 121.043))) }
        assertEquals(1, c.requestCount)
        c.update(input("2")); runCurrent(); assertEquals(2, c.requestCount)
        now += 60_000; c.update(input("2")); runCurrent(); assertEquals(3, c.requestCount)
        c.update(input("2"), refresh = true); runCurrent(); assertEquals(4, c.requestCount)
        c.update(input("2", start = Coordinate(14.391, 121.043))); runCurrent()
        assertEquals(5, c.requestCount)
    }
    @Test fun failuresRetryOnlyAfterBackoffAndHideInvalidatesCache() = runTest {
        var now = 0L
        val c = RouteController(this, RouteSource { _, _ -> RouteResult.Unavailable }, { now })
        c.update(input()); runCurrent()
        now = 14_999; c.update(input()); assertEquals(1, c.requestCount)
        now = 15_000; c.update(input()); runCurrent(); assertEquals(2, c.requestCount)
        c.update(input(visible = false)); assertSame(RouteState.Hidden, c.state.value)
        c.update(input()); runCurrent(); assertEquals(3, c.requestCount)
    }
    @Test fun lateNonCooperativeResponseCannotReplaceNewSelection() = runTest {
        var calls = 0
        val c = RouteController(this, RouteSource { _, _ ->
            if (++calls == 1) withContext(NonCancellable) { delay(100); parseOsrm(valid) }
            else RouteResult.Unavailable
        }, { testScheduler.currentTime })
        c.update(input()); runCurrent()
        c.update(input("2")); runCurrent()
        advanceUntilIdle()
        assertSame(RouteState.Unavailable, c.state.value)
    }
    @Test fun closingCancelsPendingAndRemovesGeometry() = runTest {
        val c = RouteController(this, RouteSource { _, _ -> delay(100); parseOsrm(valid) }, { 0 })
        c.update(input()); runCurrent(); c.close(); advanceUntilIdle()
        assertSame(RouteState.Hidden, c.state.value)
    }
    @Test fun deterministicRequestReplay() = runTest {
        var now = 0L
        val c = RouteController(this, RouteSource { _, _ -> parseOsrm(valid) }, { now })
        // Original effect calls once for every distinct location update even when hidden.
        val updates = (0 until 40).map { Coordinate(14.39 + it * 0.000001, 121.043) }
        updates.forEachIndexed { i, fix ->
            now = i * 1_000L
            c.update(input(visible = i >= 20, start = fix)); runCurrent()
        }
        assertEquals(1, c.requestCount)
        println("REQUEST_POLICY_REPLAY input_updates=40 original_effect_dispatches=40 remediated_dispatches=${c.requestCount} fixture=40-small-moves-v1")
    }
}
