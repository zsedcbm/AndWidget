package com.widgetbox.app.widget

import android.content.Context
import android.content.Intent
import android.provider.Settings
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
import com.widgetbox.app.service.KeepScreenController
import com.widgetbox.app.service.KeepScreenState
import kotlinx.coroutines.flow.first

/**
 * 1×1「屏幕常亮」开关小部件。
 *
 * 点一下 → 前台服务挂载透明常亮窗口，屏幕不会自动熄灭；
 * 再点一下 → 服务停止，恢复正常熄屏。
 *
 * 视觉：太阳图标 + 「屏幕常亮」+ 状态。开启时图标与标题是琥珀色，关闭是常规文字色。
 * 背景与流量小部件共用同一份样式设置（黑 / 白 / 透明）。
 */
class KeepScreenWidget : GlanceAppWidget() {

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
            val keepState by KeepScreenController.state.collectAsState()
            val openSettings = keepState == KeepScreenState.NEED_PERMISSION ||
                keepState == KeepScreenState.ERROR || !Settings.canDrawOverlays(app)
            val click = if (openSettings) {
                actionStartActivity(
                    Intent(app, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_ROUTE, Routes.KEEP_SCREEN),
                )
            } else {
                actionRunCallback<ToggleKeepScreenAction>()
            }
            val style = settings.style.resolve(isNight)
            KeepScreenTile(
                style = style,
                wallpaperIsLight = style == WidgetStyle.TRANSPARENT && wallpaperLight,
                verticalInset = verticalInset,
                keepState = keepState,
                click = click,
            )
        }
    }
}

@Composable
private fun KeepScreenTile(
    style: WidgetStyle,
    wallpaperIsLight: Boolean,
    verticalInset: Dp,
    keepState: KeepScreenState,
    click: androidx.glance.action.Action,
) {
    val palette = TilePalette.of(style, wallpaperIsLight, highlight = keepState == KeepScreenState.ON)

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
                provider = ImageProvider(R.drawable.ic_keep_screen),
                contentDescription = null,
                modifier = GlanceModifier.size(20.dp),
                colorFilter = ColorFilter.tint(palette.icon),
            )
            Spacer(GlanceModifier.height(3.dp))
            Text(
                text = "屏幕常亮",
                style = TextStyle(
                    color = palette.title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Text(
                text = when (keepState) {
                    KeepScreenState.ON -> "已开启"
                    KeepScreenState.STARTING -> "开启中…"
                    KeepScreenState.PAUSED -> "已暂停"
                    KeepScreenState.NEED_PERMISSION -> "去授权"
                    KeepScreenState.ERROR -> "去重试"
                    KeepScreenState.OFF -> "已关闭"
                },
                style = TextStyle(color = palette.subtitle, fontSize = 9.sp),
            )
        }
    }
}

/** 1×1 卡片上的三种颜色（开启态 = 琥珀色，关闭态 = 常规文字色） */
private class TilePalette(
    val icon: ColorProvider,
    val title: ColorProvider,
    val subtitle: ColorProvider,
) {
    companion object {
        fun of(
            style: WidgetStyle,
            wallpaperIsLight: Boolean,
            highlight: Boolean,
        ): TilePalette = when (style) {
            // AUTO 已在 provideGlance 里解析，这里兜底按黑卡处理
            WidgetStyle.BLACK, WidgetStyle.AUTO -> TilePalette(
                icon = if (highlight) solid(0xFFFFC24D) else solid(0xFF8A8A8A),
                title = if (highlight) solid(0xFFFFC24D) else solid(0xFFFFFFFF),
                subtitle = solid(0xFF8A8A8A),
            )

            WidgetStyle.WHITE -> TilePalette(
                icon = if (highlight) solid(0xFFD98200) else solid(0xFF9A9A9A),
                title = if (highlight) solid(0xFFC97600) else solid(0xFF111111),
                subtitle = solid(0xFF7A7A7A),
            )

            // 透明样式：浅色壁纸用深一点的字色，深色壁纸用白字
            WidgetStyle.TRANSPARENT -> if (wallpaperIsLight) {
                TilePalette(
                    icon = if (highlight) solid(0xFFC46A00) else solid(0x99000000),
                    title = if (highlight) solid(0xFFB85E00) else solid(0xF2111111),
                    subtitle = solid(0xB3161616),
                )
            } else {
                TilePalette(
                    icon = if (highlight) solid(0xFFFFC24D) else solid(0xB3FFFFFF),
                    title = if (highlight) solid(0xFFFFC24D) else solid(0xFFFFFFFF),
                    subtitle = solid(0xB3FFFFFF),
                )
            }
        }

        private fun solid(argb: Long): ColorProvider = ColorProvider(Color(argb))
    }
}
