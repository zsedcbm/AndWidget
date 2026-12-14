package com.widgetbox.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 开机后按上次的开关状态恢复「不自动熄屏」。
 *
 * 用户把开关留着“开”，重启后屏幕又按系统时间锁屏，是很自然的抱怨来源；
 * 这里在 BOOT_COMPLETED（以及覆盖安装）后把常驻服务拉回来。
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                KeepScreenController.restoreIfNeeded(context.applicationContext)
                KeepUnlockedController.restoreIfNeeded(context.applicationContext)
            }
        }
    }
}
