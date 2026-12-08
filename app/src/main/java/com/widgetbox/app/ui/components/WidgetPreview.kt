package com.widgetbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.widgetbox.app.data.WidgetStyle
import com.widgetbox.app.widget.UsageFormat

/**
 * 小部件的“所见即所得”预览（用普通 Compose 画，不是 Glance）。
 * 布局与 TrafficWidget 一一对应：左侧剩余大数字、右侧已用/套餐、底部细进度条。
 */
@Composable
fun WidgetPreview(
    style: WidgetStyle,
    planBytes: Long,
    usedBytes: Long?,
    modifier: Modifier = Modifier,
) {
    // 「跟随系统」按 App 当前的深浅色预览（App 主题本身也跟随系统）
    val palette = previewPalette(style.resolve(isSystemInDarkTheme()))
    val progress = if (usedBytes == null) 0f else UsageFormat.progress(usedBytes, planBytes)
    val headline = if (usedBytes == null) {
        "—"
    } else {
        UsageFormat.formatBytes((planBytes - usedBytes).coerceAtLeast(0L))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(2.0f)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.container)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "本月剩余",
                        fontSize = 12.sp,
                        color = palette.label,
                    )
                    Text(
                        text = headline,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.headline,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (usedBytes == null) "已用 —" else "已用 ${UsageFormat.formatBytes(usedBytes)}",
                        fontSize = 13.sp,
                        color = palette.secondary,
                    )
                    Text(
                        text = "套餐 ${UsageFormat.formatBytes(planBytes)}",
                        fontSize = 12.sp,
                        color = palette.label,
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(palette.track, RoundedCornerShape(2.dp))
            ) {
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .background(palette.accent, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}

private data class PreviewPalette(
    val container: Color,
    val headline: Color,
    val label: Color,
    val secondary: Color,
    val accent: Color,
    val track: Color,
    val border: Color,
)

private fun previewPalette(style: WidgetStyle): PreviewPalette = when (style) {
    // AUTO 在调用前已 resolve 成黑 / 白，这里兜底按黑卡
    WidgetStyle.BLACK, WidgetStyle.AUTO -> PreviewPalette(
        container = Color(0xFF0D0D0D),
        headline = Color(0xFFFFFFFF),
        label = Color(0xFF8A8A8A),
        secondary = Color(0xFFC8C8C8),
        accent = Color(0xFF4D9BFF),
        track = Color(0xFF262626),
        border = Color(0xFF2A2A2A),
    )

    WidgetStyle.WHITE -> PreviewPalette(
        container = Color(0xFFFFFFFF),
        headline = Color(0xFF111111),
        label = Color(0xFF7A7A7A),
        secondary = Color(0xFF3A3A3A),
        accent = Color(0xFF2F6BFF),
        track = Color(0xFFEDEDED),
        border = Color(0xFFE6E6E6),
    )

    // 透明样式：用一块深色“壁纸”示意，再叠一层约 20% 黑雾（与桌面上的薄雾一致）
    WidgetStyle.TRANSPARENT -> PreviewPalette(
        container = Color(0xFF18222D),
        headline = Color(0xFFFFFFFF),
        label = Color(0xB3FFFFFF),
        secondary = Color(0xD9FFFFFF),
        accent = Color(0xFFFFFFFF),
        track = Color(0x33FFFFFF),
        border = Color(0x55FFFFFF),
    )
}
