package com.widgetbox.app.poem

/**
 * 多选筛选的交集语义：同维度为「或」、跨维度为「且」。
 * 空维度 = 不限制；严格过滤，不做自动放宽。
 */
object PoolFilter {

    fun intersect(items: List<ListingItem>, selection: FilterSelection): List<ListingItem> {
        if (selection.isEmpty) return items.distinctBy { it.url }
        val typeNames = selection.typeNames
        val authorNames = selection.authorNames
        return items.filter { item ->
            val authorOk = selection.authors.isEmpty() ||
                (item.authorId != null && item.authorId in selection.authors) ||
                item.author in authorNames
            val dynastyOk = selection.dynasties.isEmpty() || item.dynasty in selection.dynasties
            val typeOk = selection.types.isEmpty() || item.tags.any { it in typeNames }
            authorOk && dynastyOk && typeOk
        }.distinctBy { it.url }
    }
}
