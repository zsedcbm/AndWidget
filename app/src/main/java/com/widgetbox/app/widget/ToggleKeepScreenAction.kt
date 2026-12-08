package com.widgetbox.app.widget

import android.content.Context
import android.widget.Toast
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.widgetbox.app.service.KeepScreenService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 点击 1×1 小部件：开 / 关「不自动熄屏」。
 *
 * 界面刷新交给服务：服务启动 / 停止时会顺手更新所有小部件，
 * 这里只兜底“系统不允许后台起前台服务”这种极端情况。
 */
class ToggleKeepScreenAction : ActionCallback {

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val app = context.applicationContext
        if (KeepScreenService.isEnabled()) {
            KeepScreenService.stop(app)
        } else if (!KeepScreenService.start(app)) {
            toast(app, "系统限制了后台开启，请打开 App 再操作")
        }
    }

    private suspend fun toast(context: Context, message: String) {
        runCatching {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
