package com.widgetbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import com.widgetbox.app.R
import com.widgetbox.app.poem.PoemStyle
import com.widgetbox.app.poem.PoemTextColor

/**
 * 诗词部件效果预览（4×3 示意）：按当前背景样式、字号、文字颜色渲染部件样式的内容，
 * 壁纸用浅色渐变示意；跟随系统在浅色下解析为白卡。
 */
@Composable
fun PoemWidgetPreview(
    style: PoemStyle,
    textScale: Float,
    textColor: PoemTextColor,
    title: String,
    meta: String,
    lines: List<String>,
    modifier: Modifier = Modifier,
    textColorCustom: Long = 0xFFFFFFFF,
) {
    val resolved = style.resolve(isSystemInDarkTheme())
    val backdrop = Brush.linearGradient(listOf(Color(0xFFE9E1D2), Color(0xFFAEBEC9)))
    val cardColor: Color? = when (resolved) {
        PoemStyle.BLACK, PoemStyle.AUTO -> Color(0xFF0D0D0D)
        PoemStyle.WHITE -> Color(0xFFFFFFFF)
        PoemStyle.SEMI -> Color(0x73FFFFFF)
        PoemStyle.NONE -> null
    }
    val onDark = resolved == PoemStyle.BLACK || resolved == PoemStyle.AUTO
    val baseHeadline = if (onDark) Color(0xFFF3EEE2) else Color(0xFF1B1B1B)
    val headline = when (textColor) {
        PoemTextColor.AUTO -> baseHeadline
        PoemTextColor.CUSTOM -> Color(textColorCustom)
        else -> Color(textColor.argb ?: 0xFF1B1B1B)
    }
    val secondary = headline.copy(alpha = 0.70f)
    val iconTint = headline.copy(alpha = 0.85f)
    val maxPreviewLines = when {
        textScale >= 2.5f -> 2
        textScale >= 2.0f -> 3
        textScale > 1.4f -> 4
        else -> 5
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(backdrop)
            .border(1.dp, Color(0x22000000), RoundedCornerShape(18.dp)),
    ) {
        cardColor?.let {
            Box(Modifier.fillMaxSize().background(it))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = headline,
                        fontSize = (14 * textScale).sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = meta,
                        color = secondary,
                        fontSize = (10 * textScale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PreviewIcon(R.drawable.ic_star_outline, iconTint)
                PreviewIcon(R.drawable.ic_refresh, iconTint)
                PreviewIcon(R.drawable.ic_open_link, iconTint)
            }
            Spacer(Modifier.height(4.dp))
            lines.take(maxPreviewLines).forEach { line ->
                Text(
                    text = line,
                    color = headline,
                    fontSize = (12 * textScale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun PreviewIcon(resId: Int, tint: Color) {
    Icon(
        painter = painterResource(resId),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.padding(start = 8.dp).size(15.dp),
    )
}

/** 文字颜色选择器：跟随背景 + 纯白/墨黑/米白/鎏金/竹青/绛红预设 + 色盘自定义。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PoemTextColorSelector(
    selected: PoemTextColor,
    onSelect: (PoemTextColor) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PoemTextColor.entries.forEach { option ->
            val isSelected = option == selected
            Column(
                modifier = Modifier.clickable { onSelect(option) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(swatchBrush(option))
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                            shape = CircleShape,
                        )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = option.label,
                    fontSize = 11.sp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

private fun swatchBrush(color: PoemTextColor): Brush = when (color) {
    // 跟随背景：黑白渐层示意自适应
    PoemTextColor.AUTO -> Brush.linearGradient(
        listOf(Color(0xFF1B1B1B), Color(0xFFF3EEE2), Color(0xFF1B1B1B))
    )
    // 自定义：彩虹环示意色盘
    PoemTextColor.CUSTOM -> Brush.sweepGradient(
        listOf(
            Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFF00FFFF),
            Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000),
        )
    )
    else -> {
        val argb = color.argb ?: 0xFFFFFFFF
        Brush.linearGradient(listOf(Color(argb), Color(argb)))
    }
}
