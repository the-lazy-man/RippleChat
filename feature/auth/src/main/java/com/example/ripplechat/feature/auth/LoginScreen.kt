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
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.ripplechat.core.ui.components.RipplePrimaryButton
import com.example.ripplechat.core.ui.components.RippleTextField

@Composable
fun LoginScreen(navController: NavController, viewModel: AuthViewModel = hiltViewModel()) {
    val state by viewModel.loginState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var username by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var rememberMe by remember { mutableStateOf(true) }

    var usernameError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    val savedCreds by viewModel.savedCredentials.collectAsState(initial = null)

    LaunchedEffect(savedCreds) {
        savedCreds?.let { (savedUsername, savedPass) ->
            if (!savedUsername.isNullOrBlank()) username = savedUsername
            if (!savedPass.isNullOrBlank()) pass = savedPass
        }
    }

    LaunchedEffect(username) {
        usernameError = when {
            username.isBlank() -> null
            username.length < 2 -> "Username must be at least 2 characters"
            else -> null
        }
    }
    LaunchedEffect(pass) {
        passwordError = when {
            pass.isBlank() -> null
            pass.length < 6 -> "Password must be at least 6 characters"
            else -> null
        }
    }

    LaunchedEffect(state) {
        when (state) {
            is AuthState.Success -> {
                snackbarHostState.showSnackbar("Login successful!")
                navController.navigate(Destination.Dashboard.route) {
                    popUpTo(Destination.Login.route) { inclusive = true }
                }
                viewModel.clearLoginState()
            }
            is AuthState.Error -> {
                snackbarHostState.showSnackbar((state as AuthState.Error).message)
                viewModel.clearLoginState()
            }
            else -> {}
        }
    }

    val isFormValid = username.isNotBlank() && pass.isNotBlank() &&
            usernameError == null && passwordError == null

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(Modifier.height(48.dp))
        AuthHeader(
            title = "Welcome back",
            subtitle = "Sign in to keep the conversation going"
        )
        Spacer(Modifier.height(32.dp))

        RippleTextField(
            value = username,
            onValueChange = { username = it },
            label = "Username",
            errorText = usernameError
        )
        Spacer(Modifier.height(12.dp))

        RippleTextField(
            value = pass,
            onValueChange = { pass = it },
            label = "Password",
            isPassword = true,
            keyboardType = KeyboardType.Password,
            errorText = passwordError
        )

        // Remember me + forgot password row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = rememberMe, onCheckedChange = { rememberMe = it })
                Text("Remember me", style = MaterialTheme.typography.bodyMedium)
            }
            TextButton(onClick = {
                scope.launch { snackbarHostState.showSnackbar("Password reset is coming soon") }
            }) {
                Text("Forgot password?")
            }
        }

        Spacer(Modifier.height(8.dp))

        RipplePrimaryButton(
            text = "Log in",
            onClick = { if (isFormValid) viewModel.login(username.trim(), pass.trim()) },
            enabled = isFormValid,
            loading = state == AuthState.Loading
        )

        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Don't have an account?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { navController.navigate(Destination.Signup.route) }) {
                Text("Create one")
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
