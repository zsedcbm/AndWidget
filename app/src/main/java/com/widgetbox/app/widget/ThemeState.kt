package com.widgetbox.app.widget

import android.content.Context

/**
 * 记录「上一次小部件渲染时系统是不是深色」。
 *
 * 用途：系统切深浅色后，App 进程只要还活着（动态广播）或被重新打开（MainActivity），
 * 就对比一下当前值，只有真的变了才重建小部件，避免每次进 App 都白刷一遍。
 *
 * 值存在独立的 SharedPreferences 里，小部件和 App 共享。
 */
internal object ThemeState {

    private const val PREF = "widget_theme"
    private const val KEY_LAST_NIGHT = "last_night"

    /** 小部件渲染完成后调用，记下这次用的是深色还是浅色 */
    fun recordRendered(context: Context, night: Boolean) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LAST_NIGHT, night)
            .apply()
    }

    /** 上次渲染时的深浅色；从没渲染过返回 null */
    fun lastRendered(context: Context): Boolean? {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_LAST_NIGHT)) prefs.getBoolean(KEY_LAST_NIGHT, false) else null
    }
}
