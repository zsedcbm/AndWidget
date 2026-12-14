package com.widgetbox.app.poem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RollingSelectorTest {

    private fun item(url: String) = ListingItem(url, "题", "作者", null, "唐代", emptyList(), listOf("句"))

    private val pool = listOf(item("a"), item("b"), item("c"))

    @Test
    fun `空池返回 null`() {
        assertNull(RollingSelector.pick(emptyList(), emptyList()))
    }

    @Test
    fun `避开最近展示过的条目`() {
        val picked = RollingSelector.pick(pool, listOf("a", "b"))
        assertEquals("c", picked?.url)
    }

    @Test
    fun `池耗尽时允许回退`() {
        val picked = RollingSelector.pick(pool, listOf("a", "b", "c"))
        assertTrue(picked != null && picked.url in listOf("a", "b", "c"))
    }

    @Test
    fun `固定种子下抽取结果可复现`() {
        val first = RollingSelector.pick(pool, emptyList(), Random(42))
        val second = RollingSelector.pick(pool, emptyList(), Random(42))
        assertEquals(first?.url, second?.url)
    }

    @Test
    fun `最近记录去重并截断到 20 条`() {
        val recent = (1..25).map { "u$it" }
        val result = RollingSelector.pushRecent("u5", recent)
        assertEquals(20, result.size)
        assertEquals("u5", result.first())
        assertEquals(1, result.count { it == "u5" })
    }
}
