package com.example.ripplechat.core.domain.usecase.auth

import com.example.ripplechat.core.common.dispatcher.DispatcherProvider
import com.example.ripplechat.core.domain.repository.AuthRepository
import com.example.ripplechat.core.domain.usecase.FlowUseCase
import com.example.ripplechat.core.domain.usecase.NoParams
import com.example.ripplechat.core.domain.usecase.UseCase
import javax.inject.Inject

/**
 * Use cases backing the auth screens. [AuthViewModel] depends only on these; input
 * validation stays in the ViewModel (presentation concern), while the actual
 * auth/Firestore orchestration lives behind [AuthRepository].
 */

class LoginUseCase @Inject constructor(
    private val repo: AuthRepository,
    dispatchers: DispatcherProvider
) : UseCase<LoginUseCase.Params, Unit>(dispatchers) {
    data class Params(val identifier: String, val password: String)
    override suspend fun execute(params: Params) = repo.login(params.identifier, params.password)
}

class SignupUseCase @Inject constructor(
    private val repo: AuthRepository,
    dispatchers: DispatcherProvider
) : UseCase<SignupUseCase.Params, Unit>(dispatchers) {
    data class Params(val name: String, val email: String, val password: String)
    override suspend fun execute(params: Params) = repo.signup(params.name, params.email, params.password)
}

/** Stream the remembered (username, password) credentials for prefilling login. */
class ObserveSavedCredentialsUseCase @Inject constructor(
    private val repo: AuthRepository,
    dispatchers: DispatcherProvider
) : FlowUseCase<NoParams, Pair<String?, String?>>(dispatchers) {
    override fun execute(params: NoParams) = repo.savedCredentials
}
