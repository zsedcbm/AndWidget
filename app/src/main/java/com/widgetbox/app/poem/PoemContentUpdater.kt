package com.widgetbox.app.poem

import android.content.Context
import kotlinx.coroutines.flow.first

/**
 * 「今日诗词 / 今日名句」的内容状态机，被每日任务、部件渲染（自愈）、刷新按钮共用。
 *
 * - 抓取失败：保留旧内容与旧日期（部件显示"离线"小字），池标记为无效，下次触发重试；
 * - 筛选变更：池已被清空并挂起，抓取成功后强制重抽；
 * - 跨天：池先按天失效 → 重新抓取 → 抽新诗。
 */
class PoemContentUpdater(
    private val repo: PoemRepository,
    private val poolService: PoemPoolService = PoemPoolService(GushiciClient::fetch),
    private val quoteFetcher: suspend () -> String? = { GushiciClient.fetch(PoemPoolService.QUOTE_URL) },
) {

    /** 每日任务入口：保证今日诗词就绪（必要时抓取）。@return 是否有内容变更。 */
    suspend fun ensureToday(): Boolean {
        val s = repo.state.first()
        val today = DaySchedule.today()
        val sig = s.selection.signature()
        val wasPending = s.pending
        val sigChanged = s.poolSignature != sig
        val poolValid = s.poolDay == today && !sigChanged && !wasPending

        if (!poolValid) {
            val result = poolService.load(s.selection)
            repo.setPending(false)
            if (result.error != null) {
                repo.savePoolError(result.error)
                return false
            }
            repo.savePool(result.items, today, sig, System.currentTimeMillis(), null)
        }

        val s2 = repo.state.first()
        val needPick = s2.todayDay != today || wasPending || sigChanged
        if (!needPick) return false
        if (s2.pool.isEmpty()) {
            repo.saveTodayEmpty(today)
            return true
        }
        val picked = RollingSelector.pick(s2.pool, s2.recent) ?: run {
            repo.saveTodayEmpty(today)
            return true
        }
        repo.saveToday(picked, today, RollingSelector.pushRecent(picked.url, s2.recent))
        return true
    }

    /** 名句侧：每天抓一次 /mingju/ 首页作为名句池，再抽今日名句。 */
    suspend fun ensureQuoteToday(): Boolean {
        val s = repo.state.first()
        val today = DaySchedule.today()
        var changed = false
        if (s.quotePoolDay != today) {
            val html = quoteFetcher()
            val quotes = html?.let { GushiciParser.parseQuotes(it, PoemPoolService.QUOTE_URL) }.orEmpty()
            if (quotes.isNotEmpty()) {
                repo.saveQuotePool(quotes, today)
                changed = true
            }
        }
        val s2 = repo.state.first()
        if (s2.quoteDay != today) {
            val picked = RollingSelector.pickQuote(s2.quotePool, s2.quoteRecent)
            if (picked != null) {
                repo.saveQuoteToday(picked, today, RollingSelector.pushRecent(picked.quoteUrl, s2.quoteRecent))
                changed = true
            } else if (s2.quotePoolDay == today && s2.quotePool.isEmpty() && s2.quoteToday == null) {
                repo.saveQuoteEmpty(today)
                changed = true
            }
        }
        return changed
    }

    /** 部件刷新按钮：当天池有效时本地重抽（不联网）。@return false = 池不可用，需调度抓取。 */
    suspend fun rerollToday(): Boolean {
        val s = repo.state.first()
        val today = DaySchedule.today()
        val valid = s.poolDay == today && s.poolSignature == s.selection.signature() && !s.pending
        if (!valid) return false
        if (s.pool.isEmpty()) {
            repo.saveTodayEmpty(today)
            return true
        }
        val picked = RollingSelector.pick(s.pool, s.recent) ?: return false
        repo.saveToday(picked, today, RollingSelector.pushRecent(picked.url, s.recent))
        return true
    }

    suspend fun rerollQuote(): Boolean {
        val s = repo.state.first()
        val today = DaySchedule.today()
        if (s.quotePoolDay != today || s.quotePool.isEmpty()) return false
        val picked = RollingSelector.pickQuote(s.quotePool, s.quoteRecent) ?: return false
        repo.saveQuoteToday(picked, today, RollingSelector.pushRecent(picked.quoteUrl, s.quoteRecent))
        return true
    }

    /** 部件渲染前自愈：跨天后若本地池仍可用则直接换诗（零网络），否则标记挂起并调度抓取。 */
    suspend fun healToday(context: Context) {
        val s = repo.state.first()
        val today = DaySchedule.today()
        if (s.todayDay == today) return
        val poolValid = s.poolDay == today && s.poolSignature == s.selection.signature() && !s.pending
        when {
            poolValid && s.pool.isEmpty() -> repo.saveTodayEmpty(today)
            poolValid -> RollingSelector.pick(s.pool, s.recent)?.let {
                repo.saveToday(it, today, RollingSelector.pushRecent(it.url, s.recent))
            }
            !s.pending -> {
                repo.setPending(true)
                DailyScheduler.runNow(context)
            }
        }
    }

    suspend fun healQuote(context: Context) {
        val s = repo.state.first()
        val today = DaySchedule.today()
        if (s.quoteDay == today) return
        when {
            s.quotePoolDay == today && s.quotePool.isNotEmpty() ->
                RollingSelector.pickQuote(s.quotePool, s.quoteRecent)?.let {
                    repo.saveQuoteToday(it, today, RollingSelector.pushRecent(it.quoteUrl, s.quoteRecent))
                } ?: repo.saveQuoteEmpty(today)
            s.quotePoolDay == today -> repo.saveQuoteEmpty(today)
            !s.pending -> {
                repo.setPending(true)
                DailyScheduler.runNow(context)
            }
        }
    }
}
