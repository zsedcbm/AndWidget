package com.widgetbox.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.widgetbox.app.service.KeepScreenController
import com.widgetbox.app.service.KeepUnlockedController
import com.widgetbox.app.ui.WidgetBoxApp
import com.widgetbox.app.ui.theme.WidgetBoxTheme
import kotlinx.coroutines.launch

/**
 * 唯一的 Activity。
 * 注意：包名必须是 com.widgetbox.app，与 AndroidManifest 里的 ".MainActivity"（含小部件点击跳转）对齐。
 *
 * 启动行为（singleTask）：
 * - App 已在运行 → 从桌面点图标只是把原任务切到前台，停在原来那一页；
 * - 没在运行 / 被用户划掉 → 新建任务，从功能列表页开始。
 */
class MainActivity : ComponentActivity() {

    /**
     * 小部件点击时带过来的目标页（见 [EXTRA_ROUTE]）。
     * 只在“刚进来”这一下生效，导航完成后立刻清空，避免界面重建时重复跳转。
     */
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingRoute = consumeRoute(intent)
        setContent {
            WidgetBoxTheme {
                WidgetBoxApp(
                    pendingRoute = pendingRoute,
                    onRouteConsumed = { pendingRoute = null },
                )
            }
        }
    }

    /** singleTask 下重复点击入口（桌面图标 / 小部件 / 通知）会走这里，界面不重建 */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeRoute(intent)?.let { pendingRoute = it }
    }

    override fun onResume() {
        super.onResume()
        // App 在后台时系统可能切过深浅色，回到前台补刷一次小部件（没变会自动跳过）
        val app = application as? WidgetBoxApplication ?: return
        lifecycleScope.launch { app.syncWidgetThemeNow() }
        // 进程被系统回收后，用户上次开着的「不自动熄屏」要自己恢复回来
        KeepScreenController.restoreIfNeeded(this)
        KeepUnlockedController.restoreIfNeeded(this)
    }

    override fun onStop() {
        super.onStop()
        // 退到桌面（或切走）时再补刷一次：确保桌面上看到的一定是最新样式，
        // 不依赖保存那一下的推送是否被启动器丢掉
        val app = application as? WidgetBoxApplication ?: return
        app.refreshWidgets()
    }

    private fun consumeRoute(intent: Intent?): String? {
        val route = intent?.getStringExtra(EXTRA_ROUTE) ?: return null
        intent.removeExtra(EXTRA_ROUTE)
        return route
    }

    companion object {
        /** 目标页路由，值取自 ui.Routes */
        const val EXTRA_ROUTE = "com.widgetbox.app.extra.ROUTE"
    }
}
