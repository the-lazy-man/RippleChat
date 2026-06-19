package com.example.ripplechat.core.common.event

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * One-shot UI effects a ViewModel fires at the screen — things that should happen
 * exactly once (a toast/snackbar, a navigation) rather than be re-rendered from
 * state. Unlike a `StateFlow`, these are not replayed on recomposition or config
 * change, which avoids duplicate toasts.
 *
 * Features can model their own navigation effects; these cover the common cases.
 */
sealed interface UiEvent {
    /** Show a transient, informational message (snackbar/toast). */
    data class ShowMessage(val message: String) : UiEvent

    /** Show a transient error message. */
    data class ShowError(val message: String) : UiEvent

    /** Pop the current destination. */
    data object NavigateBack : UiEvent
}

/**
 * Tiny helper a ViewModel keeps privately to emit one-shot [events]. Backed by a
 * buffered [Channel] so emissions are never dropped and are delivered to a single
 * collector (the screen). Expose [events] publicly; keep the emitter private.
 *
 * ```
 * private val emitter = EventEmitter<UiEvent>()
 * val events = emitter.events
 * // …
 * emitter.tryEmit(UiEvent.ShowError("Upload failed"))
 * ```
 */
class EventEmitter<T> {
    private val channel = Channel<T>(Channel.BUFFERED)

    /** Cold flow of emitted events; collect once from the screen. */
    val events: Flow<T> = channel.receiveAsFlow()

    /** Emit from a coroutine (suspends only if the buffer is full). */
    suspend fun emit(event: T) = channel.send(event)

    /** Emit from non-suspending code (callbacks, listeners). */
    fun tryEmit(event: T) { channel.trySend(event) }
}
