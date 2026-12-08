package com.widgetbox.app.widget

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Color
import android.os.Build

/**
 * 判断桌面壁纸是浅色还是深色。
 *
 * 透明背景的小部件直接压在壁纸上，Glance 又不支持文字阴影，
 * 所以只能按壁纸亮度自动切换文字配色：深色壁纸用白字，浅色壁纸用深字。
 * 壁纸信息读不到时（部分桌面不给），按深色壁纸处理，保持原来的白字方案。
 */
internal object WallpaperTone {

    fun isLight(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return false
        return try {
            val manager = WallpaperManager.getInstance(context)
            val colors = manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) ?: return false
            val argb = colors.primaryColor.toArgb()
            val luma = (0.299 * Color.red(argb) + 0.587 * Color.green(argb) + 0.114 * Color.blue(argb)) / 255.0
            luma > 0.6
        } catch (t: Throwable) {
            // 读不到壁纸信息不当作错误，退回深色方案
            false
        }
    }
}
