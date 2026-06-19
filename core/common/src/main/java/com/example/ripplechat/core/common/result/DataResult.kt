package com.example.ripplechat.core.common.result

/**
 * A discriminated result type for the data/domain layers.
 *
 * Unlike the platform [kotlin.Result], this models the three states a repository
 * call can be in while still being safe to pass across layers, and it carries a
 * human-readable [Error.message] so the presentation layer never has to inspect
 * raw exceptions. Map failures to user-facing copy in **one** place (the data
 * layer) and surface [Error] up through use cases unchanged.
 */
sealed interface DataResult<out T> {

    /** The call completed successfully with [data]. */
    data class Success<out T>(val data: T) : DataResult<T>

    /**
     * The call failed. [message] is already user-presentable; [cause] is retained
     * for logging/telemetry only and should not be shown to users.
     */
    data class Error(val message: String, val cause: Throwable? = null) : DataResult<Nothing>

    /** The call is in flight. Optional — many one-shot calls never emit this. */
    data object Loading : DataResult<Nothing>
}

/** Returns the success payload or `null` for any non-success state. */
fun <T> DataResult<T>.getOrNull(): T? = (this as? DataResult.Success)?.data

/** Maps the success payload, leaving [DataResult.Error]/[DataResult.Loading] untouched. */
inline fun <T, R> DataResult<T>.map(transform: (T) -> R): DataResult<R> = when (this) {
    is DataResult.Success -> DataResult.Success(transform(data))
    is DataResult.Error -> this
    DataResult.Loading -> DataResult.Loading
}

/** Runs [block] only on success. Returns the receiver to allow chaining. */
inline fun <T> DataResult<T>.onSuccess(block: (T) -> Unit): DataResult<T> {
    if (this is DataResult.Success) block(data)
    return this
}

/** Runs [block] only on failure. Returns the receiver to allow chaining. */
inline fun <T> DataResult<T>.onError(block: (String, Throwable?) -> Unit): DataResult<T> {
    if (this is DataResult.Error) block(message, cause)
    return this
}
