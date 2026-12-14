package com.widgetbox.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 所有小部件的统一刷新入口。
 *
 * Glance 的 updateAll() 只是把 RemoteViews 交给系统的 AppWidgetService 再推给桌面，
 * 调用点分散时很容易出现“某个入口忘了刷”的问题，所以这里收口成一个方法：
 * - 固定切到主线程调用（Glance 内部要提交 RemoteViews，后台线程偶发只跑完 SessionWorker 不落内容）；
 * - 失败不再静默吞掉：打日志 + 回退成 ACTION_APPWIDGET_UPDATE 广播让系统再拉一次。
 *
 * 流量 / 屏幕常亮 / 不锁屏 共用首页公共背景，改样式时一次性全刷；
 * 诗词与名句共用诗词专属背景，由 [poemAll] 统一刷新。
 */
object WidgetRefresh {

    private const val TAG = "WidgetRefresh"

    suspend fun all(context: Context) {
        traffic(context)
        keepScreen(context)
        keepUnlocked(context)
        poemAll(context)
    }

    /** 只刷 2×1 流量部件（套餐 / 周期 / 背景样式变化时用） */
    suspend fun traffic(context: Context) = refresh(
        context.applicationContext,
        TrafficWidget(),
        TrafficWidgetReceiver::class.java,
        "流量",
    )

    /** 只刷 1×1 屏幕常亮部件（开 / 关状态变化时用） */
    suspend fun keepScreen(context: Context) = refresh(
        context.applicationContext,
        KeepScreenWidget(),
        KeepScreenWidgetReceiver::class.java,
        "屏幕常亮",
    )

    /** 只刷 1×1 不自动锁屏部件（独立开关状态变化时用）。 */
    suspend fun keepUnlocked(context: Context) = refresh(
        context.applicationContext,
        KeepUnlockedWidget(),
        KeepUnlockedWidgetReceiver::class.java,
        "不自动锁屏",
    )

    /** 只刷诗词部件（换诗 / 收藏 / 专属背景变化时用） */
    suspend fun poem(context: Context) = refresh(
        context.applicationContext,
        com.widgetbox.app.widget.PoemWidget(),
        com.widgetbox.app.widget.PoemWidgetReceiver::class.java,
        "诗词",
    )

    /** 只刷名句部件（换句 / 专属背景变化时用） */
    suspend fun mingju(context: Context) = refresh(
        context.applicationContext,
        com.widgetbox.app.widget.MingjuWidget(),
        com.widgetbox.app.widget.MingjuWidgetReceiver::class.java,
        "名句",
    )

    /** 诗词类部件（诗词 + 名句）一起刷，两者共用诗词专属背景与内容任务 */
    suspend fun poemAll(context: Context) {
        poem(context)
        mingju(context)
    }

    private suspend fun refresh(
        app: Context,
        widget: GlanceAppWidget,
        receiver: Class<out GlanceAppWidgetReceiver>,
        label: String,
    ) {
        try {
            withContext(Dispatchers.Main.immediate) { widget.updateAll(app) }
            Log.d(TAG, "$label 小部件已推送刷新")
        } catch (t: Throwable) {
            Log.w(TAG, "$label 小部件刷新失败，改用广播兜底", t)
            broadcastRefresh(app, receiver)
        }
    }

    /** 兜底：直接给 Receiver 发一次 ACTION_APPWIDGET_UPDATE，让系统重新要一遍 RemoteViews */
    private fun broadcastRefresh(app: Context, receiver: Class<out GlanceAppWidgetReceiver>) {
        runCatching {
            val component = ComponentName(app, receiver)
            val ids = AppWidgetManager.getInstance(app).getAppWidgetIds(component)
            if (ids.isEmpty()) return
            app.sendBroadcast(
                Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .setComponent(component)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            )
            Log.d(TAG, "${receiver.simpleName} 已发送兜底广播，ids=${ids.size}")
        }.onFailure { Log.w(TAG, "兜底广播也失败了", it) }
    }
}
