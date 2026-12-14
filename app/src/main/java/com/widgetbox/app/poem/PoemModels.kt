package com.widgetbox.app.poem

import org.json.JSONArray
import org.json.JSONObject

/**
 * 列表页解析产物：一首诗词。
 *
 * 站点三种列表页（/shici/、作者标签页、类型标签页）共用 .gushici 块结构，
 * 条目本身携带作者/朝代/标签，筛选交集可以完全在本地完成。
 */
data class ListingItem(
    val url: String,
    val title: String,
    val author: String,
    val authorId: Int?,
    val dynasty: String,
    val tags: List<String>,
    val lines: List<String>,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("url", url)
        .put("title", title)
        .put("author", author)
        .put("authorId", authorId ?: -1)
        .put("dynasty", dynasty)
        .put("tags", JSONArray(tags))
        .put("lines", JSONArray(lines))

    companion object {
        fun fromJson(o: JSONObject): ListingItem = ListingItem(
            url = o.optString("url"),
            title = o.optString("title"),
            author = o.optString("author"),
            authorId = o.optInt("authorId", -1).takeIf { it > 0 },
            dynasty = o.optString("dynasty"),
            tags = o.optJSONArray("tags").toStringList(),
            lines = o.optJSONArray("lines").toStringList(),
        )

        fun listToJson(items: List<ListingItem>): String =
            JSONArray().apply { items.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(json: String?): List<ListingItem> = runCatching {
            val arr = JSONArray(json ?: "[]")
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(::fromJson) }
        }.getOrDefault(emptyList())
    }
}

/** 名句列表解析产物：一条名句。 */
data class QuoteItem(
    val text: String,
    val author: String,
    val work: String,
    val quoteUrl: String,
    val poemUrl: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("text", text)
        .put("author", author)
        .put("work", work)
        .put("quoteUrl", quoteUrl)
        .put("poemUrl", poemUrl)

    companion object {
        fun fromJson(o: JSONObject): QuoteItem = QuoteItem(
            text = o.optString("text"),
            author = o.optString("author"),
            work = o.optString("work"),
            quoteUrl = o.optString("quoteUrl"),
            poemUrl = o.optString("poemUrl"),
        )

        fun listToJson(items: List<QuoteItem>): String =
            JSONArray().apply { items.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(json: String?): List<QuoteItem> = runCatching {
            val arr = JSONArray(json ?: "[]")
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(::fromJson) }
        }.getOrDefault(emptyList())
    }
}

/** 作者筛选项（内置热门诗人名单的一条）。 */
data class AuthorTag(val id: Int, val name: String)

/** 类型筛选项（内置类型名单的一条，group 仅用于设置页分组展示）。 */
data class TypeTag(val id: Int, val name: String, val group: String)

/**
 * 当前筛选：三个维度都可多选，某维度为空 = 不限制。
 * 同维度取「或」、跨维度取「且」（见 PoolFilter）。
 */
data class FilterSelection(
    val authors: Set<Int> = emptySet(),
    val dynasties: Set<String> = emptySet(),
    val types: Set<Int> = emptySet(),
) {
    val isEmpty: Boolean get() = authors.isEmpty() && dynasties.isEmpty() && types.isEmpty()

    val authorNames: Set<String>
        get() = authors.mapNotNull { id -> PoemCatalog.authorName(id) }.toSet()

    val typeNames: Set<String>
        get() = types.mapNotNull { id -> PoemCatalog.typeName(id) }.toSet()

    /** 用于识别"筛选是否变过"的稳定签名（也用于池缓存键）。 */
    fun signature(): String = listOf(
        authors.sorted().joinToString(","),
        dynasties.sorted().joinToString(","),
        types.sorted().joinToString(","),
    ).joinToString("|")

    fun toJson(): JSONObject = JSONObject()
        .put("authors", JSONArray(authors.toList()))
        .put("dynasties", JSONArray(dynasties.toList()))
        .put("types", JSONArray(types.toList()))

    companion object {
        fun fromJson(json: String?): FilterSelection = runCatching {
            val o = JSONObject(json ?: "{}")
            FilterSelection(
                authors = o.optJSONArray("authors").toStringList().mapNotNull { it.toIntOrNull() }.toSet(),
                dynasties = o.optJSONArray("dynasties").toStringList().toSet(),
                types = o.optJSONArray("types").toStringList().mapNotNull { it.toIntOrNull() }.toSet(),
            )
        }.getOrDefault(FilterSelection())
    }
}

internal fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { i -> optString(i).takeIf { it.isNotEmpty() } }
}

/** 解析以 JSON 数组字符串持久化的字符串列表（最近展示记录等）。 */
internal fun String?.toStringList(): List<String> = runCatching {
    JSONArray(this ?: "[]").toStringList()
}.getOrDefault(emptyList())
