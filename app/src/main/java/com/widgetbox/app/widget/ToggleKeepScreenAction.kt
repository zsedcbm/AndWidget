package com.widgetbox.app.widget

import android.content.Context
import android.widget.Toast
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.widgetbox.app.service.KeepScreenController
import com.widgetbox.app.service.KeepScreenState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 正常态直接切换；需授权/失败态由部件的 Activity PendingIntent 打开功能页。 */
class ToggleKeepScreenAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        withContext(Dispatchers.Main.immediate) {
            if (KeepScreenController.isRequested(context)) {
                KeepScreenController.stop(context)
            } else {
                when (KeepScreenController.start(context)) {
                    KeepScreenState.NEED_PERMISSION -> {
                        Toast.makeText(context, "请再点部件，进入功能页授权", Toast.LENGTH_SHORT).show()
                    }
                    KeepScreenState.ERROR -> {
                        Toast.makeText(context, "未能开启，请点部件进入功能页重试", Toast.LENGTH_SHORT).show()
                    }
                    else -> Unit
                }
            }
        }
        // 在本次广播存活期间提交最终状态，避免依赖服务退出后的异步刷新。
        WidgetRefresh.keepScreen(context.applicationContext)
    }
}
