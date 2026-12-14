package com.widgetbox.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.widgetbox.app.poem.PoemCatalog
import com.widgetbox.app.poem.PoemPoolService
import com.widgetbox.app.poem.PoemRepository
import com.widgetbox.app.poem.PoemTextColor
import com.widgetbox.app.ui.components.PoemColorPickerPanel
import com.widgetbox.app.ui.components.PoemStyleSelector
import com.widgetbox.app.ui.components.PoemTextColorSelector
import com.widgetbox.app.ui.components.PoemWidgetPreview
import com.widgetbox.app.ui.components.rememberPinWidgetRequest
import com.widgetbox.app.widget.MingjuWidgetReceiver
import com.widgetbox.app.widget.PoemWidgetReceiver
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 功能页 · 古诗词：
 * 两个部件的添加入口 + 三组多选筛选（保存后按新条件换诗）+ 诗词专属五态背景 + 抓取状态 + 收藏入口。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PoetryScreen(
    viewModel: PoemViewModel,
    onBack: () -> Unit,
    onOpenFavorites: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val requestPin = rememberPinWidgetRequest(snackbarHostState)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("古诗词") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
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

            // 1. 部件添加
            SectionCard(title = "桌面部件", subtitle = "每天 0 点自动更换，当天可在部件上手动刷新") {
                WidgetRow(
                    title = "每日诗词",
                    badge = "4~5 列 × 2~4 行",
                    description = "题名、作者、正文；正文可手动滚动，支持收藏与跳转原文",
                    onAdd = { requestPin(PoemWidgetReceiver::class.java) },
                )
                Spacer(Modifier.height(12.dp))
                WidgetRow(
                    title = "诗词名句",
                    badge = "4~5 列 × 1 行",
                    description = "每天一句经典名句，点击查看出处",
                    onAdd = { requestPin(MingjuWidgetReceiver::class.java) },
                )
            }

            Spacer(Modifier.height(16.dp))

            // 2. 筛选
            SectionCard(
                title = "筛选",
                subtitle = "同组多选为「或」、跨组为「且」；不选 = 不限制。保存后立即按新条件换诗",
                action = {
                    Button(
                        enabled = state.dirty,
                        onClick = {
                            viewModel.saveSelection()
                            scope.launch { snackbarHostState.showSnackbar("筛选已保存，正在按新条件换诗") }
                        },
                    ) { Text("保存并应用") }
                },
            ) {
                val draft = state.draft

                FilterGroup(
                    title = "作者",
                    counter = "${draft.authors.size}/${PoemPoolService.MAX_AUTHORS}",
                    selectedCount = draft.authors.size,
                    onClear = viewModel::clearAuthors,
                ) {
                    ChipFlow {
                        PoemCatalog.AUTHORS.forEach { author ->
                            Chip(
                                label = author.name,
                                selected = author.id in draft.authors,
                                onClick = { viewModel.toggleAuthor(author.id) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                FilterGroup(
                    title = "朝代",
                    counter = if (draft.dynasties.isEmpty()) "不限" else "${draft.dynasties.size}/12",
                    selectedCount = draft.dynasties.size,
                    onClear = viewModel::clearDynasties,
                ) {
                    ChipFlow {
                        PoemCatalog.DYNASTIES.forEach { dynasty ->
                            Chip(
                                label = dynasty,
                                selected = dynasty in draft.dynasties,
                                onClick = { viewModel.toggleDynasty(dynasty) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                FilterGroup(
                    title = "类型",
                    counter = "${draft.types.size}/${PoemPoolService.MAX_TYPES}",
                    selectedCount = draft.types.size,
                    onClear = viewModel::clearTypes,
                ) {
                    PoemCatalog.typesByGroup().forEach { (group, tags) ->
                        Text(
                            text = group,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        ChipFlow {
                            tags.forEach { tag ->
                                Chip(
                                    label = tag.name,
                                    selected = tag.id in draft.types,
                                    onClick = { viewModel.toggleType(tag.id) },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 3. 诗词专属背景
            SectionCard(title = "专属背景", subtitle = "只作用于诗词与名句部件，独立于首页公共背景") {
                PoemStyleSelector(
                    selected = state.style,
                    onSelect = viewModel::setStyle,
                )
            }

            Spacer(Modifier.height(16.dp))

            // 3.5 文字样式：预览 + 字号 + 颜色
            SectionCard(
                title = "文字样式",
                subtitle = "作用于诗词与名句部件；下方为部件效果示意（4×3、浅色壁纸）",
            ) {
                PoemWidgetPreview(
                    style = state.style,
                    textScale = state.textScale,
                    textColor = state.textColor,
                    textColorCustom = state.textColorCustom,
                    title = state.todayTitle.ifEmpty { "静夜思" },
                    meta = state.todayMeta.ifEmpty { "唐代 · 李白" },
                    lines = state.todayLines.ifEmpty {
                        listOf("床前明月光，疑是地上霜。", "举头望明月，低头思故乡。")
                    },
                )

                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("字号", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${(state.textScale * 100).roundToInt()}%",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val scaleStops = PoemRepository.TEXT_SCALES
                val scaleIndex = scaleStops.indexOfLast { it <= state.textScale + 0.001f }.coerceAtLeast(0)
                Slider(
                    value = scaleIndex.toFloat(),
                    onValueChange = { v ->
                        val i = v.roundToInt().coerceIn(0, scaleStops.lastIndex)
                        viewModel.updateTextScaleDraft(scaleStops[i])
                    },
                    onValueChangeFinished = viewModel::commitTextScale,
                    valueRange = 0f..scaleStops.lastIndex.toFloat(),
                    steps = scaleStops.size - 2,
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("小", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text("大", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Spacer(Modifier.height(10.dp))
                Text("文字颜色", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                PoemTextColorSelector(
                    selected = state.textColor,
                    onSelect = viewModel::setTextColor,
                )
                if (state.textColor == PoemTextColor.CUSTOM) {
                    Spacer(Modifier.height(12.dp))
                    PoemColorPickerPanel(
                        color = Color(state.textColorCustom),
                        onChange = { viewModel.updateCustomColorDraft(it.toArgb().toLong()) },
                        onCommit = viewModel::commitCustomColor,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // 4. 抓取状态
            SectionCard(title = "抓取状态", subtitle = "数据来自古诗词网，每次换诗最多抓取 8 个列表页") {
                StatusLine("筛选池", "${state.poolSize} 首")
                StatusLine(
                    "上次抓取",
                    if (state.fetchedAt > 0) {
                        SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(state.fetchedAt))
                    } else {
                        "尚未抓取"
                    },
                )
                state.todayTitle.takeIf { it.isNotEmpty() }?.let { StatusLine("今日诗词", it) }
                when {
                    state.pending -> StatusLine("状态", "更新中…")
                    state.error != null -> StatusLine("状态", state.error ?: "", highlight = true)
                    else -> Unit
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { viewModel.refetchNow() }) {
                    Text("立即重新抓取")
                }
            }

            Spacer(Modifier.height(16.dp))

            // 5. 收藏入口
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onOpenFavorites() },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "我的收藏",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "已收藏 ${state.favoritesCount} 首 · 点击条目可生成宣纸分享图",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

/* --------------------------------------------------------------------- */
/*  局部组件                                                              */
/* --------------------------------------------------------------------- */

@Composable
private fun SectionCard(
    title: String,
    subtitle: String,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                action?.invoke()
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun WidgetRow(
    title: String,
    badge: String,
    description: String,
    onAdd: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$title  $badge",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(onClick = onAdd) { Text("添加") }
    }
}

/**
 * 可折叠的筛选组：候选多（作者几十个、类型几十个）时默认折叠；
 * 展开后内容由调用方自行布局（本页用 [ChipFlow]）。
 */
@Composable
private fun FilterGroup(
    title: String,
    counter: String,
    selectedCount: Int,
    onClear: () -> Unit,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier.weight(1f).clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = "  $counter",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { expanded = !expanded }) {
                Text(
                    text = when {
                        expanded -> "收起"
                        selectedCount > 0 -> "展开 · 已选 $selectedCount"
                        else -> "展开"
                    },
                    fontSize = 12.sp,
                )
            }
            if (selectedCount > 0) {
                TextButton(onClick = onClear) { Text("清空", fontSize = 12.sp) }
            }
        }
        if (expanded) {
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
        ),
    )
}

@Composable
private fun StatusLine(label: String, value: String, highlight: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            text = value,
            fontSize = 12.sp,
            color = if (highlight) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
    }
}
