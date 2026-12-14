package com.widgetbox.app.poem

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/** 诗词相关的全部持久化状态，App 与部件共享。 */
data class PoemState(
    val style: PoemStyle = PoemStyle.BLACK,
    val textScale: Float = 1f,
    val textColor: PoemTextColor = PoemTextColor.AUTO,
    val textColorCustom: Long = 0xFFFFFFFF,
    val selection: FilterSelection = FilterSelection(),
    val today: ListingItem? = null,
    val todayDay: Long = -1,
    val pool: List<ListingItem> = emptyList(),
    val poolDay: Long = -1,
    val poolSignature: String = "",
    val poolFetchedAt: Long = 0,
    val poolError: String? = null,
    val pending: Boolean = false,
    val recent: List<String> = emptyList(),
    val quoteToday: QuoteItem? = null,
    val quoteDay: Long = -1,
    val quotePool: List<QuoteItem> = emptyList(),
    val quotePoolDay: Long = -1,
    val quoteRecent: List<String> = emptyList(),
    val favorites: Map<String, FavoritePoem> = emptyMap(),
) {
    val favoritesSorted: List<FavoritePoem> get() = favorites.values.sortedByDescending { it.savedAt }
}

/** 收藏快照：整首诗 + 收藏时间，离线可读。 */
data class FavoritePoem(val poem: ListingItem, val savedAt: Long) {
    fun toJson(): JSONObject = JSONObject()
        .put("poem", poem.toJson())
        .put("savedAt", savedAt)

    companion object {
        fun fromJson(o: JSONObject): FavoritePoem? = runCatching {
            FavoritePoem(ListingItem.fromJson(o.getJSONObject("poem")), o.optLong("savedAt"))
        }.getOrNull()
    }
}

private val Context.poemDataStore: DataStore<Preferences> by preferencesDataStore(name = "poem_settings")

/**
 * 诗词设置与内容的唯一数据入口（DataStore `poem_settings`）。
 *
 * 与流量部件用的 `widget_settings` 分开存储：诗词专属背景、筛选、今日内容、收藏
 * 都属于诗词功能自己的命名空间，避免和既有配置互相污染。
 * 构造器允许注入 DataStore，便于单元测试隔离。
 */
class PoemRepository internal constructor(
    private val dataStore: DataStore<Preferences>,
) {

    private object Keys {
        val STYLE = stringPreferencesKey("poem_style")
        val TEXT_SCALE = floatPreferencesKey("poem_text_scale")
        val TEXT_COLOR = stringPreferencesKey("poem_text_color")
        val TEXT_COLOR_CUSTOM = longPreferencesKey("poem_text_color_custom")
        val FILTER = stringPreferencesKey("poem_filter")
        val TODAY = stringPreferencesKey("poem_today")
        val TODAY_DAY = longPreferencesKey("poem_today_day")
        val POOL = stringPreferencesKey("poem_pool")
        val POOL_DAY = longPreferencesKey("poem_pool_day")
        val POOL_SIG = stringPreferencesKey("poem_pool_sig")
        val POOL_FETCHED_AT = longPreferencesKey("poem_pool_fetched_at")
        val POOL_ERROR = stringPreferencesKey("poem_pool_error")
        val PENDING = booleanPreferencesKey("poem_pending")
        val RECENT = stringPreferencesKey("poem_recent")
        val QUOTE_TODAY = stringPreferencesKey("quote_today")
        val QUOTE_DAY = longPreferencesKey("quote_today_day")
        val QUOTE_POOL = stringPreferencesKey("quote_pool")
        val QUOTE_POOL_DAY = longPreferencesKey("quote_pool_day")
        val QUOTE_RECENT = stringPreferencesKey("quote_recent")
        val FAVORITES = stringPreferencesKey("favorites")
    }

    val state: Flow<PoemState> = dataStore.data.map { prefs ->
        PoemState(
            style = PoemStyle.fromKey(prefs[Keys.STYLE]),
            textScale = (prefs[Keys.TEXT_SCALE] ?: 1f).coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE),
            textColor = PoemTextColor.fromKey(prefs[Keys.TEXT_COLOR]),
            textColorCustom = (prefs[Keys.TEXT_COLOR_CUSTOM] ?: DEFAULT_CUSTOM_ARGB) and 0xFFFFFFFFL,
            selection = FilterSelection.fromJson(prefs[Keys.FILTER]),
            today = prefs[Keys.TODAY]?.takeIf { it.isNotEmpty() }
                ?.let { runCatching { ListingItem.fromJson(JSONObject(it)) }.getOrNull() },
            todayDay = prefs[Keys.TODAY_DAY] ?: -1,
            pool = ListingItem.listFromJson(prefs[Keys.POOL]),
            poolDay = prefs[Keys.POOL_DAY] ?: -1,
            poolSignature = prefs[Keys.POOL_SIG] ?: "",
            poolFetchedAt = prefs[Keys.POOL_FETCHED_AT] ?: 0,
            poolError = prefs[Keys.POOL_ERROR]?.takeIf { it.isNotEmpty() },
            pending = prefs[Keys.PENDING] ?: false,
            recent = prefs[Keys.RECENT]?.toStringList().orEmpty(),
            quoteToday = prefs[Keys.QUOTE_TODAY]?.takeIf { it.isNotEmpty() }
                ?.let { runCatching { QuoteItem.fromJson(JSONObject(it)) }.getOrNull() },
            quoteDay = prefs[Keys.QUOTE_DAY] ?: -1,
            quotePool = QuoteItem.listFromJson(prefs[Keys.QUOTE_POOL]),
            quotePoolDay = prefs[Keys.QUOTE_POOL_DAY] ?: -1,
            quoteRecent = prefs[Keys.QUOTE_RECENT]?.toStringList().orEmpty(),
            favorites = parseFavorites(prefs[Keys.FAVORITES]),
        )
    }

    suspend fun saveStyle(style: PoemStyle) {
        dataStore.edit { it[Keys.STYLE] = style.key }
    }

    suspend fun saveTextScale(scale: Float) {
        dataStore.edit { it[Keys.TEXT_SCALE] = scale.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE) }
    }

    suspend fun saveTextColor(color: PoemTextColor) {
        dataStore.edit { it[Keys.TEXT_COLOR] = color.key }
    }

    suspend fun saveTextColorCustom(argb: Long) {
        dataStore.edit { it[Keys.TEXT_COLOR_CUSTOM] = argb and 0xFFFFFFFFL }
    }

    suspend fun saveSelection(selection: FilterSelection) {
        dataStore.edit { it[Keys.FILTER] = selection.toJson().toString() }
    }

    /** 筛选变更：清空旧池、挂起标记，等待新筛选的抓取完成后再换诗。 */
    suspend fun resetForNewSelection() {
        dataStore.edit {
            it[Keys.POOL] = "[]"
            it[Keys.POOL_DAY] = -1L
            it[Keys.POOL_SIG] = ""
            it[Keys.POOL_ERROR] = ""
            it[Keys.PENDING] = true
        }
    }

    suspend fun savePool(
        pool: List<ListingItem>,
        day: Long,
        signature: String,
        fetchedAt: Long,
        error: String?,
    ) {
        dataStore.edit {
            it[Keys.POOL] = ListingItem.listToJson(pool)
            it[Keys.POOL_DAY] = day
            it[Keys.POOL_SIG] = signature
            it[Keys.POOL_FETCHED_AT] = fetchedAt
            it[Keys.POOL_ERROR] = error.orEmpty()
        }
    }

    /** 抓取失败：只记录错误，保留旧池与旧内容，等下次触发重试。 */
    suspend fun savePoolError(error: String) {
        dataStore.edit { it[Keys.POOL_ERROR] = error }
    }

    suspend fun setPending(pending: Boolean) {
        dataStore.edit { it[Keys.PENDING] = pending }
    }

    suspend fun saveToday(poem: ListingItem, day: Long, recent: List<String>) {
        dataStore.edit {
            it[Keys.TODAY] = poem.toJson().toString()
            it[Keys.TODAY_DAY] = day
            it[Keys.RECENT] = JSONArray(recent).toString()
        }
    }

    /** 今天的筛选池为空：清掉今日诗词，记录"今天已确定无内容"。 */
    suspend fun saveTodayEmpty(day: Long) {
        dataStore.edit {
            it[Keys.TODAY] = ""
            it[Keys.TODAY_DAY] = day
        }
    }

    suspend fun saveQuotePool(pool: List<QuoteItem>, day: Long) {
        dataStore.edit {
            it[Keys.QUOTE_POOL] = QuoteItem.listToJson(pool)
            it[Keys.QUOTE_POOL_DAY] = day
        }
    }

    suspend fun saveQuoteToday(quote: QuoteItem, day: Long, recent: List<String>) {
        dataStore.edit {
            it[Keys.QUOTE_TODAY] = quote.toJson().toString()
            it[Keys.QUOTE_DAY] = day
            it[Keys.QUOTE_RECENT] = JSONArray(recent).toString()
        }
    }

    suspend fun saveQuoteEmpty(day: Long) {
        dataStore.edit {
            it[Keys.QUOTE_TODAY] = ""
            it[Keys.QUOTE_DAY] = day
        }
    }

    /** 收藏 / 取消收藏，返回操作后是否处于已收藏状态。 */
    suspend fun toggleFavorite(poem: ListingItem, now: Long = System.currentTimeMillis()): Boolean {
        var favorited = false
        dataStore.edit { prefs ->
            val current = parseFavorites(prefs[Keys.FAVORITES]).toMutableMap()
            if (current.containsKey(poem.url)) {
                current.remove(poem.url)
                favorited = false
            } else {
                current[poem.url] = FavoritePoem(poem, now)
                favorited = true
            }
            prefs[Keys.FAVORITES] = favoritesToJson(current)
        }
        return favorited
    }

    suspend fun removeFavorite(url: String) {
        dataStore.edit { prefs ->
            val current = parseFavorites(prefs[Keys.FAVORITES]).toMutableMap()
            current.remove(url)
            prefs[Keys.FAVORITES] = favoritesToJson(current)
        }
    }

    companion object {
        const val MIN_TEXT_SCALE = 0.8f
        const val MAX_TEXT_SCALE = 3.0f

        /** 字号可选档位（滑杆吸附）：80%~150% 每 10% 一档，之后 200/250/300%。 */
        val TEXT_SCALES = listOf(0.8f, 0.9f, 1.0f, 1.1f, 1.2f, 1.3f, 1.4f, 1.5f, 2.0f, 2.5f, 3.0f)

        /** 自定义颜色默认值：纯白。 */
        const val DEFAULT_CUSTOM_ARGB = 0xFFFFFFFFL

        @Volatile
        private var instance: PoemRepository? = null

        fun get(context: Context): PoemRepository =
            instance ?: synchronized(this) {
                instance ?: PoemRepository(context.applicationContext.poemDataStore).also { instance = it }
            }

        private fun parseFavorites(json: String?): Map<String, FavoritePoem> = runCatching {
            val o = JSONObject(json ?: "{}")
            buildMap {
                o.keys().forEach { key ->
                    o.optJSONObject(key)?.let { FavoritePoem.fromJson(it) }?.let { put(key, it) }
                }
            }
        }.getOrDefault(emptyMap())

        private fun favoritesToJson(favorites: Map<String, FavoritePoem>): String =
            JSONObject().apply {
                favorites.forEach { (url, fav) -> put(url, fav.toJson()) }
            }.toString()
    }
}
