package com.example.ripplechat.core.domain.usecase.chat

import com.example.ripplechat.core.common.dispatcher.DispatcherProvider
import com.example.ripplechat.core.domain.model.ChatMessage
import com.example.ripplechat.core.domain.repository.MessageRepository
import com.example.ripplechat.core.domain.usecase.FlowUseCase
import com.example.ripplechat.core.domain.usecase.UseCase
import javax.inject.Inject

/**
 * Use cases covering the chat message lifecycle: observing the conversation and
 * sending / editing / deleting / clearing messages. Each depends only on
 * [MessageRepository], so the chat ViewModel never touches the data layer directly.
 */

/** Stream the conversation's messages (offline-first; remote sync runs while collected). */
class ObserveMessagesUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : FlowUseCase<String, List<ChatMessage>>(dispatchers) {
    override fun execute(params: String) = repo.observeMessages(params)
}

/**
 * Send a text message: generates the id, writes an optimistic local copy, then
 * persists it remotely and fans out chat metadata.
 */
class SendMessageUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<SendMessageUseCase.Params, Unit>(dispatchers) {

    data class Params(val chatId: String, val text: String, val senderId: String, val receiverId: String)

    override suspend fun execute(params: Params) {
        val messageId = repo.generateMessageId()
        repo.insertOrUpdate(
            ChatMessage(
                messageId = messageId,
                chatId = params.chatId,
                senderId = params.senderId,
                text = params.text,
                timestamp = System.currentTimeMillis()
            )
        )
        repo.sendMessage(params.chatId, messageId, params.text, params.senderId, params.receiverId)
    }
}

/**
 * Persist an already-uploaded media (or location) message: writes the final local
 * copy under [Params.messageId] then sends it remotely. The id is supplied by the
 * caller so it can match the optimistic placeholder shown during upload.
 */
class SendMediaMessageUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<SendMediaMessageUseCase.Params, Unit>(dispatchers) {

    data class Params(
        val chatId: String,
        val messageId: String,
        val mediaUrl: String,
        val text: String,
        val senderId: String,
        val receiverId: String,
        val mediaType: String
    )

    override suspend fun execute(params: Params) {
        repo.insertOrUpdate(
            ChatMessage(
                messageId = params.messageId,
                chatId = params.chatId,
                senderId = params.senderId,
                text = params.text,
                mediaUrl = params.mediaUrl,
                isMedia = true,
                mediaType = params.mediaType,
                timestamp = System.currentTimeMillis()
            )
        )
        repo.sendMediaMessage(
            params.chatId, params.messageId, params.mediaUrl, params.text,
            params.senderId, params.receiverId, params.mediaType
        )
    }
}

class EditMessageUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<EditMessageUseCase.Params, Unit>(dispatchers) {
    data class Params(val chatId: String, val messageId: String, val newText: String)
    override suspend fun execute(params: Params) = repo.editMessage(params.chatId, params.messageId, params.newText)
}

class DeleteMessageUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<DeleteMessageUseCase.Params, Unit>(dispatchers) {
    data class Params(val chatId: String, val messageId: String)
    override suspend fun execute(params: Params) = repo.deleteMessage(params.chatId, params.messageId)
}

class ClearChatUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<ClearChatUseCase.Params, Unit>(dispatchers) {
    data class Params(val myUid: String, val peerUid: String)
    override suspend fun execute(params: Params) = repo.clearChat(params.myUid, params.peerUid)
}

/** Insert/replace an optimistic message in the local cache (e.g. an upload placeholder). */
class CacheMessageUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<ChatMessage, Unit>(dispatchers) {
    override suspend fun execute(params: ChatMessage) = repo.insertOrUpdate(params)
}

/** Remove a message from the local cache (e.g. a failed optimistic send). */
class RemoveCachedMessageUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<String, Unit>(dispatchers) {
    override suspend fun execute(params: String) = repo.deleteLocal(params)
}

/** A fresh message id. Trivial/synchronous, so it doesn't wrap a [com.example.ripplechat.core.common.result.DataResult]. */
class GenerateMessageIdUseCase @Inject constructor(
    private val repo: MessageRepository
) {
    operator fun invoke(): String = repo.generateMessageId()
}
