package com.widgetbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * 色盘：饱和度/明度方块 + 色相条 + 当前色预览。
 * 拖动中通过 [onChange] 实时回传颜色（父级只更新草稿），松手调 [onCommit] 落库。
 */
@Composable
fun PoemColorPickerPanel(
    color: Color,
    onChange: (Color) -> Unit,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    var squareSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current

    fun current(): Color = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))

    Column(modifier = modifier) {
        // 饱和度 / 明度方块
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.White, Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f))))
                    )
                )
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                .onSizeChanged { squareSize = it }
                .pointerInput(hue) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        fun update(pos: Offset) {
                            sat = (pos.x / size.width).coerceIn(0f, 1f)
                            value = (1f - pos.y / size.height).coerceIn(0f, 1f)
                            onChange(current())
                        }
                        update(down.position)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.first()
                            if (!change.pressed) break
                            update(change.position)
                            change.consume()
                        }
                        onCommit()
                    }
                }
        ) {
            if (squareSize.width > 0) {
                val markerX = with(density) { (sat * squareSize.width).toDp() - 7.dp }
                val markerY = with(density) { ((1f - value) * squareSize.height).toDp() - 7.dp }
                Box(
                    Modifier
                        .offset(x = markerX, y = markerY)
                        .size(14.dp)
                        .border(2.dp, Color.White, CircleShape)
                        .border(1.dp, Color(0x66000000), CircleShape)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 色相条
        var barSize by remember { mutableStateOf(IntSize.Zero) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.horizontalGradient(hueBarColors))
                .onSizeChanged { barSize = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        fun update(pos: Offset) {
                            hue = (pos.x / size.width).coerceIn(0f, 1f) * 360f
                            if (hue >= 360f) hue = 359f
                            onChange(current())
                        }
                        update(down.position)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.first()
                            if (!change.pressed) break
                            update(change.position)
                            change.consume()
                        }
                        onCommit()
                    }
                }
        ) {
            if (barSize.width > 0) {
                Box(
                    Modifier
                        .offset(x = with(density) { (hue / 360f * barSize.width).toDp() } - 5.dp, y = 1.dp)
                        .size(width = 10.dp, height = 20.dp)
                        .border(2.dp, Color.White, RoundedCornerShape(5.dp))
                        .border(1.dp, Color(0x66000000), RoundedCornerShape(5.dp))
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(current())
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "#%06X".format(current().toArgb() and 0xFFFFFF),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 2.dp),
            )
        }
    }
}

private val hueBarColors = listOf(
    Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFF00FFFF),
    Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000),
)
