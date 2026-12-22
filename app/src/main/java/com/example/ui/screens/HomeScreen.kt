package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.LimitEditorDialog
import com.example.ui.components.UsageGaugeCard
import com.example.ui.components.WhatsAppQuotaCard
import com.example.ui.theme.LocalNetGuardColors
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.ProtectionStatus
import com.example.util.FormatUtils

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onRefresh: () -> Unit,
    onToggleMonitoring: (Boolean) -> Unit,
    onSaveDailyLimit: (Long) -> Unit,
    onToggleWhatsappLimit: (Boolean) -> Unit,
    onSaveWhatsappLimit: (Long) -> Unit,
    onPauseWhatsappBlock: () -> Unit,
    onResumeWhatsappBlock: () -> Unit,
    onBlockNow: () -> Unit,
    onUnblockNow: () -> Unit,
    onResumeBlocking: () -> Unit,
    onRequestUsagePermission: () -> Unit,
    onRequestVpnPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenExceptionsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showPhoneLimitDialog by remember { mutableStateOf(false) }
    var showWhatsappLimitDialog by remember { mutableStateOf(false) }

    if (showPhoneLimitDialog) {
        LimitEditorDialog(
            currentLimitBytes = uiState.settings.dailyLimitBytes,
            isWhatsAppLimit = false,
            onDismiss = { showPhoneLimitDialog = false },
            onSave = { newBytes ->
                onSaveDailyLimit(newBytes)
                showPhoneLimitDialog = false
            }
        )
    }

    if (showWhatsappLimitDialog) {
        LimitEditorDialog(
            currentLimitBytes = uiState.settings.whatsappDailyLimitBytes,
            isWhatsAppLimit = true,
            onDismiss = { showWhatsappLimitDialog = false },
            onSave = { newBytes ->
                onSaveWhatsappLimit(newBytes)
                showWhatsappLimitDialog = false
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "header") {
                HomeHeader(onRefresh = onRefresh)
            }

            item(key = "status_banner") {
                ProtectionStatusBanner(status = uiState.protectionStatus)
            }

            item(key = "permissions_card") {
                AnimatedVisibility(visible = !uiState.allPermissionsGranted) {
                    PermissionsSetupCard(
                        hasUsagePermission = uiState.hasUsageStatsPermission,
                        hasVpnPermission = uiState.hasVpnConsent,
                        hasNotificationPermission = uiState.hasNotificationPermission,
                        onRequestUsage = onRequestUsagePermission,
                        onRequestVpn = onRequestVpnPermission,
                        onRequestNotification = onRequestNotificationPermission
                    )
                }
            }

            item(key = "usage_gauge") {
                UsageGaugeCard(
                    usage = uiState.usage,
                    dailyLimitBytes = uiState.settings.dailyLimitBytes,
                    usageRatio = uiState.usageRatio,
                    remainingBytes = uiState.remainingBytes,
                    exceededBytes = uiState.exceededBytes,
                    status = uiState.protectionStatus,
                    countdownToMidnight = uiState.countdownToMidnight
                )
            }

            // Dedicated WhatsApp Independent Daily Quota Card
            item(key = "whatsapp_quota_card") {
                WhatsAppQuotaCard(
                    isLimitEnabled = uiState.settings.isWhatsappLimitEnabled,
                    usedBytes = uiState.usage.whatsappTotalBytes,
                    limitBytes = uiState.settings.whatsappDailyLimitBytes,
                    usageRatio = uiState.whatsappUsageRatio,
                    remainingBytes = uiState.whatsappRemainingBytes,
                    isBlockedNow = uiState.isWhatsappBlockedNow,
                    isPausedToday = uiState.settings.isWhatsappPausedForToday,
                    isLimitReached = uiState.isWhatsappLimitReached,
                    onToggleEnabled = onToggleWhatsappLimit,
                    onEditLimit = { showWhatsappLimitDialog = true },
                    onPauseWhatsappBlock = onPauseWhatsappBlock,
                    onResumeWhatsappBlock = onResumeWhatsappBlock
                )
            }

            item(key = "controls_card") {
                MonitoringControlsCard(
                    isMonitoringEnabled = uiState.settings.isMonitoringEnabled,
                    dailyLimitBytes = uiState.settings.dailyLimitBytes,
                    onToggleMonitoring = onToggleMonitoring,
                    onEditLimit = { showPhoneLimitDialog = true }
                )
            }

            item(key = "firewall_action_card") {
                InstantFirewallCard(
                    status = uiState.protectionStatus,
                    isAnyBlocked = uiState.isFirewallRunning || uiState.settings.isManualBlockEnabled,
                    whitelistedCount = uiState.whitelistedPackages.size,
                    onBlockNow = onBlockNow,
                    onUnblockNow = onUnblockNow,
                    onResumeBlocking = onResumeBlocking,
                    onOpenExceptions = onOpenExceptionsTab
                )
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun HomeHeader(onRefresh: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = stringResource(R.string.cd_app_shield),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        IconButton(
            onClick = onRefresh,
            modifier = Modifier.testTag("refresh_usage_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.cd_refresh_usage),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun ProtectionStatusBanner(status: ProtectionStatus) {
    val extraColors = LocalNetGuardColors.current

    val (bgTarget, fgTarget, icon, textRes) = when (status) {
        ProtectionStatus.BLOCKED_ALL -> Quadruple(
            extraColors.blockedContainer,
            extraColors.blocked,
            Icons.Rounded.Block,
            R.string.status_all_blocked
        )
        ProtectionStatus.BLOCKED_PHONE_ONLY -> Quadruple(
            extraColors.blockedContainer,
            extraColors.blocked,
            Icons.Rounded.Block,
            R.string.status_firewall_blocked
        )
        ProtectionStatus.BLOCKED_WHATSAPP_ONLY -> Quadruple(
            extraColors.warningContainer,
            extraColors.onWarningContainer,
            Icons.Rounded.Chat,
            R.string.status_whatsapp_only_blocked
        )
        ProtectionStatus.ACTIVE_WARNING -> Quadruple(
            extraColors.warningContainer,
            extraColors.warning,
            Icons.Rounded.WarningAmber,
            R.string.status_monitoring_warning
        )
        ProtectionStatus.PAUSED_TODAY -> Quadruple(
            extraColors.warningContainer,
            extraColors.onWarningContainer,
            Icons.Rounded.LockOpen,
            R.string.status_paused_today
        )
        ProtectionStatus.ACTIVE_SAFE -> Quadruple(
            extraColors.successContainer,
            extraColors.onSuccessContainer,
            Icons.Rounded.CheckCircle,
            R.string.status_monitoring_active
        )
        ProtectionStatus.OFF -> Quadruple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.Shield,
            R.string.status_monitoring_off
        )
    }

    val bgColor by animateColorAsState(bgTarget, label = "status_bg")
    val fgColor by animateColorAsState(fgTarget, label = "status_fg")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("protection_status_banner"),
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(textRes),
                style = MaterialTheme.typography.titleSmall,
                color = fgColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun PermissionsSetupCard(
    hasUsagePermission: Boolean,
    hasVpnPermission: Boolean,
    hasNotificationPermission: Boolean,
    onRequestUsage: () -> Unit,
    onRequestVpn: () -> Unit,
    onRequestNotification: () -> Unit
) {
    val extraColors = LocalNetGuardColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extraColors.warning.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.permissions_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.permissions_card_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PermissionRowItem(
                icon = Icons.Rounded.DataUsage,
                title = stringResource(R.string.perm_usage_title),
                description = stringResource(R.string.perm_usage_desc),
                granted = hasUsagePermission,
                testTag = "grant_usage_permission_button",
                onGrant = onRequestUsage
            )

            HorizontalDivider(color = extraColors.cardBorder)

            PermissionRowItem(
                icon = Icons.Rounded.VpnKey,
                title = stringResource(R.string.perm_vpn_title),
                description = stringResource(R.string.perm_vpn_desc),
                granted = hasVpnPermission,
                testTag = "grant_vpn_permission_button",
                onGrant = onRequestVpn
            )

            HorizontalDivider(color = extraColors.cardBorder)

            PermissionRowItem(
                icon = Icons.Rounded.NotificationsActive,
                title = stringResource(R.string.perm_notif_title),
                description = stringResource(R.string.perm_notif_desc),
                granted = hasNotificationPermission,
                testTag = "grant_notification_permission_button",
                onGrant = onRequestNotification
            )
        }
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    testTag: String,
    onGrant: () -> Unit
) {
    val extraColors = LocalNetGuardColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    color = if (granted) extraColors.successContainer else MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) extraColors.success else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (granted) {
            Surface(
                shape = RoundedCornerShape(50),
                color = extraColors.successContainer
            ) {
                Text(
                    text = stringResource(R.string.perm_granted_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = extraColors.onSuccessContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        } else {
            FilledTonalButton(
                onClick = onGrant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag(testTag)
            ) {
                Text(stringResource(R.string.perm_grant_button))
            }
        }
    }
}

@Composable
private fun MonitoringControlsCard(
    isMonitoringEnabled: Boolean,
    dailyLimitBytes: Long,
    onToggleMonitoring: (Boolean) -> Unit,
    onEditLimit: () -> Unit
) {
    val extraColors = LocalNetGuardColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extraColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.toggle_monitoring_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.toggle_monitoring_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = isMonitoringEnabled,
                    onCheckedChange = onToggleMonitoring,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("monitoring_toggle_switch")
                )
            }

            HorizontalDivider(color = extraColors.cardBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.daily_limit_title),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatBytesArabic(dailyLimitBytes),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                FilledTonalButton(
                    onClick = onEditLimit,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("edit_daily_limit_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.edit_limit_button))
                }
            }
        }
    }
}

@Composable
private fun InstantFirewallCard(
    status: ProtectionStatus,
    isAnyBlocked: Boolean,
    whitelistedCount: Int,
    onBlockNow: () -> Unit,
    onUnblockNow: () -> Unit,
    onResumeBlocking: () -> Unit,
    onOpenExceptions: () -> Unit
) {
    val extraColors = LocalNetGuardColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extraColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isAnyBlocked) {
                Button(
                    onClick = onUnblockNow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unblock_internet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.action_unblock_now),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else if (status == ProtectionStatus.PAUSED_TODAY) {
                Button(
                    onClick = onResumeBlocking,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extraColors.blocked,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("resume_blocking_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.action_resume_blocking),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onBlockNow,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = extraColors.blocked
                    ),
                    border = BorderStroke(1.2.dp, extraColors.blocked.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("block_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.action_block_now),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Surface(
                onClick = onOpenExceptions,
                shape = RoundedCornerShape(14.dp),
                color = extraColors.successContainer.copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_exceptions_quick_link")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.cd_whatsapp_badge),
                            tint = extraColors.success,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.exceptions_count_summary, whitelistedCount),
                            style = MaterialTheme.typography.labelLarge,
                            color = extraColors.onSuccessContainer
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = extraColors.onSuccessContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
