package com.widgetbox.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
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
import com.widgetbox.app.service.KeepUnlockedController
import com.widgetbox.app.service.KeepUnlockedState
import com.widgetbox.app.ui.components.OnResumeEffect
import com.widgetbox.app.ui.components.rememberPinWidgetRequest
import com.widgetbox.app.widget.KeepUnlockedWidgetReceiver
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeepUnlockedScreen(onBack: () -> Unit) {
    val state by KeepUnlockedController.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val requestPin = rememberPinWidgetRequest(snackbar)
    var notificationsAllowed by remember { mutableStateOf(unlockedNotificationsAllowed(context)) }
    var batteryUnrestricted by remember { mutableStateOf(unlockedBatteryUnrestricted(context)) }
    val requestNotification = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { notificationsAllowed = it }

    OnResumeEffect {
        notificationsAllowed = unlockedNotificationsAllowed(context)
        batteryUnrestricted = unlockedBatteryUnrestricted(context)
        KeepUnlockedController.restoreIfNeeded(context)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("不自动锁屏", fontSize = 17.sp) },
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
                "保留系统闲置变暗，阻止屏幕因闲置自动熄灭并锁屏。",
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
                        Text("阻止自动锁屏", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when (state) {
                                KeepUnlockedState.OFF -> "已关闭 · 使用系统自动熄屏锁屏"
                                KeepUnlockedState.STARTING -> "正在开启…"
                                KeepUnlockedState.ON -> "已开启 · 允许变暗，阻止自动锁屏"
                                KeepUnlockedState.PAUSED -> "手动锁屏时暂停 · 解锁后恢复"
                                KeepUnlockedState.RESTRICTED -> "受系统限制 · 当前仍可能自动锁屏"
                                KeepUnlockedState.NEED_PERMISSION -> "需要悬浮窗权限以兼容此系统"
                                KeepUnlockedState.ERROR -> "开启失败 · 请重试或检查后台限制"
                            },
                            fontSize = 12.sp,
                            color = if (state == KeepUnlockedState.ON) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    Switch(
                        checked = state.requested,
                        onCheckedChange = { want ->
                            if (want) KeepUnlockedController.start(context)
                            else KeepUnlockedController.stop(context)
                        },
                    )
                }
            }

            UnlockedInfoCard(
                "使用说明",
                "屏幕会按系统设置在闲置时变暗，但不会继续自动熄屏锁屏。部分小米、Redmi、POCO 系统需要“显示在其他应用上层”权限以保持后台生效；兼容窗口不会阻止变暗。\n\n按电源键仍可正常熄屏锁屏，解锁后自动恢复。此功能不保证屏幕熄灭后免密码，密码与生物识别仍由系统管理。\n\n长期开启会增加耗电。关闭开关或通知中的“关闭”，即可恢复系统自动熄屏锁屏。",
            )
            UnlockedInfoCard(
                "与“不自动熄屏”的区别",
                "“不自动熄屏”保持屏幕点亮；此功能允许系统闲置变暗。两种模式互斥：开启此功能会关闭“不自动熄屏”，开启“不自动熄屏”也会关闭此功能。",
            )
            UnlockedInfoCard(
                "系统兼容性",
                "系统版本、厂商省电策略或设备管理策略可能限制效果。是否能保留变暗、阻止自动熄屏并在解锁后恢复，需要在你的真机上验证。",
            )
            if (state == KeepUnlockedState.NEED_PERMISSION) {
                UnlockedInfoCard("允许显示在其他应用上层", "此系统需要该权限才能在后台阻止自动锁屏。授权后返回并重新开启。") {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${context.packageName}"),
                            ))
                        }.onFailure {
                            scope.launch { snackbar.showSnackbar("请在系统应用设置中允许显示在其他应用上层") }
                        }
                    }) { Text("去授权") }
                }
            }
            if (state == KeepUnlockedState.ERROR) {
                UnlockedInfoCard("暂时无法开启", "系统未允许启动服务或保持屏幕唤醒，请在应用处于前台时重试，并检查后台运行限制。") {
                    TextButton(onClick = { KeepUnlockedController.start(context) }) { Text("重新开启") }
                }
            }
            if (!batteryUnrestricted) {
                UnlockedInfoCard("后台运行", "部分系统会清理后台服务。允许后台运行可减少功能中断；系统强行停止应用后需重新打开。") {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }.onFailure {
                            scope.launch { snackbar.showSnackbar("请在系统应用设置中允许后台运行") }
                        }
                    }) { Text("允许后台运行") }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsAllowed) {
                UnlockedInfoCard("允许通知，方便关闭", "通知中可以一键关闭此功能。通知授权为可选项，不影响功能开关。") {
                    TextButton(onClick = { requestNotification.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                        Text("允许通知")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = { requestPin(KeepUnlockedWidgetReceiver::class.java) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("添加 1×1 小部件到桌面") }
            Spacer(Modifier.height(10.dp))
            Text(
                "桌面点一下切换。已开启时图标为琥珀色；启动失败时，点部件进入此页重试。",
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun UnlockedInfoCard(title: String, description: String, action: @Composable () -> Unit = {}) {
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

private fun unlockedNotificationsAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun unlockedBatteryUnrestricted(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true
