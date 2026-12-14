package com.widgetbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.widgetbox.app.poem.PoemStyle

/**
 * 诗词专属背景选择器（五态）。与首页公共背景的 WidgetStyleSelector 相互独立：
 * 只作用于诗词部件与名句部件。
 */
@Composable
fun PoemStyleSelector(
    selected: PoemStyle,
    onSelect: (PoemStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PoemStyle.entries.forEach { option ->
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
    style: PoemStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Column(
        modifier = modifier.clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(swatchBrush(style))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(14.dp),
                )
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = style.label,
            fontSize = 11.sp,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

private fun swatchBrush(style: PoemStyle): Brush = when (style) {
    PoemStyle.BLACK -> SolidColor(Color(0xFF0D0D0D))
    PoemStyle.WHITE -> SolidColor(Color(0xFFFFFFFF))
    PoemStyle.AUTO -> Brush.horizontalGradient(
        listOf(Color(0xFF0D0D0D), Color(0xFF0D0D0D), Color(0xFFFFFFFF), Color(0xFFFFFFFF))
    )
    PoemStyle.SEMI -> Brush.horizontalGradient(
        listOf(Color(0x73101010), Color(0x73FFFFFF))
    )
    // 无色：用很淡的描边示意"没有底色"
    PoemStyle.NONE -> Brush.horizontalGradient(
        listOf(Color(0x14000000), Color(0x14FFFFFF))
    )
}
