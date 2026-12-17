package com.zynkart.rewind.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zynkart.rewind.EchoVaultApp
import com.zynkart.rewind.data.local.ConversationEntity
import com.zynkart.rewind.data.local.IgnoredConversationEntity
import com.zynkart.rewind.data.local.MediaAssetEntity
import com.zynkart.rewind.data.local.MessageWithRevisions
import com.zynkart.rewind.data.local.MonitoredAppEntity
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.data.prefs.SafScanRules
import com.zynkart.rewind.data.prefs.VaultSettings
import com.zynkart.rewind.data.storage.VaultStorageStats
import com.zynkart.rewind.disguise.DisguiseController
import com.zynkart.rewind.disguise.EntryGate
import com.zynkart.rewind.disguise.LauncherSwitcher
import com.zynkart.rewind.disguise.VaultEntryGuard
import com.zynkart.rewind.service.EchoNotificationListenerService
import com.zynkart.rewind.service.VaultAlertNotifier
import com.zynkart.rewind.ui.components.PopularFolderPreset
import com.zynkart.rewind.ui.components.SafFolderPathHelper
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaConnectResult
import com.zynkart.rewind.ui.screens.onboarding.flow.FolderStepConnector
import com.zynkart.rewind.ui.screens.onboarding.flow.OnboardingStep
import com.zynkart.rewind.worker.SafSyncLogic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ChatFilter(val label: String) {
    ALL("All"),
    DELETED("Deleted"),
    EDITED("Edited"),
    MEDIA("Media")
}

enum class MediaTab(val label: String) {
    PREVIEWS("Chat Previews"),
    SAF_BACKUPS("Saved Folders")
}

data class ChatsUiState(
    val isLoading: Boolean = true,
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

    // Snackbar feedback (buffered channel ensures identical/rapid messages are never dropped)
    private val _snackbarChannel = Channel<String>(Channel.BUFFERED)
    val snackbarEvents: Flow<String> = _snackbarChannel.receiveAsFlow()

    // Exclusive heavy operation guard (backup export/import, wipe, cleanup, export)
    private val _busyOperationLabel = MutableStateFlow<String?>(null)
    val busyOperationLabel: StateFlow<String?> = _busyOperationLabel.asStateFlow()

    // Notification deep-link target thread
    private val _pendingNavigationConversationId = MutableStateFlow<Long?>(null)
    val pendingNavigationConversationId: StateFlow<Long?> = _pendingNavigationConversationId.asStateFlow()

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
            isLoading = false,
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

    // Unfiltered conversation IDs so tablet split-view does not close an open thread while filtering/searching
    val allConversationIds: StateFlow<Set<Long>> = repository.conversations
        .map { list -> list.mapTo(HashSet(list.size)) { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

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

    /** Null until the first emission, so list and loading can be read from one snapshot. */
    val monitoredAppsState: StateFlow<List<MonitoredAppEntity>?> = repository.monitoredApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val monitoredApps: StateFlow<List<MonitoredAppEntity>> = monitoredAppsState
        .map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isMonitoredAppsLoading: StateFlow<Boolean> = monitoredAppsState
        .map { it == null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    // Watched SAF folders, Ignored chats & Vault settings
    val watchedFolders: StateFlow<List<WatchedFolderEntity>> = repository.watchedFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ignoredConversations: StateFlow<List<IgnoredConversationEntity>> = repository.ignoredConversations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _hasPostNotificationPermission = MutableStateFlow(
        VaultAlertNotifier.hasNotificationPermission(application)
    )
    val hasPostNotificationPermission: StateFlow<Boolean> = _hasPostNotificationPermission.asStateFlow()

    val loadedVaultSettings: StateFlow<VaultSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val vaultSettings: StateFlow<VaultSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, VaultSettings())

    // Biometric lock session state (survives configuration changes)
    private val _isVaultLocked = MutableStateFlow(false)
    val isVaultLocked: StateFlow<Boolean> = _isVaultLocked.asStateFlow()

    private val _lockErrorMessage = MutableStateFlow<String?>(null)
    val lockErrorMessage: StateFlow<String?> = _lockErrorMessage.asStateFlow()

    private val _hasUnlockedThisSession = MutableStateFlow(false)
    val hasUnlockedThisSession: StateFlow<Boolean> = _hasUnlockedThisSession.asStateFlow()

    private var lastBackgroundedAt: Long = 0L
    private var suppressNextAutoLock: Boolean = false

    // ---- Disguise entry gate (survives configuration changes, never process death) ----

    /** True once this session got past the disguise gate (a valid challenge-code token, or entry while not disguised). */
    var disguiseEntryGranted: Boolean = false
        private set

    private val _entryGate = MutableStateFlow(EntryGate.Unknown)
    val entryGate: StateFlow<EntryGate> = _entryGate.asStateFlow()

    /** What the entry decision learned: a valid token means disguised; otherwise the value the gate read. */
    private val _entryDisguisedHint = MutableStateFlow<Boolean?>(null)

    /** Live disguise state; read errors fall back to [disguisedWhenUnreadable] and are retried. */
    private val storedDisguised: StateFlow<Boolean?> = app.disguisePreferences.isEnabledFlow
        .retryWhen { _, _ ->
            emit(disguisedWhenUnreadable())
            delay(1_000)
            true
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Disguise state for this session; null only before anything is known.
     * Callers treat null as disguised (fail closed).
     */
    val isDisguised: StateFlow<Boolean?> = combine(storedDisguised, _entryDisguisedHint) { stored, hint ->
        stored ?: hint
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var disguisedExemptStopAt: Long = 0L

    /**
     * Called from onCreate/onNewIntent with the result of consuming the intent's entry token.
     * A valid token grants the session synchronously; otherwise the disguise state decides.
     */
    fun requestEntry(tokenValid: Boolean) {
        if (tokenValid) {
            disguiseEntryGranted = true
            if (_entryDisguisedHint.value == null) _entryDisguisedHint.value = true
        }
        if (disguiseEntryGranted) {
            _entryGate.value = EntryGate.Allowed
            return
        }
        viewModelScope.launch {
            val disguised = try {
                app.disguisePreferences.isEnabled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                disguisedWhenUnreadable()
            }
            _entryDisguisedHint.value = disguised
            // Re-read the grant: another entry may have been granted while this one was loading.
            if (VaultEntryGuard.allow(disguised, disguiseEntryGranted, tokenValid = false)) {
                disguiseEntryGranted = true
                _entryGate.value = EntryGate.Allowed
            } else {
                _entryGate.value = EntryGate.Denied
            }
        }
    }

    /**
     * The stored state can't be read: the enabled Puzzles launcher still counts as disguised, but a user
     * who never turned the disguise on must not be sent to a game whose code they never set.
     */
    private fun disguisedWhenUnreadable(): Boolean = LauncherSwitcher.isPuzzlesLauncherEnabled(app)

    /** A disguised session was stopped but kept alive for an external screen. */
    fun onDisguisedExemptStop(nowMs: Long) {
        disguisedExemptStopAt = nowMs
    }

    /** True (once) if the user returns to a kept-alive disguised session too late; see [VaultEntryGuard]. */
    fun consumeExpiredDisguisedReturn(nowMs: Long): Boolean {
        val stoppedAt = disguisedExemptStopAt
        disguisedExemptStopAt = 0L
        return VaultEntryGuard.exemptReturnExpired(stoppedAt, nowMs)
    }

    // ---- Disguise setting (on / off / change code) ----

    private val disguiseController = DisguiseController(app, app.disguisePreferences)
    private var disguiseChangeInFlight = false

    private val _disguiseTurnedOn = Channel<Unit>(Channel.CONFLATED)

    /** Fires once the disguise is fully on; the activity then opens the game and closes Rewind. */
    val disguiseTurnedOn: Flow<Unit> = _disguiseTurnedOn.receiveAsFlow()

    fun turnOnDisguise(code: String) = runDisguiseChange("Couldn't turn on the disguise") {
        disguiseController.turnOn(code)
        _disguiseTurnedOn.trySend(Unit)
    }

    fun changeDisguiseCode(code: String) = runDisguiseChange("Couldn't change the code") {
        disguiseController.changeCode(code)
        showMessage("Code changed")
    }

    private val _disguiseTurnedOff = Channel<Unit>(Channel.CONFLATED)

    /** Fires once the disguise is fully off; the activity then restarts Rewind without the game below it. */
    val disguiseTurnedOff: Flow<Unit> = _disguiseTurnedOff.receiveAsFlow()

    fun turnOffDisguise() = runDisguiseChange("Couldn't turn off the disguise") {
        disguiseController.turnOff()
        _disguiseTurnedOff.trySend(Unit)
    }

    /** One change at a time; the code is never logged or kept past the call. */
    private fun runDisguiseChange(failureMessage: String, change: suspend () -> Unit) {
        if (disguiseChangeInFlight) return
        disguiseChangeInFlight = true
        viewModelScope.launch {
            try {
                change()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showMessage(failureMessage)
            } finally {
                disguiseChangeInFlight = false
            }
        }
    }

    private val _storageStats = MutableStateFlow(VaultStorageStats())
    val storageStats: StateFlow<VaultStorageStats> = _storageStats.asStateFlow()

    init {
        refreshStorageStats()
    }

    fun refreshSystemStatus() {
        val granted = EchoNotificationListenerService.isNotificationAccessGranted(app)
        _hasNotificationAccess.value = granted
        _isBatteryUnrestricted.value = checkBatteryUnrestricted(app)
        _hasPostNotificationPermission.value = VaultAlertNotifier.hasNotificationPermission(app)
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

    fun showMessage(msg: String) {
        _snackbarChannel.trySend(msg)
    }

    fun setPendingNavigationConversationId(conversationId: Long) {
        _pendingNavigationConversationId.value = conversationId
    }

    fun consumePendingNavigationConversationId() {
        _pendingNavigationConversationId.value = null
    }

    private fun runExclusiveOperation(label: String, block: suspend () -> Unit) {
        if (_busyOperationLabel.value != null) return
        viewModelScope.launch {
            _busyOperationLabel.value = label
            try {
                block()
            } finally {
                _busyOperationLabel.value = null
            }
        }
    }

    // ---- Biometric Session Lifecycle ----

    fun markExternalLauncherStarted() {
        suppressNextAutoLock = true
    }

    /** Whether we just sent the user to another app's screen; read-only, unlike [evaluateLockState]. */
    fun isExternalLaunchPending(): Boolean = suppressNextAutoLock

    /**
     * Called on every resume (after onStart's [evaluateLockState] has used the flag) and when a launch fails,
     * so a cancelled chooser or dialog that only paused the activity can't leave the flag set.
     */
    fun clearExternalLaunchPending() {
        suppressNextAutoLock = false
    }

    fun onAppBackgrounded() {
        lastBackgroundedAt = System.currentTimeMillis()
    }

    fun onVaultUnlocked() {
        _hasUnlockedThisSession.value = true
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

        if (!_hasUnlockedThisSession.value) {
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

    fun setConversationsPinned(ids: Set<Long>, pinned: Boolean) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.setConversationsPinned(ids.toList(), pinned)
            showMessage(
                if (pinned) "Pinned ${ids.size} chat(s)" else "Unpinned ${ids.size} chat(s)"
            )
        }
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
            refreshStorageStats()
            showMessage("Conversation removed from vault")
        }
    }

    fun deleteConversations(ids: Set<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deleteConversations(ids.toList())
            refreshStorageStats()
            showMessage("Deleted ${ids.size} chat(s) from vault")
        }
    }

    fun ignoreConversation(conversation: ConversationEntity) {
        viewModelScope.launch {
            repository.ignoreConversation(conversation)
            showMessage("Muted \"${conversation.title}\" — new messages won't be archived")
        }
    }

    fun ignoreConversations(conversations: List<ConversationEntity>) {
        if (conversations.isEmpty()) return
        viewModelScope.launch {
            repository.ignoreConversations(conversations)
            showMessage("Muted ${conversations.size} chat(s) from future archiving")
        }
    }

    fun unignoreConversation(conversationKey: String, title: String) {
        viewModelScope.launch {
            repository.unignoreConversation(conversationKey)
            showMessage("Resumed archiving for \"$title\"")
        }
    }

    fun exportThread(conversationId: Long, uri: Uri, asJson: Boolean) {
        runExclusiveOperation("Exporting conversation…") {
            runCatching {
                repository.exportThread(conversationId, uri, asJson)
            }.onSuccess { count ->
                val fmt = if (asJson) "JSON" else "TXT"
                showMessage("Exported $count message(s) as $fmt")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not export thread")
            }
        }
    }

    // ---- Media Vault & SAF ----

    fun selectMediaTab(tab: MediaTab) {
        _mediaTab.value = tab
    }

    fun addWatchedSafFolder(treeUri: Uri) {
        viewModelScope.launch { connectWatchedSafFolder(treeUri) }
    }

    /**
     * Onboarding media step: verify the pick first. Only a matching folder is added; a wrong
     * one gets its persisted grant released (unless it is already watched) and nothing is added.
     */
    suspend fun connectFolderForStep(preset: PopularFolderPreset, pickedUri: Uri): MediaConnectResult =
        FolderStepConnector.connect(
            preset = preset,
            pickedUri = pickedUri.toString(),
            isAlreadyWatched = { uri -> watchedFolders.value.any { it.treeUri == uri } },
            addFolder = { connectWatchedSafFolder(pickedUri) },
            releaseGrant = {
                runCatching {
                    app.contentResolver.releasePersistableUriPermission(
                        pickedUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            },
        )

    private suspend fun connectWatchedSafFolder(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        runCatching {
            app.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        val treeUriString = treeUri.toString()
        val doc = DocumentFile.fromTreeUri(app, treeUri)
        val rawName = doc?.name?.takeIf { it.isNotBlank() }
            ?: treeUri.lastPathSegment?.substringAfterLast(':')
            ?: "Selected folder"
        val displayName = SafFolderPathHelper.formatFriendlyFolderName(treeUriString, rawName)
        repository.addWatchedFolder(treeUriString, displayName)
        val isWeeklyLeaf = SafSyncLogic.isWeeklySubfolderName(rawName)
        val isSmartWhatsApp = SafFolderPathHelper.isSmartWhatsAppRoot(treeUriString)
        val addedMessage = when {
            isWeeklyLeaf ->
                "Connected \"$displayName\" — tip: connect parent \"WhatsApp Voice Notes\" so new weeks auto-sync"
            isSmartWhatsApp ->
                "Connected \"$displayName\" — scanning 6 chat folders (skipping Stickers & Sent)"
            else ->
                "Connected \"$displayName\" — saved files will appear in Media"
        }
        showMessage(addedMessage)
        scanSafFoldersNow(preserveExistingMessage = isWeeklyLeaf || isSmartWhatsApp)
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
            showMessage("Disconnected folder")
        }
    }

    fun scanSafFoldersNow(preserveExistingMessage: Boolean = false) {
        if (_isScanningSaf.value) return
        viewModelScope.launch {
            _isScanningSaf.value = true
            try {
                val result = safSyncEngine.syncAllEnabledFolders()
                refreshStorageStats()
                if (!preserveExistingMessage) {
                    val skippedSuffix = if (result.skippedByRules > 0) {
                        " • ${result.skippedByRules} skipped by limits"
                    } else {
                        ""
                    }
                    showMessage(
                        when {
                            result.foldersScanned == 0 -> "Connect a media folder first to back up files"
                            result.filesBackedUp == 0 -> "Checked ${result.foldersScanned} folder(s) — up to date$skippedSuffix"
                            else -> "Saved ${result.filesBackedUp} new file(s) to Media$skippedSuffix"
                        }
                    )
                }
            } finally {
                _isScanningSaf.value = false
            }
        }
    }

    fun deleteMediaAsset(assetId: Long) {
        viewModelScope.launch {
            repository.deleteMediaAsset(assetId)
            refreshStorageStats()
            showMessage("Media deleted from vault")
        }
    }

    fun deleteMediaAssets(assetIds: Set<Long>) {
        if (assetIds.isEmpty()) return
        viewModelScope.launch {
            repository.deleteMediaAssets(assetIds.toList())
            refreshStorageStats()
            showMessage("Deleted ${assetIds.size} media file(s)")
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

    fun setAppsMonitored(packageNames: Collection<String>, enabled: Boolean) {
        if (packageNames.isEmpty()) return
        viewModelScope.launch {
            packageNames.forEach { pkg ->
                repository.setAppEnabled(pkg, enabled)
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            repository.syncInstalledApps()
            showMessage("App list refreshed")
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

    fun setAlertOnDeleteOrEdit(enabled: Boolean) {
        viewModelScope.launch {
            _hasPostNotificationPermission.value = VaultAlertNotifier.hasNotificationPermission(app)
            repository.preferences.setAlertOnDeleteOrEdit(enabled)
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

    fun updateSafScanRules(rules: SafScanRules) {
        viewModelScope.launch {
            repository.updateSafScanRules(rules)
        }
    }

    fun dismissSetupItem(id: String) {
        viewModelScope.launch {
            repository.preferences.dismissSetupItem(id)
        }
    }

    fun dismissFolderTipsBanner() {
        viewModelScope.launch {
            repository.preferences.setDismissedFolderTipsBanner(true)
        }
    }

    fun saveOnboardingStep(step: OnboardingStep) {
        viewModelScope.launch {
            repository.preferences.setOnboardingStepId(step.id)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.preferences.setOnboardingCompleted(true)
        }
    }

    fun runCleanupNow() {
        runExclusiveOperation("Cleaning expired items…") {
            val removed = repository.runCleanupNow()
            refreshStorageStats()
            showMessage(
                if (removed > 0) "Cleaned up $removed expired item(s)" else "No expired items to remove"
            )
        }
    }

    fun clearMediaSource(source: String, label: String) {
        runExclusiveOperation("Clearing $label…") {
            val removed = repository.clearMediaCache(source)
            refreshStorageStats()
            showMessage("Cleared $removed $label")
        }
    }

    fun exportEncryptedVault(uri: Uri, passphrase: String) {
        runExclusiveOperation("Encrypting vault backup…") {
            runCatching {
                repository.exportEncryptedBackup(uri, passphrase)
            }.onSuccess { count ->
                showMessage("Encrypted backup saved ($count messages)")
            }.onFailure { err ->
                showMessage(err.message ?: "Backup export failed")
            }
        }
    }

    fun importEncryptedVault(uri: Uri, passphrase: String) {
        runExclusiveOperation("Decrypting & restoring vault…") {
            runCatching {
                repository.importEncryptedBackup(uri, passphrase)
            }.onSuccess { summary ->
                refreshStorageStats()
                showMessage(
                    "Restored ${summary.messagesImported} message(s) across ${summary.conversationsImported} chat(s)"
                )
            }.onFailure { err ->
                showMessage(err.message ?: "Backup restore failed")
            }
        }
    }

    fun wipeEntireVault() {
        runExclusiveOperation("Wiping vault data…") {
            repository.wipeEntireVault()
            refreshStorageStats()
            showMessage("Entire vault wiped cleanly")
        }
    }
}
