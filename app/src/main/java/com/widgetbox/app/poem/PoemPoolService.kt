package com.widgetbox.app.poem

import kotlin.random.Random

/**
 * 按筛选条件构建「筛选池」。
 *
 * 请求预算（轻量档）：单轮最多 [MAX_REQUESTS] 个列表页、每标签只抓第 1 页。
 * 驱动维度优先级：已选类型 > 已选作者 > 已选朝代 > 无筛选；
 * 只抓驱动维度的标签页，其余维度用条目自带的作者/朝代/标签元数据本地过滤。
 * 仅选朝代时抓 /shici/ 主列表的若干随机页。
 */
class PoemPoolService(private val fetcher: suspend (String) -> String?) {

    data class Result(
        val items: List<ListingItem>,
        val error: String?,
        val requestCount: Int,
    )

    suspend fun load(selection: FilterSelection, random: Random = Random.Default): Result {
        val urls = driverUrls(selection, random).take(MAX_REQUESTS)
        val parsed = mutableListOf<ListingItem>()
        var lastError: String? = null
        for (url in urls) {
            val html = fetcher(url)
            if (html == null) {
                lastError = "网络请求失败"
                continue
            }
            val items = GushiciParser.parseListing(html, url)
            if (items.isEmpty()) {
                lastError = "页面解析为空"
                continue
            }
            parsed += items
        }
        val items = PoolFilter.intersect(parsed, selection)
        val error = if (parsed.isEmpty()) lastError ?: "抓取失败" else null
        return Result(items, error, urls.size)
    }

    fun driverUrls(selection: FilterSelection, random: Random = Random.Default): List<String> = when {
        selection.types.isNotEmpty() ->
            selection.types.sorted().map { "${GushiciClient.BASE}/t/1/$it/" }

        selection.authors.isNotEmpty() ->
            selection.authors.sorted().map { "${GushiciClient.BASE}/t/1/$it/" }

        selection.dynasties.isNotEmpty() -> {
            // 主列表共 100 页（index.html 起算），随机抓 4 页做样本（洗牌取样保证互不重复）
            (2..100).shuffled(random).take(4)
                .map { "${GushiciClient.BASE}/shici/index_$it.html" }
        }

        else -> listOf("${GushiciClient.BASE}/shici/")
    }

    companion object {
        const val MAX_REQUESTS = 8
        const val MAX_AUTHORS = 8
        const val MAX_TYPES = 8
        const val QUOTE_URL = "${GushiciClient.BASE}/mingju/"
    }
}
