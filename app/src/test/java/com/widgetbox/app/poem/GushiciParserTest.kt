package com.widgetbox.app.poem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GushiciParserTest {

    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResourceAsStream("fixtures/$name")!!
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

    @Test
    fun `主列表页解析出标题作者朝代标签与正文行`() {
        val items = GushiciParser.parseListing(fixture("listing_main.html"), "https://www.gushici.net/shici/")
        assertEquals(2, items.size)

        val first = items[0]
        assertEquals("https://www.gushici.net/shici/08/6620.html", first.url)
        assertEquals("将进酒", first.title)
        assertEquals("唐代", first.dynasty)
        assertEquals("李白", first.author)
        assertEquals(86, first.authorId)
        assertTrue(first.tags.contains("唐诗三百首"))
        assertEquals(4, first.lines.size)
        assertTrue(first.lines.first().startsWith("君不见，黄河之水天上来"))

        // 第二首正文是 <p> 段落混排 <br>
        val second = items[1]
        assertEquals("水调歌头·明月几时有", second.title)
        assertEquals(3, second.lines.size)
        assertEquals("丙辰中秋，欢饮达旦，大醉，作此篇，兼怀子由。", second.lines[0])
    }

    @Test
    fun `作者标签页的条目标签不含朝代作者但仍能解析`() {
        val items = GushiciParser.parseListing(fixture("listing_author.html"), "https://www.gushici.net/t/1/86/")
        assertEquals(2, items.size)
        val first = items[0]
        assertEquals("李白", first.author)
        assertEquals(86, first.authorId)
        assertTrue(first.tags.none { it == "唐代" || it == "李白" })
        assertTrue(first.tags.contains("唐诗三百首"))
    }

    @Test
    fun `类型页的文言段落按行拆分并去掉首尾空白`() {
        val items = GushiciParser.parseListing(fixture("listing_type.html"), "https://www.gushici.net/t/1/1/")
        assertEquals(1, items.size)
        val poem = items[0]
        assertEquals("岳阳楼记", poem.title)
        assertEquals("范仲淹", poem.author)
        assertEquals(138, poem.authorId)
        assertEquals(3, poem.lines.size)
        assertTrue(poem.lines[0].startsWith("庆历四年春"))
        assertTrue(poem.tags.contains("初中文言文"))
    }

    @Test
    fun `名句页解析出名句与出处链接`() {
        val quotes = GushiciParser.parseQuotes(fixture("mingju.html"), "https://www.gushici.net/mingju/")
        assertEquals(2, quotes.size)
        val first = quotes[0]
        assertEquals("主人何为言少钱，径须沽取对君酌。", first.text)
        assertEquals("李白", first.author)
        assertEquals("将进酒", first.work)
        assertEquals("https://www.gushici.net/mingju/08/6620/41603.html", first.quoteUrl)
        assertEquals("https://www.gushici.net/shici/08/6620.html", first.poemUrl)

        val second = quotes[1]
        assertEquals("苏轼", second.author)
        assertEquals("水调歌头·明月几时有", second.work)
    }

    @Test
    fun `空页面与坏页面返回空列表而不抛异常`() {
        assertTrue(GushiciParser.parseListing("", "https://www.gushici.net/").isEmpty())
        assertTrue(GushiciParser.parseListing("<html><body>not found</body></html>", "https://www.gushici.net/").isEmpty())
        assertTrue(GushiciParser.parseQuotes("<html><body></body></html>", "https://www.gushici.net/").isEmpty())
        assertNotNull(GushiciParser.parseListing(fixture("listing_main.html"), "https://www.gushici.net/shici/"))
    }
}
