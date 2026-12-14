package com.widgetbox.app

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.widgetbox.app.poem.DailyScheduler
import com.widgetbox.app.widget.SystemTheme
import com.widgetbox.app.widget.ThemeJobScheduler
import com.widgetbox.app.widget.ThemeState
import com.widgetbox.app.widget.WidgetRefresh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 进程级入口：只做一件事 —— 让「跟随系统」样式的小部件在深色模式切换后及时换色。
 *
 * 为什么不用静态广播：CONFIGURATION_CHANGED 不在 Android 8.0 隐式广播豁免清单里，
 * targetSdk ≥ 26 的应用写在 manifest 里也收不到（ThemeChangeReceiver 只作为兜底保留）。
 * 所以这里在进程存活期间动态注册，用户切完深色回桌面时基本都能立刻刷新；
 * 进程被杀了则由 MainActivity 打开时补刷 + 系统 30 分钟周期刷新兜底。
 */
class WidgetBoxApplication : Application() {

    // Glance 的 updateAll 需要主线程上下文配合 RemoteViews 提交，Default 下偶尔只完成
    // SessionWorker 却不落内容，所以这里固定用主线程调度（任务本身很轻）
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val themeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_CONFIGURATION_CHANGED) {
                syncWidgetTheme()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED)
        // 系统广播不受 NOT_EXPORTED 限制，这样注册可以避免被其他应用伪造触发
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(themeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(themeReceiver, filter)
        }
        // 进程被杀后靠它继续监听系统深浅色变化
        ThemeJobScheduler.schedule(this)
        // 每日 0 点换诗：续约链不存在时排第一次（KEEP 语义，不打断已有链条）。
        // 个别 ROM 上 WorkManager 初始化异常不应拖垮进程，失败留待下个触发点重试。
        runCatching { DailyScheduler.ensureScheduled(this) }
    }

    /** 当前系统深浅色和上次渲染的不一致时，重建两个小部件（后台触发用） */
    fun syncWidgetTheme() {
        scope.launch { syncWidgetThemeNow() }
    }

    /** 同 [syncWidgetTheme]，但直接在调用方协程里执行，供 Activity 前台同步用 */
    suspend fun syncWidgetThemeNow() {
        // publish 会更新可观察的深浅色：进程里已存在的 Glance 组合会因此立刻重绘
        val night = SystemTheme.publish(this)
        if (ThemeState.lastRendered(this) == night) return
        WidgetRefresh.all(this)
        ThemeState.recordRendered(this, night)
    }

    /** 无条件重刷两个小部件（保存配置后、App 退到桌面时用） */
    fun refreshWidgets() {
        scope.launch { runCatching { WidgetRefresh.all(this@WidgetBoxApplication) } }
    }
}
