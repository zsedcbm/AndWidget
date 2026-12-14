package com.widgetbox.app.widget

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

/**
 * 1×1 开关部件卡片的上下内缩量。
 *
 * 华为 EMUI 桌面会把 1 列部件铺到整格（约 100dp 高），而同一行的 2×1 流量部件
 * 按标准公式留边（约 92dp 高），三个部件并排时卡片上下错边约 4dp。
 * 只在默认桌面是华为桌面时上下各缩 4dp，让卡片与同行的流量部件等高；
 * 其他桌面（1×1 与 2×1 宿主高度本来就一致）返回 0dp，保持铺满。
 *
 * 不能靠 LocalSize 自适应：EMUI 传给部件的 options 尺寸是 provider 的最小值
 * （实测 40×40dp），不是真实宿主尺寸。
 */
internal fun tileVerticalInset(context: Context): Dp =
    if (defaultLauncherPackage(context) == HUAWEI_LAUNCHER) 4.dp else 0.dp

private const val HUAWEI_LAUNCHER = "com.huawei.android.launcher"

private fun defaultLauncherPackage(context: Context): String? {
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    return context.packageManager
        .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName
}
