package com.example.ripplechat.feature.auth
import com.example.ripplechat.core.common.navigation.Destination

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.ripplechat.core.ui.components.RipplePrimaryButton
import com.example.ripplechat.core.ui.components.RippleTextField

@Composable
fun SignupScreen(
    navController: NavController,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val state by viewModel.signupState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    var nameError by remember { mutableStateOf<String?>(null) }
    var usernameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirmError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(fullName) {
        nameError = when {
            fullName.isBlank() -> null
            fullName.length < 2 -> "Name must be at least 2 characters"
            fullName.length > 30 -> "Name must be less than 30 characters"
            else -> null
        }
    }
    LaunchedEffect(username) {
        usernameError = when {
            username.isBlank() -> null
            username.length < 3 -> "Username must be at least 3 characters"
            username.any { it.isWhitespace() } -> "No spaces allowed"
            else -> null
        }
    }
    LaunchedEffect(email) {
        emailError = when {
            email.isBlank() -> null
            !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> "Please enter a valid email/phone"
            else -> null
        }
    }
    LaunchedEffect(password) {
        passwordError = when {
            password.isBlank() -> null
            password.length < 6 -> "Password must be at least 6 characters"
            password.length > 128 -> "Password is too long"
            else -> null
        }
    }
    LaunchedEffect(password, confirm) {
        confirmError = when {
            confirm.isBlank() -> null
            confirm != password -> "Passwords do not match"
            else -> null
        }
    }

    LaunchedEffect(state) {
        when (state) {
            is AuthState.Success -> {
                snackbarHostState.showSnackbar("Signup successful!")
                navController.navigate(Destination.Dashboard.route) {
                    popUpTo(Destination.Signup.route) { inclusive = true }
                }
                viewModel.clearSignupState()
            }
            is AuthState.Error -> {
                snackbarHostState.showSnackbar((state as AuthState.Error).message)
                viewModel.clearSignupState()
            }
            else -> { /* Idle / Loading */ }
        }
    }

    val isFormValid = fullName.isNotBlank() && username.isNotBlank() &&
            email.isNotBlank() && password.isNotBlank() && confirm.isNotBlank() &&
            nameError == null && usernameError == null && emailError == null &&
            passwordError == null && confirmError == null

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(40.dp))
        AuthHeader(
            title = "Create your account",
            subtitle = "Join RippleChat in a few seconds"
        )
        Spacer(Modifier.height(28.dp))

        RippleTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = "Full name",
            errorText = nameError
        )
        Spacer(Modifier.height(12.dp))

        RippleTextField(
            value = username,
            onValueChange = { username = it },
            label = "Username",
            errorText = usernameError
        )
        Spacer(Modifier.height(12.dp))

        RippleTextField(
            value = email,
            onValueChange = { email = it },
            label = "Email or phone",
            keyboardType = KeyboardType.Email,
            errorText = emailError
        )
        Spacer(Modifier.height(12.dp))

        RippleTextField(
            value = password,
            onValueChange = { password = it },
            label = "Password",
            isPassword = true,
            keyboardType = KeyboardType.Password,
            errorText = passwordError
        )
        PasswordStrengthMeter(password = password)
        Spacer(Modifier.height(12.dp))

        RippleTextField(
            value = confirm,
            onValueChange = { confirm = it },
            label = "Confirm password",
            isPassword = true,
            keyboardType = KeyboardType.Password,
            errorText = confirmError
        )
        Spacer(Modifier.height(20.dp))

        RipplePrimaryButton(
            text = "Create account",
            // NOTE: username is collected for the upcoming logic pass; signup() keeps
            // its current (name, email, password) contract for now.
            onClick = { if (isFormValid) viewModel.signup(fullName.trim(), email.trim(), password.trim()) },
            enabled = isFormValid,
            loading = state is AuthState.Loading
        )

        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Already have an account?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { navController.navigate(Destination.Login.route) }) {
                Text("Log in")
            }
        }
        Spacer(Modifier.height(24.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
