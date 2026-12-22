package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalNetGuardColors
import com.example.util.FormatUtils

@Composable
fun WhatsAppQuotaCard(
    isLimitEnabled: Boolean,
    usedBytes: Long,
    limitBytes: Long,
    usageRatio: Float,
    remainingBytes: Long,
    isBlockedNow: Boolean,
    isPausedToday: Boolean,
    isLimitReached: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onEditLimit: () -> Unit,
    onPauseWhatsappBlock: () -> Unit,
    onResumeWhatsappBlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extraColors = LocalNetGuardColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = usageRatio.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "wa_progress"
    )

    val accentTarget = when {
        !isLimitEnabled -> extraColors.success
        isBlockedNow -> extraColors.blocked
        isPausedToday && isLimitReached -> extraColors.warning
        usageRatio >= 0.80f -> extraColors.warning
        else -> extraColors.success
    }
    val animatedAccent by animateColorAsState(accentTarget, label = "wa_accent")

    val borderColor = if (isBlockedNow) {
        extraColors.blocked.copy(alpha = 0.45f)
    } else {
        extraColors.success.copy(alpha = 0.30f)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("whatsapp_quota_card"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row with WhatsApp icon + title + ON/OFF switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = animatedAccent.copy(alpha = 0.14f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isBlockedNow) Icons.Rounded.Block else Icons.Rounded.Chat,
                        contentDescription = stringResource(R.string.cd_whatsapp_badge),
                        tint = animatedAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wa_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            if (isLimitEnabled) R.string.wa_card_subtitle_enabled
                            else R.string.wa_card_subtitle_disabled
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = isLimitEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = extraColors.success
                    ),
                    modifier = Modifier.testTag("whatsapp_limit_toggle_switch")
                )
            }

            AnimatedVisibility(visible = isLimitEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Usage & Limit numbers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = FormatUtils.formatBytesShortArabic(usedBytes),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(
                                    R.string.usage_of_limit,
                                    FormatUtils.formatBytesShortArabic(limitBytes)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FilledTonalButton(
                            onClick = onEditLimit,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("edit_whatsapp_limit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.wa_edit_limit_button),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    // Progress Bar
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = animatedAccent,
                        trackColor = extraColors.gaugeTrack,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                    )

                    // Status Pill
                    val statusText = when {
                        isBlockedNow -> stringResource(R.string.wa_status_blocked)
                        isPausedToday && isLimitReached -> stringResource(R.string.wa_status_paused)
                        usageRatio >= 0.80f -> stringResource(
                            R.string.wa_status_warning,
                            FormatUtils.formatBytesShortArabic(remainingBytes)
                        )
                        else -> stringResource(
                            R.string.wa_status_running,
                            FormatUtils.formatBytesShortArabic(remainingBytes)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = animatedAccent.copy(alpha = 0.10f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = animatedAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    // Independent WhatsApp unblock / resume action if WhatsApp hit its limit
                    if (isBlockedNow) {
                        OutlinedButton(
                            onClick = onPauseWhatsappBlock,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("unblock_whatsapp_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.wa_unblock_button))
                        }
                    } else if (isPausedToday && isLimitReached) {
                        OutlinedButton(
                            onClick = onResumeWhatsappBlock,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("resume_whatsapp_block_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.wa_resume_block_button))
                        }
                    }
                }
            }
        }
    }
}
