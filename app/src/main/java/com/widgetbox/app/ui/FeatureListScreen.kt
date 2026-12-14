package com.widgetbox.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.widgetbox.app.service.KeepScreenState
import com.widgetbox.app.service.KeepUnlockedController
import com.widgetbox.app.service.KeepUnlockedState
import com.widgetbox.app.ui.components.OnResumeEffect
import com.widgetbox.app.ui.components.WidgetStyleSelector
import com.widgetbox.app.widget.UsageFormat

/**
 * 首页 · 功能列表。
 * 每个功能是独立的一页：流量查看（2×1）、屏幕常亮（1×1）、不锁屏（1×1）、古诗词（4×2~4×4 与名句 4~5×1）。
 */
@Composable
fun FeatureListScreen(
    viewModel: WidgetViewModel,
    onOpenTraffic: () -> Unit,
    onOpenKeepScreen: () -> Unit,
    onOpenKeepUnlocked: () -> Unit,
    onOpenPoetry: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val keepUnlockedState by KeepUnlockedController.state.collectAsStateWithLifecycle()

    OnResumeEffect { viewModel.refresh() }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(20.dp))
            Text(
                text = "小部件盒子",
                fontSize = 28.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "功能各自独立成页，点进去分别设置",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(24.dp))
            FeatureCard(
                title = "流量查看",
                sizeBadge = "2×1",
                description = "本月已用 / 剩余流量，按月自动统计",
                status = if (!state.hasUsageAccess) {
                    "未授权「使用情况访问」"
                } else {
                    state.usedBytes?.let { "本月已用 ${UsageFormat.formatBytes(it)}" } ?: "统计中…"
                },
                statusHighlight = state.hasUsageAccess,
                onClick = onOpenTraffic,
            )

            Spacer(Modifier.height(12.dp))
            FeatureCard(
                title = "屏幕常亮",
                sizeBadge = "1×1",
                description = "保持屏幕点亮，随时可以手动锁屏",
                status = when (state.keepScreenState) {
                    KeepScreenState.ON -> "已开启"
                    KeepScreenState.STARTING -> "正在开启…"
                    KeepScreenState.PAUSED -> "锁屏时暂停"
                    KeepScreenState.NEED_PERMISSION -> "待授权「显示在其他应用上层」"
                    KeepScreenState.ERROR -> "开启失败，请重试"
                    KeepScreenState.OFF -> "已关闭"
                },
                statusHighlight = state.keepScreenState == KeepScreenState.ON,
                onClick = onOpenKeepScreen,
            )

            Spacer(Modifier.height(12.dp))
            FeatureCard(
                title = "不自动锁屏",
                sizeBadge = "1×1",
                description = "保留系统闲置变暗，阻止自动熄屏锁屏",
                status = when (keepUnlockedState) {
                    KeepUnlockedState.ON -> "已开启"
                    KeepUnlockedState.STARTING -> "正在开启…"
                    KeepUnlockedState.PAUSED -> "手动锁屏时暂停"
                    KeepUnlockedState.RESTRICTED -> "受系统限制"
                    KeepUnlockedState.NEED_PERMISSION -> "待授权「显示在其他应用上层」"
                    KeepUnlockedState.ERROR -> "开启失败，请重试"
                    KeepUnlockedState.OFF -> "已关闭"
                },
                statusHighlight = keepUnlockedState == KeepUnlockedState.ON,
                onClick = onOpenKeepUnlocked,
            )

            Spacer(Modifier.height(12.dp))
            FeatureCard(
                title = "古诗词",
                sizeBadge = "4~5 列 × 2~4 行 · 名句 4~5×1",
                description = "每日一首诗词与名句，可按作者/朝代/类型筛选",
                status = "每日 0 点自动更换",
                statusHighlight = false,
                onClick = onOpenPoetry,
            )

            Spacer(Modifier.height(24.dp))
            Text(
                text = "公共设置",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        text = "背景样式",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "三个小部件共用，点选后立即生效",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    WidgetStyleSelector(
                        selected = state.settings.style,
                        onSelect = { viewModel.setStyle(it) },
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = "添加小部件：长按桌面空白处 → 小部件 → 小部件盒子，或进入对应功能页一键添加。",
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onOpenAbout,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            ) {
                Text("关于与帮助", fontSize = 13.sp)
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun FeatureCard(
    title: String,
    sizeBadge: String,
    description: String,
    status: String,
    statusHighlight: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = sizeBadge,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = description,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = status,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (statusHighlight) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
