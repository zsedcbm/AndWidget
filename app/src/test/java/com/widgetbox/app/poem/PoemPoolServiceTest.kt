package com.widgetbox.app.poem

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PoemPoolServiceTest {

    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResourceAsStream("fixtures/$name")!!
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

    private fun fakeFetcher(map: Map<String, String>): suspend (String) -> String? =
        { url -> map[url] }

    @Test
    fun `类型驱动抓取两个标签页并本地求交`() = runBlocking {
        val service = PoemPoolService(
            fakeFetcher(
                mapOf(
                    "https://www.gushici.net/t/1/68/" to fixture("listing_main.html"),
                    "https://www.gushici.net/t/1/76/" to fixture("listing_main.html"),
                )
            )
        )
        val result = service.load(
            FilterSelection(types = setOf(68, 76)),
            random = Random(1),
        )
        assertNull(result.error)
        assertEquals(2, result.requestCount)
        assertTrue(result.items.isNotEmpty())
        assertTrue(result.items.all { item ->
            item.tags.any { it == "唐诗三百首" || it == "宋词三百首" }
        })
    }

    @Test
    fun `作者驱动抓取只用选中的作者标签页`() = runBlocking {
        val requested = mutableListOf<String>()
        val fetcher: suspend (String) -> String? = { url ->
            requested += url
            if (url.endsWith("/86/")) fixture("listing_author.html") else null
        }
        val service = PoemPoolService(fetcher)
        val result = service.load(FilterSelection(authors = setOf(86, 999)), random = Random(1))
        assertNull(result.error)
        assertEquals(
            listOf("https://www.gushici.net/t/1/86/", "https://www.gushici.net/t/1/999/"),
            requested,
        )
        assertEquals(2, result.items.size)
        assertTrue(result.items.all { it.authorId == 86 })
    }

    @Test
    fun `请求数封顶 8 页`() = runBlocking {
        var count = 0
        val fetcher: suspend (String) -> String? = { count++; null }
        val service = PoemPoolService(fetcher)
        val selection = FilterSelection(
            types = setOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10),
        )
        val result = service.load(selection, random = Random(1))
        assertEquals(PoemPoolService.MAX_REQUESTS, count)
        assertEquals("网络请求失败", result.error)
        assertTrue(result.items.isEmpty())
    }

    @Test
    fun `无筛选时抓主列表一页`() = runBlocking {
        val requested = mutableListOf<String>()
        val fetcher: suspend (String) -> String? = { url ->
            requested += url
            fixture("listing_main.html")
        }
        val service = PoemPoolService(fetcher)
        val result = service.load(FilterSelection(), random = Random(1))
        assertEquals(listOf("https://www.gushici.net/shici/"), requested)
        assertEquals(2, result.items.size)
        assertNotNull(result.items.first().title)
    }

    @Test
    fun `仅选朝代时抓主列表随机页并本地过滤`() = runBlocking {
        val requested = mutableListOf<String>()
        val fetcher: suspend (String) -> String? = { url ->
            requested += url
            fixture("listing_main.html")
        }
        val service = PoemPoolService(fetcher)
        val result = service.load(FilterSelection(dynasties = setOf("唐代")), random = Random(1))
        assertEquals(4, requested.size)
        assertTrue(requested.all { it.contains("/shici/index_") })
        // 四页都是同一份 fixture：唐代 1 首 + 宋代 1 首，按朝代过滤并在跨页去重后剩 1 首
        assertEquals(1, result.items.size)
        assertTrue(result.items.all { it.dynasty == "唐代" })
    }

    @Test
    fun `解析全部失败时返回错误而不是崩溃`() = runBlocking {
        val service = PoemPoolService(fakeFetcher(emptyMap()))
        val result = service.load(FilterSelection(), random = Random(1))
        assertNotNull(result.error)
        assertTrue(result.items.isEmpty())
    }
}
