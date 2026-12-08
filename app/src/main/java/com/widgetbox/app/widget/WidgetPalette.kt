package com.widgetbox.app.widget

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.glance.unit.ColorProvider
import com.widgetbox.app.R
import com.widgetbox.app.data.WidgetStyle

/**
 * 小部件的文字 / 进度条配色。
 *
 * 黑底用亮色文字，白底用深色文字；
 * 透明底没有底色，按壁纸明暗自动二选一（深色壁纸白字，浅色壁纸深字）。
 */
internal class Palette(
    val headline: ColorProvider,
    val label: ColorProvider,
    val secondary: ColorProvider,
    val accent: ColorProvider,
    val track: ColorProvider,
) {
    companion object {
        fun of(style: WidgetStyle, wallpaperIsLight: Boolean): Palette = when (style) {
            // AUTO 进到渲染层前已被 resolve 成黑 / 白，这里兜底按黑卡处理
            WidgetStyle.BLACK, WidgetStyle.AUTO -> Palette(
                headline = solid(0xFFFFFFFF),
                label = solid(0xFF8A8A8A),
                secondary = solid(0xFFC8C8C8),
                accent = solid(0xFF4D9BFF),
                track = solid(0xFF262626),
            )

            WidgetStyle.WHITE -> Palette(
                headline = solid(0xFF111111),
                label = solid(0xFF7A7A7A),
                secondary = solid(0xFF3A3A3A),
                accent = solid(0xFF2F6BFF),
                track = solid(0xFFEDEDED),
            )

            WidgetStyle.TRANSPARENT -> if (wallpaperIsLight) {
                // 浅色壁纸：深色字 + 半透明深色轨道，保证对比度
                Palette(
                    headline = solid(0xF2111111),
                    label = solid(0xB3161616),
                    secondary = solid(0xCC242424),
                    accent = solid(0xFF2F6BFF),
                    track = solid(0x33000000),
                )
            } else {
                // 深色壁纸：原来的白字方案
                Palette(
                    headline = solid(0xFFFFFFFF),
                    label = solid(0xB3FFFFFF),
                    secondary = solid(0xD9FFFFFF),
                    accent = solid(0xFFFFFFFF),
                    track = solid(0x33FFFFFF),
                )
            }
        }

        /**
         * Glance 1.1 的 ColorProvider 只接受单个颜色（没有 day/night 双色重载），
         * 这里统一走 ColorProvider(Color) 这一条路径。
         */
        private fun solid(argb: Long): ColorProvider = ColorProvider(Color(argb))
    }
}

/**
 * 卡片背景 drawable（两种小部件共用）。
 * 黑 / 白是实底；透明样式按壁纸明暗蒙一层约 20% 的薄雾，
 * 既保留“透出壁纸”的效果，又把文字对比度拉够（Glance 不支持文字阴影，只能这么处理）。
 */
@DrawableRes
internal fun backgroundFor(style: WidgetStyle, wallpaperIsLight: Boolean): Int? =
    when (style) {
        WidgetStyle.TRANSPARENT ->
            if (wallpaperIsLight) R.drawable.widget_bg_trans_light else R.drawable.widget_bg_trans_dark
        // AUTO 正常已解析成黑/白，兜底给黑卡，避免出现“无背景”的透明卡片
        WidgetStyle.AUTO -> R.drawable.widget_bg_black
        else -> style.backgroundRes
    }
