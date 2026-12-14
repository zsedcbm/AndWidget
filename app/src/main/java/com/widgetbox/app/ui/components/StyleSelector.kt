package com.widgetbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.widgetbox.app.data.WidgetStyle

/**
 * 公共背景样式选择器：三个小部件共用一份样式。
 * 上面一行是四个色块选项，下面一行小字随选中项变化，说明该样式的效果。
 */
@Composable
fun WidgetStyleSelector(
    selected: WidgetStyle,
    onSelect: (WidgetStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WidgetStyle.entries.forEach { option ->
                StyleOption(
                    style = option,
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = selected.hint,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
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
