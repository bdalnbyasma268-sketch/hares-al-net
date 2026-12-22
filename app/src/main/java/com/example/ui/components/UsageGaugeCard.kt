package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.network.DailyUsageSnapshot
import com.example.ui.theme.LocalNetGuardColors
import com.example.ui.viewmodel.ProtectionStatus
import com.example.util.FormatUtils

@Composable
fun UsageGaugeCard(
    usage: DailyUsageSnapshot,
    dailyLimitBytes: Long,
    usageRatio: Float,
    remainingBytes: Long,
    exceededBytes: Long,
    status: ProtectionStatus,
    countdownToMidnight: String,
    modifier: Modifier = Modifier
) {
    val extraColors = LocalNetGuardColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = usageRatio.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "usage_arc_progress"
    )

    val targetAccent = when (status) {
        ProtectionStatus.BLOCKED_PHONE_ONLY,
        ProtectionStatus.BLOCKED_ALL -> extraColors.blocked
        ProtectionStatus.ACTIVE_WARNING,
        ProtectionStatus.PAUSED_TODAY -> extraColors.warning
        ProtectionStatus.BLOCKED_WHATSAPP_ONLY -> if (usageRatio >= 0.80f) extraColors.warning else MaterialTheme.colorScheme.primary
        ProtectionStatus.ACTIVE_SAFE,
        ProtectionStatus.OFF -> MaterialTheme.colorScheme.primary
    }
    val animatedAccent by animateColorAsState(targetValue = targetAccent, label = "gauge_accent")

    val percentInt = (usageRatio * 100f).toInt().coerceAtLeast(0)
    val gaugeTrackColor = extraColors.gaugeTrack

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extraColors.cardBorder),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top source indicator pill
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Text(
                    text = if (usage.isAccurateSystemStats) {
                        stringResource(R.string.usage_source_accurate)
                    } else {
                        stringResource(R.string.usage_source_live)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Radial Arc Gauge
            Box(
                modifier = Modifier
                    .widthIn(max = 240.dp)
                    .fillMaxWidth(0.76f)
                    .aspectRatio(1.12f),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 18.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset(
                        x = (size.width - diameter) / 2f,
                        y = (size.height - diameter) / 2f + 10.dp.toPx()
                    )
                    val arcSize = Size(diameter, diameter)
                    val startAngle = 145f
                    val maxSweep = 250f

                    // Track Arc
                    drawArc(
                        color = gaugeTrackColor,
                        startAngle = startAngle,
                        sweepAngle = maxSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    // Active Progress Arc
                    val sweep = (maxSweep * animatedProgress).coerceAtLeast(
                        if (usage.totalBytes > 0L) 6f else 0f
                    )
                    if (sweep > 0f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    animatedAccent.copy(alpha = 0.78f),
                                    animatedAccent,
                                    animatedAccent
                                )
                            ),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.usage_today_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = FormatUtils.formatBytesShortArabic(usage.totalBytes),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(
                            R.string.usage_of_limit,
                            FormatUtils.formatBytesShortArabic(dailyLimitBytes)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = animatedAccent.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = if (exceededBytes > 0L) {
                                stringResource(
                                    R.string.usage_exceeded,
                                    FormatUtils.formatBytesShortArabic(exceededBytes)
                                )
                            } else {
                                "${percentInt}% • " + stringResource(
                                    R.string.usage_remaining,
                                    FormatUtils.formatBytesShortArabic(remainingBytes)
                                )
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = animatedAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Mobile Data & Wi-Fi split metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NetworkSplitPill(
                    icon = Icons.Rounded.CellTower,
                    label = stringResource(R.string.usage_mobile_label),
                    value = FormatUtils.formatBytesShortArabic(usage.mobileBytes),
                    accentColor = extraColors.mobileAccent,
                    containerColor = extraColors.mobileContainer,
                    modifier = Modifier.weight(1f)
                )
                NetworkSplitPill(
                    icon = Icons.Rounded.Wifi,
                    label = stringResource(R.string.usage_wifi_label),
                    value = FormatUtils.formatBytesShortArabic(usage.wifiBytes),
                    accentColor = extraColors.wifiAccent,
                    containerColor = extraColors.wifiContainer,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Midnight reset countdown footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.midnight_reset_countdown, countdownToMidnight),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NetworkSplitPill(
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(accentColor.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
