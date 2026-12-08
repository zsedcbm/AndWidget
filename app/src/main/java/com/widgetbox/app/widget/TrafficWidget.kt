package com.widgetbox.app.widget

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.widgetbox.app.MainActivity
import com.widgetbox.app.data.SettingsRepository
import com.widgetbox.app.data.TrafficRepository
import com.widgetbox.app.data.TrafficResult
import com.widgetbox.app.data.UsagePeriod
import com.widgetbox.app.data.WidgetSettings
import com.widgetbox.app.data.WidgetStyle
import com.widgetbox.app.ui.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * 2×1 流量小部件。
 *
 * 结构（一张圆角卡片）：
 *   左侧：「本月剩余」+ 大号数字（剩余流量，数值与单位分成两个 Text，避免折行）
 *   右侧：「已用 xx」「套餐 xx」
 *   底部：3dp 细进度条
 *
 * 背景由 shape drawable 提供（黑色 / 白色 / 跟随系统解析后的黑或白），透明样式则不画背景，
 * 这样圆角在 Android 8~11 上也能生效（Glance 的 cornerRadius 只在 12+ 有效）。
 */
class TrafficWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val repo = SettingsRepository.get(appContext)

        // 1. 首帧快照：读配置（套餐总量 / 周期起始日 / 背景样式）
        val initialSettings = repo.settings.first()

        // 2. 按计费周期读系统流量（网络与统计都在 IO 线程）
        val period = UsagePeriod.current(initialSettings.cycleStartDay)
        val result = withContext(Dispatchers.IO) {
            TrafficRepository(appContext).queryUsage(period)
        }

        // 3. 判断系统深浅色（同时同步给组合里订阅的 Flow），并记下这次渲染用的值
        val night = SystemTheme.publish(appContext)
        ThemeState.recordRendered(appContext, night)
        // 壁纸明暗跟样式无关，先算一次；只有「透明」样式会用到
        val wallpaperLight = WallpaperTone.isLight(appContext)
        Log.d(TAG, "provideGlance style=${initialSettings.style} night=$night")

        // 4. 渲染
        provideContent {
            // 关键：配置和深浅色要在组合里订阅，不能只在上面读一次快照。
            // Glance 复用已有 session 重绘时不会重新执行 provideGlance，
            // 快照写法会导致「App 里改了背景样式，桌面小部件迟迟不变」。
            val settings by repo.settings.collectAsState(initial = initialSettings)
            val isNight by SystemTheme.night.collectAsState()
            val style = settings.style.resolve(isNight)
            TrafficWidgetContent(
                context = appContext,
                settings = settings,
                style = style,
                result = result,
                wallpaperIsLight = style == WidgetStyle.TRANSPARENT && wallpaperLight,
            )
        }
    }

    private companion object {
        const val TAG = "TrafficWidget"
    }
}

/* --------------------------------------------------------------------- */
/*  小部件界面                                                            */
/* --------------------------------------------------------------------- */

@Composable
private fun TrafficWidgetContent(
    context: Context,
    settings: WidgetSettings,
    style: WidgetStyle,
    result: TrafficResult,
    wallpaperIsLight: Boolean,
) {
    val palette = Palette.of(style, wallpaperIsLight)
    val texts = buildTexts(settings, result)
    val progress = if (result is TrafficResult.Available) {
        UsageFormat.progress(result.usedBytes, settings.planBytes)
    } else {
        0f
    }

    // 整块区域可点击 → 打开 App 的流量查看页（带上路由，App 已在前台时会直接跳过去）
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(
                actionStartActivity(
                    Intent(context, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_ROUTE, Routes.TRAFFIC)
                )
            )
    ) {
        // 圆角背景：黑/白是实底；透明样式按壁纸明暗蒙一层极淡薄雾（仍透壁纸）
        val bgRes = backgroundFor(style, wallpaperIsLight)
        if (bgRes != null) {
            Image(
                provider = ImageProvider(bgRes),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxSize(),
            )
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                // 2×1 卡片实测宽度约 134dp，内边距必须收窄，否则内容会被挤到折行
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 左：剩余流量。数值与单位分开，保证数值不折行
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = texts.label,
                        style = TextStyle(
                            color = palette.label,
                            fontSize = 10.sp,
                        )
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = texts.headlineValue,
                            style = TextStyle(
                                color = palette.headline,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        )
                        if (texts.headlineUnit.isNotEmpty()) {
                            Text(
                                text = " " + texts.headlineUnit,
                                style = TextStyle(
                                    color = palette.secondary,
                                    fontSize = 9.sp,
                                )
                            )
                        }
                    }
                }
                // 右：已用 / 套餐（单位跟着数值一起给，字号压到 9sp 才塞得下）
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = texts.detailTop,
                        style = TextStyle(
                            color = palette.secondary,
                            fontSize = 9.sp,
                        )
                    )
                    Text(
                        text = texts.detailBottom,
                        style = TextStyle(
                            color = palette.label,
                            fontSize = 9.sp,
                        )
                    )
                }
            }

            // 细进度条：直接用 Glance 自带的 LinearProgressIndicator（支持 0~1 比例）
            LinearProgressIndicator(
                progress = progress,
                modifier = GlanceModifier.fillMaxWidth().height(3.dp),
                color = palette.accent,
                backgroundColor = palette.track,
            )
        }
    }
}

/* --------------------------------------------------------------------- */
/*  文案组装：有数据 / 没权限 / 统计失败 三种状态                          */
/* --------------------------------------------------------------------- */

private data class WidgetTexts(
    /** 大数字本身，例如 "15.1" */
    val headlineValue: String,
    /** 大数字后面的单位，例如 "GB"；无数据时为空串 */
    val headlineUnit: String,
    val label: String,
    val detailTop: String,
    val detailBottom: String,
)

private fun buildTexts(settings: WidgetSettings, result: TrafficResult): WidgetTexts =
    when (result) {
        is TrafficResult.Available -> {
            val remaining = (settings.planBytes - result.usedBytes).coerceAtLeast(0L)
            val remainingText = UsageFormat.split(remaining)
            // 单位统一按“套餐”的维度取，避免剩余不足 1GB 时左边 MB、右边 GB 混着看
            val unit = UsageFormat.split(settings.planBytes).second
            val scale = if (unit == "GB") 1024.0 * 1024 * 1024 else 1024.0 * 1024
            WidgetTexts(
                headlineValue = remainingText.first,
                headlineUnit = remainingText.second,
                label = "本月剩余",
                detailTop = "已用 " + num(result.usedBytes, scale) + " " + unit,
                detailBottom = "套餐 " + num(settings.planBytes, scale) + " " + unit,
            )
        }

        TrafficResult.PermissionMissing -> WidgetTexts(
            headlineValue = "—",
            headlineUnit = "",
            label = "未授权",
            detailTop = "点击开启",
            detailBottom = "使用情况访问",
        )

        is TrafficResult.Unavailable -> WidgetTexts(
            headlineValue = "—",
            headlineUnit = "",
            label = "不可用",
            detailTop = "统计失败",
            detailBottom = "点击查看原因",
        )
    }

/** 按给定单位换算成一个数值（一位小数） */
private fun num(bytes: Long, unitBytes: Double): String =
    String.format(java.util.Locale.CHINA, "%.1f", bytes / unitBytes)
