package com.zynkart.rewind.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zynkart.rewind.R
import com.zynkart.rewind.data.local.ConversationEntity
import com.zynkart.rewind.data.storage.ThreadExportFormatter
import com.zynkart.rewind.data.storage.VaultBackupManager
import com.zynkart.rewind.service.EchoNotificationListenerService
import com.zynkart.rewind.service.OnboardingTestNotification
import com.zynkart.rewind.service.VaultAlertNotifier
import com.zynkart.rewind.ui.components.BackupPassphraseDialog
import com.zynkart.rewind.ui.components.MediaFolderGuideSheet
import com.zynkart.rewind.ui.components.PopularFolderPreset
import com.zynkart.rewind.ui.components.SafFolderPathHelper
import com.zynkart.rewind.ui.components.SafScannerRulesSheet
import com.zynkart.rewind.ui.screens.AppPickerScreen
import com.zynkart.rewind.ui.screens.ChatsScreen
import com.zynkart.rewind.ui.screens.MediaVaultScreen
import com.zynkart.rewind.ui.screens.ThreadDetailScreen
import com.zynkart.rewind.ui.screens.VaultSettingsScreen
import com.zynkart.rewind.ui.screens.onboarding.OnboardingActions
import com.zynkart.rewind.ui.screens.onboarding.OnboardingHost
import com.zynkart.rewind.ui.screens.onboarding.OnboardingUiState
import com.zynkart.rewind.ui.screens.onboarding.flow.FolderPickOrigin
import com.zynkart.rewind.ui.screens.onboarding.flow.FolderPickRoute
import com.zynkart.rewind.ui.screens.onboarding.flow.FolderPickRouting
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaFolderProbe
import com.zynkart.rewind.ui.screens.onboarding.flow.PendingFolderPick
import com.zynkart.rewind.ui.screens.onboarding.flow.RecoveredFolderPick
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupChecklist
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupItem
import com.zynkart.rewind.ui.screens.onboarding.flow.SystemSetupIntents
import com.zynkart.rewind.ui.screens.onboarding.steps.AccessStep
import com.zynkart.rewind.ui.screens.onboarding.steps.ConnectMediaStep
import com.zynkart.rewind.ui.screens.onboarding.steps.KeepRunningStep
import com.zynkart.rewind.ui.theme.AmoledBlack
import com.zynkart.rewind.ui.theme.OneUiBlue
import com.zynkart.rewind.ui.theme.OneUiBlueContainer
import com.zynkart.rewind.ui.theme.OneUiCardElevated
import com.zynkart.rewind.ui.theme.OneUiDivider
import com.zynkart.rewind.ui.theme.OneUiSurface
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary
import kotlinx.coroutines.launch

object Routes {
    const val CHATS = "chats"
    const val THREAD = "thread/{conversationId}"
    const val MEDIA = "media"
    const val APPS = "apps"
    const val VAULT = "vault"

    fun thread(conversationId: Long): String = "thread/$conversationId"
}

private data class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val TOP_DESTINATIONS = listOf(
    TopLevelDestination(
        route = Routes.CHATS,
        labelRes = R.string.nav_chats,
        selectedIcon = Icons.Rounded.ChatBubble,
        unselectedIcon = Icons.Outlined.ChatBubbleOutline,
        tag = "nav_chats"
    ),
    TopLevelDestination(
        route = Routes.MEDIA,
        labelRes = R.string.nav_media,
        selectedIcon = Icons.Rounded.PhotoLibrary,
        unselectedIcon = Icons.Outlined.PhotoLibrary,
        tag = "nav_media"
    ),
    TopLevelDestination(
        route = Routes.APPS,
        labelRes = R.string.nav_apps,
        selectedIcon = Icons.Rounded.Apps,
        unselectedIcon = Icons.Outlined.Apps,
        tag = "nav_apps"
    ),
    TopLevelDestination(
        route = Routes.VAULT,
        labelRes = R.string.nav_vault,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        tag = "nav_vault"
    )
)

@Composable
fun EchoVaultRoot(
    viewModel: EchoVaultViewModel,
    biometricAvailable: Boolean,
    onRequestBiometricEnable: (Boolean) -> Unit,
    onRequestWipeVault: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val chatsState by viewModel.chatsUiState.collectAsStateWithLifecycle()
    val allConversationIds by viewModel.allConversationIds.collectAsStateWithLifecycle()
    val hasNotificationAccess by viewModel.hasNotificationAccess.collectAsStateWithLifecycle()
    val isListenerConnected by viewModel.isListenerConnected.collectAsStateWithLifecycle()
    val isBatteryUnrestricted by viewModel.isBatteryUnrestricted.collectAsStateWithLifecycle()
    val hasPostNotificationPermission by viewModel.hasPostNotificationPermission.collectAsStateWithLifecycle()
    val mediaTab by viewModel.mediaTab.collectAsStateWithLifecycle()
    val allMedia by viewModel.allMedia.collectAsStateWithLifecycle()
    val isScanningSaf by viewModel.isScanningSaf.collectAsStateWithLifecycle()
    val appSearch by viewModel.appSearchQuery.collectAsStateWithLifecycle()
    val monitoredApps by viewModel.monitoredApps.collectAsStateWithLifecycle()
    val isMonitoredAppsLoading by viewModel.isMonitoredAppsLoading.collectAsStateWithLifecycle()
    val monitoredAppsSnapshot by viewModel.monitoredAppsState.collectAsStateWithLifecycle()
    val watchedFolders by viewModel.watchedFolders.collectAsStateWithLifecycle()
    val ignoredConversations by viewModel.ignoredConversations.collectAsStateWithLifecycle()
    val loadedSettings by viewModel.loadedVaultSettings.collectAsStateWithLifecycle()
    val settings = loadedSettings ?: com.zynkart.rewind.data.prefs.VaultSettings()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val busyOperationLabel by viewModel.busyOperationLabel.collectAsStateWithLifecycle()
    val pendingNavigationConversationId by viewModel.pendingNavigationConversationId.collectAsStateWithLifecycle()

    val ignoredKeys = remember(ignoredConversations) {
        ignoredConversations.map { it.conversationKey }.toSet()
    }
    val installedPackages = remember(monitoredApps) {
        monitoredApps.map { it.packageName }.toSet()
    }

    // Selected conversation for Expanded / Tablet List-Detail mode
    var selectedTabletConversationId by rememberSaveable { mutableStateOf<Long?>(null) }

    // Pending SAF / Export / Backup targets (saved across activity recreation while system picker is open)
    var pendingExportConversationId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingBackupExportUriStr by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingBackupImportUriStr by rememberSaveable { mutableStateOf<String?>(null) }
    var showMediaFolderGuide by rememberSaveable { mutableStateOf(false) }
    var openFolderGuideWithTips by rememberSaveable { mutableStateOf(false) }
    var showSafScannerRules by rememberSaveable { mutableStateOf(false) }
    var isReplayingOnboarding by rememberSaveable { mutableStateOf(false) }

    val showOnboarding = !settings.hasCompletedOnboarding || isReplayingOnboarding

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Clear tablet detail selection ONLY if that conversation was actually deleted (not merely filtered out)
    LaunchedEffect(allConversationIds, chatsState.isLoading, selectedTabletConversationId) {
        val currentId = selectedTabletConversationId
        if (!chatsState.isLoading && currentId != null && currentId !in allConversationIds) {
            selectedTabletConversationId = null
        }
    }

    // Guided folder picks: the live step callback, plus a saveable record of which preset the
    // pick is for, so a result that lands after recreation is still verified, never added blindly.
    val pendingFolderStepResult = remember { arrayOfNulls<(Uri?) -> Unit>(1) }
    var pendingFolderStep by rememberSaveable { mutableStateOf<String?>(null) }
    var recoveredFolderPick by remember { mutableStateOf<RecoveredFolderPick?>(null) }
    var setupOverlayId by rememberSaveable { mutableStateOf<String?>(null) }
    var setupOverlaySnapshot by remember { mutableStateOf<SetupItem?>(null) }
    val rootScope = rememberCoroutineScope()
    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = OpenDocumentTreeAtUriContract()
    ) { uri: Uri? ->
        val liveCallback = pendingFolderStepResult[0]
        pendingFolderStepResult[0] = null
        val pending = PendingFolderPick.decode(pendingFolderStep)
        pendingFolderStep = null
        when (val route = FolderPickRouting.route(uri, liveCallback, pending)) {
            is FolderPickRoute.Live -> route.callback(uri)
            is FolderPickRoute.Verify -> {
                val picked = uri ?: return@rememberLauncherForActivityResult
                val preset = route.preset
                if (route.origin == FolderPickOrigin.OVERLAY && setupOverlayId == null) {
                    // Reopen the card's step so the user sees the outcome.
                    FolderPickRouting.groupFor(preset.id)?.let { group ->
                        val item = SetupItem.MediaMissing(group.appKey, group.appName)
                        setupOverlayId = item.id
                        setupOverlaySnapshot = item
                    }
                }
                recoveredFolderPick = RecoveredFolderPick(preset.id, picked, result = null)
                rootScope.launch {
                    val result = viewModel.connectFolderForStep(preset, picked)
                    recoveredFolderPick = RecoveredFolderPick(preset.id, picked, result)
                }
            }
            FolderPickRoute.AddUnverified -> uri?.let(viewModel::addWatchedSafFolder)
            FolderPickRoute.Ignore -> Unit
        }
    }

    val pendingPostNotificationResult = remember { arrayOfNulls<(Boolean) -> Unit>(1) }
    val postNotificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        val onboardingCallback = pendingPostNotificationResult[0]
        pendingPostNotificationResult[0] = null
        if (granted) {
            viewModel.setAlertOnDeleteOrEdit(true)
            viewModel.showMessage("Quiet deletion & edit alerts enabled")
        } else {
            viewModel.setAlertOnDeleteOrEdit(false)
            viewModel.showMessage("Notification permission denied — quiet alerts remain off")
        }
        onboardingCallback?.invoke(granted)
    }

    val exportThreadTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        val convId = pendingExportConversationId
        pendingExportConversationId = null
        if (uri != null && convId != null) {
            viewModel.exportThread(convId, uri, asJson = false)
        }
    }

    val exportThreadJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val convId = pendingExportConversationId
        pendingExportConversationId = null
        if (uri != null && convId != null) {
            viewModel.exportThread(convId, uri, asJson = true)
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) {
            pendingBackupExportUriStr = uri.toString()
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingBackupImportUriStr = uri.toString()
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in TOP_DESTINATIONS.map { it.route }

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openNotificationSettings = {
        viewModel.markExternalLauncherStarted()
        openSystemNotificationListenerSettings(context)
    }
    val openBatterySettings = {
        viewModel.markExternalLauncherStarted()
        openSystemBatterySettings(context)
    }
    val launchFolderPicker: (Uri?) -> Boolean = { initialUri ->
        val opened = runCatching { safFolderLauncher.launch(initialUri) }.isSuccess
        if (!opened) viewModel.showMessage("This phone can't open the folder picker")
        opened
    }
    val pickSafFolder = {
        viewModel.markExternalLauncherStarted()
        launchFolderPicker(null)
        Unit
    }
    val pickSafFolderAtPreset: (PopularFolderPreset) -> Unit = { preset ->
        viewModel.markExternalLauncherStarted()
        val initialUri = SafFolderPathHelper.buildInitialDocumentUri(preset.preferredRelativePath())
        launchFolderPicker(initialUri)
    }
    val pickFolderForStep: (PopularFolderPreset, (Uri?) -> Unit) -> Boolean = { preset, onResult ->
        pendingFolderStepResult[0] = onResult
        val origin = if (showOnboarding) FolderPickOrigin.ONBOARDING else FolderPickOrigin.OVERLAY
        pendingFolderStep = PendingFolderPick(origin, preset.id).encode()
        viewModel.markExternalLauncherStarted()
        val initialUri = SafFolderPathHelper.buildInitialDocumentUri(preset.preferredRelativePath())
        val opened = runCatching { safFolderLauncher.launch(initialUri) }.isSuccess
        if (!opened) {
            pendingFolderStepResult[0] = null
            pendingFolderStep = null
        }
        opened
    }
    val startExportThread: (ConversationEntity, Boolean) -> Unit = { conv, asJson ->
        pendingExportConversationId = conv.id
        viewModel.markExternalLauncherStarted()
        val ext = if (asJson) "json" else "txt"
        val suggested = ThreadExportFormatter.suggestFileName(conv.title, ext)
        if (asJson) {
            exportThreadJsonLauncher.launch(suggested)
        } else {
            exportThreadTxtLauncher.launch(suggested)
        }
    }
    val startExportEncryptedBackup = {
        viewModel.markExternalLauncherStarted()
        exportBackupLauncher.launch(VaultBackupManager.suggestEncryptedBackupFileName())
    }
    val startImportEncryptedBackup = {
        viewModel.markExternalLauncherStarted()
        importBackupLauncher.launch(arrayOf("*/*"))
    }
    val toggleQuietAlerts: (Boolean) -> Unit = { enable ->
        if (!enable) {
            viewModel.setAlertOnDeleteOrEdit(false)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !VaultAlertNotifier.hasNotificationPermission(context)
        ) {
            viewModel.markExternalLauncherStarted()
            postNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setAlertOnDeleteOrEdit(true)
            viewModel.showMessage("Quiet deletion & edit alerts enabled")
        }
    }

    val shareFile: (String, String) -> Unit = { path, mime ->
        val shareUri = viewModel.getShareUri(path)
        if (shareUri != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            viewModel.markExternalLauncherStarted()
            runCatching {
                context.startActivity(Intent.createChooser(intent, "Share from Rewind"))
            }
        } else {
            viewModel.showMessage("Unable to open file for sharing")
        }
    }
    val openFileExternally: (String, String) -> Unit = { path, mime ->
        val shareUri = viewModel.getShareUri(path)
        if (shareUri != null) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(shareUri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            viewModel.markExternalLauncherStarted()
            val opened = runCatching {
                context.startActivity(Intent.createChooser(intent, "Open with"))
            }.isSuccess
            if (!opened) {
                viewModel.showMessage("No app found to open this file")
            }
        } else {
            viewModel.showMessage("File is no longer available on disk")
        }
    }

    val onboardingActions = OnboardingActions(
        openAccess = openNotificationSettings,
        openBattery = openBatterySettings,
        requestPostNotifications = { onResult ->
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                VaultAlertNotifier.hasNotificationPermission(context)
            ) {
                viewModel.setAlertOnDeleteOrEdit(true)
                onResult(true)
            } else {
                pendingPostNotificationResult[0] = onResult
                viewModel.markExternalLauncherStarted()
                postNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        toggleApp = viewModel::setAppMonitored,
        enableApps = { pkgs ->
            viewModel.setAppsMonitored(pkgs, true)
            viewModel.showMessage("Enabled ${pkgs.size} messaging app(s)")
        },
        refreshApps = viewModel::refreshInstalledApps,
        pickFolderAtPreset = pickSafFolderAtPreset,
        pickFolderForStep = pickFolderForStep,
        connectFolder = viewModel::connectFolderForStep,
        recoveredFolderPick = recoveredFolderPick,
        onRecoveredFolderPickHandled = { recoveredFolderPick = null },
        probeFolder = { uri -> MediaFolderProbe.probe(context, uri) },
        saveStep = viewModel::saveOnboardingStep,
        isAccessGranted = { EchoNotificationListenerService.isNotificationAccessGranted(context) },
        isBatteryUnrestricted = {
            runCatching {
                (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)
                    ?.isIgnoringBatteryOptimizations(context.packageName) ?: false
            }.getOrDefault(false)
        },
        postTestNotification = { OnboardingTestNotification.post(context) },
        cancelTestNotification = { OnboardingTestNotification.cancel(context) },
        requestRebind = { EchoNotificationListenerService.requestRebindIfPermitted(context) },
    )
    val setupItems = SetupChecklist.compute(
        hasAccess = hasNotificationAccess,
        batteryUnrestricted = isBatteryUnrestricted,
        enabledPackages = monitoredApps.filter { it.isEnabled }.map { it.packageName }.toSet(),
        watchedFolders = watchedFolders,
        dismissedIds = settings.dismissedSetupItemIds,
    )

    if (showOnboarding) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = AmoledBlack,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 84.dp)
                )
            }
        ) { _ ->
            OnboardingHost(
                isReplay = isReplayingOnboarding && settings.hasCompletedOnboarding,
                savedStepId = settings.onboardingStepId,
                state = OnboardingUiState(
                    hasNotificationAccess = hasNotificationAccess,
                    isListenerConnected = isListenerConnected,
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    hasPostNotificationPermission = hasPostNotificationPermission,
                    monitoredApps = monitoredAppsSnapshot.orEmpty(),
                    isMonitoredAppsLoading = monitoredAppsSnapshot == null,
                    watchedFolders = watchedFolders,
                    dismissedSetupItemIds = settings.dismissedSetupItemIds,
                ),
                actions = onboardingActions,
                onExitApp = { (context as? Activity)?.finish() },
                onFinished = {
                    if (!settings.hasCompletedOnboarding) {
                        viewModel.completeOnboarding()
                    }
                    isReplayingOnboarding = false
                }
            )
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        val useRail = maxWidth >= 600.dp
        val useListDetail = maxWidth >= 840.dp

        // Deep-link directly into the conversation when user taps a quiet deletion/edit alert
        LaunchedEffect(pendingNavigationConversationId, useListDetail) {
            val targetId = pendingNavigationConversationId ?: return@LaunchedEffect
            if (useListDetail) {
                selectedTabletConversationId = targetId
                navigateTopLevel(Routes.CHATS)
            } else {
                navController.navigate(Routes.thread(targetId)) {
                    launchSingleTop = true
                }
            }
            viewModel.consumePendingNavigationConversationId()
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = AmoledBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar(
                        containerColor = OneUiSurface,
                        windowInsets = WindowInsets.navigationBars,
                        tonalElevation = 0.dp
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = OneUiBlue,
                                    selectedTextColor = OneUiBlue,
                                    indicatorColor = OneUiBlueContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(
                        containerColor = OneUiSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = OneUiBlue,
                                    selectedTextColor = OneUiBlue,
                                    indicatorColor = OneUiBlueContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val navModifier = if (useListDetail && currentRoute == Routes.CHATS) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.CHATS,
                        modifier = navModifier
                    ) {
                        composable(Routes.CHATS) {
                            if (useListDetail) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    ChatsScreen(
                                        uiState = chatsState,
                                        hasNotificationAccess = hasNotificationAccess,
                                        isListenerConnected = isListenerConnected,
                                        isBatteryUnrestricted = isBatteryUnrestricted,
                                        watchedFolderCount = watchedFolders.size,
                                        setupItems = setupItems,
                                        selectedConversationId = selectedTabletConversationId,
                                        onSearchChange = viewModel::updateChatSearch,
                                        onSelectFilter = viewModel::selectChatFilter,
                                        onSelectApp = viewModel::selectAppFilter,
                                        onOpenConversation = { id ->
                                            selectedTabletConversationId = id
                                        },
                                        onTogglePin = viewModel::togglePin,
                                        onDeleteConversation = viewModel::deleteConversation,
                                        onBatchPin = viewModel::setConversationsPinned,
                                        onBatchIgnore = viewModel::ignoreConversations,
                                        onBatchDelete = viewModel::deleteConversations,
                                        onOpenNotificationSettings = openNotificationSettings,
                                        onOpenMediaFolderGuide = { showMediaFolderGuide = true },
                                        onOpenBatterySettings = openBatterySettings,
                                        onOpenAppsTab = { navigateTopLevel(Routes.APPS) },
                                        onStatusPillClick = {
                                            if (!hasNotificationAccess) openNotificationSettings()
                                            else navigateTopLevel(Routes.VAULT)
                                        },
                                        onOpenSetupItem = { setupOverlayId = it.id },
                                        onDismissSetupItem = { viewModel.dismissSetupItem(it.id) },
                                        modifier = Modifier
                                            .weight(0.42f)
                                            .fillMaxHeight()
                                    )

                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .fillMaxHeight()
                                            .background(OneUiDivider)
                                    )

                                    Box(
                                        modifier = Modifier
                                            .weight(0.58f)
                                            .fillMaxHeight()
                                    ) {
                                        val detailId = selectedTabletConversationId
                                        if (detailId != null) {
                                            val conversation by viewModel.observeConversation(detailId)
                                                .collectAsStateWithLifecycle(initialValue = null)
                                            val messages by viewModel.observeThreadMessages(detailId)
                                                .collectAsStateWithLifecycle(initialValue = emptyList())
                                            val isIgnored = conversation?.conversationKey in ignoredKeys

                                            ThreadDetailScreen(
                                                conversation = conversation,
                                                messages = messages,
                                                isConversationIgnored = isIgnored,
                                                showBackButton = false,
                                                onBack = { selectedTabletConversationId = null },
                                                onTogglePin = { conversation?.let(viewModel::togglePin) },
                                                onToggleIgnoreChat = {
                                                    conversation?.let { conv ->
                                                        if (isIgnored) {
                                                            viewModel.unignoreConversation(conv.conversationKey, conv.title)
                                                        } else {
                                                            viewModel.ignoreConversation(conv)
                                                        }
                                                    }
                                                },
                                                onExportThreadTxt = {
                                                    conversation?.let { startExportThread(it, false) }
                                                },
                                                onExportThreadJson = {
                                                    conversation?.let { startExportThread(it, true) }
                                                },
                                                onDeleteThread = {
                                                    viewModel.deleteConversation(detailId)
                                                    selectedTabletConversationId = null
                                                },
                                                onShareImagePath = { path -> shareFile(path, "image/*") },
                                                onOpenImageExternal = { path -> openFileExternally(path, "image/*") },
                                                onCopiedMessage = viewModel::showMessage
                                            )
                                        } else {
                                            EmptyDetailPane(totalMessages = chatsState.totalMessages)
                                        }
                                    }
                                }
                            } else {
                                ChatsScreen(
                                    uiState = chatsState,
                                    hasNotificationAccess = hasNotificationAccess,
                                    isListenerConnected = isListenerConnected,
                                    isBatteryUnrestricted = isBatteryUnrestricted,
                                    watchedFolderCount = watchedFolders.size,
                                    setupItems = setupItems,
                                    onSearchChange = viewModel::updateChatSearch,
                                    onSelectFilter = viewModel::selectChatFilter,
                                    onSelectApp = viewModel::selectAppFilter,
                                    onOpenConversation = { id ->
                                        navController.navigate(Routes.thread(id))
                                    },
                                    onTogglePin = viewModel::togglePin,
                                    onDeleteConversation = viewModel::deleteConversation,
                                    onBatchPin = viewModel::setConversationsPinned,
                                    onBatchIgnore = viewModel::ignoreConversations,
                                    onBatchDelete = viewModel::deleteConversations,
                                    onOpenNotificationSettings = openNotificationSettings,
                                    onOpenMediaFolderGuide = { showMediaFolderGuide = true },
                                    onOpenBatterySettings = openBatterySettings,
                                    onOpenAppsTab = { navigateTopLevel(Routes.APPS) },
                                    onStatusPillClick = {
                                        if (!hasNotificationAccess) openNotificationSettings()
                                        else navigateTopLevel(Routes.VAULT)
                                    },
                                    onOpenSetupItem = { setupOverlayId = it.id },
                                    onDismissSetupItem = { viewModel.dismissSetupItem(it.id) }
                                )
                            }
                        }

                        composable(
                            route = Routes.THREAD,
                            arguments = listOf(navArgument("conversationId") { type = NavType.LongType })
                        ) { entry ->
                            val conversationId = entry.arguments?.getLong("conversationId") ?: return@composable
                            val conversation by viewModel.observeConversation(conversationId)
                                .collectAsStateWithLifecycle(initialValue = null)
                            val messages by viewModel.observeThreadMessages(conversationId)
                                .collectAsStateWithLifecycle(initialValue = emptyList())
                            val isIgnored = conversation?.conversationKey in ignoredKeys

                            ThreadDetailScreen(
                                conversation = conversation,
                                messages = messages,
                                isConversationIgnored = isIgnored,
                                showBackButton = true,
                                onBack = { navController.popBackStack() },
                                onTogglePin = {
                                    conversation?.let { viewModel.togglePin(it) }
                                },
                                onToggleIgnoreChat = {
                                    conversation?.let { conv ->
                                        if (isIgnored) {
                                            viewModel.unignoreConversation(conv.conversationKey, conv.title)
                                        } else {
                                            viewModel.ignoreConversation(conv)
                                        }
                                    }
                                },
                                onExportThreadTxt = {
                                    conversation?.let { startExportThread(it, false) }
                                },
                                onExportThreadJson = {
                                    conversation?.let { startExportThread(it, true) }
                                },
                                onDeleteThread = {
                                    viewModel.deleteConversation(conversationId)
                                    navController.popBackStack()
                                },
                                onShareImagePath = { path -> shareFile(path, "image/*") },
                                onOpenImageExternal = { path -> openFileExternally(path, "image/*") },
                                onCopiedMessage = viewModel::showMessage
                            )
                        }

                        composable(Routes.MEDIA) {
                            MediaVaultScreen(
                                activeTab = mediaTab,
                                allMedia = allMedia,
                                watchedFolders = watchedFolders,
                                scanRules = settings.safScanRules,
                                hasDismissedFolderTipsBanner = settings.hasDismissedFolderTipsBanner,
                                isScanning = isScanningSaf,
                                onSelectTab = viewModel::selectMediaTab,
                                onOpenFolderGuide = {
                                    openFolderGuideWithTips = false
                                    showMediaFolderGuide = true
                                },
                                onOpenFolderTips = {
                                    openFolderGuideWithTips = true
                                    showMediaFolderGuide = true
                                },
                                onOpenScanRules = { showSafScannerRules = true },
                                onDismissFolderTipsBanner = viewModel::dismissFolderTipsBanner,
                                onScanNow = { viewModel.scanSafFoldersNow() },
                                onShareMedia = { asset -> shareFile(asset.vaultFilePath, asset.mimeType) },
                                onOpenMediaExternal = { asset -> openFileExternally(asset.vaultFilePath, asset.mimeType) },
                                onDeleteMedia = viewModel::deleteMediaAsset,
                                onBatchDeleteMedia = viewModel::deleteMediaAssets
                            )
                        }

                        composable(Routes.APPS) {
                            AppPickerScreen(
                                apps = monitoredApps,
                                isLoading = isMonitoredAppsLoading,
                                searchQuery = appSearch,
                                hasNotificationAccess = hasNotificationAccess,
                                onSearchChange = viewModel::updateAppSearch,
                                onToggleApp = viewModel::setAppMonitored,
                                onRefreshApps = viewModel::refreshInstalledApps,
                                onOpenNotificationSettings = openNotificationSettings
                            )
                        }

                        composable(Routes.VAULT) {
                            VaultSettingsScreen(
                                settings = settings,
                                hasNotificationAccess = hasNotificationAccess,
                                isListenerConnected = isListenerConnected,
                                isBatteryUnrestricted = isBatteryUnrestricted,
                                hasPostNotificationPermission = hasPostNotificationPermission,
                                biometricAvailable = biometricAvailable,
                                watchedFolders = watchedFolders,
                                ignoredConversations = ignoredConversations,
                                storageStats = storageStats,
                                isScanningSaf = isScanningSaf,
                                onOpenNotificationSettings = openNotificationSettings,
                                onOpenBatterySettings = openBatterySettings,
                                onOpenMediaFolderGuide = {
                                    openFolderGuideWithTips = false
                                    showMediaFolderGuide = true
                                },
                                onOpenSafScanRules = { showSafScannerRules = true },
                                onScanSafNow = { viewModel.scanSafFoldersNow() },
                                onToggleAutoScanSaf = viewModel::setAutoScanSafOnNotification,
                                onToggleBiometricLock = onRequestBiometricEnable,
                                onSelectLockTimeout = viewModel::setAutoLockTimeoutSeconds,
                                onToggleFlagSecure = viewModel::setFlagSecureEnabled,
                                onToggleSkipOtp = viewModel::setSkipOtpMessages,
                                onToggleAlertOnDeleteOrEdit = toggleQuietAlerts,
                                onUnignoreConversation = { ignored ->
                                    viewModel.unignoreConversation(ignored.conversationKey, ignored.title)
                                },
                                onStartExportEncryptedBackup = startExportEncryptedBackup,
                                onStartImportEncryptedBackup = startImportEncryptedBackup,
                                onWipeEntireVault = onRequestWipeVault,
                                onSelectRetentionDays = viewModel::setRetentionDays,
                                onRunCleanupNow = viewModel::runCleanupNow,
                                onClearMediaSource = viewModel::clearMediaSource,
                                onReplayOnboarding = { isReplayingOnboarding = true }
                            )
                        }
                    }
                }
            }
        }

        val overlayItem = setupOverlayId?.let { id -> setupItems.firstOrNull { it.id == id } }
        if (setupOverlayId != null && overlayItem == null) {
            // The item was fixed or dismissed while open.
            LaunchedEffect(Unit) { setupOverlayId = null }
        }
        if (overlayItem != null) {
            val closeOverlay = { setupOverlayId = null }
            BackHandler(onBack = closeOverlay)
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    when (overlayItem) {
                        SetupItem.AccessOff -> AccessStep(
                            isAccessGranted = onboardingActions.isAccessGranted,
                            openAccess = onboardingActions.openAccess,
                            onResumeCheck = onboardingActions.requestRebind,
                            onNotNow = closeOverlay,
                            onContinue = closeOverlay,
                        )
                        SetupItem.BatteryRestricted -> KeepRunningStep(
                            isBatteryUnrestricted = {
                                isBatteryUnrestricted || onboardingActions.isBatteryUnrestricted()
                            },
                            openBattery = onboardingActions.openBattery,
                            onNotNow = closeOverlay,
                            onContinue = closeOverlay,
                        )
                        is SetupItem.MediaMissing -> ConnectMediaStep(
                            appKey = overlayItem.appKey,
                            watchedFolders = watchedFolders,
                            pickFolderForStep = onboardingActions.pickFolderForStep,
                            connectFolder = onboardingActions.connectFolder,
                            probeFolder = onboardingActions.probeFolder,
                            onContinue = closeOverlay,
                            onDoThisLater = closeOverlay,
                            recoveredFolderPick = onboardingActions.recoveredFolderPick,
                            onRecoveredFolderPickHandled = onboardingActions.onRecoveredFolderPickHandled,
                        )
                    }
                }
            }
        }
    }

    if (showMediaFolderGuide) {
        MediaFolderGuideSheet(
            watchedFolders = watchedFolders,
            installedPackages = installedPackages,
            scanRules = settings.safScanRules,
            isScanning = isScanningSaf,
            initialExpandTips = openFolderGuideWithTips,
            onChooseFolder = pickSafFolder,
            onEnablePreset = pickSafFolderAtPreset,
            onOpenScanRules = {
                showMediaFolderGuide = false
                openFolderGuideWithTips = false
                showSafScannerRules = true
            },
            onToggleFolder = viewModel::toggleWatchedFolder,
            onRemoveFolder = viewModel::removeWatchedFolder,
            onScanNow = { viewModel.scanSafFoldersNow() },
            onDismiss = {
                showMediaFolderGuide = false
                openFolderGuideWithTips = false
            }
        )
    }

    if (showSafScannerRules) {
        SafScannerRulesSheet(
            rules = settings.safScanRules,
            onUpdateRules = viewModel::updateSafScanRules,
            onDismiss = { showSafScannerRules = false }
        )
    }

    pendingBackupExportUriStr?.let { uriStr ->
        BackupPassphraseDialog(
            isExport = true,
            onDismiss = { pendingBackupExportUriStr = null },
            onConfirm = { passphrase ->
                pendingBackupExportUriStr = null
                viewModel.exportEncryptedVault(Uri.parse(uriStr), passphrase)
            }
        )
    }

    pendingBackupImportUriStr?.let { uriStr ->
        BackupPassphraseDialog(
            isExport = false,
            onDismiss = { pendingBackupImportUriStr = null },
            onConfirm = { passphrase ->
                pendingBackupImportUriStr = null
                viewModel.importEncryptedVault(Uri.parse(uriStr), passphrase)
            }
        )
    }

    busyOperationLabel?.let { label ->
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = OneUiCardElevated,
                border = BorderStroke(1.dp, OneUiDivider)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.5.dp,
                        color = OneUiBlue
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDetailPane(totalMessages: Int) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(OneUiBlueContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Forum,
                    contentDescription = null,
                    tint = OneUiBlue,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Select a conversation",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (totalMessages > 0) {
                    "$totalMessages archived message(s) ready to inspect, search, or export."
                } else {
                    "Choose any chat on the left to inspect edit history, deleted messages, and media."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextTertiary,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun openSystemNotificationListenerSettings(context: Context) {
    val intent = SystemSetupIntents.notificationAccess(context).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun openSystemBatterySettings(context: Context) {
    val batteryIntent = SystemSetupIntents.battery(context).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val opened = runCatching { context.startActivity(batteryIntent) }.isSuccess
    if (!opened) {
        val fallback = SystemSetupIntents.batteryFallback(context).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }
}

/**
 * Custom SAF tree picker contract that opens directly inside a target primary storage subfolder
 * (via [StorageManager.getPrimaryStorageVolume] + [DocumentsContract.EXTRA_INITIAL_URI]) so
 * non-technical users can just press "Use this folder › Allow".
 */
private class OpenDocumentTreeAtUriContract : ActivityResultContract<Uri?, Uri?>() {
    override fun createIntent(context: Context, input: Uri?): Intent {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val storageManager = context.getSystemService(StorageManager::class.java)
            storageManager?.primaryStorageVolume?.createOpenDocumentTreeIntent()
                ?: Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        } else {
            Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        }
        intent.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        )
        if (input != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, input)
        }
        return intent
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (resultCode == Activity.RESULT_OK) intent?.data else null
    }
}
