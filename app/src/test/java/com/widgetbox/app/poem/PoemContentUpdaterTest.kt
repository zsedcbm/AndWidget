package com.widgetbox.app.poem

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PoemContentUpdaterTest {

    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResourceAsStream("fixtures/$name")!!
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

    private fun newRepo(): PoemRepository {
        val dir = Files.createTempDirectory("poem-updater-test").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore: DataStore<Preferences> =
            PreferenceDataStoreFactory.create(scope = scope) { File(dir, "test.preferences_pb") }
        return PoemRepository(dataStore)
    }

    @Test
    fun `首次抓取后今日诗词就绪且当天不重复抓取`() = runBlocking {
        val repo = newRepo()
        var requests = 0
        val fetcher: suspend (String) -> String? = {
            requests++
            fixture("listing_main.html")
        }
        val updater = PoemContentUpdater(repo, PoemPoolService(fetcher), quoteFetcher = { fetcher(PoemPoolService.QUOTE_URL) })

        assertTrue(updater.ensureToday())
        val state = repo.state.first()
        assertNotNull(state.today)
        assertEquals(2, state.pool.size)
        assertEquals(1, requests)

        // 第二次：池仍有效、今日已就绪 → 零请求零变更
        assertFalse(updater.ensureToday())
        assertEquals(1, requests)
    }

    @Test
    fun `刷新按钮在池内重抽并避开最近展示`() = runBlocking {
        val repo = newRepo()
        val fetcher: suspend (String) -> String? = { fixture("listing_main.html") }
        val updater = PoemContentUpdater(repo, PoemPoolService(fetcher), quoteFetcher = { fetcher(PoemPoolService.QUOTE_URL) })
        updater.ensureToday()

        val before = repo.state.first()
        // 只有两首时，把其中一首记为最近展示 → 重抽必然换另一首
        val other = before.pool.first { it.url != before.today!!.url }
        repo.saveToday(before.today!!, DaySchedule.today(), listOf(before.today!!.url))

        assertTrue(updater.rerollToday())
        assertEquals(other.url, repo.state.first().today!!.url)
    }

    @Test
    fun `抓取失败保留旧内容并记录错误`() = runBlocking {
        val repo = newRepo()
        val old = repo.let {
            val poem = ListingItem("u-old", "旧诗", "作者", 86, "唐代", emptyList(), listOf("句"))
            it.saveToday(poem, DaySchedule.today() - 1, emptyList())
            poem
        }
        val failing: suspend (String) -> String? = { null }
        val updater = PoemContentUpdater(repo, PoemPoolService(failing), quoteFetcher = { failing(PoemPoolService.QUOTE_URL) })

        assertFalse(updater.ensureToday())
        val state = repo.state.first()
        assertEquals(old.url, state.today!!.url)
        assertEquals(DaySchedule.today() - 1, state.todayDay)
        assertEquals("网络请求失败", state.poolError)
    }

    @Test
    fun `名句首次抓取并抽取`() = runBlocking {
        val repo = newRepo()
        val fetcher: suspend (String) -> String? = { fixture("mingju.html") }
        val updater = PoemContentUpdater(repo, PoemPoolService(fetcher), quoteFetcher = { fetcher(PoemPoolService.QUOTE_URL) })

        assertTrue(updater.ensureQuoteToday())
        val state = repo.state.first()
        assertEquals(2, state.quotePool.size)
        assertNotNull(state.quoteToday)
        assertEquals(DaySchedule.today(), state.quoteDay)
    }
}
