package com.example.ripplechat.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ripplechat.core.common.result.getOrNull
import com.example.ripplechat.core.common.result.onError
import com.example.ripplechat.core.common.result.onSuccess
import com.example.ripplechat.core.domain.usecase.NoParams
import com.example.ripplechat.core.domain.usecase.auth.LoginUseCase
import com.example.ripplechat.core.domain.usecase.auth.ObserveSavedCredentialsUseCase
import com.example.ripplechat.core.domain.usecase.auth.SignupUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    object Success : AuthState()
    data class Error(val message: String) : AuthState()
}
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val signupUseCase: SignupUseCase,
    observeSavedCredentials: ObserveSavedCredentialsUseCase
) : ViewModel() {

    private val _loginState = MutableStateFlow<AuthState>(AuthState.Idle)
    val loginState = _loginState.asStateFlow()

    private val _signupState = MutableStateFlow<AuthState>(AuthState.Idle)
    val signupState = _signupState.asStateFlow()

    /** Remembered (username, password) for prefilling the login form. */
    val savedCredentials: Flow<Pair<String?, String?>> =
        observeSavedCredentials(NoParams).map { it.getOrNull() ?: (null to null) }

    fun login(username: String, password: String) {
        if (username.isBlank()) {
            _loginState.value = AuthState.Error("Username cannot be empty")
            return
        }
        if (password.isBlank()) {
            _loginState.value = AuthState.Error("Password cannot be empty")
            return
        }

        _loginState.value = AuthState.Loading

        viewModelScope.launch {
            loginUseCase(LoginUseCase.Params(username, password))
                .onSuccess { _loginState.value = AuthState.Success }
                .onError { msg, _ -> _loginState.value = AuthState.Error(msg) }
        }
    }


    fun signup(name: String, email: String, password: String) {
        // Input validation
        val validationError = validateSignupInput(name, email, password)
        if (validationError != null) {
            _signupState.value = AuthState.Error(validationError)
            return
        }

        _signupState.value = AuthState.Loading

        viewModelScope.launch {
            signupUseCase(SignupUseCase.Params(name, email, password))
                .onSuccess { _signupState.value = AuthState.Success }
                .onError { msg, _ -> _signupState.value = AuthState.Error(msg) }
        }
    }

    private fun validateSignupInput(name: String, email: String, password: String): String? {
        return when {
            name.isBlank() -> "Name cannot be empty"
            name.length < 2 -> "Name must be at least 2 characters"
            name.length > 30 -> "Name must be less than 30 characters"

            email.isBlank() -> "Email cannot be empty"
            !isValidEmail(email) -> "Please enter a valid email address"

            password.isBlank() -> "Password cannot be empty"
            password.length < 6 -> "Password must be at least 6 characters"
            password.length > 128 -> "Password is too long"

            else -> null // All validations passed
        }
    }

    private fun isValidEmail(email: String): Boolean {
        return android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    }

    fun clearLoginState() { _loginState.value = AuthState.Idle }
    fun clearSignupState() { _signupState.value = AuthState.Idle }
}
