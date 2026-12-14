package com.widgetbox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.widgetbox.app.data.WidgetSettings
import com.widgetbox.app.data.WidgetStyle
import com.widgetbox.app.ui.components.OnResumeEffect
import com.widgetbox.app.ui.components.WidgetPreview
import com.widgetbox.app.ui.components.rememberPinWidgetRequest
import com.widgetbox.app.widget.TrafficWidgetReceiver
import com.widgetbox.app.widget.UsageFormat
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 功能页 A · 流量查看（2×1）：预览 + 数据 + 添加到桌面 + 套餐/周期/样式设置，全在一页。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrafficScreen(
    viewModel: WidgetViewModel,
    onBack: () -> Unit,
    onOpenPermission: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // 「添加到桌面」统一入口（与「屏幕常亮」「不锁屏」页共用同一套回执逻辑）
    val requestPin = rememberPinWidgetRequest(snackbarHostState)

    var planInput by rememberSaveable { mutableStateOf("") }
    var startDay by rememberSaveable { mutableStateOf(1) }
    var styleKey by rememberSaveable { mutableStateOf(WidgetStyle.BLACK.key) }
    var initialized by rememberSaveable { mutableStateOf(false) }

    // 首次拿到已保存配置后，填充表单
    LaunchedEffect(state.loaded) {
        if (state.loaded && !initialized) {
            planInput = formatGb(state.settings.planBytes)
            startDay = state.settings.cycleStartDay
            styleKey = state.settings.style.key
            initialized = true
        }
    }

    OnResumeEffect { viewModel.refresh() }

    val selectedStyle = WidgetStyle.fromKey(styleKey)
    val previewPlanBytes = planInput.toDoubleOrNull()
        ?.let { (it * WidgetSettings.GB).toLong() }
        ?: state.settings.planBytes

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("流量查看", fontSize = 17.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            WidgetPreview(
                style = selectedStyle,
                planBytes = previewPlanBytes,
                usedBytes = state.usedBytes,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "预览为示意效果，桌面上的实际大小由系统网格决定",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!state.hasUsageAccess) {
                Spacer(Modifier.height(16.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "未开启流量统计权限",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "未授权时小部件会显示“—”，套餐和样式仍可正常设置。",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onOpenPermission) { Text("去授权") }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    InfoRow("本月已用", state.usedBytes?.let { UsageFormat.formatBytes(it) } ?: "—")
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = MaterialTheme.colorScheme.outline,
                    )
                    InfoRow(
                        "剩余流量",
                        state.usedBytes?.let {
                            UsageFormat.formatBytes((state.settings.planBytes - it).coerceAtLeast(0L))
                        } ?: "—",
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = MaterialTheme.colorScheme.outline,
                    )
                    InfoRow("统计区间", state.periodText.ifBlank { "—" })
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = MaterialTheme.colorScheme.outline,
                    )
                    InfoRow("背景样式", state.settings.style.label)
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = { viewModel.refresh() },
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("重新统计", fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                // 统一走 rememberPinWidgetRequest：先发请求，再按“桌面部件数量是否真的增加”提示。
                // 原来的 requestPinWidget 返回值只代表“请求已递交”，不是“已弹框”。
                onClick = { requestPin(TrafficWidgetReceiver::class.java) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("添加到桌面")
            }

            Spacer(Modifier.height(24.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(20.dp))

            SectionTitle("套餐总流量")
            OutlinedTextField(
                value = planInput,
                onValueChange = { planInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                suffix = { Text("GB") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                placeholder = { Text("例如 20") },
            )

            Spacer(Modifier.height(20.dp))
            SectionTitle("计费周期起始日")
            Text(
                text = "每月 $startDay 号开始统计",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = startDay.toFloat(),
                onValueChange = { startDay = it.roundToInt() },
                valueRange = 1f..28f,
                steps = 26,
            )

            Spacer(Modifier.height(8.dp))
            SectionTitle("背景样式")
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WidgetStyle.entries.forEach { option ->
                    StyleOption(
                        style = option,
                        selected = option.key == styleKey,
                        onClick = { styleKey = option.key },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = selectedStyle.hint,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    val gb = planInput.toDoubleOrNull()
                    if (gb == null || gb <= 0.0) {
                        scope.launch { snackbarHostState.showSnackbar("请填写大于 0 的套餐总量") }
                    } else {
                        viewModel.save(gb, startDay, selectedStyle) {
                            scope.launch { snackbarHostState.showSnackbar("已保存，桌面小部件已刷新") }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("保存并更新小部件")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "刷新频率固定为 30 分钟（系统限制），保存后会立即刷新一次。",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun StyleOption(
    style: WidgetStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline
    }
    Column(
        modifier = modifier.clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(swatchBrush(style))
                .border(width = if (selected) 2.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(14.dp))
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = style.label,
            fontSize = 12.sp,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/**
 * 样式选择色块：
 * 黑 / 白 / 透明都是纯色示意，跟随系统用「左黑右白」的渐变表示会在两色间自动切换。
 */
private fun swatchBrush(style: WidgetStyle): Brush = when (style) {
    WidgetStyle.BLACK -> SolidColor(Color(0xFF0D0D0D))
    WidgetStyle.WHITE -> SolidColor(Color(0xFFFFFFFF))
    // 透明样式在设置页用一块深色示意，方便看清边框
    WidgetStyle.TRANSPARENT -> SolidColor(Color(0xFF1E2A38))
    WidgetStyle.AUTO -> Brush.horizontalGradient(
        listOf(Color(0xFF0D0D0D), Color(0xFF0D0D0D), Color(0xFFFFFFFF), Color(0xFFFFFFFF))
    )
}

private fun formatGb(bytes: Long): String {
    val gb = bytes / WidgetSettings.GB
    return if (gb == gb.toLong().toDouble()) {
        gb.toLong().toString()
    } else {
        String.format(Locale.CHINA, "%.1f", gb)
    }
}
