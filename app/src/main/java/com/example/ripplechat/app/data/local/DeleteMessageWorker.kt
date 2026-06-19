package com.example.ripplechat.app.data.local

import android.content.Context
import com.example.ripplechat.core.common.log.AppLogger
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.ripplechat.core.data.di.ChatRepositoryEntryPoint
import com.example.ripplechat.core.data.repository.ChatRepository
import dagger.hilt.android.EntryPointAccessors

/**
 * Worker that deletes ALL messages in a chat after a scheduled delay.
 * Handles both Firestore deletion and Cloudinary media cleanup for all messages.
 */
class DeleteChatMessagesWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val TAG = "DeleteChatWorker"
        const val KEY_CHAT_ID = "chat_id"
    }

    override suspend fun doWork(): Result {
        val chatId = inputData.getString(KEY_CHAT_ID)

        if (chatId.isNullOrBlank()) {
            AppLogger.e(TAG, "Missing chatId. Cannot delete messages.")
            return Result.failure()
        }

        // Manual Hilt Retrieval (Service Locator Pattern)
        val chatRepository = try {
            EntryPointAccessors.fromApplication(
                applicationContext,
                ChatRepositoryEntryPoint::class.java
            ).chatRepository()
        } catch (e: Exception) {
            AppLogger.e(TAG, "Failed to retrieve ChatRepository via Hilt EntryPoint", e)
            return Result.failure()
        }

        return try {
            // Delete all Firestore messages + Cloudinary media for this chat
            chatRepository.deleteChatMessages(chatId)
            AppLogger.d(TAG, "All messages deleted successfully in chat: $chatId")
            Result.success()
        } catch (e: Exception) {
            AppLogger.e(TAG, "Failed to delete chat messages. Retrying.", e)
            Result.retry()
        }
    }
}
