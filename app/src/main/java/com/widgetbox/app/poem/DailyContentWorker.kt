package com.widgetbox.app.poem

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.widgetbox.app.widget.WidgetRefresh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * 每日内容任务：换今日诗词 + 换今日名句，然后排下一次（自续约链）。
 *
 * 每天 00:05 起加 0~10 分钟抖动。除本任务外，打开 App、部件更新、筛选保存
 * 都会按 dayKey / 挂起标记兜底触发更换或抓取。
 */
class DailyContentWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = PoemRepository.get(applicationContext)
        val updater = PoemContentUpdater(repo)
        runCatching { updater.ensureToday() }
        runCatching { updater.ensureQuoteToday() }
        withContext(Dispatchers.Main.immediate) {
            runCatching { WidgetRefresh.poemAll(applicationContext) }
        }
        DailyScheduler.scheduleNext(applicationContext)
        return Result.success()
    }

    companion object {
        const val TAG = "poem_daily"
    }
}

/** WorkManager 调度入口：续约链 + 立即执行。 */
object DailyScheduler {

    private const val UNIQUE_DAILY = "poem_daily_chain"

    /** 立即执行一次（筛选保存 / 刷新按钮发现池不可用时）。 */
    fun runNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<DailyContentWorker>().build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork("poem_now", ExistingWorkPolicy.REPLACE, request)
    }

    /** 进程启动时调用：不存在续约链就排第一次；已存在则保持不动（KEEP）。 */
    fun ensureScheduled(context: Context) {
        val delay = DaySchedule.nextRunDelayMillis()
        val request = OneTimeWorkRequestBuilder<DailyContentWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(DailyContentWorker.TAG)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(UNIQUE_DAILY, ExistingWorkPolicy.KEEP, request)
    }

    /**
     * 任务结束时排下一次。用 APPEND_OR_REPLACE 挂在当前链尾：
     * 直接 REPLACE 会取消正在收尾的本次任务，APPEND 则让链条自然向后延伸。
     */
    fun scheduleNext(context: Context) {
        val delay = DaySchedule.nextRunDelayMillis()
        val request = OneTimeWorkRequestBuilder<DailyContentWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(DailyContentWorker.TAG)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(UNIQUE_DAILY, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }
}
