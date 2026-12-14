# 小部件盒子 WidgetBox（V1.1 · 流量查看 + 不自动熄屏）

一个 Android 桌面小部件 App，两个互相独立的功能：

| 功能 | 尺寸 | 说明 |
| --- | --- | --- |
| 流量查看 | 2×1 | 本月「剩余流量 / 已用流量」，背景可选黑 / 白 / 透明 / 跟随系统 |
| 不自动熄屏 | 1×1 | 点一下保持屏幕点亮，再点一下恢复系统熄屏；支持手动锁屏 |

- 技术栈：Kotlin + Jetpack Glance（小部件）+ Jetpack Compose（App 页面）+ DataStore（本地配置）
- 流量数据：系统 `NetworkStatsManager` 按计费周期汇总移动数据（需“使用情况访问”权限，用户手动授权一次）
- 不自动熄屏：前台服务管理透明小窗口，通过 `FLAG_KEEP_SCREEN_ON` 保持屏幕点亮；亮度由系统管理，常驻通知支持关闭
- 不联网、无账号、不上传任何数据

## 目录结构

```
AndWidget/
├── settings.gradle.kts          工程设置（模块、仓库）
├── build.gradle.kts             插件版本（AGP 8.5.2 / Kotlin 2.0.21）
├── gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
└── app/
    ├── build.gradle.kts         依赖与编译配置（compileSdk 35 / minSdk 26）
    └── src/main/
        ├── AndroidManifest.xml           权限、Activity、两个小部件 Receiver、常亮服务
        ├── java/com/widgetbox/app/
        │   ├── MainActivity.kt           唯一的 Activity，承载 Compose
        │   ├── WidgetBoxApplication.kt   进程级入口：深浅色切换时刷新小部件
        │   ├── data/
        │   │   ├── WidgetStyle.kt        四种背景样式（黑/白/透明/跟随系统）
        │   │   ├── WidgetSettings.kt     DataStore 配置（套餐、周期、样式）
        │   │   ├── UsagePeriod.kt        计费周期起止时间计算
        │   │   └── TrafficRepository.kt  读系统流量 + 权限判断
        │   ├── service/
        │   │   ├── KeepScreenController.kt  常亮开关、权限和状态的统一入口
│   │   ├── KeepScreenService.kt  前台通知、锁屏暂停和解锁恢复
│   │   ├── ScreenOnOverlay.kt    不获取焦点、不接收触摸的透明常亮窗口
│   │   └── BootReceiver.kt       开机和覆盖安装后尽力恢复用户开关
        │   ├── widget/
        │   │   ├── TrafficWidget.kt      2×1 流量小部件界面（Glance）
        │   │   ├── TrafficWidgetReceiver.kt
        │   │   ├── KeepScreenWidget.kt   1×1 不锁屏开关小部件
        │   │   ├── KeepScreenWidgetReceiver.kt
        │   │   ├── ToggleKeepScreenAction.kt  小部件点击 → 开/关服务
        │   │   ├── WidgetPalette.kt      各背景的文字/进度条配色 + 共用背景
        │   │   ├── SystemTheme.kt        读系统深色模式（ui_night_mode + Configuration）
        │   │   ├── ThemeState.kt         记录上次渲染时的深浅色，避免白刷
        │   │   ├── ThemeJobScheduler.kt  15 分钟周期任务，兜底检查深浅色变化
        │   │   ├── NightModeJobService.kt
        │   │   ├── ThemeChangeReceiver.kt 静态广播兜底（多数 ROM 收不到，见说明）
        │   │   ├── WallpaperTone.kt      判断壁纸明暗，决定字色与薄雾深浅
        │   │   └── UsageFormat.kt        字节 → GB/MB 格式化（数值与单位分开返回）
        │   └── ui/
        │       ├── AppNav.kt             导航与路由（默认进功能列表）
        │       ├── WidgetViewModel.kt     共享状态：配置 + 统计结果 + 常亮开关
        │       ├── FeatureListScreen.kt  首页：功能列表
        │       ├── TrafficScreen.kt      流量查看：预览 + 数据 + 设置
        │       ├── KeepScreenScreen.kt   不自动熄屏：开关 + 说明
        │       ├── PermissionScreen.kt   权限引导页
        │       ├── AboutScreen.kt        关于/帮助
        │       ├── components/WidgetPreview.kt   所见即所得预览
        │       ├── components/OnResumeEffect.kt  回到前台时重新检测
        │       └── theme/Theme.kt        深/浅两套极简配色
        └── res/
            ├── drawable/widget_bg_black.xml      黑色圆角背景（16dp 圆角）
            ├── drawable/widget_bg_white.xml      白色圆角背景
            ├── drawable/widget_bg_trans_dark.xml 透明样式·深色壁纸的极淡黑雾
            ├── drawable/widget_bg_trans_light.xml透明样式·浅色壁纸的极淡白雾
            ├── drawable/ic_keep_screen.xml       太阳图标（运行时染成琥珀/灰色）
            ├── drawable/ic_launcher_foreground.xml
            ├── layout/widget_preview.xml         流量小部件面板缩略图
            ├── layout/keep_screen_preview.xml    1×1 小部件面板缩略图
            ├── mipmap-anydpi-v26/ic_launcher*.xml
            ├── values/{strings,colors,themes}.xml
            ├── xml/traffic_widget_info.xml       2×1 尺寸与刷新周期声明
            └── xml/keep_screen_widget_info.xml   1×1 尺寸声明
```

## 打包 APK（Android Studio，最省事）

1. 安装 [Android Studio](https://developer.android.com/studio)（自带 JDK 17 + Android SDK）。
2. 打开本目录 `D:\Workspace\TestWorkspace\AndWidget`，等待 Gradle Sync 完成（首次会下载依赖，约 3–10 分钟）。
3. 连手机（开发者选项 → USB 调试），点顶部绿色 ▶ Run，直接装到手机上调试。
4. 出正式 APK：菜单 **Build → Build Bundle(s) / APK(s) → Build APK(s)**，
   产物在 `app/build/outputs/apk/debug/app-debug.apk`，拷到手机点击安装即可。

## 打包 APK（纯命令行）

```bash
# 需要：JDK 17+、Android SDK（设置 ANDROID_HOME 或写 local.properties 的 sdk.dir）
# 首次生成 Gradle Wrapper（仓库里只有 wrapper 配置，没有 jar）
gradle wrapper --gradle-version 8.7

# 打 debug 包（可直装手机）
./gradlew :app:assembleDebug

# 打 release 包（需先配置签名，见下）
./gradlew :app:assembleRelease
```

### 签名 release 包

1. 生成密钥（只需一次）：
   ```bash
   keytool -genkeypair -v -keystore widgetbox.jks -alias widgetbox \
     -keyalg RSA -keysize 2048 -validity 10000
   ```
2. 在工程根目录建 `key.properties`（**不要提交到 git**）：
   ```
   storeFile=../widgetbox.jks
   storePassword=你的密码
   keyAlias=widgetbox
   keyPassword=你的密码
   ```
3. 在 `app/build.gradle.kts` 的 `android {}` 里加（示例）：
   ```kotlin
   signingConfigs {
       create("release") {
           val props = java.util.Properties().apply {
               load(rootProject.file("key.properties").inputStream())
           }
           storeFile = file(props.getProperty("storeFile"))
           storePassword = props.getProperty("storePassword")
           keyAlias = props.getProperty("keyAlias")
           keyPassword = props.getProperty("keyPassword")
       }
   }
   buildTypes { release { signingConfig = signingConfigs.getByName("release") } }
   ```
4. `./gradlew :app:assembleRelease` → `app/build/outputs/apk/release/app-release.apk`

## 小部件视觉规格（真机实测校准过）

实测 2×1 卡片在 1080×2400 / 520dpi 机型上约 **149×79dp**，据此定稿：

| 项 | 值 | 说明 |
|---|---|---|
| 圆角 | **16dp** | 与桌面 App 图标观感一致（图标实测约 15dp）；26dp 会接近药丸，已改小 |
| 内边距 | 左右 10dp / 上下 8dp | 卡片窄，内边距再大就会折行 |
| 大数字 | 19sp Medium + 单位 9sp | **数值和单位是两个 Text 横排**，整串 21sp 会被折成两行把进度条顶出卡片 |
| 右侧两行 | 9sp，带单位 | 「已用 5.3 GB」「套餐 35.0 GB」 |
| 进度条 | 3dp | Glance 的 `LinearProgressIndicator`，支持 0~1 比例 |
| 黑色 | `#0D0D0D` + 1dp `#14FFFFFF` 描边 | |
| 白色 | `#FFFFFF` + 1dp `#14000000` 描边 | |
| 透明 | 20% 黑雾 / 20% 白雾（按壁纸明暗选） | 仍能看清壁纸纹理；Glance 不支持文字阴影，不加薄雾时花壁纸会把字糊掉 |
| 跟随系统 | 深色 → 黑卡，浅色 → 白卡 | 文字/进度条配色整套跟着换，两个小部件共用同一份样式设置 |

透明样式的文字颜色也会跟着壁纸走：壁纸偏暗 → 白字，壁纸偏亮 → 深字（`WallpaperTone` 读 `WallpaperManager` 的主色算亮度，阈值 0.6；读不到按深色处理）。

### 「跟随系统」是怎么生效的

小部件不是 Activity，切深浅色不会自动重绘，只能在“下一次重新构建 RemoteViews”时读到新的系统模式。本项目叠了这几层触发：

| 触发 | 延迟 | 说明 |
|---|---|---|
| App 内保存设置 | 立即 | 保存后主动 `updateAll` |
| 打开 / 切回 App | 立即 | `MainActivity.onResume` → `syncWidgetTheme()`，值没变则跳过 |
| 点小部件 | 立即 | 1×1 点击会 toggle 并刷新；2×1 点击打开 App 后同样同步 |
| 进程存活时的动态广播 | 通常立即 | `WidgetBoxApplication` 注册 `CONFIGURATION_CHANGED`；国产 ROM 冻结后台进程时会推迟到进程被唤醒 |
| JobScheduler 周期检查 | ≤ 15 分钟 | 进程被杀后仍能拉起，读一次设置值，变了才重建 |
| 系统 `updatePeriodMillis` | ≤ 30 分钟 | widget info 里声明的兜底刷新 |

> 静态注册 `CONFIGURATION_CHANGED` 收不到（它不在 Android 8.0 隐式广播豁免清单里），`ThemeChangeReceiver` 仅作兜底保留。JobScheduler 的 `triggerContentUri` 监听 `settings/secure` 在 MIUI 上实测等不到通知（`cmd uimode` 不走标准 notify），所以退化成 15 分钟周期检查。

## 第一次运行要做的事

1. 打开 App（默认进入功能列表）→ 点「流量查看」→ 会提示「未开启流量统计权限」→ 点「去授权」
2. 系统跳到「使用情况访问」列表 → 找到「小部件盒子」→ 打开开关
3. 返回「流量查看」页，填套餐总量（如 20 GB）、选起始日和背景样式 → 保存
4. 点「添加到桌面」（或长按桌面空白处手动添加）
5. 需要不熄屏时：功能列表 →「不自动熄屏」→ 打开开关 → 首次允许「显示在其他应用上层」，返回后自动开启。可选允许通知，方便在通知栏关闭。

## 「不自动熄屏」的行为与限制

- 常亮只使用一个透明小窗口，设置 `FLAG_KEEP_SCREEN_ON | FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE`。不持有屏幕唤醒锁、不修改系统亮度、不叠加全屏黑色遮罩，也不读取屏幕或其它应用的触摸。
- 需要「显示在其他应用上层」权限；缺权限时明确显示待授权，窗口挂载成功才显示已开启。授权返回后自动继续用户尚未取消的开启请求。
- 开启期间运行前台服务，通知中可一键关闭。手动锁屏时移除窗口并暂停，解锁后恢复；系统安全页面也可能隐藏悬浮窗。
- 开关意图保存在本机；系统重启服务、手机开机、覆盖安装或重新进入应用时会尝试恢复。系统强行停止和厂商后台限制可能阻止恢复，需要重新打开应用。
- 不申请精确闹钟权限、不周期唤醒进程。普通进程被杀时来不及发送最后一次状态，桌面显示可能暂时停留在旧值，下一次点击或刷新会同步。
- 1×1 小部件正常时直接切换；缺权限或失败时用 Activity PendingIntent 打开功能页，避免通过广播间接启动页面。
- 长时间常亮会增加耗电；关闭后立即移除窗口，恢复系统的熄屏行为。

## 「不自动锁屏」：保留系统闲置变暗

- 新增独立的 1×1「不自动锁屏」小部件及功能页，点击切换，通知中也可关闭。
- 使用前台服务持有 `SCREEN_DIM_WAKE_LOCK`：用户正常操作时由系统管理亮度，闲置后系统仍可变暗，暗亮后阻止自动熄屏进入锁屏。不修改系统亮度、自动亮度模式或熄屏时间，不使用悬浮窗，也不定时模拟触摸。
- 本功能与「不自动熄屏」互斥：开启其中一个会关闭另一个，避免常亮窗口抑制闲置变暗。
- 按电源键仍可手动锁屏，屏幕关闭时释放唤醒锁；手动解锁后恢复。不会绕过密码、指纹或已有锁屏，也不会主动唤醒屏幕。
- `SCREEN_DIM_WAKE_LOCK` 是已弃用的 Android 接口，普通应用没有替代的全局「仅禁自动锁屏且保留闲置变暗」接口。设备必须支持此唤醒锁；厂商电源策略、设备管理策略和后台清理仍可能使效果中断，需要在目标手机验证。
- 服务停止时立即释放；手机重启、覆盖安装、系统重启服务或重新打开应用时按用户意图尝试恢复。长期开启会增加耗电。
- 真机验收：关闭旧常亮功能，确认系统启用了自动锁屏；开启新功能后停止操作，观察原有变暗阶段仍发生，超过熄屏时间后仍保持暗亮；触摸恢复正常亮度；电源键可正常锁屏，解锁后恢复；关闭新功能后系统重新自动熄屏锁屏。

## 常见打包报错

| 报错 | 原因 / 处理 |
|---|---|
| `SDK location not found` | 没有 Android SDK，或没写 `local.properties` 的 `sdk.dir`；用 Android Studio 打开一次会自动生成 |
| `Unsupported class file major version` | JDK 版本太新/太旧，用 Android Studio 自带 JDK 17 |
| `Could not resolve androidx.glance...` | 网络/代理问题，检查 Gradle 是否能访问 `google()` 仓库 |
| `minCompileSdk (34) specified by ...` | `compileSdk` 必须 ≥ 34，本项目已设为 35 |
| 小部件面板里找不到它 | 确认 Manifest 里 `receiver exported="true"` 且 `meta-data` 指向对应的 `@xml/*_widget_info` |
| 小部件显示「—」 | 权限未开或该机型不允许读取；去 App 内权限页重新检测 |
| 开启后没有常驻通知 | Android 13+ 未授予通知权限；功能页里有「允许通知」入口 |
