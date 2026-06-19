package com.example.ripplechat.core.domain.usecase

import com.example.ripplechat.core.common.dispatcher.DispatcherProvider
import com.example.ripplechat.core.common.result.DataResult
import com.example.ripplechat.core.common.result.toUserMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * Base class for an observable (streaming) use case.
 *
 * Wraps each emission of [execute] in [DataResult.Success], maps stream failures
 * to [DataResult.Error], and moves collection onto the IO dispatcher. Ideal for
 * Firestore/Room listeners surfaced to the presentation layer.
 *
 * @param P input parameter type (use [NoParams] when none).
 * @param R element type of the stream.
 */
abstract class FlowUseCase<in P, R>(private val dispatchers: DispatcherProvider) {

    operator fun invoke(params: P): Flow<DataResult<R>> =
        execute(params)
            .map<R, DataResult<R>> { DataResult.Success(it) }
            .catch { e -> emit(DataResult.Error(e.toUserMessage(), e)) }
            .flowOn(dispatchers.io)

    /** Implement the actual stream here; collected on [DispatcherProvider.io]. */
    protected abstract fun execute(params: P): Flow<R>
}
