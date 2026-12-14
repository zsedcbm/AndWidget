package com.widgetbox.app.service

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.annotation.MainThread
import androidx.core.content.ContextCompat
import com.widgetbox.app.widget.WidgetRefresh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** ON 仅表示常亮窗口已挂载；锁屏期间保留开关，状态为 PAUSED。 */
enum class KeepScreenState(val requested: Boolean = false) {
    OFF,
    STARTING(true),
    ON(true),
    PAUSED(true),
    NEED_PERMISSION,
    ERROR,
}

/** 统一处理页面、小部件和通知的开关。所有写操作在主线程串行执行。 */
object KeepScreenController {
    private const val TAG = "KeepScreenController"
    private const val PREFS = "keep_screen_prefs"
    private const val KEY_DESIRED = "desired_on"
    private val updates = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val current = MutableStateFlow(KeepScreenState.OFF)
    val state = current.asStateFlow()

    fun isRequested(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_DESIRED, false)

    @MainThread
    fun start(context: Context): KeepScreenState {
        val app = context.applicationContext
        KeepUnlockedController.stop(app)
        setRequested(app, true)
        if (!Settings.canDrawOverlays(app)) {
            publish(app, KeepScreenState.NEED_PERMISSION)
            return state.value
        }
        // PAUSED 说明窗口在锁屏时被移除；重新进入前台 / 解锁事件丢失后需要重新武装。
        if (state.value.requested && state.value != KeepScreenState.PAUSED) return state.value
        publish(app, KeepScreenState.STARTING)
        try {
            ContextCompat.startForegroundService(app, Intent(app, KeepScreenService::class.java))
        } catch (error: RuntimeException) {
            fail(app, error)
        }
        return state.value
    }

    @MainThread
    fun stop(context: Context) {
        val app = context.applicationContext
        setRequested(app, false)
        // 先移除当前窗口，再取消尚未处理的启动；旧 Intent 也会检查持久化开关。
        KeepScreenService.stopRunning()
        app.stopService(Intent(app, KeepScreenService::class.java))
        publish(app, KeepScreenState.OFF)
    }

    /** 只从前台页面或系统开机/升级广播恢复，禁止由任意后台进程入口拉起服务。 */
    @MainThread
    fun restoreIfNeeded(context: Context) {
        if (isRequested(context)) start(context)
    }

    @MainThread
    internal fun publish(context: Context, value: KeepScreenState) {
        if (current.value == value) return
        current.value = value
        updates.launch { WidgetRefresh.keepScreen(context.applicationContext) }
    }

    @MainThread
    internal fun fail(context: Context, error: RuntimeException) {
        Log.w(TAG, "无法保持屏幕点亮", error)
        setRequested(context, false)
        publish(context, KeepScreenState.ERROR)
    }

    @MainThread
    internal fun permissionLost(context: Context) {
        setRequested(context, false)
        publish(context, KeepScreenState.NEED_PERMISSION)
    }

    private fun setRequested(context: Context, requested: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DESIRED, requested).apply()
    }
}
