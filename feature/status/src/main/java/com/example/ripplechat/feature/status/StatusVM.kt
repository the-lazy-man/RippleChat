package com.example.ripplechat.feature.status

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ripplechat.core.common.log.AppLogger
import com.example.ripplechat.core.common.result.getOrNull
import com.example.ripplechat.core.common.result.onError
import com.example.ripplechat.core.common.result.onSuccess
import com.example.ripplechat.core.data.util.CloudinaryUploadHelper
import com.example.ripplechat.core.domain.model.MediaType
import com.example.ripplechat.core.domain.model.Status
import com.example.ripplechat.core.domain.usecase.status.AddStatusUseCase
import com.example.ripplechat.core.domain.usecase.status.DeleteStatusMediaUseCase
import com.example.ripplechat.core.domain.usecase.status.DeleteStatusUseCase
import com.example.ripplechat.core.domain.usecase.status.GetUserNamesUseCase
import com.example.ripplechat.core.domain.usecase.status.ObserveStatusesUseCase
import com.example.ripplechat.core.domain.usecase.status.UpdateStatusUseCase
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Presentation logic for status/stories. Depends only on status **use cases** —
 * no [com.example.ripplechat.core.data] sources or Firebase listeners. Cloudinary
 * upload plumbing stays here as framework integration; persistence goes through
 * the [AddStatusUseCase].
 */
@HiltViewModel
class StatusVM @Inject constructor(
    private val observeStatuses: ObserveStatusesUseCase,
    private val addStatusUseCase: AddStatusUseCase,
    private val deleteStatusUseCase: DeleteStatusUseCase,
    private val deleteStatusMediaUseCase: DeleteStatusMediaUseCase,
    private val updateStatusUseCase: UpdateStatusUseCase,
    private val getUserNames: GetUserNamesUseCase
) : ViewModel() {

    private val currentUserId: String? = FirebaseAuth.getInstance().currentUser?.uid

    private val _contactStatuses = MutableStateFlow<Map<String, List<Status>>>(emptyMap())
    val contactStatuses = _contactStatuses.asStateFlow()

    private val _myStatuses = MutableStateFlow<List<Status>>(emptyList())
    val myStatuses = _myStatuses.asStateFlow()

    // Cache for user names: userId -> userName
    private val _userNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val userNames = _userNames.asStateFlow()

    private var contactStatusJob: Job? = null
    private var myStatusJob: Job? = null

    init {
        fetchMyStatuses()
    }

    /**
     * Listen to statuses of contacts and resolve their names.
     */
    fun startListeningContactStatuses(contactIds: List<String>) {
        contactStatusJob?.cancel()
        contactStatusJob = viewModelScope.launch {
            observeStatuses(contactIds).collect { result ->
                result.getOrNull()?.let { updatedMap ->
                    _contactStatuses.value = updatedMap
                    fetchUserNames(updatedMap.keys.toList())
                }
            }
        }
    }

    /**
     * Resolve and cache user names for the given UIDs (only those not already cached).
     */
    private fun fetchUserNames(uids: List<String>) {
        val missing = uids.filterNot { _userNames.value.containsKey(it) }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            getUserNames(missing)
                .onSuccess { resolved -> _userNames.value = _userNames.value + resolved }
                .onError { msg, t -> AppLogger.e("StatusVM", "Error fetching user names: $msg", t) }
        }
    }

    /**
     * Listen to my own statuses.
     */
    private fun fetchMyStatuses() {
        val uid = currentUserId ?: return
        myStatusJob?.cancel()
        myStatusJob = viewModelScope.launch {
            observeStatuses(listOf(uid)).collect { result ->
                result.getOrNull()?.let { map -> _myStatuses.value = map[uid] ?: emptyList() }
            }
        }
    }

    /**
     * Add a new status update (internal helper).
     */
    private fun addStatus(
        mediaType: MediaType = MediaType.TEXT,
        mediaUrl: String? = null,
        caption: String? = null,
        backgroundColor: String? = null
    ) {
        val uid = currentUserId ?: return
        val now = System.currentTimeMillis()
        val status = Status(
            userId = uid,
            mediaType = mediaType,
            mediaUrl = mediaUrl,
            caption = caption,
            backgroundColor = backgroundColor,
            timestamp = now,
            expiresAt = now + (24 * 60 * 60 * 1000), // 24 hours later
            duration = when (mediaType) {
                MediaType.TEXT -> 5000
                MediaType.IMAGE -> 5000
                MediaType.VIDEO -> 30000 // Default max, will be updated with actual video duration
            }
        )

        viewModelScope.launch {
            addStatusUseCase(AddStatusUseCase.Params(uid, status))
                .onError { msg, t -> AppLogger.e("StatusVM", "Error adding status: $msg", t) }
        }
    }

    /**
     * Upload status with media using Cloudinary.
     */
    fun uploadStatusWithMedia(
        mediaType: MediaType,
        mediaUri: Uri?,
        caption: String?,
        backgroundColor: String?,
        contentResolver: ContentResolver,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val uid = currentUserId ?: return

        viewModelScope.launch {
            try {
                when (mediaType) {
                    MediaType.IMAGE -> {
                        if (mediaUri == null) {
                            onError("No image selected")
                            return@launch
                        }

                        // 1. Convert URI to compressed bytes
                        val imageBytes = CloudinaryUploadHelper.uriToImageBytes(
                            uri = mediaUri,
                            contentResolver = contentResolver,
                            maxDimension = 1024,
                            quality = 85
                        )

                        // 2. Upload to Cloudinary
                        val publicId = "status_${uid}_${System.currentTimeMillis()}"
                        val cdnUrl = CloudinaryUploadHelper.uploadImage(
                            bytes = imageBytes,
                            publicId = publicId
                        )

                        // 3. Create status with CDN URL
                        addStatus(
                            mediaType = MediaType.IMAGE,
                            mediaUrl = cdnUrl,
                            caption = caption,
                            backgroundColor = null
                        )
                        onSuccess()
                    }

                    MediaType.VIDEO -> {
                        if (mediaUri == null) {
                            onError("No video selected")
                            return@launch
                        }

                        // 1. Upload video to Cloudinary
                        val publicId = "status_${uid}_${System.currentTimeMillis()}"
                        val cdnUrl = CloudinaryUploadHelper.uploadVideo(
                            uri = mediaUri,
                            publicId = publicId,
                            contentResolver = contentResolver
                        )

                        // 2. Create status with CDN URL
                        addStatus(
                            mediaType = MediaType.VIDEO,
                            mediaUrl = cdnUrl,
                            caption = caption,
                            backgroundColor = null
                        )
                        onSuccess()
                    }

                    MediaType.TEXT -> {
                        // Text status doesn't need media upload
                        addStatus(
                            mediaType = MediaType.TEXT,
                            mediaUrl = null,
                            caption = caption,
                            backgroundColor = backgroundColor
                        )
                        onSuccess()
                    }
                }
            } catch (e: Exception) {
                AppLogger.e("StatusVM", "Error uploading status: ${e.message}", e)
                onError(e.message ?: "Unknown error")
            }
        }
    }

    /**
     * Delete a status (removes from Firestore and deletes media from Cloudinary if applicable).
     */
    fun deleteStatus(statusId: String) {
        val uid = currentUserId ?: return
        viewModelScope.launch {
            // Find the status to check if it has media
            val status = _myStatuses.value.find { it.statusId == statusId }

            deleteStatusUseCase(DeleteStatusUseCase.Params(uid, statusId))
                .onError { msg, t -> AppLogger.e("StatusVM", "Error deleting status: $msg", t) }

            // If it's a media status, delete the media file from Cloudinary
            val mediaUrl = status?.mediaUrl
            if (status != null && mediaUrl != null &&
                (status.mediaType == MediaType.IMAGE || status.mediaType == MediaType.VIDEO)) {
                val resourceType = if (status.mediaType == MediaType.VIDEO) "video" else "image"
                deleteStatusMediaUseCase(DeleteStatusMediaUseCase.Params(mediaUrl, resourceType))
                    .onError { msg, t -> AppLogger.e("StatusVM", "Error deleting status media: $msg", t) }
            }
        }
    }

    /**
     * Update a text status (caption and/or background color).
     */
    fun updateStatus(statusId: String, newCaption: String, newBackgroundColor: String?) {
        val uid = currentUserId ?: return
        viewModelScope.launch {
            val updates = mutableMapOf<String, Any?>("caption" to newCaption)
            if (newBackgroundColor != null) {
                updates["backgroundColor"] = newBackgroundColor
            }
            updateStatusUseCase(UpdateStatusUseCase.Params(uid, statusId, updates))
                .onError { msg, t -> AppLogger.e("StatusVM", "Error updating status: $msg", t) }
        }
    }
}
