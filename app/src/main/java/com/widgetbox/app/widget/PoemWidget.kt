package com.widgetbox.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.widgetbox.app.MainActivity
import com.widgetbox.app.R
import com.widgetbox.app.poem.DaySchedule
import com.widgetbox.app.poem.PoemContentUpdater
import com.widgetbox.app.poem.PoemRepository
import com.widgetbox.app.poem.PoemState
import com.widgetbox.app.poem.PoemStyle
import com.widgetbox.app.ui.Routes
import kotlinx.coroutines.flow.first

/**
 * 诗词部件（4 列宽，高 2~4 行可拖拽）。
 *
 * 结构：题名 + 朝代·作者 → 收藏/刷新/链接三个图标 → 正文 LazyColumn（行级手动滚动）。
 * 正文点击与链接按钮都跳系统浏览器打开站点详情页；空态/离线/更新中在头部下方显示状态小字。
 */
class PoemWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(250.dp, 110.dp), // 4×2
            DpSize(250.dp, 180.dp), // 4×3
            DpSize(250.dp, 250.dp), // 4×4
            DpSize(320.dp, 110.dp), // 5×2
            DpSize(320.dp, 180.dp), // 5×3
            DpSize(320.dp, 250.dp), // 5×4
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val repo = PoemRepository.get(appContext)
        val initial = repo.state.first()

        SystemTheme.publish(appContext)
        // 跨天自愈：本地池可用时直接换诗，否则挂起并调度抓取
        runCatching { PoemContentUpdater(repo).healToday(appContext) }
        val wallpaperLight = WallpaperTone.isLight(appContext)

        provideContent {
            val state by repo.state.collectAsState(initial = initial)
            val isNight by SystemTheme.night.collectAsState()
            PoemWidgetContent(
                context = appContext,
                state = state,
                style = state.style.resolve(isNight),
                wallpaperIsLight = wallpaperLight,
            )
        }
    }
}

@Composable
private fun PoemWidgetContent(
    context: Context,
    state: PoemState,
    style: PoemStyle,
    wallpaperIsLight: Boolean,
) {
    val palette = PoemPalette.of(style, wallpaperIsLight, state.textColor, state.textColorCustom)
    val scale = state.textScale
    val size = LocalSize.current
    val compact = size.height < 150.dp
    // 大尺寸（4×3 及以上高度）内容整体居中显示
    val large = size.height >= 180.dp
    val textAlign = if (large) TextAlign.Center else TextAlign.Start
    val stale = DaySchedule.isStale(state.todayDay, DaySchedule.today())
    val poem = state.today
    val favorited = poem != null && state.favorites.containsKey(poem.url)

    val status = when {
        state.pending -> "更新中…"
        poem == null && state.poolError != null -> "抓取失败，点刷新重试"
        poem == null && stale -> "点刷新获取今日诗词"
        poem == null -> "当前筛选无匹配诗词，点击调整"
        stale && state.poolError != null -> "抓取失败 · 显示上次内容"
        stale -> "离线 · 显示上次内容"
        else -> null
    }

    Box(modifier = GlanceModifier.fillMaxSize()) {
        poemBackgroundFor(style, wallpaperIsLight)?.let { res ->
            Image(
                provider = ImageProvider(res),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxSize(),
            )
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    horizontalAlignment = if (large) Alignment.CenterHorizontally else Alignment.Start,
                ) {
                    Text(
                        text = poem?.title ?: "古诗词",
                        style = TextStyle(
                            color = palette.headline,
                            fontSize = (14 * scale).sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = textAlign,
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.fillMaxWidth(),
                    )
                    if (!compact) {
                        Text(
                            text = poem?.metaLine() ?: "每日一首，静心品读",
                            style = TextStyle(
                                color = palette.secondary,
                                fontSize = (10 * scale).sp,
                                textAlign = textAlign,
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.fillMaxWidth(),
                        )
                    }
                }
                if (poem != null) {
                    WidgetIcon(
                        res = if (favorited) R.drawable.ic_star_filled else R.drawable.ic_star_outline,
                        tint = if (favorited) palette.accent else palette.icon,
                        description = if (favorited) "取消收藏" else "收藏",
                        action = actionRunCallback<TogglePoemFavoriteAction>(),
                    )
                }
                WidgetIcon(
                    res = R.drawable.ic_refresh,
                    tint = palette.icon,
                    description = "换一首",
                    action = actionRunCallback<RefreshPoemAction>(),
                )
                if (poem != null) {
                    WidgetIcon(
                        res = R.drawable.ic_open_link,
                        tint = palette.icon,
                        description = "查看原文",
                        action = actionStartActivity(browserIntent(poem.url)),
                    )
                }
            }

            if (status != null) {
                Text(
                    text = status,
                    style = TextStyle(
                        color = palette.secondary,
                        fontSize = (9 * scale).sp,
                        textAlign = textAlign,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.fillMaxWidth().padding(bottom = 2.dp),
                )
            }

            if (poem == null) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .clickable(actionStartActivity(poemAppIntent(context))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (state.pending) "请稍候，正在获取今日诗词" else "点此调整筛选",
                        style = TextStyle(color = palette.secondary, fontSize = (11 * scale).sp),
                    )
                }
            } else {
                // HyperOS 桌面不认 ListView 自身的 weight（高度塌成 0），用外层 Box 承接权重
                Box(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                ) {
                    LazyColumn(
                        modifier = GlanceModifier.fillMaxSize(),
                    ) {
                        items(poem.lines) { line ->
                            Text(
                                text = line,
                                style = TextStyle(
                                    color = palette.headline,
                                    fontSize = (12 * scale).sp,
                                    textAlign = textAlign,
                                ),
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .clickable(actionStartActivity(browserIntent(poem.url))),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WidgetIcon(
    @DrawableRes res: Int,
    tint: ColorProvider,
    description: String,
    action: Action,
) {
    Box(
        modifier = GlanceModifier.size(28.dp).clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(res),
            contentDescription = description,
            modifier = GlanceModifier.size(15.dp),
            colorFilter = androidx.glance.ColorFilter.tint(tint),
        )
    }
}

private fun com.widgetbox.app.poem.ListingItem.metaLine(): String =
    listOf(dynasty, author).filter { it.isNotEmpty() }.joinToString(" · ")

internal fun browserIntent(url: String): Intent =
    Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

internal fun poemAppIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_ROUTE, Routes.POETRY)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
