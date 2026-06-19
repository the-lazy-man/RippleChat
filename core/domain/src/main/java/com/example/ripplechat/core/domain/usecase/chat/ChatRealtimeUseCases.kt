package com.example.ripplechat.core.domain.usecase.chat

import com.example.ripplechat.core.common.dispatcher.DispatcherProvider
import com.example.ripplechat.core.domain.model.PresenceState
import com.example.ripplechat.core.domain.repository.MessageRepository
import com.example.ripplechat.core.domain.usecase.FlowUseCase
import javax.inject.Inject

/** Realtime peripheral chat state: typing, presence, and chat metadata. */

class ObserveTypingUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : FlowUseCase<ObserveTypingUseCase.Params, Boolean>(dispatchers) {
    data class Params(val chatId: String, val peerUid: String)
    override fun execute(params: Params) = repo.observeTyping(params.chatId, params.peerUid)
}

class ObservePresenceUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : FlowUseCase<String, PresenceState>(dispatchers) {
    override fun execute(params: String) = repo.observePresence(params)
}

class ObserveChatMetadataUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : FlowUseCase<ObserveChatMetadataUseCase.Params, Map<String, Any>?>(dispatchers) {
    data class Params(val myUid: String, val chatId: String)
    override fun execute(params: Params) = repo.observeChatMetadata(params.myUid, params.chatId)
}

/** Fire-and-forget typing flag write. Synchronous, so it doesn't wrap a DataResult. */
class SetTypingUseCase @Inject constructor(
    private val repo: MessageRepository
) {
    operator fun invoke(chatId: String, uid: String, isTyping: Boolean) = repo.setTyping(chatId, uid, isTyping)
}
