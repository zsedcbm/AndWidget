package com.widgetbox.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.widgetbox.app.service.KeepScreenController
import com.widgetbox.app.service.KeepScreenState
import com.widgetbox.app.ui.components.OnResumeEffect
import com.widgetbox.app.ui.components.rememberPinWidgetRequest
import com.widgetbox.app.widget.KeepScreenWidgetReceiver
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeepScreenScreen(viewModel: WidgetViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val requestPin = rememberPinWidgetRequest(snackbar)
    var overlayAllowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notificationsAllowed by remember { mutableStateOf(hasNotificationPermission(context)) }
    var batteryUnrestricted by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    val requestNotification = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { notificationsAllowed = it }

    fun refreshPermissions() {
        overlayAllowed = Settings.canDrawOverlays(context)
        notificationsAllowed = hasNotificationPermission(context)
        batteryUnrestricted = isIgnoringBatteryOptimizations(context)
        if (overlayAllowed) KeepScreenController.restoreIfNeeded(context)
    }

    val requestOverlay = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { refreshPermissions() }
    OnResumeEffect { refreshPermissions() }

    fun openOverlaySettings() {
        runCatching {
            requestOverlay.launch(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
            )
        }.onFailure {
            scope.launch { snackbar.showSnackbar("无法打开授权页，请在系统设置中允许显示在其他应用上层") }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("不自动熄屏", fontSize = 17.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Text(
                "阅读、看菜谱时保持屏幕点亮，随时可以手动锁屏。",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("保持屏幕点亮", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when (state.keepScreenState) {
                                KeepScreenState.OFF -> "已关闭 · 使用系统熄屏时间"
                                KeepScreenState.STARTING -> "正在开启…"
                                KeepScreenState.ON -> "已开启 · 屏幕保持点亮"
                                KeepScreenState.PAUSED -> "锁屏时暂停 · 解锁后恢复"
                                KeepScreenState.NEED_PERMISSION -> "尚未开启 · 需要悬浮窗权限"
                                KeepScreenState.ERROR -> "开启失败 · 请重试或检查后台限制"
                            },
                            fontSize = 12.sp,
                            color = if (state.keepScreenState == KeepScreenState.ON) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    Switch(
                        checked = state.keepScreenState.requested,
                        onCheckedChange = { want ->
                            // 先记录意图，授权返回后才有可靠依据继续启动。
                            viewModel.setKeepScreen(want) { result ->
                                if (result == KeepScreenState.NEED_PERMISSION) openOverlaySettings()
                            }
                        },
                    )
                }
            }

            if (!overlayAllowed) {
                InfoCard("先允许悬浮窗权限", "需要一个透明小窗口来保持屏幕点亮。窗口不会获取焦点、接收触摸或读取屏幕内容。") {
                    TextButton(onClick = { openOverlaySettings() }, contentPadding = PaddingValues(0.dp)) {
                        Text("去授权")
                    }
                    if (KeepScreenController.isRequested(context)) {
                        TextButton(onClick = { viewModel.setKeepScreen(false) }) { Text("取消等待授权") }
                    }
                }
            }

            InfoCard("使用说明", "开启后保持当前亮度，自动亮度仍由系统管理。\n\n按电源键可正常锁屏，解锁后继续常亮。关闭开关或通知中的“关闭”，即可恢复系统熄屏。\n\n开启期间有一条常驻通知。长时间常亮会增加耗电，用完请关闭。")

            if (state.keepScreenState == KeepScreenState.ERROR) {
                InfoCard("暂时无法开启", "系统未允许启动服务或挂载常亮窗口，请确认悬浮窗权限，并在应用处于前台时重试。") {
                    TextButton(onClick = { viewModel.setKeepScreen(true) }) { Text("重新开启") }
                }
            }
            if (!batteryUnrestricted) {
                InfoCard("后台运行", "部分系统会清理后台服务。允许后台运行可以减少常亮中断；系统强行停止应用后需重新打开。") {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                            )
                        }.onFailure {
                            scope.launch { snackbar.showSnackbar("请在系统应用设置中允许后台运行") }
                        }
                    }) { Text("允许后台运行") }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsAllowed) {
                InfoCard("允许通知，方便关闭", "通知中可以一键关闭常亮。通知权限不影响常亮功能。") {
                    TextButton(onClick = { requestNotification.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                        Text("允许通知")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = { requestPin(KeepScreenWidgetReceiver::class.java) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("添加 1×1 小部件到桌面") }
            Spacer(Modifier.height(10.dp))
            Text(
                "桌面点一下切换。显示“已开启”时图标为琥珀色；缺权限或启动失败时，点部件进入此页处理。",
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun InfoCard(title: String, description: String, action: @Composable () -> Unit = {}) {
    Spacer(Modifier.height(12.dp))
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Text(description, fontSize = 12.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            action()
        }
    }
}

private fun hasNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun isIgnoringBatteryOptimizations(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true
