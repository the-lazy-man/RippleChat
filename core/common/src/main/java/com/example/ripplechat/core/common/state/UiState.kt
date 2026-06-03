package com.example.ripplechat.core.common.state

/**
 * The single immutable state a screen's ViewModel exposes via one StateFlow.
 *
 * Screens render exactly one of these branches, which keeps loading / empty /
 * error / content handling exhaustive at the call site (`when (state)`).
 * For screens whose content is itself a rich object, prefer a dedicated
 * `data class XxxUiState` and keep [UiState] for simple list/detail fetches.
 */
sealed interface UiState<out T> {

    /** Initial / in-flight load with no data yet to show. */
    data object Loading : UiState<Nothing>

    /** Loaded successfully but the payload is logically empty (show empty-state CTA). */
    data object Empty : UiState<Nothing>

    /** Loaded successfully with [data]. */
    data class Success<out T>(val data: T) : UiState<T>

    /** Load failed; [message] is user-presentable and [onRetry] may be wired to a button. */
    data class Error(val message: String, val cause: Throwable? = null) : UiState<Nothing>
}
