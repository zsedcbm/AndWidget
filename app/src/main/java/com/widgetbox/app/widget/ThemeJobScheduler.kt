package com.widgetbox.app.widget

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context

/**
 * 定期检查系统深浅色是否变了，变了就重建小部件。
 *
 * 为什么不用广播 / ContentObserver：CONFIGURATION_CHANGED 是隐式广播，manifest 注册收不到；
 * 进程内动态注册虽然能收到，但国产 ROM（实测 MIUI）会冻结后台进程，广播要等进程被唤醒才处理。
 * 而 SettingsProvider 的变化通知在 MIUI 上也不可靠（实测 JobScheduler 的 triggerContentUri
 * 一直等不到通知），所以最后用系统允许的最小周期 15 分钟做兜底。
 *
 * 即时的几条路仍然保留：App 回到前台（onResume）、App 内保存、点击小部件，都会立刻同步。
 */
internal object ThemeJobScheduler {

    private const val JOB_ID = 4201

    /** JobScheduler 允许的最小周期：15 分钟 */
    private const val PERIOD_MS = 15 * 60 * 1000L

    fun schedule(context: Context) {
        val jobScheduler = context.getSystemService(JobScheduler::class.java) ?: return
        // 同一个 ID 重复 schedule 会覆盖旧的，不用先 cancel
        val job = JobInfo.Builder(
            JOB_ID,
            ComponentName(context, NightModeJobService::class.java)
        )
            .setPeriodic(PERIOD_MS)
            .build()

        runCatching { jobScheduler.schedule(job) }
    }
}
