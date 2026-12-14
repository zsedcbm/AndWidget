package com.widgetbox.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

object Routes {
    /** 启动页：功能列表 */
    const val LIST = "list"
    const val TRAFFIC = "traffic"
    const val KEEP_SCREEN = "keep_screen"
    const val KEEP_UNLOCKED = "keep_unlocked"
    const val PERMISSION = "permission"
    const val ABOUT = "about"
}

/**
 * 功能列表 → 流量查看 / 屏幕常亮 / 不锁屏 / 权限引导 / 关于
 *
 * @param pendingRoute 从小部件点进来时要直达的页面（null = 不做额外跳转）
 * @param onRouteConsumed 跳转完成后回调，调用方据此清空待跳转目标
 */
@Composable
fun WidgetBoxApp(
    pendingRoute: String? = null,
    onRouteConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    // 所有页面共用同一个 ViewModel，配置与统计结果不用重复加载
    val viewModel: WidgetViewModel = viewModel()

    // 点小部件进来的场景：冷启动时从列表页再跳到目标页（返回能回到列表），
    // App 已在前台时（singleTask + onNewIntent）则直接在当前栈上跳过去
    LaunchedEffect(pendingRoute) {
        val target = pendingRoute ?: return@LaunchedEffect
        navController.navigate(target) { launchSingleTop = true }
        onRouteConsumed()
    }

    NavHost(navController = navController, startDestination = Routes.LIST) {
        composable(Routes.LIST) {
            FeatureListScreen(
                viewModel = viewModel,
                onOpenTraffic = { navController.navigate(Routes.TRAFFIC) },
                onOpenKeepScreen = { navController.navigate(Routes.KEEP_SCREEN) },
                onOpenKeepUnlocked = { navController.navigate(Routes.KEEP_UNLOCKED) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
            )
        }
        composable(Routes.TRAFFIC) {
            TrafficScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenPermission = { navController.navigate(Routes.PERMISSION) },
            )
        }
        composable(Routes.KEEP_SCREEN) {
            KeepScreenScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.KEEP_UNLOCKED) {
            KeepUnlockedScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.PERMISSION) {
            PermissionScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }
}
