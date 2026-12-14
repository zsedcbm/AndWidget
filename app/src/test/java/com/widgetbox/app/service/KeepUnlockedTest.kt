package com.widgetbox.app.service

import android.app.Application
import android.app.KeyguardManager
import android.app.Service
import android.content.Intent
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowPowerManager
import org.robolectric.shadows.ShadowSettings

@Suppress("DEPRECATION")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, shadows = [RecordingPowerManager::class, ListeningWakeLock::class])
@LooperMode(LooperMode.Mode.PAUSED)
class KeepUnlockedTest {
    private lateinit var app: Application
    private lateinit var power: PowerManager
    private var service: ServiceController<KeepUnlockedService>? = null

    @Before
    fun setup() {
        app = RuntimeEnvironment.getApplication()
        power = app.getSystemService(PowerManager::class.java)
        shadowOf(power).setIsInteractive(true)
        shadowOf(power).setIsWakeLockLevelSupported(PowerManager.SCREEN_DIM_WAKE_LOCK, true)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        KeepScreenController.stop(app)
        KeepUnlockedController.stop(app)
    }

    @After
    fun cleanup() {
        KeepUnlockedController.stop(app)
        KeepScreenController.stop(app)
        service?.destroy()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun holdsDimLockWithoutChangingBrightnessOrTimeoutAndReleasesOnStop() {
        Settings.System.putInt(app.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 123)
        Settings.System.putInt(app.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 30_000)
        ShadowSettings.setCanDrawOverlays(false)
        startService()
        val lock = ShadowPowerManager.getLatestWakeLock()
        assertTrue(lock.isHeld)
        assertEquals(PowerManager.SCREEN_DIM_WAKE_LOCK, RecordingPowerManager.lastFlags)
        assertEquals(KeepUnlockedState.ON, KeepUnlockedController.state.value)
        assertEquals(123, Settings.System.getInt(app.contentResolver, Settings.System.SCREEN_BRIGHTNESS))
        assertEquals(30_000, Settings.System.getInt(app.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT))
        KeepUnlockedController.stop(app)
        assertFalse(lock.isHeld)
        assertEquals(KeepUnlockedState.OFF, KeepUnlockedController.state.value)
    }

    @Test
    fun manualScreenOffReleasesAndOnlyUnlockReacquires() {
        startService()
        val first = ShadowPowerManager.getLatestWakeLock()
        shadowOf(power).setIsInteractive(false)
        broadcast(Intent.ACTION_SCREEN_OFF)
        assertFalse(first.isHeld)
        assertEquals(KeepUnlockedState.PAUSED, KeepUnlockedController.state.value)
        assertTrue(KeepUnlockedController.isRequested(app))
        shadowOf(power).setIsInteractive(true)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        broadcast(Intent.ACTION_SCREEN_ON)
        assertFalse(first.isHeld)
        assertEquals(KeepUnlockedState.PAUSED, KeepUnlockedController.state.value)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        broadcast(Intent.ACTION_USER_PRESENT)
        assertTrue(ShadowPowerManager.getLatestWakeLock().isHeld)
        assertEquals(KeepUnlockedState.ON, KeepUnlockedController.state.value)
    }

    @Test
    fun pausedStateRearmsWhenAppReturnsToForeground() {
        startService()
        val first = ShadowPowerManager.getLatestWakeLock()
        shadowOf(power).setIsInteractive(false)
        broadcast(Intent.ACTION_SCREEN_OFF)
        assertFalse(first.isHeld)
        assertEquals(KeepUnlockedState.PAUSED, KeepUnlockedController.state.value)

        // 解锁广播可能因厂商后台限制丢失；回到前台时 PAUSED 必须能重新武装
        shadowOf(power).setIsInteractive(true)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        assertEquals(KeepUnlockedState.STARTING, KeepUnlockedController.start(app))
        service!!.get().onStartCommand(null, 0, 2)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(KeepUnlockedState.ON, KeepUnlockedController.state.value)
        assertTrue(ShadowPowerManager.getLatestWakeLock().isHeld)
    }

    @Test
    fun systemDisablingHeldLockMustNotRemainOnAndLateCallbacksCannotRestoreStoppedService() {
        startService()
        val lock = ShadowPowerManager.getLatestWakeLock()
        val monitor = org.robolectric.shadow.api.Shadow.extract<ListeningWakeLock>(lock)
        assertNotNull("Register the actual system enabled-state listener", monitor.listener)
        monitor.dispatch(false)
        assertTrue("System disabled is different from application released", lock.isHeld)
        assertNotEquals(KeepUnlockedState.ON, KeepUnlockedController.state.value)
        assertTrue(KeepUnlockedController.isRequested(app))
        monitor.dispatch(true)
        assertEquals(KeepUnlockedState.ON, KeepUnlockedController.state.value)
        val stale = monitor.listener!!
        KeepUnlockedController.stop(app)
        stale.onStateChanged(true)
        assertEquals(KeepUnlockedState.OFF, KeepUnlockedController.state.value)
    }

    @Test
    fun delayedStartAfterCancellationCannotAcquire() {
        KeepUnlockedController.start(app)
        KeepUnlockedController.stop(app)
        service = Robolectric.buildService(KeepUnlockedService::class.java).create()
        val result = service!!.get().onStartCommand(null, 0, 1)
        assertEquals(Service.START_NOT_STICKY, result)
        assertEquals(KeepUnlockedState.OFF, KeepUnlockedController.state.value)
        assertNull(ShadowPowerManager.getLatestWakeLock())
    }

    @Test
    fun notificationStopClearsRequestAndReleasesLock() {
        startService()
        val lock = ShadowPowerManager.getLatestWakeLock()
        service!!.get().onStartCommand(Intent().setAction(KeepUnlockedService.ACTION_STOP), 0, 2)
        assertFalse(lock.isHeld)
        assertFalse(KeepUnlockedController.isRequested(app))
        assertEquals(KeepUnlockedState.OFF, KeepUnlockedController.state.value)
    }

    @Test
    fun unsupportedDimLockReportsFailure() {
        shadowOf(power).setIsWakeLockLevelSupported(PowerManager.SCREEN_DIM_WAKE_LOCK, false)
        startService()
        assertEquals(KeepUnlockedState.ERROR, KeepUnlockedController.state.value)
        assertFalse(KeepUnlockedController.isRequested(app))
        assertTrue(shadowOf(service!!.get()).isStoppedBySelf)
    }

    @Test
    fun switchingModesClearsOtherRequestAndReleasesLock() {
        ShadowSettings.setCanDrawOverlays(true)
        KeepScreenController.start(app)
        assertTrue(KeepScreenController.isRequested(app))
        startService()
        assertFalse(KeepScreenController.isRequested(app))
        val lock = ShadowPowerManager.getLatestWakeLock()
        KeepScreenController.start(app)
        assertFalse(KeepUnlockedController.isRequested(app))
        assertFalse(lock.isHeld)
    }

    @Test
    fun unexpectedDestroyReleasesButKeepsRequestForRestore() {
        startService()
        val lock = ShadowPowerManager.getLatestWakeLock()
        service!!.destroy()
        service = null
        assertFalse(lock.isHeld)
        assertTrue(KeepUnlockedController.isRequested(app))
        assertEquals(KeepUnlockedState.OFF, KeepUnlockedController.state.value)
        KeepUnlockedController.restoreIfNeeded(app)
        assertEquals(KeepUnlockedState.STARTING, KeepUnlockedController.state.value)
    }

    @Test
    fun vendorCompatibilityWindowPreservesDimmingAndIsRemovedOnStop() {
        org.robolectric.util.ReflectionHelpers.setStaticField(android.os.Build::class.java, "MANUFACTURER", "Xiaomi")
        ShadowSettings.setCanDrawOverlays(true)
        startService()
        val view = compatibilityViews().single()
        val params = view.layoutParams as android.view.WindowManager.LayoutParams
        assertEquals(0, params.flags and android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        assertTrue(params.flags and android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
        assertTrue(params.flags and android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
        assertEquals(android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, params.screenBrightness)
        KeepUnlockedController.stop(app)
        assertTrue("Stopping must remove the vendor visibility window", compatibilityViews().isEmpty())
    }

    @Test
    fun vendorCompatibilityWindowIsRemovedWhileLockedAndRestoredOnlyAfterUnlock() {
        org.robolectric.util.ReflectionHelpers.setStaticField(android.os.Build::class.java, "MANUFACTURER", "Xiaomi")
        ShadowSettings.setCanDrawOverlays(true)
        startService()
        assertEquals(1, compatibilityViews().size)
        shadowOf(power).setIsInteractive(false)
        broadcast(Intent.ACTION_SCREEN_OFF)
        assertTrue("Manual lock must remove the compatibility window", compatibilityViews().isEmpty())
        shadowOf(power).setIsInteractive(true)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        broadcast(Intent.ACTION_SCREEN_ON)
        assertTrue(compatibilityViews().isEmpty())
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        broadcast(Intent.ACTION_USER_PRESENT)
        assertEquals(1, compatibilityViews().size)
        service!!.destroy()
        service = null
        assertTrue("Service destruction must release all windows", compatibilityViews().isEmpty())
    }

    private fun compatibilityViews(): List<android.view.View> =
        org.robolectric.shadow.api.Shadow.extract<org.robolectric.shadows.ShadowWindowManagerImpl>(
            app.getSystemService(android.view.WindowManager::class.java),
        ).views.filter {
            (it.layoutParams as? android.view.WindowManager.LayoutParams)?.title == "WidgetBox:KeepUnlockedCompatibility"
        }

    private fun startService() {
        KeepUnlockedController.start(app)
        service = Robolectric.buildService(KeepUnlockedService::class.java).create().startCommand(0, 1)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun broadcast(action: String) {
        app.sendBroadcast(Intent(action))
        shadowOf(Looper.getMainLooper()).idle()
    }
}

@org.robolectric.annotation.Implements(PowerManager.WakeLock::class)
class ListeningWakeLock : ShadowPowerManager.ShadowWakeLock() {
    var listener: PowerManager.WakeLockStateListener? = null
    private var executor: java.util.concurrent.Executor? = null

    @org.robolectric.annotation.Implementation(minSdk = 33)
    fun setStateListener(executor: java.util.concurrent.Executor, listener: PowerManager.WakeLockStateListener?) {
        this.executor = executor
        this.listener = listener
    }

    fun dispatch(enabled: Boolean) {
        val callback = listener ?: return
        executor!!.execute { callback.onStateChanged(enabled) }
        shadowOf(Looper.getMainLooper()).idle()
    }
}

/** Robolectric's default WakeLock shadow omits mFlags; record the actual system call. */
@org.robolectric.annotation.Implements(PowerManager::class)
class RecordingPowerManager : ShadowPowerManager() {
    @org.robolectric.annotation.Implementation
    public override fun newWakeLock(flags: Int, tag: String): PowerManager.WakeLock {
        lastFlags = flags
        return super.newWakeLock(flags, tag)
    }

    companion object {
        var lastFlags: Int = 0
    }
}
