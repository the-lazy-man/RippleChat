package com.example.ripplechat.core.common.dispatcher

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Indirection over [Dispatchers] so use cases and ViewModels can be unit-tested
 * with a deterministic (e.g. `StandardTestDispatcher`) scheduler instead of the
 * real thread pools. Inject this rather than referencing [Dispatchers] directly.
 */
interface DispatcherProvider {
    /** For CPU-bound work. */
    val default: CoroutineDispatcher

    /** For disk/network IO (Firestore, Room, Retrofit, Cloudinary). */
    val io: CoroutineDispatcher

    /** For main-thread / UI work. */
    val main: CoroutineDispatcher
}

/** Production implementation backed by the real [Dispatchers]. */
class DefaultDispatcherProvider : DispatcherProvider {
    override val default: CoroutineDispatcher = Dispatchers.Default
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val main: CoroutineDispatcher = Dispatchers.Main
}
