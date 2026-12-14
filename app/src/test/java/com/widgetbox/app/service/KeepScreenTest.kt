package com.widgetbox.app.service

import android.app.Application
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.os.PowerManager
import android.view.WindowManager
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowSettings
import org.robolectric.android.controller.ServiceController

/** 验证实际 Controller→Service→Window 调用链，不模拟自身状态转换。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class KeepScreenTest {
    private lateinit var app: Application
    private var service: ServiceController<KeepScreenService>? = null

    @Before
    fun setup() {
        app = RuntimeEnvironment.getApplication()
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(app.getSystemService(PowerManager::class.java)).setIsInteractive(true)
        shadowOf(app.getSystemService(PowerManager::class.java))
            .setIsWakeLockLevelSupported(PowerManager.SCREEN_BRIGHT_WAKE_LOCK, true)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        KeepScreenController.stop(app)
    }

    @After
    fun cleanup() {
        KeepScreenController.stop(app)
        service?.destroy()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun missingPermissionThenGrantStartsWithoutClaimingSuccessEarly() {
        ShadowSettings.setCanDrawOverlays(false)
        assertEquals(KeepScreenState.NEED_PERMISSION, KeepScreenController.start(app))
        assertFalse(KeepScreenController.state.value.requested)
        assertTrue(KeepScreenController.isRequested(app))
        assertNull(shadowOf(app).nextStartedService)

        ShadowSettings.setCanDrawOverlays(true)
        KeepScreenController.restoreIfNeeded(app)
        assertEquals(KeepScreenState.STARTING, KeepScreenController.state.value)
        assertNotNull(shadowOf(app).nextStartedService)
        startService()
        assertEquals(KeepScreenState.ON, KeepScreenController.state.value)
    }

    @Test
    fun cancelBeforeQueuedStartDoesNotResurrectService() {
        KeepScreenController.start(app)
        KeepScreenController.stop(app)
        val controller = Robolectric.buildService(KeepScreenService::class.java).create()
        service = controller
        val result = controller.get().onStartCommand(Intent(app, KeepScreenService::class.java), 0, 1)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Service.START_NOT_STICKY, result)
        assertEquals(KeepScreenState.OFF, KeepScreenController.state.value)
        assertFalse(KeepScreenController.isRequested(app))
        assertTrue(shadowOf(controller.get()).isStoppedBySelf)
    }

    @Test
    fun manualLockPausesAndUnlockRestoresWithoutChangingBrightness() {
        android.provider.Settings.System.putInt(app.contentResolver, "screen_brightness", 123)
        android.provider.Settings.System.putInt(app.contentResolver, "screen_off_timeout", 30_000)
        KeepScreenController.start(app)
        startService()
        assertEquals(KeepScreenState.ON, KeepScreenController.state.value)
        val brightLock = org.robolectric.shadows.ShadowPowerManager.getLatestWakeLock()
        assertTrue("亮屏期间需持有屏幕唤醒锁兜底", brightLock.isHeld)
        shadowOf(app.getSystemService(PowerManager::class.java)).setIsInteractive(false)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(KeepScreenState.PAUSED, KeepScreenController.state.value)
        assertTrue(KeepScreenController.isRequested(app))
        assertFalse("锁屏后必须释放唤醒锁", brightLock.isHeld)

        shadowOf(app.getSystemService(PowerManager::class.java)).setIsInteractive(true)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(KeepScreenState.PAUSED, KeepScreenController.state.value)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(KeepScreenState.ON, KeepScreenController.state.value)
        assertTrue(
            "解锁恢复后重新持有唤醒锁",
            org.robolectric.shadows.ShadowPowerManager.getLatestWakeLock().isHeld,
        )
        assertEquals(123, android.provider.Settings.System.getInt(app.contentResolver, "screen_brightness"))
        assertEquals(30_000, android.provider.Settings.System.getInt(app.contentResolver, "screen_off_timeout"))
    }

    @Test
    fun pausedStateRearmsWhenAppReturnsToForeground() {
        KeepScreenController.start(app)
        startService()
        assertEquals(KeepScreenState.ON, KeepScreenController.state.value)
        shadowOf(app.getSystemService(PowerManager::class.java)).setIsInteractive(false)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(KeepScreenState.PAUSED, KeepScreenController.state.value)

        // 解锁广播可能因厂商后台限制丢失；回到前台时 PAUSED 必须能重新武装
        shadowOf(app.getSystemService(PowerManager::class.java)).setIsInteractive(true)
        KeepScreenController.restoreIfNeeded(app)
        assertEquals(KeepScreenState.STARTING, KeepScreenController.state.value)
        assertNotNull(shadowOf(app).nextStartedService)
        service!!.get().onStartCommand(Intent(app, KeepScreenService::class.java), 0, 2)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(KeepScreenState.ON, KeepScreenController.state.value)
    }

    @Test
    fun revokedOverlayPermissionStopsInsteadOfShowingEnabled() {
        KeepScreenController.start(app)
        startService()
        assertEquals(KeepScreenState.ON, KeepScreenController.state.value)
        ShadowSettings.setCanDrawOverlays(false)
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(
            AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW,
            app.applicationInfo.uid,
            app.packageName,
            AppOpsManager.MODE_IGNORED,
        )
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(KeepScreenState.NEED_PERMISSION, KeepScreenController.state.value)
        assertFalse(KeepScreenController.isRequested(app))
        assertTrue(shadowOf(service!!.get()).isStoppedBySelf)
        service!!.destroy()
        service = null
        assertEquals(KeepScreenState.NEED_PERMISSION, KeepScreenController.state.value)
    }

    @Test
    fun notificationStopClearsIntentAndKeepsOffAfterDestroy() {
        KeepScreenController.start(app)
        startService()
        val result = service!!.get().onStartCommand(
            Intent(app, KeepScreenService::class.java).setAction(KeepScreenService.ACTION_STOP), 0, 2,
        )
        assertEquals(Service.START_NOT_STICKY, result)
        assertFalse(KeepScreenController.isRequested(app))
        assertEquals(KeepScreenState.OFF, KeepScreenController.state.value)
        service!!.destroy()
        service = null
        assertEquals(KeepScreenState.OFF, KeepScreenController.state.value)
    }

    @Test
    fun overlayDoesNotInterceptInputOrOverrideBrightness() {
        var attached = false
        var unexpectedDetach = false
        val overlay = ScreenOnOverlay(app, { attached = true }, { unexpectedDetach = true })
        overlay.show()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(attached)
        val views = org.robolectric.shadow.api.Shadow.extract<org.robolectric.shadows.ShadowWindowManagerImpl>(
            app.getSystemService(WindowManager::class.java),
        ).views
        val view = views.single { (it.layoutParams as? WindowManager.LayoutParams)?.title == "WidgetBox:KeepScreen" }
        val params = view.layoutParams as WindowManager.LayoutParams
        assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, params.type)
        assertEquals(1, params.width)
        assertEquals(1, params.height)
        assertTrue(params.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0)
        assertTrue(params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
        assertTrue(params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
        assertEquals(0, params.flags and WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH)
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, params.screenBrightness)
        assertTrue(params.alpha > 0 && params.alpha < 0.8f)
        overlay.hide()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(unexpectedDetach)
        assertFalse(view.isAttachedToWindow)
    }

    private fun startService() {
        service = Robolectric.buildService(KeepScreenService::class.java).create().startCommand(0, 1)
        shadowOf(Looper.getMainLooper()).idle()
    }
}
