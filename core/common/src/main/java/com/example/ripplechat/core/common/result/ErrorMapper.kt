package com.example.ripplechat.core.common.result

import java.io.IOException

/**
 * The single place that turns a raw [Throwable] into a short, user-presentable
 * message. The base use cases call this when wrapping a failure in
 * [DataResult.Error], so screens can show `error.message` verbatim and never have
 * to inspect exception types themselves.
 *
 * It maps by exception **class name** and message keywords rather than importing
 * Firebase/Retrofit types, so `:core:common` stays dependency-free while still
 * recognising the SDK errors this app actually produces (Firestore, Auth, network).
 */
fun Throwable.toUserMessage(): String {
    val name = this::class.simpleName.orEmpty()
    val raw = (message ?: "").lowercase()

    return when {
        // --- Connectivity ---------------------------------------------------
        this is IOException ||
            name.contains("UnknownHost") ||
            name.contains("Timeout") ||
            name.contains("FirebaseNetwork") ||
            raw.contains("unavailable") ||
            raw.contains("network") ->
            "No internet connection. Please check your network and try again."

        // --- Firestore ------------------------------------------------------
        raw.contains("permission_denied") || raw.contains("permission denied") ->
            "You don't have permission to do that."
        raw.contains("not_found") || raw.contains("no document") ->
            "That item no longer exists."
        name.contains("FirebaseFirestore") ->
            "Couldn't reach the server. Please try again."

        // --- Auth -----------------------------------------------------------
        name.contains("InvalidUser") || raw.contains("no user record") ->
            "No account found for those details."
        name.contains("InvalidCredentials") || raw.contains("password is invalid") ->
            "Incorrect email or password."
        name.contains("UserCollision") || raw.contains("already in use") ->
            "An account with those details already exists."
        name.contains("FirebaseAuth") ->
            "Authentication failed. Please try again."

        // --- Fallback -------------------------------------------------------
        message.isNullOrBlank() -> "Something went wrong. Please try again."
        else -> message!!
    }
}
