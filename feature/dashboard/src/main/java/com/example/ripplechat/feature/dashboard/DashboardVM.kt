package com.example.ripplechat.feature.dashboard


import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ripplechat.core.common.log.AppLogger
import com.example.ripplechat.core.common.result.getOrNull
import com.example.ripplechat.core.common.result.onError
import com.example.ripplechat.core.common.result.onSuccess
import com.example.ripplechat.core.domain.model.ChatListItem
import com.example.ripplechat.core.domain.model.User
import com.example.ripplechat.core.domain.usecase.NoParams
import com.example.ripplechat.core.domain.usecase.dashboard.AddContactUseCase
import com.example.ripplechat.core.domain.usecase.dashboard.GetAllUsersUseCase
import com.example.ripplechat.core.domain.usecase.dashboard.MarkChatAsReadUseCase
import com.example.ripplechat.core.domain.usecase.dashboard.MuteUserUseCase
import com.example.ripplechat.core.domain.usecase.dashboard.ObserveChatListUseCase
import com.example.ripplechat.core.domain.usecase.dashboard.ObserveMutedUsersUseCase
import com.example.ripplechat.core.domain.usecase.dashboard.RemoveChatUseCase
import com.example.ripplechat.core.domain.usecase.dashboard.SearchUsersUseCase
import com.example.ripplechat.core.domain.usecase.dashboard.UnmuteUserUseCase
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Dashboard presentation logic. Depends only on dashboard **use cases** — chat
 * list, user directory (search/contacts) and mute preferences — never on
 * [com.example.ripplechat.core.data] sources directly.
 */
@HiltViewModel
class DashBoardVM @Inject constructor(
    private val observeChatList: ObserveChatListUseCase,
    private val markChatAsReadUseCase: MarkChatAsReadUseCase,
    private val removeChatUseCase: RemoveChatUseCase,
    private val getAllUsersUseCase: GetAllUsersUseCase,
    private val searchUsersUseCase: SearchUsersUseCase,
    private val addContactUseCase: AddContactUseCase,
    private val observeMutedUsers: ObserveMutedUsersUseCase,
    private val muteUserUseCase: MuteUserUseCase,
    private val unmuteUserUseCase: UnmuteUserUseCase
) : ViewModel() {

    private val currentUserId: String? = FirebaseAuth.getInstance().currentUser?.uid

    val mutedUsers: StateFlow<Set<String>> = observeMutedUsers(NoParams)
        .map { it.getOrNull() ?: emptySet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    fun muteUser(userId: String) {
        viewModelScope.launch { muteUserUseCase(userId) }
    }

    fun unmuteUser(userId: String) {  // Renamed from removeMutedUser  for clarity
        viewModelScope.launch { unmuteUserUseCase(userId) }
    }

    // Chat list with metadata.
    private val _chatList = MutableStateFlow<List<ChatListItem>>(emptyList())
    val chatList = _chatList.asStateFlow()

    // True until the first chat snapshot arrives, so the UI can show a skeleton
    // loader instead of an empty state on cold start.
    private val _isLoadingChats = MutableStateFlow(true)
    val isLoadingChats = _isLoadingChats.asStateFlow()

    private val _searchResults = MutableStateFlow<List<User>>(emptyList())
    val searchResults = _searchResults.asStateFlow()

    // State for all users fetched when search is activated
    private val _allUsersForSearch = MutableStateFlow<List<User>>(emptyList())
    val allUsersForSearch = _allUsersForSearch.asStateFlow()

    /**
     * Deletes chat from dashboard + wipes all messages/media.
     * Does NOT remove the user from contacts — they can still be found via search.
     */
    fun removeContact(peerUid: String) {
        val uid = currentUserId ?: return
        viewModelScope.launch {
            removeChatUseCase(RemoveChatUseCase.Params(uid, peerUid))
                .onError { msg, t -> AppLogger.e("DashBoardVM", "Error clearing chat: $msg", t) }
        }
    }

    /**
     * Fetches the entire list of users (excluding the current user) for the search/selection view.
     */
    fun fetchAllUsers() {
        viewModelScope.launch {
            getAllUsersUseCase(NoParams)
                .onSuccess { _allUsersForSearch.value = it }
                .onError { msg, t -> AppLogger.e("DashBoardVM", "Error fetching all users: $msg", t) }
        }
    }

    /**
     * Clears the list of all users used for the search/selection view.
     */
    fun clearAllUsersForSearch() {
        _allUsersForSearch.value = emptyList()
    }

    /**
     * Searches users by name.
     */
    fun search(query: String) {
        viewModelScope.launch {
            searchUsersUseCase(query)
                .onSuccess { _searchResults.value = it }
                .onError { msg, t ->
                    _searchResults.value = emptyList()
                    AppLogger.e("DashBoardVM", "Error searching users: $msg", t)
                }
        }
    }

    /**
     * Sets up the real-time listener for the chat list.
     */
    init {
        val uid = currentUserId
        if (uid != null) {
            viewModelScope.launch {
                observeChatList(uid).collect { result ->
                    result.getOrNull()?.let { _chatList.value = it }
                    _isLoadingChats.value = false
                }
            }
        } else {
            _isLoadingChats.value = false
        }
    }

    /**
     * Clears the search results state.
     */
    fun clearSearch() {
        _searchResults.value = emptyList()
    }

    /**
     * Adds a peer to the current user's contacts list.
     */
    fun addContact(peerUid: String) {
        viewModelScope.launch { addContactUseCase(peerUid) }
    }

    /**
     * Mark a chat as read when user opens it.
     */
    fun markChatAsRead(chatId: String) {
        val uid = currentUserId ?: return
        viewModelScope.launch {
            markChatAsReadUseCase(MarkChatAsReadUseCase.Params(uid, chatId))
        }
    }
}
