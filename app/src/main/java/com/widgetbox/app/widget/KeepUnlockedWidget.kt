package com.widgetbox.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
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
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.widgetbox.app.R
import com.widgetbox.app.data.SettingsRepository
import com.widgetbox.app.data.WidgetStyle
import com.widgetbox.app.MainActivity
import com.widgetbox.app.ui.Routes
import com.widgetbox.app.service.KeepUnlockedController
import com.widgetbox.app.service.KeepUnlockedState
import kotlinx.coroutines.flow.first

/**
 * 1×1「不自动锁屏」开关小部件。
 *
 * 点一下 → 前台服务保留闲置变暗、阻止自动熄屏锁屏；
 * 再点一下 → 服务停止，恢复系统自动熄屏锁屏。
 *
 * 视觉：开锁图标 + 「不自动锁屏」+ 状态。开启时图标与标题是琥珀色，关闭是常规文字色。
 * 背景与流量小部件共用同一份样式设置（黑 / 白 / 透明）。
 */
class KeepUnlockedWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext
        val repo = SettingsRepository.get(app)

        // 首帧快照：背景样式跟流量小部件共用一份设置，设置页改一次，两个小部件都跟着变
        val initialSettings = repo.settings.first()
        val night = SystemTheme.publish(app)
        ThemeState.recordRendered(app, night)
        val wallpaperLight = WallpaperTone.isLight(app)
        val verticalInset = tileVerticalInset(app)

        provideContent {
            // 配置 / 深浅色 / 开关状态都在组合里订阅：
            // Glance 复用已有 session 时不会重跑 provideGlance，读死快照会一直显示旧样式
            val settings by repo.settings.collectAsState(initial = initialSettings)
            val isNight by SystemTheme.night.collectAsState()
            val keepState by KeepUnlockedController.state.collectAsState()
            val openSettings = keepState == KeepUnlockedState.ERROR || keepState == KeepUnlockedState.NEED_PERMISSION
            val click = if (openSettings) {
                actionStartActivity(
                    Intent(app, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_ROUTE, Routes.KEEP_UNLOCKED),
                )
            } else {
                actionRunCallback<ToggleKeepUnlockedAction>()
            }
            val style = settings.style.resolve(isNight)
            KeepUnlockedTile(
                style = style,
                wallpaperIsLight = style == WidgetStyle.TRANSPARENT && wallpaperLight,
                verticalInset = verticalInset,
                keepState = keepState,
                requested = KeepUnlockedController.isRequested(app),
                click = click,
            )
        }
    }
}

@Composable
private fun KeepUnlockedTile(
    style: WidgetStyle,
    wallpaperIsLight: Boolean,
    verticalInset: Dp,
    keepState: KeepUnlockedState,
    requested: Boolean,
    click: androidx.glance.action.Action,
) {
    val palette = UnlockedTilePalette.of(style, wallpaperIsLight, highlight = keepState == KeepUnlockedState.ON)

    // 整块区域可点击 → 直接开 / 关，不用打开 App；
    // 内缩加在 clickable 之后，点击热区仍是整个宿主区域
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(click)
            .padding(vertical = verticalInset),
        contentAlignment = Alignment.Center,
    ) {
        // 圆角背景：黑/白实底，透明样式按壁纸明暗蒙薄雾
        backgroundFor(style, wallpaperIsLight)?.let { res ->
            Image(
                provider = ImageProvider(res),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxSize(),
            )
        }

        Column(
            modifier = GlanceModifier.padding(horizontal = 3.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_keep_unlocked),
                contentDescription = null,
                modifier = GlanceModifier.size(20.dp),
                colorFilter = ColorFilter.tint(palette.icon),
            )
            Spacer(GlanceModifier.height(3.dp))
            Text(
                text = "不锁屏",
                style = TextStyle(
                    color = palette.title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Text(
                text = when (keepState) {
                    KeepUnlockedState.ON -> "已开启"
                    KeepUnlockedState.STARTING -> "开启中…"
                    KeepUnlockedState.PAUSED -> "已暂停"
                    KeepUnlockedState.RESTRICTED -> "受限制"
                    KeepUnlockedState.NEED_PERMISSION -> "去授权"
                    KeepUnlockedState.ERROR -> "去重试"
                    KeepUnlockedState.OFF -> if (requested) "待恢复" else "已关闭"
                },
                style = TextStyle(color = palette.subtitle, fontSize = 9.sp),
            )
        }
    }
}

/** 1×1 卡片上的三种颜色（开启态 = 琥珀色，关闭态 = 常规文字色） */
private class UnlockedTilePalette(
    val icon: ColorProvider,
    val title: ColorProvider,
    val subtitle: ColorProvider,
) {
    companion object {
        fun of(
            style: WidgetStyle,
            wallpaperIsLight: Boolean,
            highlight: Boolean,
        ): UnlockedTilePalette = when (style) {
            // AUTO 已在 provideGlance 里解析，这里兜底按黑卡处理
            WidgetStyle.BLACK, WidgetStyle.AUTO -> UnlockedTilePalette(
                icon = if (highlight) solid(0xFFFFC24D) else solid(0xFF8A8A8A),
                title = if (highlight) solid(0xFFFFC24D) else solid(0xFFFFFFFF),
                subtitle = solid(0xFF8A8A8A),
            )

            WidgetStyle.WHITE -> UnlockedTilePalette(
                icon = if (highlight) solid(0xFFD98200) else solid(0xFF9A9A9A),
                title = if (highlight) solid(0xFFC97600) else solid(0xFF111111),
                subtitle = solid(0xFF7A7A7A),
            )

            // 透明样式：浅色壁纸用深一点的字色，深色壁纸用白字
            WidgetStyle.TRANSPARENT -> if (wallpaperIsLight) {
                UnlockedTilePalette(
                    icon = if (highlight) solid(0xFFC46A00) else solid(0x99000000),
                    title = if (highlight) solid(0xFFB85E00) else solid(0xF2111111),
                    subtitle = solid(0xB3161616),
                )
            } else {
                UnlockedTilePalette(
                    icon = if (highlight) solid(0xFFFFC24D) else solid(0xB3FFFFFF),
                    title = if (highlight) solid(0xFFFFC24D) else solid(0xFFFFFFFF),
                    subtitle = solid(0xB3FFFFFF),
                )
            }
        }

        private fun solid(argb: Long): ColorProvider = ColorProvider(Color(argb))
    }
}
