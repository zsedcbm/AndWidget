package com.widgetbox.app.widget

import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.widgetbox.app.ui.components.PinWidgetHelper
import com.widgetbox.app.ui.components.receiverRequestId

/** 名句部件接收器（Glance）+「添加到桌面」回执处理。 */
class MingjuWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = MingjuWidget()

    override fun onReceive(context: android.content.Context, intent: Intent) {
        if (intent.action == PinWidgetHelper.ACTION_PIN_RESULT) {
            val requestId = receiverRequestId(intent) ?: return
            val accepted = intent.getBooleanExtra(PinWidgetHelper.KEY_PIN_RESULT, false)
            PinWidgetHelper.deliverResult(requestId, accepted)
            return
        }
        super.onReceive(context, intent)
    }
}
