package com.example.ripplechat.core.common.navigation

/**
 * Type-safe catalogue of every navigation destination in the app.
 *
 * Each destination owns its [route] template; parameterised destinations expose
 * `create(...)` builders (so call sites never hand-format route strings) and
 * `ARG_*` constants for reading [androidx.navigation.NavBackStackEntry] arguments.
 *
 * Real navigation destinations are intentionally limited to: Auth (splash/login/
 * signup), Dashboard, Chat (1:1 + group) and the Status viewers. Overlay surfaces
 * (New Group, status upload, AI assistant, group info, QR, attachment picker,
 * profile edit, location preview) are dialogs/bottom sheets, not destinations.
 */
sealed interface Destination {
    val route: String

    // ---- Auth graph ----
    data object Splash : Destination { override val route = "splash" }
    data object Login : Destination { override val route = "login" }
    data object Signup : Destination { override val route = "signup" }

    // ---- Main destinations ----
    data object Dashboard : Destination { override val route = "dashboard" }

    /** The current user's own status viewer. */
    data object MyStatusViewer : Destination { override val route = "my_status_viewer" }

    /** A contact's status viewer. */
    data object StatusViewer : Destination {
        const val ARG_USER_ID = "userId"
        override val route = "status_viewer/{$ARG_USER_ID}"
        fun create(userId: String) = "status_viewer/$userId"
    }

    /** 1:1 or group chat. For groups, [peerUid] is "group" and [peerName] the group name. */
    data object Chat : Destination {
        const val ARG_CHAT_ID = "chatId"
        const val ARG_PEER_UID = "peerUid"
        const val ARG_PEER_NAME = "peerName"
        override val route = "chat/{$ARG_CHAT_ID}/{$ARG_PEER_UID}/{$ARG_PEER_NAME}"
        fun create(chatId: String, peerUid: String, peerName: String) =
            "chat/$chatId/$peerUid/$peerName"
    }

    /** External deep link entry point: `ripplechat://chat/{peerUid}/{peerName}`. */
    data object DeepLinkChat : Destination {
        const val ARG_PEER_UID = "peerUid"
        const val ARG_PEER_NAME = "peerName"
        override val route = "deeplink_chat/{$ARG_PEER_UID}/{$ARG_PEER_NAME}"
        const val URI_PATTERN = "ripplechat://chat/{$ARG_PEER_UID}/{$ARG_PEER_NAME}"
    }

    companion object {
        /** Nested graph that hosts splash/login/signup while logged out. */
        const val AUTH_GRAPH = "auth_graph"
    }
}
