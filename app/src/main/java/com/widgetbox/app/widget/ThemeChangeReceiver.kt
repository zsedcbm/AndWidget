package com.widgetbox.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 兜底的静态接收器：系统深浅色切换时刷新小部件。
 *
 * CONFIGURATION_CHANGED 不在 Android 8.0 的隐式广播豁免清单里，实测多数机型（含 MIUI）
 * 不会投递给 manifest 注册的接收器。真正生效的是 [com.widgetbox.app.WidgetBoxApplication]
 * 里的动态注册；这里保留一份，能收到时同样刷新。
 */
class ThemeChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_CONFIGURATION_CHANGED) return

        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main.immediate).launch {
            try {
                // 两个卡共用背景样式，一起换
                WidgetRefresh.all(app)
            } finally {
                pending.finish()
            }
        }
    }
}
