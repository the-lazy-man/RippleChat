package com.example.ripplechat.app.ui.screens.splash
import com.example.ripplechat.core.common.navigation.Destination

import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.ripplechat.MainActivity
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(navController: NavController) {
    val scale = remember { Animatable(0.6f) }

    val hasPendingNavigation = (navController.context as MainActivity)
        .hasPendingNotificationNavigation

    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
        )
        delay(800)

        if (!hasPendingNavigation) {
            val viewModel = SplashViewModel()
            val isLoggedIn = viewModel.isUserLoggedIn()

            if (isLoggedIn) {
                navController.navigate(Destination.Dashboard.route) {
                    popUpTo(Destination.Splash.route) { inclusive = true }
                }
            } else {
                navController.navigate(Destination.Login.route) {
                    popUpTo(Destination.Splash.route) { inclusive = true }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = "RippleChat",
            fontSize = 40.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.scale(scale.value)
        )
    }
}
