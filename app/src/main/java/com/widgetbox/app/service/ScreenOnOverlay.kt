package com.widgetbox.app.service

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/** 单一常亮窗口：不获取焦点、不接收触摸、不改变系统亮度。仅在主线程使用。 */
class ScreenOnOverlay(
    context: Context,
    private val onAttached: () -> Unit,
    private val onDetached: () -> Unit,
    private val keepScreenOn: Boolean = true,
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val app = context.applicationContext
    private var view: View? = null
    var generation: Long = 0
        private set

    fun show() {
        view?.let {
            if (it.isAttachedToWindow) onAttached()
            return
        }
        val manager = checkNotNull(windowManager) { "无法取得系统窗口服务" }
        val candidate = View(app).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    if (view === v) onAttached()
                }

                override fun onViewDetachedFromWindow(v: View) {
                    if (view === v) {
                        view = null
                        onDetached()
                    }
                }
            })
        }
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                (if (keepScreenOn) WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON else 0),
            PixelFormat.TRANSLUCENT,
        ).apply {
            title = if (keepScreenOn) "WidgetBox:KeepScreen" else "WidgetBox:KeepUnlockedCompatibility"
            gravity = Gravity.TOP or Gravity.START
            // 透明像素 + 非零窗口透明度保留窗口可见性；低于 Android 12 的触摸遮挡阈值。
            alpha = if (keepScreenOn) 0.01f else 1f
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        generation++
        view = candidate
        try {
            manager.addView(candidate, params)
        } catch (error: RuntimeException) {
            view = null
            throw error
        }
    }

    fun hide() {
        val current = view ?: return
        // 主动移除不触发 onDetached，避免把关闭或锁屏当成窗口异常。
        generation++
        view = null
        windowManager?.removeViewImmediate(current)
    }
}
