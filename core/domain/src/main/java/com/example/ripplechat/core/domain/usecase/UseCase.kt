package com.example.ripplechat.core.domain.usecase

import com.example.ripplechat.core.common.dispatcher.DispatcherProvider
import com.example.ripplechat.core.common.result.DataResult
import com.example.ripplechat.core.common.result.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

/** Marker for use cases that take no parameters: `useCase(NoParams)`. */
object NoParams

/**
 * Base class for a one-shot suspending use case.
 *
 * Executes [execute] on the IO dispatcher and wraps the outcome in [DataResult],
 * mapping any thrown exception to [DataResult.Error] in one place so callers
 * (ViewModels) never deal with raw exceptions. Cooperative cancellation is
 * preserved by rethrowing [CancellationException].
 *
 * @param P input parameter type (use [NoParams] when none).
 * @param R success payload type.
 */
abstract class UseCase<in P, R>(private val dispatchers: DispatcherProvider) {

    suspend operator fun invoke(params: P): DataResult<R> =
        try {
            withContext(dispatchers.io) { DataResult.Success(execute(params)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            DataResult.Error(e.toUserMessage(), e)
        }

    /** Implement the actual work here; runs on [DispatcherProvider.io]. */
    protected abstract suspend fun execute(params: P): R
}
