package com.widgetbox.app.poem

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * 站点 HTML 解析（纯函数，可用 fixture 离线测试）。
 *
 * 三种诗词列表页共用 `.gushici` 条目块：
 *   div.gushici
 *     div.gushici-box
 *       p.tit > a > b        标题 + 详情页相对链接
 *       p.source > a, a      朝代、作者（作者链接含标签 ID）
 *       div.gushici-box-text 正文（<br> 或 <p> 分段）
 *     div.tag > a              条目标签（作者标签页里不含朝代/作者标签）
 * 名句列表页：div.ju-box > a.juzi（名句）+ a.jucc（作者《出处》）。
 */
object GushiciParser {

    fun parseListing(html: String, baseUrl: String): List<ListingItem> {
        val doc = Jsoup.parse(html, baseUrl)
        return doc.select("div.gushici").mapNotNull(::parseBlock)
    }

    private fun parseBlock(block: Element): ListingItem? {
        val titleA = block.selectFirst("div.gushici-box > p.tit a") ?: return null
        val url = titleA.absUrl("href").ifEmpty { absolute(titleA.attr("href")) }
        val title = titleA.text().trim()
        if (url.isEmpty() || title.isEmpty()) return null

        val sourceLinks = block.select("div.gushici-box > p.source a")
        val dynasty = sourceLinks.getOrNull(0)?.text()?.trim().orEmpty()
        val authorLink = sourceLinks.getOrNull(1)
        val author = authorLink?.text()?.trim().orEmpty()
        val authorId = authorLink?.attr("href")
            ?.let { Regex("/t/1/(\\d+)/?").find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }

        val textEl = block.selectFirst("div.gushici-box-text") ?: return null
        val lines = extractLines(textEl)
        if (lines.isEmpty()) return null

        val tags = block.select("div.tag a").map { it.text().trim() }.filter { it.isNotEmpty() }
        return ListingItem(url, title, author, authorId, dynasty, tags, lines)
    }

    /**
     * 正文可能是「裸文本 + &lt;br&gt;」也可能是「&lt;p&gt; 段落」混排：
     * 按节点顺序把 br 视为换行、p 视为包住一段的换行，再统一拆行清洗。
     */
    private fun extractLines(el: Element): List<String> {
        val sb = StringBuilder()
        fun walk(node: Node) {
            when (node) {
                is TextNode -> sb.append(node.text())
                is Element -> when (node.tagName()) {
                    "br" -> sb.append('\n')
                    "p" -> {
                        sb.append('\n')
                        node.childNodes().forEach(::walk)
                        sb.append('\n')
                    }
                    else -> node.childNodes().forEach(::walk)
                }
                else -> Unit
            }
        }
        el.childNodes().forEach(::walk)
        return sb.toString().split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun parseQuotes(html: String, baseUrl: String): List<QuoteItem> {
        val doc = Jsoup.parse(html, baseUrl)
        return doc.select("div.ju-box").mapNotNull { box ->
            val textA = box.selectFirst("a.juzi") ?: return@mapNotNull null
            val sourceA = box.selectFirst("a.jucc")
            val text = textA.text().trim()
            val quoteUrl = textA.absUrl("href").ifEmpty { absolute(textA.attr("href")) }
            val source = sourceA?.text()?.trim().orEmpty()
            val author = source.substringBefore("《").trim()
            val work = source.substringAfter("《", "").substringBefore("》").trim()
            val poemUrl = sourceA?.let { it.absUrl("href").ifEmpty { absolute(it.attr("href")) } }.orEmpty()
            if (text.isEmpty() || quoteUrl.isEmpty()) null
            else QuoteItem(text, author, work, quoteUrl, poemUrl)
        }
    }

    private fun absolute(path: String): String =
        if (path.isEmpty() || path.startsWith("http")) path else GushiciClient.BASE + path
}
