package com.widgetbox.app.data

import androidx.annotation.DrawableRes
import com.widgetbox.app.R

/**
 * 小部件背景样式。
 *
 * backgroundRes 指向 res/drawable 里的圆角矩形 drawable：
 * Glance 在 Android 11 及以下不支持 cornerRadius，用 shape drawable 才能让圆角在旧系统也生效。
 * 透明 / 跟随系统样式这里为 null，实际由渲染层动态决定：
 *  - 透明：按壁纸明暗挑一张「极淡薄雾」drawable
 *  - 跟随系统：按系统深浅色解析成 BLACK 或 WHITE（见 [resolve]）
 */
enum class WidgetStyle(
    val key: String,
    val label: String,
    val hint: String,
    @DrawableRes val backgroundRes: Int?,
) {
    BLACK("black", "黑色", "深色壁纸首选", R.drawable.widget_bg_black),
    WHITE("white", "白色", "浅色壁纸更清爽", R.drawable.widget_bg_white),
    TRANSPARENT("transparent", "透明", "透出壁纸，蒙一层极淡薄雾", null),
    AUTO("auto", "跟随系统", "系统深色用黑卡、浅色用白卡，切换后打开 App 或点小部件即同步", null),
    ;

    /**
     * 把「跟随系统」解析成具体的黑 / 白，其他样式原样返回。
     *
     * 小部件渲染和 App 内预览都先走这一步，后面的配色逻辑就只认黑 / 白 / 透明三种，
     * 不用在每个 when 里重复处理 AUTO。
     */
    fun resolve(systemNight: Boolean): WidgetStyle = when (this) {
        AUTO -> if (systemNight) BLACK else WHITE
        else -> this
    }

    companion object {
        fun fromKey(key: String?): WidgetStyle = entries.firstOrNull { it.key == key } ?: BLACK
    }
}
