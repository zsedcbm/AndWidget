package com.widgetbox.app.poem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PoolFilterTest {

    private fun item(
        url: String,
        author: String,
        authorId: Int?,
        dynasty: String,
        tags: List<String>,
    ) = ListingItem(url, "题", author, authorId, dynasty, tags, listOf("句"))

    private val items = listOf(
        item("u1", "李白", 86, "唐代", listOf("唐诗三百首", "抒情")),
        item("u2", "杜甫", 87, "唐代", listOf("唐诗三百首", "写景")),
        item("u3", "苏轼", 89, "宋代", listOf("宋词三百首", "豪放")),
        item("u4", "李白", 86, "唐代", listOf("抒情")),
        item("u1", "李白", 86, "唐代", listOf("唐诗三百首", "抒情")), // 重复 URL 去重
    )

    @Test
    fun `空筛选返回全部并按 URL 去重`() {
        val result = PoolFilter.intersect(items, FilterSelection())
        assertEquals(4, result.size)
    }

    @Test
    fun `作者多选为或语义`() {
        val result = PoolFilter.intersect(items, FilterSelection(authors = setOf(86, 87)))
        assertEquals(listOf("u1", "u2", "u4"), result.map { it.url })
    }

    @Test
    fun `朝代与作者跨维度为且`() {
        val result = PoolFilter.intersect(
            items,
            FilterSelection(authors = setOf(86), dynasties = setOf("宋代")),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun `类型多选为或且按标签名匹配`() {
        // 68 = 唐诗三百首，76 = 宋词三百首
        val result = PoolFilter.intersect(items, FilterSelection(types = setOf(68, 76)))
        assertEquals(listOf("u1", "u2", "u1", "u3").distinct(), result.map { it.url })
    }

    @Test
    fun `三个维度同时过滤`() {
        val result = PoolFilter.intersect(
            items,
            FilterSelection(authors = setOf(86), dynasties = setOf("唐代"), types = setOf(68)),
        )
        assertEquals(listOf("u1"), result.map { it.url })
    }

    @Test
    fun `作者未知标签 ID 时回退到名字匹配`() {
        val anonymous = item("u9", "李白", null, "唐代", listOf("抒情"))
        val result = PoolFilter.intersect(listOf(anonymous), FilterSelection(authors = setOf(86)))
        assertEquals(1, result.size)
    }
}
