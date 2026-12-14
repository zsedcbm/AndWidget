package com.widgetbox.app.widget

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.widgetbox.app.ui.components.PinWidgetHelper
import com.widgetbox.app.ui.components.receiverRequestId

/** 独立 1×1 不自动锁屏小部件，同时接收添加到桌面的结果。 */
class KeepUnlockedWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = KeepUnlockedWidget()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == PinWidgetHelper.ACTION_PIN_RESULT) {
            val requestId = receiverRequestId(intent) ?: return
            val accepted = intent.getBooleanExtra(PinWidgetHelper.KEY_PIN_RESULT, false)
            PinWidgetHelper.deliverResult(requestId, accepted)
            return
        }
        super.onReceive(context, intent)
    }
}
