package com.widgetbox.app.ui.components

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

/**
 * 「添加到桌面」的唯一实现：流量查看页、屏幕常亮页与不锁屏页共用（见 [rememberPinWidgetRequest]）。
 *
 * 改动前两个页面各自调用 `AppWidgetManager.requestPinAppWidget`，并直接把它返回的 Boolean
 * 当成“系统已经弹出确认框”的证据，于是出现「提示已弹出，实际没弹框、桌面也没部件」。根因：
 *
 * 1. [AppWidgetManager.requestPinAppWidget] 的返回值只表示“请求已递交”，**不代表用户已经看到弹框**；
 *    真实的确认 / 取消只会通过 callback [PendingIntent] 异步回来。
 * 2. `isRequestPinAppWidgetSupported` 在国内 ROM（MIUI / ColorOS / EMUI / 三星等）上普遍是假阳性：
 *    返回 true，但桌面 Launcher 既不弹框、也不回执。
 * 3. 弹框由桌面进程展示，App 只是同步发一次 Binder 请求；在同一个 OnClick 里紧接着
 *    `showSnackbar("已弹出确认框")`，用户往往先看到提示、再（或者再也）看不到弹框。
 *
 * 因此这里把“已弹出”这句话整个删掉：**先发请求 → 看部件数量是否真的增加（真值）→ 再提示**；
 * 数量没变就明确告知“桌面没有完成添加”，并给出长按桌面手动添加的兜底路径。
 */
object PinWidgetHelper {

    /** 回执广播 action：Launcher 在用户确认 / 取消后发回 App 自己的 receiver（仅作辅助信号） */
    const val ACTION_PIN_RESULT = "com.widgetbox.app.action.PIN_RESULT"

    /** 回执里的请求 id（区分是哪个页面、哪一次点击） */
    const val KEY_REQUEST_ID = "com.widgetbox.app.extra.PIN_REQUEST_ID"

    /** 用户是否确认添加（false = 取消，或被桌面拒绝） */
    const val KEY_PIN_RESULT = "com.widgetbox.app.extra.PIN_RESULT"

    /** 等回执的最长时间：超过就认定桌面根本没弹框 */
    private const val RESULT_TIMEOUT_MS = 5_000L

    /** 回执提前到达（部分 ROM 先回执后落库）时，再给部件数量一次变化的机会 */
    private const val SETTLE_AFTER_RESULT_MS = 1_500L

    private val requestSeq = AtomicInteger(0)

    /** 回执分发中心：App 的 receiver 收到广播后写进这里，等待中的页面从这里取结果 */
    private val pending = Channel<Pair<String, Boolean>>(Channel.UNLIMITED)

    /** 每次请求一个唯一 id；requestCode 也因此互不覆盖 */
    fun nextRequestId(): String = "pin-${System.currentTimeMillis()}-${requestSeq.incrementAndGet()}"

    /** 当前已添加到桌面的该小部件数量（成功与否的判定基线） */
    fun count(context: Context, receiver: Class<*>): Int = runCatching {
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, receiver))
            .size
    }.getOrDefault(0)

    /**
     * 发一次 pin 请求（须在主线程、来自前台 Activity 调用）。
     *
     * @return true = 请求已交给系统桌面（是否真的加上要看 [count] 是否变化）；
     *         false = 系统 / 桌面明确不支持 pin，调用方应立即给出手动添加引导。
     */
    fun request(context: Context, receiver: Class<*>, requestId: String): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false

        val provider = ComponentName(context, receiver)
        val callback = resultIntent(context, receiver, requestId)
            ?: return runCatching { manager.requestPinAppWidget(provider, null, null) }
                .getOrDefault(false)

        return runCatching { manager.requestPinAppWidget(provider, null, callback) }
            .getOrElse {
                // 个别 ROM 对带 callback 的调用直接抛异常 → 退回不带回调的调用
                runCatching { manager.requestPinAppWidget(provider, null, null) }.getOrDefault(false)
            }
    }

    /**
     * 等待“这次到底加没加上”的结论（供 [rememberPinWidgetRequest] 调用）。
     *
     * 判定顺序（真值优先）：
     * 1. 先看 [count] 是否 > 请求前的数量：桌面已落库 ⇒ 立即算成功，不等回执；
     * 2. 回执说“已确认” ⇒ 视为成功（部分 Launcher 落库稍慢，再等一小段）；
     * 3. 回执说“取消” ⇒ 失败；
     * 4. 超时内既没回执、数量也没变 ⇒ 认定桌面没完成添加。
     */
    suspend fun awaitOutcome(
        context: Context,
        receiver: Class<*>,
        requestId: String,
        beforeCount: Int,
    ): Boolean {
        val deadline = System.currentTimeMillis() + RESULT_TIMEOUT_MS
        while (true) {
            if (count(context, receiver) > beforeCount) return true
            val remain = deadline - System.currentTimeMillis()
            if (remain <= 0) return false
            val reply = withTimeoutOrNull(remain) { awaitReply(requestId) }
                ?: return count(context, receiver) > beforeCount
            if (!reply) return false
            // 回执说成功，但部件可能还没落库：再给一次机会
            val settle = System.currentTimeMillis() + SETTLE_AFTER_RESULT_MS
            while (System.currentTimeMillis() < settle) {
                if (count(context, receiver) > beforeCount) return true
                delay(100)
            }
            // 收到“已确认”而数量始终不变：仍按数量真值判失败
            return count(context, receiver) > beforeCount
        }
    }

    /** 拿一条匹配本次请求的回执；Channel 会被两个页面共享，跳过历史消息 */
    private suspend fun awaitReply(requestId: String): Boolean {
        while (true) {
            val (id, accepted) = pending.receive()
            if (id == requestId) return accepted
        }
    }

    /** 由回执 receiver 调用；请求已被超时放弃时这里没人取，不会阻塞 */
    fun deliverResult(requestId: String, accepted: Boolean) {
        pending.trySend(requestId to accepted)
    }

    /**
     * 构造回执用的广播 PendingIntent。
     * - 显式 ComponentName 指向 App 自己的 receiver ⇒ 桌面无需知道 App 内部路由；
     * - requestCode 用 requestId 的哈希，两次请求互不覆盖；
     * - API 31+ 必须 FLAG_MUTABLE，否则 Launcher 无权把 KEY_PIN_RESULT 写进 extra。
     */
    private fun resultIntent(context: Context, receiver: Class<*>, requestId: String): PendingIntent? {
        val intent = Intent(context, receiver).apply { action = ACTION_PIN_RESULT }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return runCatching {
            PendingIntent.getBroadcast(context, requestId.hashCode(), intent, flags)
        }.getOrNull()
    }
}

/*
 * 三档文案（按“部件数量是否真的变了”判定，任何一句都不断言“已弹出确认框”）：
 *  - 真加上           → PIN_ADDED
 *  - 数量未变 + 超时  → PIN_NOT_ADDED
 *  - 数量未变 + 已有  → PIN_ALREADY_ON_DESKTOP
 * 另有“桌面明确不支持 pin”时直接走手动引导 PIN_NOT_SUPPORTED。
 */
const val PIN_ADDED = "已添加到桌面"
const val PIN_NOT_ADDED = "桌面没有完成添加，请长按桌面空白处手动添加"
const val PIN_NOT_SUPPORTED = "当前桌面不支持一键添加，请长按桌面空白处手动添加"
const val PIN_ALREADY_ON_DESKTOP = "该部件已在桌面上，请翻页查找"

/**
 * 页面里的统一入口：
 *
 * ```kotlin
 * val requestPin = rememberPinWidgetRequest(snackbarHostState)
 * OutlinedButton(onClick = { requestPin(TrafficWidgetReceiver::class.java) }) { ... }
 * ```
 *
 * 流程：记录请求前数量 → 发请求 → 等数量变化 / 回执 → 按数量真值给出三档提示。
 * “不支持 / 没加上 / 已在桌面”这类引导文案通过 [onManualHint] 交给页面（默认走同一套 snackbar）。
 */
@Composable
fun rememberPinWidgetRequest(
    snackbarHostState: SnackbarHostState,
    onManualHint: ((String) -> Unit)? = null,
): (Class<*>) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 引导文案（不支持 / 没加上 / 已在桌面）默认复用同一个 snackbar；页面可传自己的实现
    val latestSnackbar by rememberUpdatedState(snackbarHostState)
    val currentManualHint by rememberUpdatedState(onManualHint)

    return remember(context, scope) {
        { receiver: Class<*> ->
            fun hint(message: String) {
                val custom = currentManualHint
                if (custom != null) {
                    custom(message)
                } else {
                    scope.launch { latestSnackbar.showSnackbar(message) }
                }
            }

            // 真值基线：请求发出前桌面上已有几个该部件
            val beforeCount = PinWidgetHelper.count(context, receiver)
            val requestId = PinWidgetHelper.nextRequestId()
            if (!PinWidgetHelper.request(context, receiver, requestId)) {
                hint(PIN_NOT_SUPPORTED)
            } else {
                scope.launch {
                    val added = PinWidgetHelper.awaitOutcome(context, receiver, requestId, beforeCount)
                    when {
                        added -> latestSnackbar.showSnackbar(PIN_ADDED)
                        // 数量没变：本来就有 → 让它去翻页；否则就是桌面没完成添加
                        beforeCount > 0 -> hint(PIN_ALREADY_ON_DESKTOP)
                        else -> hint(PIN_NOT_ADDED)
                    }
                }
            }
        }
    }
}

/**
 * 回执入口：用 [com.widgetbox.app.widget.TrafficWidgetReceiver] / KeepScreenWidgetReceiver
 * 直接处理 `com.widgetbox.app.action.PIN_RESULT`（见两个 Receiver 的 onReceive）。
 */
internal fun receiverRequestId(intent: Intent): String? =
    intent.getStringExtra(PinWidgetHelper.KEY_REQUEST_ID)
