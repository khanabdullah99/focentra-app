package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.ArenaCloudRepository
import com.example.data.cloud.ArenaCloudRoom
import com.example.data.cloud.ArenaFriendDoc
import com.example.data.cloud.ArenaLeaderboardDoc
import com.example.data.cloud.ArenaReactionItem
import com.example.data.cloud.ArenaSafetyDoc
import com.example.data.cloud.friendlyFirestoreMessage
import com.example.data.local.FocusSessionEntity
import com.example.domain.ArenaParticipantStatus
import com.example.domain.ArenaReactionPreset
import com.example.domain.ArenaReportReason
import com.example.domain.ArenaRoomStatus
import com.example.domain.StudyArenaEngine
import com.example.domain.VerifiedStudyStats
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

sealed interface ArenaUiState<out T> {
    data object Loading : ArenaUiState<Nothing>
    data class Success<T>(val data: T) : ArenaUiState<T>
    data class Error(val message: String, val isQuotaExceeded: Boolean = false) : ArenaUiState<Nothing>
}

/**
 * Auth-scoped ViewModel managing live Firestore listeners and actions for Study Arena.
 * Created strictly inside key(uid) when a user is signed in with Google so zero listeners
 * run when unauthenticated or after sign-out.
 */
class StudyArenaCloudViewModel(
    private val context: Context,
    private val repository: ArenaCloudRepository,
    val currentUserId: String
) : ViewModel() {

    private val arenaPrefs = context.getSharedPreferences("focentra_arena_prefs_$currentUserId", Context.MODE_PRIVATE)

    private val _publicRooms = MutableStateFlow<ArenaUiState<List<ArenaCloudRoom>>>(ArenaUiState.Loading)
    val publicRooms: StateFlow<ArenaUiState<List<ArenaCloudRoom>>> = _publicRooms.asStateFlow()

    private val _myRooms = MutableStateFlow<List<ArenaCloudRoom>>(emptyList())
    val myRooms: StateFlow<List<ArenaCloudRoom>> = _myRooms.asStateFlow()

    private val _activeRoom = MutableStateFlow<ArenaUiState<ArenaCloudRoom?>>(ArenaUiState.Success(null))
    val activeRoom: StateFlow<ArenaUiState<ArenaCloudRoom?>> = _activeRoom.asStateFlow()

    private val _reactions = MutableStateFlow<List<ArenaReactionItem>>(emptyList())
    val reactions: StateFlow<List<ArenaReactionItem>> = _reactions.asStateFlow()

    private val _leaderboard = MutableStateFlow<ArenaUiState<List<ArenaLeaderboardDoc>>>(ArenaUiState.Loading)
    val leaderboard: StateFlow<ArenaUiState<List<ArenaLeaderboardDoc>>> = _leaderboard.asStateFlow()

    private val _friends = MutableStateFlow<List<ArenaFriendDoc>>(emptyList())
    val friends: StateFlow<List<ArenaFriendDoc>> = _friends.asStateFlow()

    private val _safetySettings = MutableStateFlow(ArenaSafetyDoc(id = "default", userId = currentUserId, dmsDisabled = true))
    val safetySettings: StateFlow<ArenaSafetyDoc> = _safetySettings.asStateFlow()

    private val _myFriendCode = MutableStateFlow(loadOrGenerateFriendCode())
    val myFriendCode: StateFlow<String> = _myFriendCode.asStateFlow()

    private val _lastCreatedInviteCode = MutableStateFlow<String?>(null)
    val lastCreatedInviteCode: StateFlow<String?> = _lastCreatedInviteCode.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var activeRoomJob: Job? = null
    private var activeReactionsJob: Job? = null
    private var observedReactionRoomId: String? = null

    init {
        startCoreListeners()
    }

    private fun loadOrGenerateFriendCode(): String {
        val existing = arenaPrefs.getString("friend_code", null)
        if (existing != null && StudyArenaEngine.isValidCode(existing)) return existing
        val generated = StudyArenaEngine.generateShareCode()
        arenaPrefs.edit().putString("friend_code", generated).apply()
        return generated
    }

    private fun persistFriendCode(code: String) {
        if (StudyArenaEngine.isValidCode(code)) {
            arenaPrefs.edit().putString("friend_code", code).apply()
            _myFriendCode.value = code
        }
    }

    private fun loadSubmittedHashes(): Set<String> =
        arenaPrefs.getStringSet("submitted_session_hashes", emptySet())?.toSet() ?: emptySet()

    private fun saveSubmittedHashes(newHashes: Set<String>) {
        if (newHashes.isEmpty()) return
        val merged = (loadSubmittedHashes() + newHashes).toList().takeLast(200).toSet()
        arenaPrefs.edit().putStringSet("submitted_session_hashes", merged).apply()
    }

    private fun avatarColorIndex(): Int {
        val existing = arenaPrefs.getInt("avatar_color_idx", -1)
        if (existing in 0..7) return existing
        val picked = (currentUserId.hashCode() and 0x7FFFFFFF) % 8
        arenaPrefs.edit().putInt("avatar_color_idx", picked).apply()
        return picked
    }

    private fun extractFirestoreError(e: Throwable): Throwable? = when {
        e is FirebaseFirestoreException -> e
        e is CancellationException && e.cause != null -> e.cause
        e !is CancellationException -> e
        else -> null
    }

    private fun startCoreListeners() {
        viewModelScope.launch {
            repository.observePublicRooms()
                .catch { e ->
                    val err = extractFirestoreError(e) ?: throw e
                    val msg = friendlyFirestoreMessage(err)
                    _publicRooms.value = ArenaUiState.Error(msg, msg.contains("quota", ignoreCase = true))
                }
                .collect { rooms ->
                    _publicRooms.value = ArenaUiState.Success(rooms)
                }
        }

        viewModelScope.launch {
            repository.observeMyRooms(currentUserId)
                .catch { e ->
                    val err = extractFirestoreError(e) ?: throw e
                    _statusBanner.value = friendlyFirestoreMessage(err)
                }
                .collect { rooms ->
                    _myRooms.value = rooms
                }
        }

        viewModelScope.launch {
            repository.observeLeaderboard()
                .catch { e ->
                    val err = extractFirestoreError(e) ?: throw e
                    val msg = friendlyFirestoreMessage(err)
                    _leaderboard.value = ArenaUiState.Error(msg, msg.contains("quota", ignoreCase = true))
                }
                .collect { entries ->
                    _leaderboard.value = ArenaUiState.Success(entries)
                    entries.firstOrNull { it.userId == currentUserId }?.friendCode?.let {
                        if (StudyArenaEngine.isValidCode(it)) persistFriendCode(it)
                    }
                }
        }

        viewModelScope.launch {
            repository.observeFriends(currentUserId)
                .catch { e ->
                    extractFirestoreError(e) ?: throw e
                }
                .collect { _friends.value = it }
        }

        viewModelScope.launch {
            repository.observeSafetySettings(currentUserId)
                .catch { e ->
                    extractFirestoreError(e) ?: throw e
                }
                .collect { _safetySettings.value = it }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun clearLastInviteCode() {
        _lastCreatedInviteCode.value = null
    }

    fun openRoom(roomId: String) {
        activeRoomJob?.cancel()
        activeReactionsJob?.cancel()
        observedReactionRoomId = null
        _reactions.value = emptyList()
        _activeRoom.value = ArenaUiState.Loading

        activeRoomJob = viewModelScope.launch {
            repository.observeRoom(roomId)
                .catch { e ->
                    val err = extractFirestoreError(e) ?: throw e
                    _activeRoom.value = ArenaUiState.Error(friendlyFirestoreMessage(err))
                }
                .collect { room ->
                    _activeRoom.value = ArenaUiState.Success(room)
                    if (room != null && observedReactionRoomId != room.id) {
                        observedReactionRoomId = room.id
                        activeReactionsJob?.cancel()
                        activeReactionsJob = viewModelScope.launch {
                            repository.observeReactions(room.id, room.privateRoom, currentUserId)
                                .catch { e ->
                                    extractFirestoreError(e) ?: throw e
                                }
                                .collect { _reactions.value = it }
                        }
                    }
                }
        }
    }

    fun closeRoomView() {
        activeRoomJob?.cancel()
        activeReactionsJob?.cancel()
        observedReactionRoomId = null
        _reactions.value = emptyList()
        _activeRoom.value = ArenaUiState.Success(null)
    }

    fun createRoom(
        name: String,
        category: String,
        subject: String,
        durationMinutes: Int,
        privateRoom: Boolean,
        nickname: String,
        onRoomReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            repository.createRoom(
                name = name,
                category = category,
                subject = subject,
                durationMinutes = durationMinutes,
                privateRoom = privateRoom,
                hostNickname = nickname,
                avatarColorIndex = avatarColorIndex()
            ).onSuccess { result ->
                _lastCreatedInviteCode.value = result.inviteCode
                if (result.inviteCode != null) {
                    _statusBanner.value = "Private room created. Invite code: ${result.inviteCode}"
                } else {
                    _statusBanner.value = "Study room created and live."
                }
                openRoom(result.roomId)
                onRoomReady(result.roomId)
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err)
            }
            _isSyncing.value = false
        }
    }

    fun joinPublicRoom(
        room: ArenaCloudRoom,
        nickname: String,
        subject: String,
        onRoomReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            repository.joinPublicRoom(room, nickname, subject, avatarColorIndex())
                .onSuccess {
                    openRoom(room.id)
                    onRoomReady(room.id)
                }
                .onFailure { err ->
                    _statusBanner.value = friendlyFirestoreMessage(err)
                }
            _isSyncing.value = false
        }
    }

    fun joinPrivateByCode(
        code: String,
        nickname: String,
        subject: String,
        onRoomReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            repository.joinPrivateRoomByCode(code, nickname, subject, avatarColorIndex())
                .onSuccess { roomId ->
                    _statusBanner.value = "Joined private study room."
                    openRoom(roomId)
                    onRoomReady(roomId)
                }
                .onFailure { err ->
                    _statusBanner.value = friendlyFirestoreMessage(err)
                }
            _isSyncing.value = false
        }
    }

    fun updateMyPresence(
        room: ArenaCloudRoom,
        status: ArenaParticipantStatus,
        nickname: String,
        subject: String
    ) {
        viewModelScope.launch {
            repository.updateMyPresence(room, status, nickname, subject, avatarColorIndex())
                .onSuccess { _statusBanner.value = "Status set to ${status.label}." }
                .onFailure { err -> _statusBanner.value = friendlyFirestoreMessage(err) }
        }
    }

    fun leaveRoom(room: ArenaCloudRoom, onLeft: () -> Unit) {
        viewModelScope.launch {
            repository.leaveRoom(room)
                .onSuccess {
                    closeRoomView()
                    _statusBanner.value = "Left ${room.name}."
                    onLeft()
                }
                .onFailure { err -> _statusBanner.value = friendlyFirestoreMessage(err) }
        }
    }

    fun hostSetTimerStatus(room: ArenaCloudRoom, durationSeconds: Int, status: ArenaRoomStatus) {
        viewModelScope.launch {
            repository.hostUpdateRoomTimer(room, durationSeconds, status)
                .onSuccess {
                    _statusBanner.value = when (status) {
                        ArenaRoomStatus.ACTIVE -> "Room session timer started."
                        ArenaRoomStatus.COMPLETED -> "Room session marked completed."
                        ArenaRoomStatus.OPEN -> "Room timer reset."
                    }
                }
                .onFailure { err -> _statusBanner.value = friendlyFirestoreMessage(err) }
        }
    }

    fun hostRemoveParticipant(room: ArenaCloudRoom, targetUid: String, ban: Boolean) {
        viewModelScope.launch {
            repository.hostKickOrBanParticipant(room, targetUid, ban)
                .onSuccess {
                    _statusBanner.value = if (ban) "Participant banned from room." else "Participant removed from room."
                }
                .onFailure { err -> _statusBanner.value = friendlyFirestoreMessage(err) }
        }
    }

    fun deleteRoom(room: ArenaCloudRoom, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteRoom(room)
                .onSuccess {
                    closeRoomView()
                    _statusBanner.value = "Deleted ${room.name}."
                    onDeleted()
                }
                .onFailure { err -> _statusBanner.value = friendlyFirestoreMessage(err) }
        }
    }

    fun sendReaction(room: ArenaCloudRoom, senderNickname: String, preset: ArenaReactionPreset, targetNickname: String? = null) {
        viewModelScope.launch {
            repository.sendReaction(room, senderNickname, preset, targetNickname)
                .onFailure { err -> _statusBanner.value = friendlyFirestoreMessage(err) }
        }
    }

    fun syncVerifiedStats(
        stats: VerifiedStudyStats,
        nickname: String,
        localSessions: List<FocusSessionEntity>,
        isTimerActive: Boolean
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            val status = if (isTimerActive) ArenaParticipantStatus.STUDYING else ArenaParticipantStatus.OFFLINE
            repository.syncVerifiedStats(
                stats = stats,
                nickname = nickname,
                avatarColorIndex = avatarColorIndex(),
                preferredFriendCode = _myFriendCode.value,
                status = status,
                localSessions = localSessions,
                knownSubmittedHashes = loadSubmittedHashes()
            ).onSuccess { (code, newHashes) ->
                persistFriendCode(code)
                saveSubmittedHashes(newHashes)
                _statusBanner.value = "Stats synced to Study Arena."
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err)
            }
            _isSyncing.value = false
        }
    }

    fun addFriendByCode(code: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            repository.addFriendByCode(code)
                .onSuccess { friendName -> _statusBanner.value = "Added $friendName to your friends." }
                .onFailure { err -> _statusBanner.value = friendlyFirestoreMessage(err) }
            _isSyncing.value = false
        }
    }

    fun removeFriend(friendUid: String) {
        viewModelScope.launch {
            repository.removeFriend(friendUid)
                .onSuccess { _statusBanner.value = "Friend removed." }
                .onFailure { err -> _statusBanner.value = friendlyFirestoreMessage(err) }
        }
    }

    fun blockUser(targetUid: String) {
        if (targetUid.isBlank() || targetUid == currentUserId) return
        val updated = (_safetySettings.value.blockedUids + targetUid).distinct()
        viewModelScope.launch {
            repository.updateBlockedList(updated)
                .onSuccess { _statusBanner.value = "User blocked and hidden from your Arena view." }
                .onFailure { err -> _statusBanner.value = friendlyFirestoreMessage(err) }
        }
    }

    fun unblockUser(targetUid: String) {
        val updated = _safetySettings.value.blockedUids.filter { it != targetUid }
        viewModelScope.launch {
            repository.updateBlockedList(updated)
                .onSuccess { _statusBanner.value = "User unblocked." }
                .onFailure { err -> _statusBanner.value = friendlyFirestoreMessage(err) }
        }
    }

    fun reportUser(reportedUid: String, roomId: String?, reason: ArenaReportReason, note: String) {
        viewModelScope.launch {
            repository.submitReport(reportedUid, roomId, reason, note)
                .onSuccess { _statusBanner.value = "Safety report submitted privately." }
                .onFailure { err -> _statusBanner.value = friendlyFirestoreMessage(err) }
        }
    }
}
