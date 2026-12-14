package com.widgetbox.app.poem

import kotlin.random.Random

/** 从候选池随机抽取，尽量避开最近展示过的内容（池耗尽时允许回退）。 */
object RollingSelector {

    private const val MAX_RECENT = 20

    fun pick(pool: List<ListingItem>, recentUrls: List<String>, random: Random = Random.Default): ListingItem? =
        pickGeneric(pool, recentUrls, { it.url }, random)

    fun pickQuote(pool: List<QuoteItem>, recentUrls: List<String>, random: Random = Random.Default): QuoteItem? =
        pickGeneric(pool, recentUrls, { it.quoteUrl }, random)

    fun <T> pickGeneric(pool: List<T>, recent: List<String>, keyOf: (T) -> String, random: Random): T? {
        if (pool.isEmpty()) return null
        val fresh = pool.filter { keyOf(it) !in recent }
        val candidates = fresh.ifEmpty { pool }
        return candidates[random.nextInt(candidates.size)]
    }

    /** 把新展示的内容插到最近记录头部并截断（最近展示过的排前面）。 */
    fun pushRecent(newKey: String, recent: List<String>): List<String> =
        (listOf(newKey) + recent.filter { it != newKey }).take(MAX_RECENT)
}
