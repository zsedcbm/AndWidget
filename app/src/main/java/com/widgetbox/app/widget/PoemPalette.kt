package com.widgetbox.app.widget

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.glance.unit.ColorProvider
import com.widgetbox.app.R
import com.widgetbox.app.poem.PoemStyle
import com.widgetbox.app.poem.PoemTextColor

/**
 * 诗词类部件（诗词 + 名句）的五态配色。
 * 黑/白为固定配色；半透明/无色按壁纸明暗取字色，保证对比度（Glance 不支持文字阴影）。
 * 用户在设置里指定了文字颜色时，主文字用该色、次要文字与图标用同色降透明度。
 */
internal class PoemPalette(
    val headline: ColorProvider,
    val secondary: ColorProvider,
    val icon: ColorProvider,
    val accent: ColorProvider,
) {
    companion object {
        private val OnDark = PoemPalette(
            headline = solid(0xFFF3EEE2),
            secondary = solid(0xB3F3EEE2),
            icon = solid(0xCCF3EEE2),
            accent = solid(0xFFD9B96C),
        )

        private val OnLight = PoemPalette(
            headline = solid(0xFF1B1B1B),
            secondary = solid(0x991B1B1B),
            icon = solid(0xB31B1B1B),
            accent = solid(0xFF8A6A2F),
        )

        fun of(
            style: PoemStyle,
            wallpaperIsLight: Boolean,
            textColor: PoemTextColor = PoemTextColor.AUTO,
            customArgb: Long = 0xFFFFFFFF,
        ): PoemPalette {
            val base = when (style) {
                PoemStyle.BLACK, PoemStyle.AUTO -> OnDark
                PoemStyle.WHITE -> OnLight
                PoemStyle.SEMI, PoemStyle.NONE -> if (wallpaperIsLight) OnLight else OnDark
            }
            val argb = when (textColor) {
                PoemTextColor.AUTO -> return base
                PoemTextColor.CUSTOM -> customArgb or 0xFF000000L
                else -> textColor.argb ?: return base
            }
            return PoemPalette(
                headline = solid(argb),
                secondary = solid(withAlpha(argb, 0.70f)),
                icon = solid(withAlpha(argb, 0.85f)),
                accent = base.accent,
            )
        }

        private fun solid(argb: Long): ColorProvider = ColorProvider(Color(argb))

        private fun withAlpha(argb: Long, alpha: Float): Long =
            (argb and 0x00FFFFFF) or (alpha.times(255).toInt().toLong() shl 24)
    }
}

/** 五态背景 drawable；无色返回 null（不画底）。 */
@DrawableRes
internal fun poemBackgroundFor(style: PoemStyle, wallpaperIsLight: Boolean): Int? = when (style) {
    PoemStyle.BLACK, PoemStyle.AUTO -> R.drawable.widget_bg_black
    PoemStyle.WHITE -> R.drawable.widget_bg_white
    PoemStyle.SEMI ->
        if (wallpaperIsLight) R.drawable.widget_bg_semi_light else R.drawable.widget_bg_semi_dark
    PoemStyle.NONE -> null
}
