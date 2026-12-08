package com.widgetbox.app.widget

import android.app.job.JobParameters
import android.app.job.JobService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 定期被 JobScheduler 拉起：比对当前系统深浅色和上次渲染时用的值，
 * 只在真的变了的时候重建小部件（没变就什么都不做，开销只有读一个 int）。
 */
class NightModeJobService : JobService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartJob(params: JobParameters): Boolean {
        val app = applicationContext
        scope.launch {
            try {
                val night = SystemTheme.publish(app)
                if (ThemeState.lastRendered(app) != night) {
                    WidgetRefresh.all(app)
                    ThemeState.recordRendered(app, night)
                }
            } finally {
                jobFinished(params, false)
            }
        }
        return true // 异步执行
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
