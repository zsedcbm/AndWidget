package com.widgetbox.app.poem

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** 每个测试用例用独立的临时 DataStore，互不影响。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PoemRepositoryTest {

    private fun newRepo(): PoemRepository {
        val dir = Files.createTempDirectory("poem-repo-test").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore: DataStore<Preferences> =
            PreferenceDataStoreFactory.create(scope = scope) { File(dir, "test.preferences_pb") }
        return PoemRepository(dataStore)
    }

    private fun item(url: String = "https://www.gushici.net/shici/08/6620.html") = ListingItem(
        url = url,
        title = "将进酒",
        author = "李白",
        authorId = 86,
        dynasty = "唐代",
        tags = listOf("唐诗三百首"),
        lines = listOf("君不见，黄河之水天上来。", "奔流到海不复回。"),
    )

    @Test
    fun `筛选读写往返`() = runBlocking {
        val repo = newRepo()
        val selection = FilterSelection(
            authors = setOf(86, 87),
            dynasties = setOf("唐代", "宋代"),
            types = setOf(68),
        )
        repo.saveSelection(selection)
        assertEquals(selection, repo.state.first().selection)
    }

    @Test
    fun `今日诗词与最近记录持久化`() = runBlocking {
        val repo = newRepo()
        val poem = item()
        repo.saveToday(poem, day = 100, recent = listOf(poem.url, "other"))
        val state = repo.state.first()
        assertEquals(poem, state.today)
        assertEquals(100, state.todayDay)
        assertEquals(listOf(poem.url, "other"), state.recent)
    }

    @Test
    fun `收藏与取消收藏`() = runBlocking {
        val repo = newRepo()
        val poem = item()
        assertTrue(repo.toggleFavorite(poem, now = 123))
        assertTrue(repo.state.first().favorites.containsKey(poem.url))

        assertFalse(repo.toggleFavorite(poem, now = 456))
        assertTrue(repo.state.first().favorites.isEmpty())
    }

    @Test
    fun `按 URL 删除收藏`() = runBlocking {
        val repo = newRepo()
        val a = item("u-a")
        val b = item("u-b")
        repo.toggleFavorite(a)
        repo.toggleFavorite(b)
        repo.removeFavorite(a.url)
        val favorites = repo.state.first().favorites
        assertEquals(1, favorites.size)
        assertTrue(favorites.containsKey(b.url))
    }

    @Test
    fun `池缓存与筛选签名往返`() = runBlocking {
        val repo = newRepo()
        val pool = listOf(item("p1"), item("p2"))
        repo.savePool(pool, day = 200, signature = "sig", fetchedAt = 999, error = null)
        val state = repo.state.first()
        assertEquals(pool, state.pool)
        assertEquals(200, state.poolDay)
        assertEquals("sig", state.poolSignature)
        assertEquals(999, state.poolFetchedAt)
        assertNull(state.poolError)
    }

    @Test
    fun `抓取失败标记不影响旧池`() = runBlocking {
        val repo = newRepo()
        repo.savePool(listOf(item("keep")), day = 300, signature = "s", fetchedAt = 1, error = null)
        repo.savePoolError("网络请求失败")
        val state = repo.state.first()
        assertEquals(1, state.pool.size)
        assertEquals("网络请求失败", state.poolError)
    }

    @Test
    fun `名句池与今日名句往返`() = runBlocking {
        val repo = newRepo()
        val quote = QuoteItem("句", "李白", "将进酒", "q-url", "p-url")
        repo.saveQuotePool(listOf(quote), day = 400)
        repo.saveQuoteToday(quote, day = 400, recent = listOf(quote.quoteUrl))
        val state = repo.state.first()
        assertEquals(1, state.quotePool.size)
        assertEquals(quote, state.quoteToday)
        assertEquals(400, state.quoteDay)
    }

    @Test
    fun `文字样式默认值与往返`() = runBlocking {
        val repo = newRepo()
        val initial = repo.state.first()
        assertEquals(1f, initial.textScale)
        assertEquals(PoemTextColor.AUTO, initial.textColor)
        assertEquals(0xFFFFFFFF, initial.textColorCustom)

        repo.saveTextScale(1.5f)
        repo.saveTextColor(PoemTextColor.GOLD)
        val state = repo.state.first()
        assertEquals(1.5f, state.textScale)
        assertEquals(PoemTextColor.GOLD, state.textColor)

        repo.saveTextColorCustom(0xFF12AB34)
        repo.saveTextColor(PoemTextColor.CUSTOM)
        val custom = repo.state.first()
        assertEquals(0xFF12AB34, custom.textColorCustom)
        assertEquals(PoemTextColor.CUSTOM, custom.textColor)
    }

    @Test
    fun `字号越界被收敛`() = runBlocking {
        val repo = newRepo()
        repo.saveTextScale(9f)
        assertEquals(PoemRepository.MAX_TEXT_SCALE, repo.state.first().textScale)
        repo.saveTextScale(0.1f)
        assertEquals(PoemRepository.MIN_TEXT_SCALE, repo.state.first().textScale)
    }
}
