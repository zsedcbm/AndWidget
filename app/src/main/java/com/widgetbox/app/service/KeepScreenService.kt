package com.widgetbox.app.service

import android.app.AppOpsManager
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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.widgetbox.app.MainActivity
import com.widgetbox.app.R
import com.widgetbox.app.ui.Routes

/** 前台服务管理一个常亮窗口；窗口标记之外再持屏幕唤醒锁，兼容不采信后台窗口常亮标记的厂商系统。 */
@Suppress("DEPRECATION")
class KeepScreenService : Service() {
    private lateinit var screenWindow: ScreenOnOverlay
    private var wakeLock: PowerManager.WakeLock? = null
    private val main = Handler(Looper.getMainLooper())
    private var finishing = false
    private var registered = false
    private val appOps by lazy { getSystemService(AppOpsManager::class.java) }
    private val permissionListener = AppOpsManager.OnOpChangedListener { op, packageName ->
        if (op == AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW && packageName == this.packageName) {
            main.post {
                if (!finishing && !Settings.canDrawOverlays(this)) {
                    finish(KeepScreenState.NEED_PERMISSION)
                }
            }
        }
    }
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (finishing) return
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> pause()
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> applyWindow()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        running = this
        screenWindow = ScreenOnOverlay(
            this,
            onAttached = {
                if (!finishing && KeepScreenController.isRequested(this)) {
                    KeepScreenController.publish(this, KeepScreenState.ON)
                    updateNotification(paused = false)
                }
            },
            onDetached = {
                val detachedGeneration = screenWindow.generation
                main.post {
                    if (!finishing && screenWindow.generation == detachedGeneration) {
                        if (!Settings.canDrawOverlays(this)) {
                            finish(KeepScreenState.NEED_PERMISSION)
                        } else {
                            KeepScreenController.fail(this, IllegalStateException("常亮窗口已被系统移除"))
                            finish(KeepScreenState.ERROR)
                        }
                    }
                }
            },
        )
        createChannel()
        // 华为等 ROM 的 USER_PRESENT 由 SystemUI 发出，NOT_EXPORTED 的动态接收器会被拒绝投递，
        // 解锁后无法恢复常亮，所以这里必须显式注册为 EXPORTED（只处理三个固定 action）。
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_EXPORTED,
        )
        registered = true
        appOps?.startWatchingMode(
            AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW,
            packageName,
            permissionListener,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            KeepScreenController.stop(this)
            return START_NOT_STICKY
        }
        // stop() 可能发生在此启动消息到达前，绝不能因陈旧 Intent 重新打开开关。
        if (!KeepScreenController.isRequested(this)) {
            finish(KeepScreenState.OFF)
            return START_NOT_STICKY
        }
        finishing = false
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(paused = false),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else {
                    0
                },
            )
            applyWindow()
        } catch (error: RuntimeException) {
            KeepScreenController.fail(this, error)
            finish(KeepScreenState.ERROR)
        }
        return if (finishing) START_NOT_STICKY else START_STICKY
    }

    private fun applyWindow() {
        if (!KeepScreenController.isRequested(this)) {
            finish(KeepScreenState.OFF)
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            finish(KeepScreenState.NEED_PERMISSION)
            return
        }
        val interactive = getSystemService(PowerManager::class.java)?.isInteractive == true
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        if (!interactive || locked) {
            pause()
            return
        }
        try {
            screenWindow.show()
        } catch (error: RuntimeException) {
            if (!Settings.canDrawOverlays(this)) {
                finish(KeepScreenState.NEED_PERMISSION)
            } else {
                KeepScreenController.fail(this, error)
                finish(KeepScreenState.ERROR)
            }
            return
        }
        acquireBrightLock()
    }

    /**
     * 小米 / 华为等系统不采信后台应用窗口的 FLAG_KEEP_SCREEN_ON，仅靠窗口会按系统超时熄屏。
     * 屏幕常亮的语义是“保持全亮”，亮屏解锁期间补持 SCREEN_BRIGHT_WAKE_LOCK 兜底。
     */
    private fun acquireBrightLock() {
        val power = getSystemService(PowerManager::class.java) ?: return
        if (!power.isWakeLockLevelSupported(PowerManager.SCREEN_BRIGHT_WAKE_LOCK)) return
        val lock = wakeLock ?: power
            .newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK, "WidgetBox:KeepScreen")
            .apply { setReferenceCounted(false) }
            .also { wakeLock = it }
        if (!lock.isHeld) lock.acquire()
    }

    private fun releaseBrightLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun pause() {
        screenWindow.hide()
        releaseBrightLock()
        KeepScreenController.publish(this, KeepScreenState.PAUSED)
        updateNotification(paused = true)
    }

    private fun finish(state: KeepScreenState) {
        finishing = true
        screenWindow.hide()
        releaseBrightLock()
        if (state == KeepScreenState.NEED_PERMISSION) {
            KeepScreenController.permissionLost(this)
        } else {
            KeepScreenController.publish(this, state)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        val wasFinishing = finishing
        finishing = true
        if (running === this) running = null
        main.removeCallbacksAndMessages(null)
        if (registered) unregisterReceiver(screenReceiver)
        appOps?.stopWatchingMode(permissionListener)
        screenWindow.hide()
        releaseBrightLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        // 主动停止已发布终态；旧实例退出不能覆盖随后提交的新启动状态。
        if (KeepScreenController.state.value.requested && !wasFinishing) {
            KeepScreenController.publish(this, KeepScreenState.OFF)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateNotification(paused: Boolean) {
        getSystemService(NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, buildNotification(paused))
    }

    private fun buildNotification(paused: Boolean): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_ROUTE, Routes.KEEP_SCREEN),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, KeepScreenService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_keep_screen)
            .setContentTitle(if (paused) "屏幕常亮 · 锁屏时暂停" else "屏幕常亮已开启")
            .setContentText(if (paused) "解锁后恢复，可随时关闭" else "屏幕保持点亮，可手动锁屏或点“关闭”")
            .setContentIntent(open)
            .addAction(0, "关闭", stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun createChannel() {
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "屏幕常亮", NotificationManager.IMPORTANCE_LOW).apply {
                description = "屏幕常亮状态与关闭入口"
                setShowBadge(false)
            },
        )
    }

    companion object {
        const val ACTION_STOP = "com.widgetbox.app.action.KEEP_SCREEN_STOP"
        private const val CHANNEL_ID = "keep_screen"
        private const val NOTIFICATION_ID = 41
        private var running: KeepScreenService? = null

        /** 主线程立即移除窗口，不等待 stopService 的异步 onDestroy。 */
        internal fun stopRunning() {
            running?.finish(KeepScreenState.OFF)
        }
    }
}
