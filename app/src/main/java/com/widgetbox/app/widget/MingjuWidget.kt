package com.widgetbox.app.widget

import android.content.Context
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
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.widgetbox.app.R
import com.widgetbox.app.poem.DaySchedule
import com.widgetbox.app.poem.PoemContentUpdater
import com.widgetbox.app.poem.PoemRepository
import com.widgetbox.app.poem.PoemState
import com.widgetbox.app.poem.PoemStyle
import kotlinx.coroutines.flow.first

/**
 * 名句部件：宽 4~5 列可拖拽、高固定 1 行；今日名句 + 作者《出处》 + 刷新按钮。
 * 与诗词部件共用诗词专属背景；不提供筛选与收藏；点名句跳站点名句详情页。
 */
class MingjuWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val repo = PoemRepository.get(appContext)
        val initial = repo.state.first()

        SystemTheme.publish(appContext)
        runCatching { PoemContentUpdater(repo).healQuote(appContext) }
        val wallpaperLight = WallpaperTone.isLight(appContext)

        provideContent {
            val state by repo.state.collectAsState(initial = initial)
            val isNight by SystemTheme.night.collectAsState()
            MingjuWidgetContent(
                state = state,
                style = state.style.resolve(isNight),
                wallpaperIsLight = wallpaperLight,
            )
        }
    }
}

@Composable
private fun MingjuWidgetContent(
    state: PoemState,
    style: PoemStyle,
    wallpaperIsLight: Boolean,
) {
    val palette = PoemPalette.of(style, wallpaperIsLight, state.textColor, state.textColorCustom)
    val scale = state.textScale
    val stale = DaySchedule.isStale(state.quoteDay, DaySchedule.today())
    val quote = state.quoteToday

    Box(modifier = GlanceModifier.fillMaxSize()) {
        poemBackgroundFor(style, wallpaperIsLight)?.let { res ->
            Image(
                provider = ImageProvider(res),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxSize(),
            )
        }

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .let { base ->
                        if (quote != null) base.clickable(actionStartActivity(browserIntent(quote.quoteUrl))) else base
                    }
            ) {
                Text(
                    text = quote?.text ?: "诗词名句",
                    style = TextStyle(color = palette.headline, fontSize = (13 * scale).sp),
                    maxLines = 2,
                )
                val subtitle = when {
                    quote != null -> {
                        val source = when {
                            quote.author.isNotEmpty() && quote.work.isNotEmpty() -> "${quote.author}《${quote.work}》"
                            quote.author.isNotEmpty() -> quote.author
                            quote.work.isNotEmpty() -> "《${quote.work}》"
                            else -> ""
                        }
                        val suffix = when {
                            state.pending -> " · 更新中…"
                            stale -> " · 离线"
                            else -> ""
                        }
                        source + suffix
                    }
                    state.pending -> "正在获取今日名句…"
                    stale -> "点刷新获取今日名句"
                    else -> "点刷新试试"
                }
                Text(
                    text = subtitle,
                    style = TextStyle(
                        color = palette.secondary,
                        fontSize = (9 * scale).sp,
                        textAlign = TextAlign.End,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.fillMaxWidth(),
                )
            }
            WidgetIcon(
                res = R.drawable.ic_refresh,
                tint = palette.icon,
                description = "换一句",
                action = actionRunCallback<RefreshQuoteAction>(),
            )
        }
    }
}
