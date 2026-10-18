package com.application.optimizedevacuaid.core

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface RequestState<out T> {
    data object Ready : RequestState<Nothing>
    data object Loading : RequestState<Nothing>
    data class Success<T>(val value: T) : RequestState<T>
    data object Failure : RequestState<Nothing>
    data object Cancelled : RequestState<Nothing>
}

/** Screen-owned request state. Timing and Android rendering are separate concerns. */
class FeatureRequest<T>(private val scope: CoroutineScope, private val load: suspend () -> T) {
    private val mutableState = MutableStateFlow<RequestState<T>>(RequestState.Ready)
    val state: StateFlow<RequestState<T>> = mutableState
    private var generation = 0L
    private var job: Job? = null

    fun start(): Boolean {
        if (mutableState.value == RequestState.Loading) return false
        val ticket = ++generation
        mutableState.value = RequestState.Loading
        job = scope.launch {
            try {
                val value = load()
                ensureActive()
                if (ticket == generation) mutableState.value = RequestState.Success(value)
            } catch (cancelled: CancellationException) {
                if (ticket == generation) mutableState.value = RequestState.Cancelled
                throw cancelled
            } catch (_: Exception) {
                if (ticket == generation) mutableState.value = RequestState.Failure
            }
        }
        return true
    }
    fun cancel() {
        generation++
        job?.cancel(); job = null
        mutableState.value = RequestState.Cancelled
    }
}
