package com.widgetbox.app.poem

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * gushici.net 的最小抓取客户端：移动浏览器 UA + 15 秒超时，失败返回 null（不抛异常）。
 * 站点是纯服务端渲染 HTML，无公开 API；云控/改版导致的异常由调用方降级处理。
 */
object GushiciClient {

    const val BASE = "https://www.gushici.net"

    private const val UA =
        "Mozilla/5.0 (Linux; Android 12; Pixel 6) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/119.0.0.0 Mobile Safari/537.36"

    private const val TIMEOUT_MS = 15_000

    /** @return 页面 HTML；非 200、超时、异常或内容明显不完整时返回 null。 */
    suspend fun fetch(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
            try {
                if (conn.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    // 正常页面都带站点标题或条目容器；太短视为风控/错误页
                    .takeIf { it.length > 2_000 && (it.contains("gushici") || it.contains("古诗词")) }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
