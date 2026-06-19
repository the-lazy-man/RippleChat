package com.example.ripplechat.core.domain.usecase.chat

import com.example.ripplechat.core.common.dispatcher.DispatcherProvider
import com.example.ripplechat.core.domain.repository.MessageRepository
import com.example.ripplechat.core.domain.usecase.UseCase
import javax.inject.Inject

/** Peer/user reads, block-list actions, FCM fan-out, and group administration. */

/** Full peer profile document for the contact-info sheet / header avatar. */
class GetPeerInfoUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<String, Map<String, Any>?>(dispatchers) {
    override suspend fun execute(params: String) = repo.getUserInfo(params)
}

/** Display name for a uid (e.g. the current user, for outgoing notifications). */
class GetUserNameUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<String, String>(dispatchers) {
    override suspend fun execute(params: String) = repo.getSenderName(params)
}

class IsUserBlockedUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<IsUserBlockedUseCase.Params, Boolean>(dispatchers) {
    data class Params(val myUid: String, val peerUid: String)
    override suspend fun execute(params: Params) = repo.isUserBlocked(params.myUid, params.peerUid)
}

class BlockUserUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<BlockUserUseCase.Params, Unit>(dispatchers) {
    data class Params(val myUid: String, val peerUid: String)
    override suspend fun execute(params: Params) = repo.blockUser(params.myUid, params.peerUid)
}

class UnblockUserUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<UnblockUserUseCase.Params, Unit>(dispatchers) {
    data class Params(val myUid: String, val peerUid: String)
    override suspend fun execute(params: Params) = repo.unblockUser(params.myUid, params.peerUid)
}

/** Push an offline FCM notification to a single recipient (backend skips online users). */
class TriggerFcmNotificationUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<TriggerFcmNotificationUseCase.Params, Unit>(dispatchers) {
    data class Params(
        val recipientId: String,
        val senderId: String,
        val messageText: String,
        val chatId: String,
        val senderName: String
    )
    override suspend fun execute(params: Params) = repo.triggerFcmNotification(
        params.recipientId, params.senderId, params.messageText, params.chatId, params.senderName
    )
}

/** Resolve a group's participant uids to display names ("You" for the current user). */
class ResolveParticipantNamesUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<ResolveParticipantNamesUseCase.Params, Map<String, String>>(dispatchers) {
    data class Params(val participants: List<String>, val currentUid: String?)
    override suspend fun execute(params: Params): Map<String, String> = buildMap {
        params.participants.forEach { uid ->
            put(uid, if (uid == params.currentUid) "You" else repo.getSenderName(uid))
        }
    }
}

class SetGroupIconUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<SetGroupIconUseCase.Params, Unit>(dispatchers) {
    data class Params(val chatId: String, val iconUrl: String, val participants: List<String>)
    override suspend fun execute(params: Params) = repo.setGroupIcon(params.chatId, params.iconUrl, params.participants)
}

class RemoveParticipantUseCase @Inject constructor(
    private val repo: MessageRepository,
    dispatchers: DispatcherProvider
) : UseCase<RemoveParticipantUseCase.Params, Unit>(dispatchers) {
    data class Params(val chatId: String, val participantToRemove: String, val currentParticipants: List<String>)
    override suspend fun execute(params: Params) =
        repo.removeParticipant(params.chatId, params.participantToRemove, params.currentParticipants)
}
