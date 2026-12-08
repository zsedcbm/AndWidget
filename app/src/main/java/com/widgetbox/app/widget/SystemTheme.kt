package com.widgetbox.app.widget

import android.content.Context
import android.content.res.Configuration
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 系统深浅色（全局 night mode）判断。
 *
 * 为什么不只看 `resources.configuration`：小部件刷新可能发生在 App 进程处于后台、
 * 且没有任何 Activity 的时候，这时进程内的 Resources 仍是旧配置，会把「深色」读成「浅色」。
 * 所以先读系统设置里的 `ui_night_mode`（1 = 浅色，2 = 深色），
 * 只有它是 0（跟随时间 / 日出日落）或读不到时，才退回用 Configuration 判断。
 */
internal object SystemTheme {

    private const val SETTING_UI_NIGHT_MODE = "ui_night_mode"
    private const val MODE_NIGHT_NO = 1
    private const val MODE_NIGHT_YES = 2

    private val _night = MutableStateFlow(false)

    /**
     * 可观察的当前深浅色。小部件的组合里订阅它：
     * Glance 复用已有 session 重绘时不会再执行 provideGlance，靠这个 Flow 才能真的换色。
     */
    val night: StateFlow<Boolean> = _night.asStateFlow()

    fun isNight(context: Context): Boolean {
        val setting = runCatching {
            Settings.Secure.getInt(context.contentResolver, SETTING_UI_NIGHT_MODE, -1)
        }.getOrDefault(-1)

        when (setting) {
            MODE_NIGHT_YES -> return true
            MODE_NIGHT_NO -> return false
        }

        // 自动模式 / 读不到设置：用进程配置兜底
        return (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

    /** 重新判断一次并同步到 [night]，返回本次结果 */
    fun publish(context: Context): Boolean {
        val current = isNight(context)
        _night.value = current
        return current
    }
}
