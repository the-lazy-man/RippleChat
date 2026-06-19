package com.example.ripplechat.core.domain.usecase.profile

import com.example.ripplechat.core.common.dispatcher.DispatcherProvider
import com.example.ripplechat.core.domain.model.User
import com.example.ripplechat.core.domain.repository.ProfileRepository
import com.example.ripplechat.core.domain.usecase.FlowUseCase
import com.example.ripplechat.core.domain.usecase.UseCase
import javax.inject.Inject

/**
 * Use cases backing the Profile screen. [ProfileViewModel] depends only on these,
 * never on Firestore directly.
 */

class ObserveProfileUseCase @Inject constructor(
    private val repo: ProfileRepository,
    dispatchers: DispatcherProvider
) : FlowUseCase<String, User>(dispatchers) {
    override fun execute(params: String) = repo.observeProfile(params)
}

class UpdateNameUseCase @Inject constructor(
    private val repo: ProfileRepository,
    dispatchers: DispatcherProvider
) : UseCase<UpdateNameUseCase.Params, Unit>(dispatchers) {
    data class Params(val uid: String, val name: String)
    override suspend fun execute(params: Params) = repo.updateName(params.uid, params.name)
}

class UpdateUpiIdUseCase @Inject constructor(
    private val repo: ProfileRepository,
    dispatchers: DispatcherProvider
) : UseCase<UpdateUpiIdUseCase.Params, Unit>(dispatchers) {
    data class Params(val uid: String, val upiId: String)
    override suspend fun execute(params: Params) = repo.updateUpiId(params.uid, params.upiId)
}

class UpdateProfileImageUrlUseCase @Inject constructor(
    private val repo: ProfileRepository,
    dispatchers: DispatcherProvider
) : UseCase<UpdateProfileImageUrlUseCase.Params, Unit>(dispatchers) {
    data class Params(val uid: String, val url: String)
    override suspend fun execute(params: Params) = repo.updateProfileImageUrl(params.uid, params.url)
}
