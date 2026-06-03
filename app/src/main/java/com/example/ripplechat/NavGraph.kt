package com.example.ripplechat

import androidx.navigation.navDeepLink
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.runtime.LaunchedEffect
import com.example.ripplechat.app.ui.screens.auth.LoginScreen
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import com.example.ripplechat.app.ui.screens.auth.SignupScreen
import com.example.ripplechat.app.ui.screens.splash.SplashScreen
import com.example.ripplechat.app.ui.chat.ChatScreen
import com.example.ripplechat.app.ui.screens.dashboard.DashboardScreen
import com.example.ripplechat.app.ui.status.MyStatusViewerScreen
import com.example.ripplechat.app.ui.status.OthersStatusViewerScreen
import com.example.ripplechat.navigation.Destination

/**
 * Single navigation host for the whole app.
 *
 * Auth (splash/login/signup) lives in its own nested [Destination.AUTH_GRAPH];
 * the rest are top-level destinations. Routes are sourced from [Destination] so
 * there are no stringly-typed routes here or at call sites. Deep link
 * (`ripplechat://chat/...`) and FCM chat navigation are preserved.
 */
@Composable
fun NavGraph(navController: NavHostController) {
    NavHost(navController, startDestination = Destination.AUTH_GRAPH) {

        // ---- Auth graph (shown while logged out) ----
        navigation(startDestination = Destination.Splash.route, route = Destination.AUTH_GRAPH) {
            composable(Destination.Splash.route) { SplashScreen(navController) }
            composable(Destination.Login.route) { LoginScreen(navController) }
            composable(Destination.Signup.route) { SignupScreen(navController) }
        }

        // ---- Dashboard (top-level home: Chats / Updates / Profile tabs) ----
        // New Group is a bottom sheet hosted inside DashboardScreen, not a destination.
        composable(Destination.Dashboard.route) { DashboardScreen(navController) }

        // ---- Chat (1:1 / group) ----
        // Container-transform-style open: the chat scales up and fades in, and
        // scales/fades back out on pop. Approximates a shared-element open without
        // the cross-destination wiring (true shared element is a later step).
        composable(
            route = Destination.Chat.route,
            enterTransition = { fadeIn(tween(220)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)) },
            popExitTransition = { fadeOut(tween(180)) + scaleOut(targetScale = 0.92f, animationSpec = tween(180)) }
        ) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getString(Destination.Chat.ARG_CHAT_ID) ?: ""
            val peerUid = backStackEntry.arguments?.getString(Destination.Chat.ARG_PEER_UID) ?: ""
            val peerName = backStackEntry.arguments?.getString(Destination.Chat.ARG_PEER_NAME) ?: ""
            ChatScreen(
                navController = navController,
                chatId = chatId,
                peerUid = peerUid,
                peerName = peerName
            )
        }

        // ---- Deep link entry point: ripplechat://chat/{peerUid}/{peerName} ----
        composable(
            route = Destination.DeepLinkChat.route,
            deepLinks = listOf(navDeepLink { uriPattern = Destination.DeepLinkChat.URI_PATTERN }),
            enterTransition = { fadeIn(tween(220)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)) },
            popExitTransition = { fadeOut(tween(180)) + scaleOut(targetScale = 0.92f, animationSpec = tween(180)) }
        ) { backStackEntry ->
            val peerUid = backStackEntry.arguments?.getString(Destination.DeepLinkChat.ARG_PEER_UID) ?: ""
            val peerName = backStackEntry.arguments?.getString(Destination.DeepLinkChat.ARG_PEER_NAME) ?: ""
            val currentUid = FirebaseAuth.getInstance().currentUser?.uid

            if (currentUid != null) {
                val chatId = if (currentUid < peerUid) "$currentUid-$peerUid" else "$peerUid-$currentUid"
                ChatScreen(
                    navController = navController,
                    chatId = chatId,
                    peerUid = peerUid,
                    peerName = peerName
                )
            } else {
                LaunchedEffect(Unit) {
                    navController.navigate(Destination.Login.route) { popUpTo(0) }
                }
            }
        }

        // ---- Status viewers ----
        composable(Destination.MyStatusViewer.route) {
            MyStatusViewerScreen(navController = navController)
        }
        composable(Destination.StatusViewer.route) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString(Destination.StatusViewer.ARG_USER_ID) ?: ""
            OthersStatusViewerScreen(navController = navController, userId = userId)
        }
    }
}
