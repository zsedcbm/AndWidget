package com.widgetbox.app.data

import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.telephony.TelephonyManager
import android.util.Log

/** 流量统计的三种结果：拿到数据、没权限、统计不出来。 */
sealed interface TrafficResult {
    data class Available(val usedBytes: Long) : TrafficResult
    data object PermissionMissing : TrafficResult
    data class Unavailable(val reason: String) : TrafficResult
}

/**
 * 从系统读“本机移动数据”的用量。
 *
 * 原理：NetworkStatsManager 按时间段汇总移动网络收发字节，
 * 属于“使用情况访问”权限的保护范围（PACKAGE_USAGE_STATS）。
 *
 * 注意：不同厂商 ROM 对 subscriberId 的要求不一致，这里做三级兜底：
 *  1) subscriberId 传 null（Android 官方文档允许，表示匹配全部订阅）
 *  2) 传 TelephonyManager 的 subscriberId（部分老系统需要）
 *  3) 都失败 → 返回 Unavailable，界面引导用户检查权限
 */
class TrafficRepository(private val context: Context) {

    /** 是否已获得“使用情况访问”权限 */
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** 查询一个计费周期内的移动数据用量（上行 + 下行） */
    fun queryUsage(period: UsagePeriod): TrafficResult {
        if (!hasUsageAccess()) return TrafficResult.PermissionMissing

        val manager = context.getSystemService(NetworkStatsManager::class.java)
            ?: return TrafficResult.Unavailable("系统不支持流量统计接口")

        // 兜底 1：subscriberId = null
        runCatching {
            val bucket = manager.querySummaryForDevice(
                ConnectivityManager.TYPE_MOBILE,
                null,
                period.startMillis,
                period.endMillis,
            )
            return TrafficResult.Available((bucket.rxBytes + bucket.txBytes).coerceAtLeast(0L))
        }.onFailure { Log.w(TAG, "query with null subscriberId failed: ${it.message}") }

        // 兜底 2：带上 subscriberId（部分机型必须）。无特权时抛出的异常由 runCatching 处理。
        @android.annotation.SuppressLint("MissingPermission", "HardwareIds")
        val subscriberId = runCatching {
            @Suppress("DEPRECATION")
            (context.getSystemService(TelephonyManager::class.java))?.subscriberId
        }.getOrNull()

        if (!subscriberId.isNullOrBlank()) {
            runCatching {
                val bucket = manager.querySummaryForDevice(
                    ConnectivityManager.TYPE_MOBILE,
                    subscriberId,
                    period.startMillis,
                    period.endMillis,
                )
                return TrafficResult.Available((bucket.rxBytes + bucket.txBytes).coerceAtLeast(0L))
            }.onFailure { Log.w(TAG, "query with subscriberId failed: ${it.message}") }
        }

        return TrafficResult.Unavailable("该机型不允许读取移动数据用量")
    }

    /** 跳到系统“使用情况访问”列表页，用户需在其中找到本 App 并打开开关 */
    fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                // 少数 ROM 没有这个页面，退回应用详情页
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(android.net.Uri.parse("package:${context.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
    }

    private companion object {
        const val TAG = "TrafficRepository"
    }
}
