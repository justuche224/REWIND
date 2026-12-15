package com.zynkart.rewind.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.R
import com.zynkart.rewind.data.local.MonitoredAppEntity
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.ui.components.DeletedPill
import com.zynkart.rewind.ui.components.EditedPill
import com.zynkart.rewind.ui.components.OneUiGroupCard
import com.zynkart.rewind.ui.components.PopularFolderPreset
import com.zynkart.rewind.ui.theme.AmoledBlack
import com.zynkart.rewind.ui.theme.DeletedContainer
import com.zynkart.rewind.ui.theme.DeletedCoral
import com.zynkart.rewind.ui.theme.EditedAmber
import com.zynkart.rewind.ui.theme.EditedContainer
import com.zynkart.rewind.ui.theme.LiveContainer
import com.zynkart.rewind.ui.theme.LiveEmerald
import com.zynkart.rewind.ui.theme.MediaContainer
import com.zynkart.rewind.ui.theme.MediaViolet
import com.zynkart.rewind.ui.theme.OneUiBlue
import com.zynkart.rewind.ui.theme.OneUiBlueContainer
import com.zynkart.rewind.ui.theme.OneUiCard
import com.zynkart.rewind.ui.theme.OneUiCardElevated
import com.zynkart.rewind.ui.theme.OneUiDivider
import com.zynkart.rewind.ui.theme.OneUiOutline
import com.zynkart.rewind.ui.theme.OneUiSurface
import com.zynkart.rewind.ui.theme.TextPrimary
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary

enum class OnboardingStep(val title: String) {
    WELCOME("Welcome"),
    TIPS("Smart Tips"),
    PERMISSIONS("Permissions"),
    APPS("Apps to Track"),
    FOLDERS("Saved Folders")
}

@Composable
fun OnboardingScreen(
    isReplay: Boolean,
    hasNotificationAccess: Boolean,
    isListenerConnected: Boolean,
    isBatteryUnrestricted: Boolean,
    quietAlertsEnabled: Boolean,
    hasPostNotificationPermission: Boolean,
    monitoredApps: List<MonitoredAppEntity>,
    isMonitoredAppsLoading: Boolean,
    watchedFolders: List<WatchedFolderEntity>,
    onOpenNotificationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onToggleQuietAlerts: (Boolean) -> Unit,
    onToggleApp: (String, Boolean) -> Unit,
    onEnableAllMessagingApps: (Collection<String>) -> Unit,
    onRefreshApps: () -> Unit,
    onEnableFolderPreset: (PopularFolderPreset) -> Unit,
    onToggleWatchedFolder: (String, Boolean) -> Unit,
    onChooseCustomFolder: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentStepIndex by rememberSaveable { mutableIntStateOf(0) }
    val steps = OnboardingStep.entries
    val currentStep = steps[currentStepIndex.coerceIn(0, steps.lastIndex)]

    BackHandler(enabled = currentStepIndex > 0 || isReplay) {
        if (currentStepIndex > 0) {
            currentStepIndex -= 1
        } else if (isReplay) {
            onFinish()
        }
    }

    val accentGlowColor by animateColorAsState(
        targetValue = when (currentStep) {
            OnboardingStep.WELCOME -> OneUiBlue
            OnboardingStep.TIPS -> EditedAmber
            OnboardingStep.PERMISSIONS -> if (hasNotificationAccess) LiveEmerald else OneUiBlue
            OnboardingStep.APPS -> OneUiBlue
            OnboardingStep.FOLDERS -> MediaViolet
        },
        label = "onboarding_accent_glow"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentGlowColor.copy(alpha = 0.16f),
                            accentGlowColor.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.06f),
                        radius = size.maxDimension * 0.58f
                    ),
                    radius = size.maxDimension * 0.58f,
                    center = Offset(size.width * 0.5f, size.height * 0.06f)
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Top Progress & Skip/Close Chrome
            OnboardingTopChrome(
                currentStepIndex = currentStepIndex,
                totalSteps = steps.size,
                stepLabel = currentStep.title,
                isReplay = isReplay,
                accentColor = accentGlowColor,
                onSkipOrClose = onFinish
            )

            // Main Animated Step Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = currentStepIndex,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        val enter = slideInHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            initialOffsetX = { width -> if (forward) width / 3 else -width / 3 }
                        ) + fadeIn()
                        val exit = slideOutHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            targetOffsetX = { width -> if (forward) -width / 4 else width / 4 }
                        ) + fadeOut()
                        (enter togetherWith exit).using(SizeTransform(clip = false))
                    },
                    label = "onboarding_step_transition"
                ) { stepIdx ->
                    when (steps[stepIdx]) {
                        OnboardingStep.WELCOME -> WelcomeStepContent()
                        OnboardingStep.TIPS -> TipsStepContent()
                        OnboardingStep.PERMISSIONS -> PermissionsStepContent(
                            hasNotificationAccess = hasNotificationAccess,
                            isListenerConnected = isListenerConnected,
                            isBatteryUnrestricted = isBatteryUnrestricted,
                            quietAlertsEnabled = quietAlertsEnabled,
                            hasPostNotificationPermission = hasPostNotificationPermission,
                            onOpenNotificationSettings = onOpenNotificationSettings,
                            onOpenBatterySettings = onOpenBatterySettings,
                            onToggleQuietAlerts = onToggleQuietAlerts
                        )
                        OnboardingStep.APPS -> TrackedAppsStepContent(
                            apps = monitoredApps,
                            isLoading = isMonitoredAppsLoading,
                            onToggleApp = onToggleApp,
                            onEnableAllMessagingApps = onEnableAllMessagingApps,
                            onRefreshApps = onRefreshApps
                        )
                        OnboardingStep.FOLDERS -> SavedFoldersStepContent(
                            monitoredApps = monitoredApps,
                            watchedFolders = watchedFolders,
                            onEnablePreset = onEnableFolderPreset,
                            onToggleFolder = onToggleWatchedFolder,
                            onChooseCustomFolder = onChooseCustomFolder
                        )
                    }
                }
            }

            // Pinned Bottom Navigation Bar
            OnboardingBottomBar(
                currentStepIndex = currentStepIndex,
                totalSteps = steps.size,
                isReplay = isReplay,
                onBack = { if (currentStepIndex > 0) currentStepIndex -= 1 },
                onNextOrFinish = {
                    if (currentStepIndex < steps.lastIndex) {
                        currentStepIndex += 1
                    } else {
                        onFinish()
                    }
                }
            )
        }
    }
}

@Composable
private fun OnboardingTopChrome(
    currentStepIndex: Int,
    totalSteps: Int,
    stepLabel: String,
    isReplay: Boolean,
    accentColor: Color,
    onSkipOrClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "STEP ${currentStepIndex + 1} OF $totalSteps • ${stepLabel.uppercase()}",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            TextButton(
                onClick = onSkipOrClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("onboarding_skip_button")
            ) {
                Text(
                    text = stringResource(
                        if (isReplay) R.string.onboarding_close else R.string.onboarding_skip
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(totalSteps) { index ->
                val isCompletedOrActive = index <= currentStepIndex
                val weight by animateFloatAsState(
                    targetValue = if (index == currentStepIndex) 1.65f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "step_segment_weight_$index"
                )
                val barColor by animateColorAsState(
                    targetValue = when {
                        index == currentStepIndex -> accentColor
                        isCompletedOrActive -> accentColor.copy(alpha = 0.5f)
                        else -> OneUiCardElevated
                    },
                    label = "step_segment_color_$index"
                )
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }
    }
}

@Composable
private fun OnboardingBottomBar(
    currentStepIndex: Int,
    totalSteps: Int,
    isReplay: Boolean,
    onBack: () -> Unit,
    onNextOrFinish: () -> Unit
) {
    val isFirst = currentStepIndex == 0
    val isLast = currentStepIndex == totalSteps - 1

    Surface(
        color = OneUiSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, OneUiDivider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isFirst) {
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, OneUiOutline),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("onboarding_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.onboarding_back),
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.onboarding_back),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
            }

            Button(
                onClick = onNextOrFinish,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OneUiBlue,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag(if (isLast) "onboarding_finish_button" else "onboarding_next_button")
            ) {
                Text(
                    text = when {
                        isFirst -> stringResource(R.string.onboarding_get_started)
                        isLast && isReplay -> stringResource(R.string.onboarding_done)
                        isLast -> stringResource(R.string.onboarding_finish)
                        else -> stringResource(R.string.onboarding_continue)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun WelcomeStepContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        // Hero Emblem + Title
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(OneUiBlueContainer, MediaContainer)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = OneUiBlue,
                    modifier = Modifier.size(30.dp)
                )
            }
            Column {
                Text(
                    text = "Welcome to Rewind",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary
                )
                Text(
                    text = "Your private on-device message & media archive",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // Authentic Mini Preview Card showing what Rewind captures
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = OneUiCard,
            border = BorderStroke(1.dp, OneUiBlue.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PREVIEW • ARCHIVED TIMELINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = OneUiBlue
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DeletedPill()
                        EditedPill()
                    }
                }

                // Sample recovered deleted bubble
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = OneUiCardElevated,
                    border = BorderStroke(1.dp, DeletedCoral.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Alex • WhatsApp",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "Unsent 2m later",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeletedCoral
                            )
                        }
                        Text(
                            text = "Actually meet at Gate B instead — I'll bring the spare passes!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }

                // Sample edit revision bubble
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = OneUiCardElevated,
                    border = BorderStroke(1.dp, EditedAmber.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Design Team • Telegram",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "Edited",
                                style = MaterialTheme.typography.labelSmall,
                                color = EditedAmber
                            )
                        }
                        Text(
                            text = "Original: Let's push launch to Friday at 4pm",
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDecoration = TextDecoration.LineThrough
                            ),
                            color = TextTertiary
                        )
                        Text(
                            text = "Updated: Launch confirmed for Thursday at 2pm",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Core Value Pillars
        OneUiGroupCard {
            WelcomePillarRow(
                icon = Icons.Rounded.History,
                iconTint = DeletedCoral,
                iconBg = DeletedContainer,
                title = "Rewind deleted & edited messages",
                subtitle = "See original text even after someone deletes or quietly edits a chat message."
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)
            WelcomePillarRow(
                icon = Icons.Rounded.PhotoLibrary,
                iconTint = MediaViolet,
                iconBg = MediaContainer,
                title = "Back up chat photos, videos & voice notes",
                subtitle = "Saves notification previews automatically and backs up full files from folders you approve."
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)
            WelcomePillarRow(
                icon = Icons.Rounded.Shield,
                iconTint = LiveEmerald,
                iconBg = LiveContainer,
                title = "100% private & offline on your phone",
                subtitle = "No cloud servers, no accounts, and no tracking. Everything stays strictly on your device."
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun WelcomePillarRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun TipsStepContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(EditedContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = EditedAmber,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tips for Best Results",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Four quick habits that make message & media recovery rock-solid",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        OnboardingTipCard(
            icon = Icons.Rounded.NotificationsActive,
            iconTint = OneUiBlue,
            iconBg = OneUiBlueContainer,
            tag = "Notifications",
            tagColor = OneUiBlue,
            tagBg = OneUiBlueContainer,
            title = "Keep chat notifications turned ON",
            body = "Rewind captures messages as notifications arrive. Chats that are muted inside your messaging app—or currently open on screen—don't post Android notifications."
        )

        OnboardingTipCard(
            icon = Icons.Rounded.FolderCopy,
            iconTint = MediaViolet,
            iconBg = MediaContainer,
            tag = "Media Backup",
            tagColor = MediaViolet,
            tagBg = MediaContainer,
            title = "Enable Auto-Download & Save to Gallery",
            body = "In WhatsApp (Storage and data › Media auto-download) or Telegram (Save to Gallery), turn on auto-download so incoming photos, videos, and voice notes save before a sender deletes them."
        )

        OnboardingTipCard(
            icon = Icons.Rounded.AutoAwesome,
            iconTint = LiveEmerald,
            iconBg = LiveContainer,
            tag = "Smart Scan",
            tagColor = LiveEmerald,
            tagBg = LiveContainer,
            title = "Smart folder scanning saves storage",
            body = "Connecting WhatsApp Media scans the 6 real chat folders (including Private & weekly Voice Notes) while automatically skipping Stickers, Profile Photos, and Sent files."
        )

        OnboardingTipCard(
            icon = Icons.Rounded.Lock,
            iconTint = EditedAmber,
            iconBg = EditedContainer,
            tag = "Privacy",
            tagColor = EditedAmber,
            tagBg = EditedContainer,
            title = "2FA codes skipped & optional Biometric Lock",
            body = "One-time login and OTP verification codes are skipped by default. Anytime in Settings, you can enable Biometric Lock, block screenshots, or export encrypted .rewind backups."
        )

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun OnboardingTipCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    tag: String,
    tagColor: Color,
    tagBg: Color,
    title: String,
    body: String
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = OneUiCard,
        border = BorderStroke(1.dp, OneUiDivider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = tagBg
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = tagColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}
