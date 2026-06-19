package com.example.ripplechat.core.domain.usecase.status

import com.example.ripplechat.core.common.dispatcher.DispatcherProvider
import com.example.ripplechat.core.domain.model.Status
import com.example.ripplechat.core.domain.repository.StatusRepository
import com.example.ripplechat.core.domain.usecase.FlowUseCase
import com.example.ripplechat.core.domain.usecase.UseCase
import javax.inject.Inject

/**
 * Use cases backing the Status feature. [StatusVM] depends only on these, never on
 * [StatusRepository] or any data source directly.
 */

/** Stream the listed users' statuses, keyed by uid. */
class ObserveStatusesUseCase @Inject constructor(
    private val repo: StatusRepository,
    dispatchers: DispatcherProvider
) : FlowUseCase<List<String>, Map<String, List<Status>>>(dispatchers) {
    override fun execute(params: List<String>) = repo.observeStatuses(params)
}

class AddStatusUseCase @Inject constructor(
    private val repo: StatusRepository,
    dispatchers: DispatcherProvider
) : UseCase<AddStatusUseCase.Params, Unit>(dispatchers) {
    data class Params(val myUid: String, val status: Status)
    override suspend fun execute(params: Params) = repo.addStatus(params.myUid, params.status)
}

class DeleteStatusUseCase @Inject constructor(
    private val repo: StatusRepository,
    dispatchers: DispatcherProvider
) : UseCase<DeleteStatusUseCase.Params, Unit>(dispatchers) {
    data class Params(val myUid: String, val statusId: String)
    override suspend fun execute(params: Params) = repo.deleteStatus(params.myUid, params.statusId)
}

class DeleteStatusMediaUseCase @Inject constructor(
    private val repo: StatusRepository,
    dispatchers: DispatcherProvider
) : UseCase<DeleteStatusMediaUseCase.Params, Unit>(dispatchers) {
    data class Params(val mediaUrl: String, val resourceType: String)
    override suspend fun execute(params: Params) = repo.deleteStatusMedia(params.mediaUrl, params.resourceType)
}

class UpdateStatusUseCase @Inject constructor(
    private val repo: StatusRepository,
    dispatchers: DispatcherProvider
) : UseCase<UpdateStatusUseCase.Params, Unit>(dispatchers) {
    data class Params(val myUid: String, val statusId: String, val updates: Map<String, Any?>)
    override suspend fun execute(params: Params) = repo.updateStatus(params.myUid, params.statusId, params.updates)
}

/** Resolve display names for a set of uids (e.g. the contacts who posted statuses). */
class GetUserNamesUseCase @Inject constructor(
    private val repo: StatusRepository,
    dispatchers: DispatcherProvider
) : UseCase<List<String>, Map<String, String>>(dispatchers) {
    override suspend fun execute(params: List<String>): Map<String, String> = buildMap {
        params.forEach { uid -> put(uid, repo.getUserName(uid)) }
    }
}
