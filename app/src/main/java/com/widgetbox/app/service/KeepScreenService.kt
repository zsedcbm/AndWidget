package com.widgetbox.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.widgetbox.app.MainActivity
import com.widgetbox.app.R
import com.widgetbox.app.ui.Routes
import com.widgetbox.app.widget.WidgetRefresh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 「不自动熄屏」的实际执行者：一个前台服务，持有 SCREEN_DIM 唤醒锁。
 *
 * 效果：用户操作时屏幕正常亮度；长时间不操作，系统把屏幕调到“变暗”级别，
 * 但因为有这把锁，屏幕不会熄灭、也不会锁屏。关掉开关立刻恢复正常熄屏逻辑。
 *
 * 为什么必须是前台服务：
 * - 唤醒锁由进程持有，服务一停锁就没了，所以要有常驻服务；
 * - Android 12+ 不允许后台静默起服务，前台服务是合规且稳定的方式（带一条常驻通知）。
 *
 * 状态只保存在内存里（[enabled]）：进程还在 = 锁还在；手机重启或进程被杀后服务会由
 * START_STICKY 拉起来，但如果系统没拉起，界面会如实显示“已关闭”，不会假装开着。
 */
class KeepScreenService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        // 通知必须在 5 秒内挂上，先 startForeground 再干活
        runCatching { startAsForeground() }

        acquireWakeLock()
        publishState(true)
        return START_STICKY
    }

    override fun onDestroy() {
        releaseWakeLock()
        publishState(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /* ------------------------------------------------------------------ */

    private fun startAsForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val manager = getSystemService(PowerManager::class.java) ?: return
        @Suppress("DEPRECATION")
        wakeLock = manager
            .newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK, "WidgetBox::KeepScreen")
            .apply {
                setReferenceCounted(false)
                runCatching { acquire() }
            }
    }

    private fun releaseWakeLock() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
    }

    private fun publishState(on: Boolean) {
        _enabled.value = on
        // 1×1 小部件上的文字跟着变。
        // 注意用进程级的 scope：onDestroy 里紧接着就 cancel 服务自己的 scope，
        // 用它发出去的刷新会被取消，小部件就会停在旧状态。
        updateScope.launch { runCatching { WidgetRefresh.keepScreen(applicationContext) } }
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_ROUTE, Routes.KEEP_SCREEN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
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
            .setContentTitle("不自动熄屏已开启")
            .setContentText("屏幕变暗但不会锁屏，点“关闭”恢复正常")
            .setContentIntent(open)
            .addAction(0, "关闭", stop)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "不自动熄屏",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "开启后常驻的通知，可随时关闭屏幕常亮"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_STOP = "com.widgetbox.app.action.KEEP_SCREEN_STOP"

        private const val CHANNEL_ID = "keep_screen"
        private const val NOTIFICATION_ID = 41

        /** 进程级 scope：服务销毁后仍能把最后一次状态刷到小部件上 */
        private val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        private val _enabled = MutableStateFlow(false)

        /** 当前是否开启；只反映运行中的服务，进程重启后自动回到 false */
        val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

        fun isEnabled(): Boolean = _enabled.value

        /** 开启：拉起前台服务。返回 false 表示系统不允许后台起前台服务。 */
        fun start(context: Context): Boolean = runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, KeepScreenService::class.java),
            )
        }.isSuccess

        fun stop(context: Context) {
            // 先把状态和界面改掉，再去停服务：stopService 之后 onDestroy 可能过一会儿才跑
            if (_enabled.value) {
                _enabled.value = false
                updateScope.launch {
                    runCatching { WidgetRefresh.keepScreen(context.applicationContext) }
                }
            }
            runCatching { context.stopService(Intent(context, KeepScreenService::class.java)) }
        }

        fun setEnabled(context: Context, enable: Boolean): Boolean =
            if (enable) start(context) else { stop(context); true }
    }
}
