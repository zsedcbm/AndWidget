package com.widgetbox.app.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.widgetbox.app.poem.DailyScheduler
import com.widgetbox.app.poem.PoemContentUpdater
import com.widgetbox.app.poem.PoemRepository
import kotlinx.coroutines.flow.first

/** 部件星标：收藏 / 取消收藏当前诗词，并刷新诗词类部件。 */
class TogglePoemFavoriteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = PoemRepository.get(context)
        val poem = repo.state.first().today ?: return
        repo.toggleFavorite(poem)
        WidgetRefresh.poem(context)
    }
}

/** 部件刷新：当天池有效则本地重抽；否则挂起并调度一次抓取。 */
class RefreshPoemAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = PoemRepository.get(context)
        val done = PoemContentUpdater(repo).rerollToday()
        if (!done) {
            repo.setPending(true)
            DailyScheduler.runNow(context)
        }
        WidgetRefresh.poem(context)
    }
}

/** 名句刷新：当天名句池内重抽；池不可用时调度抓取。 */
class RefreshQuoteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = PoemRepository.get(context)
        val done = PoemContentUpdater(repo).rerollQuote()
        if (!done) {
            repo.setPending(true)
            DailyScheduler.runNow(context)
        }
        WidgetRefresh.mingju(context)
    }
}
