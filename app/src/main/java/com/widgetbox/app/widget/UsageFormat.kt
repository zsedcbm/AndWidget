package com.widgetbox.app.widget

import java.util.Locale
import kotlin.math.abs

/** 字节数的显示格式：≥1GB 显示一位小数的 GB，否则显示整数 MB。 */
object UsageFormat {

    /** 数值 + 单位，作为一个整体显示（例如 "15.1 GB"）。 */
    fun formatBytes(bytes: Long): String {
        val (value, unit) = split(bytes)
        return "$value $unit"
    }

    /**
     * 拆开数值与单位。
     *
     * 2×1 小部件只有 130dp 左右宽，"15.1 GB" 作为一整个 Text 在窄卡片里会被折行，
     * 所以界面里把数值和单位分成两个 Text 横排，保证数值永远是单行。
     */
    fun split(bytes: Long): Pair<String, String> {
        val safe = abs(bytes)
        val gb = safe / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1.0) {
            String.format(Locale.CHINA, "%.1f", gb) to "GB"
        } else {
            String.format(Locale.CHINA, "%.0f", safe / (1024.0 * 1024.0)) to "MB"
        }
    }

    /** 进度条比例，限制在 0.02~1 之间，避免 0 宽度不显示 */
    fun progress(usedBytes: Long, planBytes: Long): Float {
        if (planBytes <= 0L) return 0f
        val ratio = usedBytes.toFloat() / planBytes.toFloat()
        return ratio.coerceIn(0f, 1f).let { if (it > 0f && it < 0.02f) 0.02f else it }
    }
}
