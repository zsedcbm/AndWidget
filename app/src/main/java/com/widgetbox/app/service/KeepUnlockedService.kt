package com.widgetbox.app.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.widgetbox.app.MainActivity
import com.widgetbox.app.R
import com.widgetbox.app.ui.Routes

/**
 * SCREEN_DIM_WAKE_LOCK 只将屏幕保持在至少暗亮状态；正常亮度和闲置变暗由系统决定。
 * 不使用 ACQUIRE_CAUSES_WAKEUP / ON_AFTER_RELEASE，不唤醒屏幕、不重置用户活动计时。
 * 电源键可以使屏幕休眠；收到 SCREEN_OFF 后释放，只有用户解锁后才重新持有。
 */
@Suppress("DEPRECATION")
class KeepUnlockedService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    private var lockEnabled: Boolean? = null
    private var finishing = false
    private var registered = false
    private var compatibilityWindow: ScreenOnOverlay? = null
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!finishing) applyLock()
        }
    }

    override fun onCreate() {
        super.onCreate()
        running = this
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "不自动锁屏", NotificationManager.IMPORTANCE_LOW).apply {
                description = "允许系统变暗，阻止自动熄屏锁屏"
                setShowBadge(false)
            },
        )
        // 华为等 ROM 的 USER_PRESENT 由 SystemUI 发出，NOT_EXPORTED 的动态接收器会被拒绝投递，
        // 解锁后无法恢复唤醒锁，所以这里必须显式注册为 EXPORTED（只处理三个固定 action）。
        ContextCompat.registerReceiver(
            this, screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_EXPORTED,
        )
        registered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            KeepUnlockedController.stop(this)
            return START_NOT_STICKY
        }
        if (!KeepUnlockedController.isRequested(this)) {
            finish(KeepUnlockedState.OFF)
            return START_NOT_STICKY
        }
        finishing = false
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification(paused = true),
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
            )
            applyLock()
        } catch (error: RuntimeException) {
            KeepUnlockedController.fail(this, error)
            finish(KeepUnlockedState.ERROR)
        }
        return if (finishing) START_NOT_STICKY else START_STICKY
    }

    private fun applyLock() {
        if (!KeepUnlockedController.isRequested(this)) {
            finish(KeepUnlockedState.OFF)
            return
        }
        try {
            val power = checkNotNull(getSystemService(PowerManager::class.java))
            val keyguard = checkNotNull(getSystemService(KeyguardManager::class.java))
            val paused = !power.isInteractive || keyguard.isKeyguardLocked
            if (paused) {
                releaseLock()
            } else {
                if (KeepUnlockedController.needsCompatibilityWindow()) {
                    val window = compatibilityWindow ?: ScreenOnOverlay(
                        this, onAttached = {},
                        onDetached = {
                            if (!finishing) publishStatus(KeepUnlockedState.RESTRICTED)
                        },
                        keepScreenOn = false,
                    ).also { compatibilityWindow = it }
                    window.show()
                }
                check(power.isWakeLockLevelSupported(PowerManager.SCREEN_DIM_WAKE_LOCK)) {
                    "系统不支持 SCREEN_DIM_WAKE_LOCK"
                }
                val lock = wakeLock ?: power.newWakeLock(
                    PowerManager.SCREEN_DIM_WAKE_LOCK, "WidgetBox:KeepUnlocked",
                ).apply { setReferenceCounted(false) }.also { lock ->
                    wakeLock = lock
                    lockEnabled = null
                    if (Build.VERSION.SDK_INT >= 33) {
                        lock.setStateListener(mainExecutor) { enabled ->
                            // Released locks can still have callbacks queued on the main executor.
                            if (!finishing && wakeLock === lock && lock.isHeld &&
                                KeepUnlockedController.isRequested(this)) {
                                lockEnabled = enabled
                                publishStatus(if (enabled) KeepUnlockedState.ON else KeepUnlockedState.RESTRICTED)
                            }
                        }
                    }
                }
                // 持续生效直至关闭；通知、手动锁屏、服务销毁均会释放。
                if (!lock.isHeld) lock.acquire()
                check(lock.isHeld) { "系统未授予暗屏唤醒锁" }
            }
            publishStatus(when {
                paused -> KeepUnlockedState.PAUSED
                lockEnabled == false -> KeepUnlockedState.RESTRICTED
                else -> KeepUnlockedState.ON
            })
        } catch (error: RuntimeException) {
            KeepUnlockedController.fail(this, error)
            finish(KeepUnlockedState.ERROR)
        }
    }

    private fun publishStatus(state: KeepUnlockedState) {
        KeepUnlockedController.publish(this, state)
        getSystemService(NotificationManager::class.java)?.notify(
            NOTIFICATION_ID, notification(paused = state == KeepUnlockedState.PAUSED),
        )
    }

    private fun releaseLock() {
        compatibilityWindow?.hide()
        val previous = wakeLock
        wakeLock = null
        lockEnabled = null
        if (Build.VERSION.SDK_INT >= 33) previous?.setStateListener(mainExecutor, null)
        previous?.let { if (it.isHeld) it.release() }
    }

    private fun finish(state: KeepUnlockedState) {
        finishing = true
        releaseLock()
        KeepUnlockedController.publish(this, state)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        val wasFinishing = finishing
        finishing = true
        if (running === this) running = null
        if (registered) unregisterReceiver(screenReceiver)
        releaseLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (!wasFinishing && KeepUnlockedController.state.value.requested) {
            KeepUnlockedController.publish(this, KeepUnlockedState.OFF)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification(paused: Boolean): Notification {
        val open = PendingIntent.getActivity(
            this, NOTIFICATION_ID,
            Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, Routes.KEEP_UNLOCKED),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, KeepUnlockedService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val restricted = KeepUnlockedController.state.value == KeepUnlockedState.RESTRICTED
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_keep_unlocked)
            .setContentTitle(when {
                restricted -> "不自动锁屏 · 受系统限制"
                paused -> "不自动锁屏 · 已暂停"
                else -> "不自动锁屏已开启"
            })
            .setContentText(when {
                restricted -> "系统已停用屏幕唤醒锁，当前仍可能自动锁屏"
                paused -> "手动解锁后恢复"
                else -> "保留系统闲置变暗，按电源键仍可锁屏"
            })
            .setContentIntent(open)
            .addAction(0, "关闭", stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.widgetbox.app.action.KEEP_UNLOCKED_STOP"
        private const val CHANNEL_ID = "keep_unlocked"
        private const val NOTIFICATION_ID = 42
        private var running: KeepUnlockedService? = null

        internal fun stopRunning() {
            running?.finish(KeepUnlockedState.OFF)
        }
    }
}
