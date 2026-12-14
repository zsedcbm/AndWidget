package com.widgetbox.app.widget

import android.content.Context
import android.widget.Toast
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.widgetbox.app.service.KeepUnlockedController
import com.widgetbox.app.service.KeepUnlockedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 正常状态直接切换，失败状态由小部件的 Activity PendingIntent 打开功能页。 */
class ToggleKeepUnlockedAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        withContext(Dispatchers.Main.immediate) {
            if (KeepUnlockedController.isRequested(context)) {
                KeepUnlockedController.stop(context)
            } else if (KeepUnlockedController.start(context) == KeepUnlockedState.ERROR) {
                Toast.makeText(context, "未能开启，请点部件进入功能页重试", Toast.LENGTH_SHORT).show()
            }
        }
        WidgetRefresh.keepUnlocked(context.applicationContext)
    }
}
