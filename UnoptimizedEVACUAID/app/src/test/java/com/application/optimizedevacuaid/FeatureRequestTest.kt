package com.application.optimizedevacuaid

import com.application.optimizedevacuaid.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FeatureRequestTest {
    @Test fun openingIsSetupAndProcessingRejectsDuplicateSubmission() = runTest {
        var calls = 0
        val result = CompletableDeferred<SosResult>()
        val request = FeatureRequest(this) { calls++; result.await() }
        assertSame(RequestState.Ready, request.state.value); assertEquals(0, calls)
        assertTrue(request.start()); assertFalse(request.start())
        assertSame(RequestState.Loading, request.state.value)
        runCurrent(); assertEquals(1, calls)
        result.complete(SosResult.LocalCompleted); runCurrent()
        assertEquals(RequestState.Success(SosResult.LocalCompleted), request.state.value)
        assertTrue(request.start()); runCurrent(); assertEquals(2, calls)
    }
    @Test fun emptyIsSuccessfulDataRatherThanAnInventedEntry() = runTest {
        val request = FeatureRequest(this) { emptyList<FeatureEntry>() }
        request.start(); runCurrent()
        assertEquals(RequestState.Success(emptyList<FeatureEntry>()), request.state.value)
    }
    @Test fun failureCanBeRetriedWithoutReplacingItWithFakeContent() = runTest {
        var calls = 0
        val request = FeatureRequest(this) { if (++calls == 1) error("test source") else listOf("value") }
        request.start(); runCurrent(); assertSame(RequestState.Failure, request.state.value)
        request.start(); runCurrent(); assertEquals(RequestState.Success(listOf("value")), request.state.value)
    }
    @Test fun cancellationPropagatesAndOldNonCooperativeResultCannotReplaceNewVisit() = runTest {
        val oldResult = CompletableDeferred<String>()
        var calls = 0
        var released = false
        val request = FeatureRequest(this) {
            if (++calls == 1) withContext(NonCancellable) { oldResult.await().also { released = true } }
            else "fresh"
        }
        request.start(); runCurrent(); request.cancel()
        assertSame(RequestState.Cancelled, request.state.value)
        request.start(); runCurrent(); assertEquals(RequestState.Success("fresh"), request.state.value)
        oldResult.complete("obsolete"); runCurrent()
        assertTrue(released); assertEquals(RequestState.Success("fresh"), request.state.value)
    }
    @Test fun sourceCancellationIsNotAnErrorOrSuccess() = runTest {
        val request = FeatureRequest<String>(this) { throw CancellationException("test cancellation") }
        request.start(); runCurrent(); assertSame(RequestState.Cancelled, request.state.value)
    }
    @Test fun backendUnavailableAndTestAcknowledgementRemainDistinctFromLocalCompletion() = runTest {
        for (result in listOf(SosResult.LocalCompleted, SosResult.BackendUnavailable, SosResult.TestServerRecorded("test"))) {
            val request = FeatureRequest(this) { result }
            request.start(); runCurrent(); assertEquals(RequestState.Success(result), request.state.value)
        }
    }
}
