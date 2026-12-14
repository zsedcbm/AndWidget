package com.widgetbox.app.service

import android.content.Context
import android.content.Intent
import android.util.Log
import android.os.Build
import android.provider.Settings
import androidx.annotation.MainThread
import androidx.core.content.ContextCompat
import com.widgetbox.app.widget.WidgetRefresh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class KeepUnlockedState(val requested: Boolean = false) {
    OFF, STARTING(true), ON(true), PAUSED(true), RESTRICTED(true), NEED_PERMISSION, ERROR,
}

/** 独立于常亮模式；两个模式互斥，避免常亮窗口阻止系统闲置变暗。 */
object KeepUnlockedController {
    private const val PREFS = "keep_unlocked_prefs"
    private const val KEY_DESIRED = "desired_on"
    private val updates = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val current = MutableStateFlow(KeepUnlockedState.OFF)
    val state = current.asStateFlow()

    fun isRequested(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_DESIRED, false)

    // These vendor builds disable screen wake locks for UIDs without a visible window.
    fun needsCompatibilityWindow(): Boolean =
        Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true) ||
            Build.BRAND.equals("Redmi", ignoreCase = true) ||
            Build.BRAND.equals("POCO", ignoreCase = true)

    @MainThread
    fun start(context: Context): KeepUnlockedState {
        val app = context.applicationContext
        if (needsCompatibilityWindow() && !Settings.canDrawOverlays(app)) {
            publish(app, KeepUnlockedState.NEED_PERMISSION)
            return state.value
        }
        KeepScreenController.stop(app)
        setRequested(app, true)
        // PAUSED 说明锁屏期间唤醒锁已释放；解锁广播丢失或重新进入前台时需要重新武装。
        if (state.value.requested && state.value != KeepUnlockedState.PAUSED) return state.value
        publish(app, KeepUnlockedState.STARTING)
        try {
            ContextCompat.startForegroundService(app, Intent(app, KeepUnlockedService::class.java))
        } catch (error: RuntimeException) {
            fail(app, error)
        }
        return state.value
    }

    @MainThread
    fun stop(context: Context) {
        val app = context.applicationContext
        setRequested(app, false)
        KeepUnlockedService.stopRunning()
        app.stopService(Intent(app, KeepUnlockedService::class.java))
        publish(app, KeepUnlockedState.OFF)
    }

    @MainThread
    fun restoreIfNeeded(context: Context) {
        if (isRequested(context)) start(context)
    }

    @MainThread
    internal fun publish(context: Context, value: KeepUnlockedState) {
        if (current.value == value) return
        current.value = value
        updates.launch { WidgetRefresh.keepUnlocked(context.applicationContext) }
    }

    @MainThread
    internal fun fail(context: Context, error: RuntimeException) {
        Log.w("KeepUnlockedController", "无法阻止自动锁屏", error)
        setRequested(context, false)
        publish(context, KeepUnlockedState.ERROR)
    }

    private fun setRequested(context: Context, requested: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DESIRED, requested).apply()
    }
}
