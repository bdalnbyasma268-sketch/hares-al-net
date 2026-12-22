package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DailyUsageEntity
import com.example.data.network.AppUsageItem
import com.example.ui.theme.LocalNetGuardColors
import com.example.ui.viewmodel.MainUiState
import com.example.util.FormatUtils

@Composable
fun HistoryScreen(
    uiState: MainUiState,
    onRequestUsagePermission: () -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToHome)

    val extraColors = LocalNetGuardColors.current
    val todayKey = FormatUtils.todayDateKey()
    val historyAscending = uiState.recentHistory.reversed()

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
            item(key = "history_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.history_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 7-Day Usage Bar Chart Card
            item(key = "weekly_chart") {
                if (historyAscending.isEmpty()) {
                    EmptyHistoryCard()
                } else {
                    WeeklyUsageChartCard(
                        records = historyAscending,
                        todayKey = todayKey
                    )
                }
            }

            // Top Apps Today Section
            item(key = "top_apps_section_title") {
                Text(
                    text = stringResource(R.string.history_top_apps_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (!uiState.hasUsageStatsPermission) {
                item(key = "usage_perm_prompt") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extraColors.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DataUsage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = stringResource(R.string.history_top_apps_need_perm),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            FilledTonalButton(
                                onClick = onRequestUsagePermission,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("history_grant_usage_button")
                            ) {
                                Text(stringResource(R.string.perm_grant_button))
                            }
                        }
                    }
                }
            } else if (uiState.topAppsToday.isEmpty()) {
                item(key = "no_app_stats_yet") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extraColors.cardBorder)
                    ) {
                        Text(
                            text = stringResource(R.string.history_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        )
                    }
                }
            } else {
                val maxAppBytes = uiState.topAppsToday.maxOf { it.totalBytes }.coerceAtLeast(1L)
                items(
                    items = uiState.topAppsToday,
                    key = { "app_usage_${it.packageName}" }
                ) { appItem ->
                    TopAppUsageRow(
                        item = appItem,
                        maxBytes = maxAppBytes,
                        isWhitelisted = uiState.whitelistedPackages.contains(appItem.packageName)
                    )
                }
            }

            // Daily Records List
            if (uiState.recentHistory.isNotEmpty()) {
                items(
                    items = uiState.recentHistory,
                    key = { "day_record_${it.dateKey}" }
                ) { record ->
                    DailyRecordCard(
                        record = record,
                        isToday = record.dateKey == todayKey
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard() {
    val extraColors = LocalNetGuardColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extraColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_history_1797713370693),
                contentDescription = stringResource(R.string.cd_empty_history),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(140.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Text(
                text = stringResource(R.string.history_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.history_empty_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun WeeklyUsageChartCard(
    records: List<DailyUsageEntity>,
    todayKey: String
) {
    val extraColors = LocalNetGuardColors.current
    val maxScale = records.maxOf { maxOf(it.totalBytes, it.limitBytes) }.coerceAtLeast(1L)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extraColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.history_chart_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                records.forEach { day ->
                    val fraction = (day.totalBytes.toFloat() / maxScale.toFloat())
                        .coerceIn(0.06f, 1f)
                    val exceeded = day.totalBytes >= day.limitBytes || day.blockedTriggered
                    val barColor = if (exceeded) {
                        extraColors.blocked
                    } else if (day.dateKey == todayKey) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Text(
                            text = FormatUtils.formatBytesShortArabic(day.totalBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.48f)
                                    .fillMaxHeight(fraction)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(barColor)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (day.dateKey == todayKey) {
                                stringResource(R.string.history_today_tag)
                            } else {
                                FormatUtils.formatArabicDayLabel(day.dateKey)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (day.dateKey == todayKey) FontWeight.Bold else FontWeight.Normal,
                            color = if (day.dateKey == todayKey) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopAppUsageRow(
    item: AppUsageItem,
    maxBytes: Long,
    isWhitelisted: Boolean
) {
    val extraColors = LocalNetGuardColors.current
    val progress = (item.totalBytes.toFloat() / maxBytes.toFloat()).coerceIn(0.03f, 1f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extraColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = item.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isWhitelisted) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = extraColors.successContainer
                        ) {
                            Text(
                                text = stringResource(R.string.exceptions_allowed_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = extraColors.onSuccessContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = FormatUtils.formatBytesShortArabic(item.totalBytes),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                color = if (isWhitelisted) extraColors.success else MaterialTheme.colorScheme.primary,
                trackColor = extraColors.gaugeTrack,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "${stringResource(R.string.usage_mobile_label)}: ${FormatUtils.formatBytesShortArabic(item.mobileBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${stringResource(R.string.usage_wifi_label)}: ${FormatUtils.formatBytesShortArabic(item.wifiBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DailyRecordCard(
    record: DailyUsageEntity,
    isToday: Boolean
) {
    val extraColors = LocalNetGuardColors.current
    val wasBlocked = record.blockedTriggered || record.totalBytes >= record.limitBytes

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extraColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isToday) {
                        "${stringResource(R.string.history_today_tag)} • ${FormatUtils.formatShortDateLabel(record.dateKey)}"
                    } else {
                        "${FormatUtils.formatArabicDayLabel(record.dateKey)} • ${FormatUtils.formatShortDateLabel(record.dateKey)}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${FormatUtils.formatBytesShortArabic(record.totalBytes)} / ${FormatUtils.formatBytesShortArabic(record.limitBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (wasBlocked) extraColors.blockedContainer else extraColors.successContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (wasBlocked) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (wasBlocked) extraColors.blocked else extraColors.success,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(
                            if (wasBlocked) R.string.history_blocked_chip else R.string.history_within_limit_chip
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (wasBlocked) extraColors.onBlockedContainer else extraColors.onSuccessContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
