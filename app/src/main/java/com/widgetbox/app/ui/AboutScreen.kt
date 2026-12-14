package com.widgetbox.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 页面 D · 关于与帮助。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("关于与帮助", fontSize = 17.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "小部件盒子",
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "版本 1.3.0 · 流量查看（2×1）+ 屏幕常亮（1×1）+ 不锁屏（1×1）",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(24.dp))
            Section("如何把小部件加到桌面")
            Body("1. 回到手机桌面，长按空白处\n2. 选择“小部件 / 微件”\n3. 找到“小部件盒子”分类，把需要的小部件拖到桌面")
            Body("也可以在对应功能页点“添加到桌面”，由系统弹出确认框。")

            Spacer(Modifier.height(20.dp))
            Section("“屏幕常亮”是怎么实现的")
            Body("开启后会运行一个前台服务并挂载 1×1 透明窗口，通过系统的 KEEP_SCREEN_ON 标记保持屏幕点亮（部分厂商系统不采信后台应用的窗口标记，会同时持有屏幕唤醒锁兜底），不修改亮度，也不拦截其它应用的触摸。")
            Body("需要允许“显示在其他应用上层”。开启期间有常驻通知，可一键关闭；按电源键锁屏时暂停，解锁后恢复。开机后会尝试恢复上次的开关，系统强行停止或后台限制可能阻止恢复，此时需重新打开 App。")

            Spacer(Modifier.height(20.dp))
            Section("数字为什么不等于运营商 App？")
            Body("这里统计的是手机系统记录的移动数据用量（含上行 + 下行），运营商计费可能另有口径与延迟，通常差异在百分之几以内。")

            Spacer(Modifier.height(20.dp))
            Section("刷新机制")
            Body("系统每 30 分钟刷新一次小部件，这是 Android 允许的最小周期；在 App 里保存设置会立即刷新一次。")

            Spacer(Modifier.height(20.dp))
            Section("隐私")
            Body("所有配置与统计只保存在本机，App 不联网、不上传任何数据。")

            Spacer(Modifier.height(20.dp))
            Section("后续版本")
            Body("V2：多尺寸小部件、流量预警通知、月度趋势\nV3：电池 / 步数 / 天气等更多小部件，统一管理")

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun Body(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        lineHeight = 19.sp,
    )
}
