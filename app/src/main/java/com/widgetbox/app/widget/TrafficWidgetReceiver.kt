package com.widgetbox.app.widget

import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.widgetbox.app.ui.components.PinWidgetHelper
import com.widgetbox.app.ui.components.receiverRequestId

/**
 * 小部件的“广播接收器”。
 * 系统在需要刷新小部件时通过它找到 [TrafficWidget]，
 * 在 AndroidManifest.xml 里注册的就是这个类。
 *
 * 同时负责接收「添加到桌面」的结果回执：requestPinAppWidget 的 callback
 * 指向的就是这里（显式 Intent + [PinWidgetHelper.ACTION_PIN_RESULT]）。
 */
class TrafficWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = TrafficWidget()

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
