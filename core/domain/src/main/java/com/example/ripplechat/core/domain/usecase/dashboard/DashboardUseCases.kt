package com.example.ripplechat.core.domain.usecase.dashboard

import com.example.ripplechat.core.common.dispatcher.DispatcherProvider
import com.example.ripplechat.core.domain.model.ChatListItem
import com.example.ripplechat.core.domain.model.User
import com.example.ripplechat.core.domain.repository.ChatListRepository
import com.example.ripplechat.core.domain.repository.MutePreferencesRepository
import com.example.ripplechat.core.domain.repository.UserDirectoryRepository
import com.example.ripplechat.core.domain.usecase.FlowUseCase
import com.example.ripplechat.core.domain.usecase.NoParams
import com.example.ripplechat.core.domain.usecase.UseCase
import javax.inject.Inject

/**
 * Use cases backing the Dashboard: the chat list, user search / contacts, and
 * notification mute preferences. [DashBoardVM] depends only on these, never on
 * [ChatListRepository]/[UserDirectoryRepository]/[MutePreferencesRepository] or
 * any data source directly.
 */

// ---- Chat list -------------------------------------------------------------

class ObserveChatListUseCase @Inject constructor(
    private val repo: ChatListRepository,
    dispatchers: DispatcherProvider
) : FlowUseCase<String, List<ChatListItem>>(dispatchers) {
    override fun execute(params: String) = repo.observeUserChats(params)
}

class MarkChatAsReadUseCase @Inject constructor(
    private val repo: ChatListRepository,
    dispatchers: DispatcherProvider
) : UseCase<MarkChatAsReadUseCase.Params, Unit>(dispatchers) {
    data class Params(val myUid: String, val chatId: String)
    override suspend fun execute(params: Params) = repo.markChatAsRead(params.myUid, params.chatId)
}

class RemoveChatUseCase @Inject constructor(
    private val repo: ChatListRepository,
    dispatchers: DispatcherProvider
) : UseCase<RemoveChatUseCase.Params, Unit>(dispatchers) {
    data class Params(val myUid: String, val peerUid: String)
    override suspend fun execute(params: Params) = repo.removeChat(params.myUid, params.peerUid)
}

// ---- User directory --------------------------------------------------------

class GetAllUsersUseCase @Inject constructor(
    private val repo: UserDirectoryRepository,
    dispatchers: DispatcherProvider
) : UseCase<NoParams, List<User>>(dispatchers) {
    override suspend fun execute(params: NoParams) = repo.getAllUsers()
}

class SearchUsersUseCase @Inject constructor(
    private val repo: UserDirectoryRepository,
    dispatchers: DispatcherProvider
) : UseCase<String, List<User>>(dispatchers) {
    override suspend fun execute(params: String) = repo.searchUsers(params)
}

class AddContactUseCase @Inject constructor(
    private val repo: UserDirectoryRepository,
    dispatchers: DispatcherProvider
) : UseCase<String, Unit>(dispatchers) {
    override suspend fun execute(params: String) = repo.addContact(params)
}

// ---- Mute preferences ------------------------------------------------------

class ObserveMutedUsersUseCase @Inject constructor(
    private val repo: MutePreferencesRepository,
    dispatchers: DispatcherProvider
) : FlowUseCase<NoParams, Set<String>>(dispatchers) {
    override fun execute(params: NoParams) = repo.mutedUsersFlow
}

class MuteUserUseCase @Inject constructor(
    private val repo: MutePreferencesRepository,
    dispatchers: DispatcherProvider
) : UseCase<String, Unit>(dispatchers) {
    override suspend fun execute(params: String) = repo.addMutedUser(params)
}

class UnmuteUserUseCase @Inject constructor(
    private val repo: MutePreferencesRepository,
    dispatchers: DispatcherProvider
) : UseCase<String, Unit>(dispatchers) {
    override suspend fun execute(params: String) = repo.removeMutedUser(params)
}
