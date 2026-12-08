package com.widgetbox.app.widget

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.widgetbox.app.ui.components.PinWidgetHelper
import com.widgetbox.app.ui.components.receiverRequestId

/**
 * 1×1 常亮小部件的接收器，在 AndroidManifest.xml 里注册。
 * 同时负责接收「添加到桌面」的结果回执（与 [TrafficWidgetReceiver] 一致）。
 */
class KeepScreenWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = KeepScreenWidget()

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
