package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.AppPickerScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.MediaVaultScreen
import com.example.ui.screens.ThreadDetailScreen
import com.example.ui.screens.VaultSettingsScreen
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.OneUiBlue
import com.example.ui.theme.OneUiBlueContainer
import com.example.ui.theme.OneUiSurface
import com.example.ui.theme.TextSecondary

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
        selectedIcon = Icons.Rounded.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        tag = "nav_vault"
    )
)

@Composable
fun EchoVaultRoot(
    viewModel: EchoVaultViewModel,
    biometricAvailable: Boolean,
    onRequestBiometricEnable: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val chatsState by viewModel.chatsUiState.collectAsStateWithLifecycle()
    val hasNotificationAccess by viewModel.hasNotificationAccess.collectAsStateWithLifecycle()
    val isListenerConnected by viewModel.isListenerConnected.collectAsStateWithLifecycle()
    val isBatteryUnrestricted by viewModel.isBatteryUnrestricted.collectAsStateWithLifecycle()
    val mediaTab by viewModel.mediaTab.collectAsStateWithLifecycle()
    val allMedia by viewModel.allMedia.collectAsStateWithLifecycle()
    val isScanningSaf by viewModel.isScanningSaf.collectAsStateWithLifecycle()
    val appSearch by viewModel.appSearchQuery.collectAsStateWithLifecycle()
    val monitoredApps by viewModel.monitoredApps.collectAsStateWithLifecycle()
    val watchedFolders by viewModel.watchedFolders.collectAsStateWithLifecycle()
    val settings by viewModel.vaultSettings.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.addWatchedSafFolder(uri)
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
    val pickSafFolder = {
        viewModel.markExternalLauncherStarted()
        safFolderLauncher.launch(null)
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        val useRail = maxWidth >= 600.dp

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
                    NavHost(
                        navController = navController,
                        startDestination = Routes.CHATS,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        composable(Routes.CHATS) {
                            ChatsScreen(
                                uiState = chatsState,
                                hasNotificationAccess = hasNotificationAccess,
                                isListenerConnected = isListenerConnected,
                                isBatteryUnrestricted = isBatteryUnrestricted,
                                watchedFolderCount = watchedFolders.size,
                                hasDismissedSetupBanner = settings.hasDismissedSetupBanner,
                                onSearchChange = viewModel::updateChatSearch,
                                onSelectFilter = viewModel::selectChatFilter,
                                onSelectApp = viewModel::selectAppFilter,
                                onOpenConversation = { id ->
                                    navController.navigate(Routes.thread(id))
                                },
                                onTogglePin = viewModel::togglePin,
                                onDeleteConversation = viewModel::deleteConversation,
                                onOpenNotificationSettings = openNotificationSettings,
                                onPickSafFolder = pickSafFolder,
                                onOpenBatterySettings = openBatterySettings,
                                onDismissSetupBanner = viewModel::dismissSetupBanner
                            )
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

                            ThreadDetailScreen(
                                conversation = conversation,
                                messages = messages,
                                onBack = { navController.popBackStack() },
                                onTogglePin = {
                                    conversation?.let { viewModel.togglePin(it) }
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
                                isScanning = isScanningSaf,
                                onSelectTab = viewModel::selectMediaTab,
                                onPickSafFolder = pickSafFolder,
                                onScanNow = viewModel::scanSafFoldersNow,
                                onShareMedia = { asset -> shareFile(asset.vaultFilePath, asset.mimeType) },
                                onOpenMediaExternal = { asset -> openFileExternally(asset.vaultFilePath, asset.mimeType) },
                                onDeleteMedia = viewModel::deleteMediaAsset
                            )
                        }

                        composable(Routes.APPS) {
                            AppPickerScreen(
                                apps = monitoredApps,
                                searchQuery = appSearch,
                                onSearchChange = viewModel::updateAppSearch,
                                onToggleApp = viewModel::setAppMonitored,
                                onRefreshApps = viewModel::refreshInstalledApps
                            )
                        }

                        composable(Routes.VAULT) {
                            VaultSettingsScreen(
                                settings = settings,
                                hasNotificationAccess = hasNotificationAccess,
                                isListenerConnected = isListenerConnected,
                                isBatteryUnrestricted = isBatteryUnrestricted,
                                biometricAvailable = biometricAvailable,
                                watchedFolders = watchedFolders,
                                storageStats = storageStats,
                                isScanningSaf = isScanningSaf,
                                onOpenNotificationSettings = openNotificationSettings,
                                onOpenBatterySettings = openBatterySettings,
                                onAddSafFolder = pickSafFolder,
                                onToggleSafFolder = viewModel::toggleWatchedFolder,
                                onRemoveSafFolder = viewModel::removeWatchedFolder,
                                onScanSafNow = viewModel::scanSafFoldersNow,
                                onToggleAutoScanSaf = viewModel::setAutoScanSafOnNotification,
                                onToggleBiometricLock = onRequestBiometricEnable,
                                onSelectLockTimeout = viewModel::setAutoLockTimeoutSeconds,
                                onToggleFlagSecure = viewModel::setFlagSecureEnabled,
                                onToggleSkipOtp = viewModel::setSkipOtpMessages,
                                onSelectRetentionDays = viewModel::setRetentionDays,
                                onRunCleanupNow = viewModel::runCleanupNow,
                                onClearMediaSource = viewModel::clearMediaSource
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun openSystemNotificationListenerSettings(context: Context) {
    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun openSystemBatterySettings(context: Context) {
    val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val opened = runCatching { context.startActivity(batteryIntent) }.isSuccess
    if (!opened) {
        val fallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }
}
