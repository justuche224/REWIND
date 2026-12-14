package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.EchoVaultApp
import com.example.data.local.ConversationEntity
import com.example.data.local.MediaAssetEntity
import com.example.data.local.MessageWithRevisions
import com.example.data.local.MonitoredAppEntity
import com.example.data.local.WatchedFolderEntity
import com.example.data.prefs.VaultSettings
import com.example.data.storage.VaultStorageStats
import com.example.service.EchoNotificationListenerService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ChatFilter(val label: String) {
    ALL("All"),
    DELETED("Deleted"),
    EDITED("Edited"),
    MEDIA("Media")
}

enum class MediaTab(val label: String) {
    PREVIEWS("Previews"),
    SAF_BACKUPS("Folder Backups")
}

data class ChatsUiState(
    val conversations: List<ConversationEntity> = emptyList(),
    val availableApps: List<Pair<String, String>> = emptyList(),
    val searchQuery: String = "",
    val activeFilter: ChatFilter = ChatFilter.ALL,
    val selectedPackage: String? = null,
    val totalMessages: Int = 0,
    val totalDeleted: Int = 0,
    val totalEdited: Int = 0
)

class EchoVaultViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as EchoVaultApp
    private val repository = app.repository
    private val safSyncEngine = app.safSyncEngine

    // System status
    private val _hasNotificationAccess = MutableStateFlow(
        EchoNotificationListenerService.isNotificationAccessGranted(application)
    )
    val hasNotificationAccess: StateFlow<Boolean> = _hasNotificationAccess.asStateFlow()
    val isListenerConnected: StateFlow<Boolean> = EchoNotificationListenerService.isConnected

    private val _isBatteryUnrestricted = MutableStateFlow(checkBatteryUnrestricted(application))
    val isBatteryUnrestricted: StateFlow<Boolean> = _isBatteryUnrestricted.asStateFlow()

    // Snackbar feedback
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    // Chat filters
    private val _chatSearchQuery = MutableStateFlow("")
    private val _chatFilter = MutableStateFlow(ChatFilter.ALL)
    private val _selectedAppPackage = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private val matchingConversationIdsFlow: Flow<Set<Long>?> = _chatSearchQuery
        .map { it.trim() }
        .distinctUntilChanged()
        .debounce { query -> if (query.isEmpty()) 0L else 200L }
        .flatMapLatest { trimmed ->
            if (trimmed.isEmpty()) {
                flowOf(null)
            } else {
                repository.observeMatchingConversationIds(trimmed).map { it.toSet() }
            }
        }

    val chatsUiState: StateFlow<ChatsUiState> = combine(
        repository.conversations,
        _chatSearchQuery,
        _chatFilter,
        _selectedAppPackage,
        matchingConversationIdsFlow,
        repository.totalMessageCount,
        repository.totalDeletedCount,
        repository.totalEditedCount
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allConversations = values[0] as List<ConversationEntity>
        val query = values[1] as String
        val filter = values[2] as ChatFilter
        val pkgFilter = values[3] as String?
        @Suppress("UNCHECKED_CAST")
        val matchingIds = values[4] as Set<Long>?
        val totalMsgs = values[5] as Int
        val totalDel = values[6] as Int
        val totalEd = values[7] as Int

        val distinctApps = allConversations
            .distinctBy { it.packageName }
            .map { it.packageName to it.appName }
            .sortedBy { it.second.lowercase() }

        val qLower = query.trim().lowercase()
        val filtered = allConversations.filter { conv ->
            val matchesStatus = when (filter) {
                ChatFilter.ALL -> true
                ChatFilter.DELETED -> conv.deletedCount > 0
                ChatFilter.EDITED -> conv.editedCount > 0
                ChatFilter.MEDIA -> conv.hasMedia
            }
            val matchesPkg = pkgFilter == null || conv.packageName == pkgFilter
            val matchesQuery = qLower.isEmpty() ||
                conv.title.lowercase().contains(qLower) ||
                conv.appName.lowercase().contains(qLower) ||
                conv.lastMessageText.lowercase().contains(qLower) ||
                (matchingIds != null && conv.id in matchingIds)
            matchesStatus && matchesPkg && matchesQuery
        }

        ChatsUiState(
            conversations = filtered,
            availableApps = distinctApps,
            searchQuery = query,
            activeFilter = filter,
            selectedPackage = pkgFilter,
            totalMessages = totalMsgs,
            totalDeleted = totalDel,
            totalEdited = totalEd
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ChatsUiState())

    // Media Vault state
    private val _mediaTab = MutableStateFlow(MediaTab.PREVIEWS)
    val mediaTab: StateFlow<MediaTab> = _mediaTab.asStateFlow()

    private val _isScanningSaf = MutableStateFlow(false)
    val isScanningSaf: StateFlow<Boolean> = _isScanningSaf.asStateFlow()

    val allMedia: StateFlow<List<MediaAssetEntity>> = repository.allMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Monitored Apps state
    private val _appSearchQuery = MutableStateFlow("")
    val appSearchQuery: StateFlow<String> = _appSearchQuery.asStateFlow()

    val monitoredApps: StateFlow<List<MonitoredAppEntity>> = repository.monitoredApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Watched SAF folders & Vault settings
    val watchedFolders: StateFlow<List<WatchedFolderEntity>> = repository.watchedFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val loadedVaultSettings: StateFlow<VaultSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val vaultSettings: StateFlow<VaultSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, VaultSettings())

    // Biometric lock session state (survives configuration changes)
    private val _isVaultLocked = MutableStateFlow(false)
    val isVaultLocked: StateFlow<Boolean> = _isVaultLocked.asStateFlow()

    private val _lockErrorMessage = MutableStateFlow<String?>(null)
    val lockErrorMessage: StateFlow<String?> = _lockErrorMessage.asStateFlow()

    var hasUnlockedThisSession: Boolean = false
        private set
    private var lastBackgroundedAt: Long = 0L
    private var suppressNextAutoLock: Boolean = false

    private val _storageStats = MutableStateFlow(VaultStorageStats())
    val storageStats: StateFlow<VaultStorageStats> = _storageStats.asStateFlow()

    init {
        refreshStorageStats()
    }

    fun refreshSystemStatus() {
        val granted = EchoNotificationListenerService.isNotificationAccessGranted(app)
        _hasNotificationAccess.value = granted
        _isBatteryUnrestricted.value = checkBatteryUnrestricted(app)
        if (granted && !EchoNotificationListenerService.isConnected.value) {
            EchoNotificationListenerService.requestRebindIfPermitted(app)
        }
        refreshStorageStats()
    }

    private fun checkBatteryUnrestricted(context: Context): Boolean {
        return runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        }.getOrDefault(false)
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = repository.computeStorageStats()
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    // ---- Biometric Session Lifecycle ----

    fun markExternalLauncherStarted() {
        suppressNextAutoLock = true
    }

    fun onAppBackgrounded() {
        lastBackgroundedAt = System.currentTimeMillis()
    }

    fun onVaultUnlocked() {
        hasUnlockedThisSession = true
        _isVaultLocked.value = false
        _lockErrorMessage.value = null
        lastBackgroundedAt = 0L
        suppressNextAutoLock = false
    }

    fun onVaultLockError(message: String?) {
        _lockErrorMessage.value = message
    }

    fun onVaultLockDisabled() {
        _isVaultLocked.value = false
        _lockErrorMessage.value = null
        lastBackgroundedAt = 0L
        suppressNextAutoLock = false
    }

    fun evaluateLockState(biometricAvailable: Boolean): Boolean {
        val settings = loadedVaultSettings.value ?: return false
        if (!settings.biometricLockEnabled || !biometricAvailable) {
            _isVaultLocked.value = false
            suppressNextAutoLock = false
            lastBackgroundedAt = 0L
            return false
        }

        if (!hasUnlockedThisSession) {
            _isVaultLocked.value = true
            return true
        }

        val backgroundedAt = lastBackgroundedAt
        lastBackgroundedAt = 0L

        if (suppressNextAutoLock) {
            suppressNextAutoLock = false
            val elapsed = if (backgroundedAt > 0L) (System.currentTimeMillis() - backgroundedAt) / 1000L else 0L
            if (elapsed < 120L) {
                return false
            }
        }

        if (backgroundedAt > 0L) {
            val elapsedSeconds = (System.currentTimeMillis() - backgroundedAt) / 1000L
            if (elapsedSeconds >= settings.autoLockTimeoutSeconds) {
                _isVaultLocked.value = true
                return true
            }
        }

        return _isVaultLocked.value
    }

    // ---- Chats & Thread ----

    fun updateChatSearch(query: String) {
        _chatSearchQuery.value = query
    }

    fun selectChatFilter(filter: ChatFilter) {
        _chatFilter.value = filter
    }

    fun selectAppFilter(packageName: String?) {
        _selectedAppPackage.value = if (_selectedAppPackage.value == packageName) null else packageName
    }

    fun observeConversation(id: Long): Flow<ConversationEntity?> =
        repository.observeConversation(id)

    fun observeThreadMessages(conversationId: Long): Flow<List<MessageWithRevisions>> =
        repository.observeMessagesWithRevisions(conversationId)

    fun togglePin(conversation: ConversationEntity) {
        viewModelScope.launch {
            repository.toggleConversationPinned(conversation.id, conversation.isPinned)
        }
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
            refreshStorageStats()
            _snackbarMessage.value = "Conversation removed from vault"
        }
    }

    // ---- Media Vault & SAF ----

    fun selectMediaTab(tab: MediaTab) {
        _mediaTab.value = tab
    }

    fun addWatchedSafFolder(treeUri: Uri) {
        viewModelScope.launch {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            runCatching {
                app.contentResolver.takePersistableUriPermission(treeUri, flags)
            }
            val doc = DocumentFile.fromTreeUri(app, treeUri)
            val displayName = doc?.name?.takeIf { it.isNotBlank() }
                ?: treeUri.lastPathSegment?.substringAfterLast(':')
                ?: "Selected folder"
            repository.addWatchedFolder(treeUri.toString(), displayName)
            _snackbarMessage.value = "Watching \"$displayName\""
            scanSafFoldersNow()
        }
    }

    fun toggleWatchedFolder(treeUri: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setWatchedFolderEnabled(treeUri, enabled)
        }
    }

    fun removeWatchedFolder(treeUri: String) {
        viewModelScope.launch {
            runCatching {
                app.contentResolver.releasePersistableUriPermission(
                    Uri.parse(treeUri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            repository.removeWatchedFolder(treeUri)
            _snackbarMessage.value = "Stopped watching folder"
        }
    }

    fun scanSafFoldersNow() {
        if (_isScanningSaf.value) return
        viewModelScope.launch {
            _isScanningSaf.value = true
            val result = safSyncEngine.syncAllEnabledFolders()
            _isScanningSaf.value = false
            refreshStorageStats()
            _snackbarMessage.value = when {
                result.foldersScanned == 0 -> "Add a watched folder first to back up media"
                result.filesBackedUp == 0 -> "Scanned ${result.foldersScanned} folder(s) — vault is up to date"
                else -> "Backed up ${result.filesBackedUp} new file(s) to vault"
            }
        }
    }

    fun deleteMediaAsset(assetId: Long) {
        viewModelScope.launch {
            repository.deleteMediaAsset(assetId)
            refreshStorageStats()
            _snackbarMessage.value = "Media deleted from vault"
        }
    }

    fun getShareUri(filePath: String): Uri? = repository.fileManager.getShareUri(filePath)

    // ---- Monitored Apps ----

    fun updateAppSearch(query: String) {
        _appSearchQuery.value = query
    }

    fun setAppMonitored(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setAppEnabled(packageName, enabled)
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            repository.syncInstalledApps()
            _snackbarMessage.value = "App list refreshed"
        }
    }

    // ---- Vault Settings & Privacy ----

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setBiometricLockEnabled(enabled)
        }
    }

    fun setAutoLockTimeoutSeconds(seconds: Int) {
        viewModelScope.launch {
            repository.preferences.setAutoLockTimeoutSeconds(seconds)
        }
    }

    fun setFlagSecureEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setFlagSecureEnabled(enabled)
        }
    }

    fun setSkipOtpMessages(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setSkipOtpMessages(enabled)
        }
    }

    fun setRetentionDays(days: Int) {
        viewModelScope.launch {
            repository.preferences.setRetentionDays(days)
        }
    }

    fun setAutoScanSafOnNotification(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setAutoScanSafOnNotification(enabled)
        }
    }

    fun dismissSetupBanner() {
        viewModelScope.launch {
            repository.preferences.setDismissedSetupBanner(true)
        }
    }

    fun runCleanupNow() {
        viewModelScope.launch {
            val removed = repository.runCleanupNow()
            refreshStorageStats()
            _snackbarMessage.value = if (removed > 0) {
                "Cleaned up $removed expired item(s)"
            } else {
                "No expired items to remove"
            }
        }
    }

    fun clearMediaSource(source: String, label: String) {
        viewModelScope.launch {
            val removed = repository.clearMediaCache(source)
            refreshStorageStats()
            _snackbarMessage.value = "Cleared $removed $label"
        }
    }
}
