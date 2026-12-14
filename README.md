# 小部件盒子 WidgetBox（V1.4 · 流量查看 + 屏幕常亮 + 不锁屏 + 古诗词）

一个 Android 桌面小部件 App，各功能独立成页：

| 功能 | 尺寸 | 说明 |
| --- | --- | --- |
| 流量查看 | 2×1 | 本月「剩余流量 / 已用流量」，背景可选黑 / 白 / 透明 / 跟随系统 |
| 屏幕常亮 | 1×1 | 点一下保持屏幕点亮，再点恢复系统熄屏；支持手动锁屏 |
| 不锁屏 | 1×1 | 保留系统闲置变暗，阻止屏幕因闲置自动熄屏锁屏；支持手动锁屏 |
| 每日诗词 | 4~5 列 × 2~4 行 | 每天随机一首古诗词，可按作者/朝代/类型多选筛选；正文可滚动、可收藏、可跳转原文；背景独立五态（黑/白/跟随系统/半透明/无色）；字号 80%~300% 与文字颜色可调（预设色 + 色盘自定义，配置页带实时预览） |
| 诗词名句 | 4~5 列 × 1 行 | 每天一句经典名句，点击跳转出处 |

- 技术栈：Kotlin + Jetpack Glance（小部件）+ Jetpack Compose（App 页面）+ DataStore（本地配置）+ jsoup（诗词页面解析）+ WorkManager（每日换诗）
- 流量数据：系统 `NetworkStatsManager` 按计费周期汇总移动数据（需“使用情况访问”权限，用户手动授权一次）
- 屏幕常亮：前台服务挂载 1×1 透明窗口，通过 `FLAG_KEEP_SCREEN_ON` 保持屏幕点亮；不持有唤醒锁、不修改亮度，常驻通知支持一键关闭
- 不锁屏：前台服务持有 `SCREEN_DIM_WAKE_LOCK`，允许系统闲置变暗但不自动熄屏锁屏；小米 / 红米 / POCO 额外挂一个不可见的兼容窗口防止后台唤醒锁被系统禁用
- 古诗词：运行时抓取 [古诗词网](https://www.gushici.net/) 列表页（每标签 1 页、单轮封顶 8 个请求，当天缓存）；0 点自动换诗/换句；收藏与离线降级均在本地完成
- 「屏幕常亮」与「不锁屏」互斥：开启其中一个会关闭另一个
- 无账号、不上传任何用户数据；古诗词部件仅访问古诗词网抓取展示内容

## 目录结构

```
AndWidget/
├── settings.gradle.kts          工程设置（模块、仓库）
├── build.gradle.kts             插件版本（AGP 8.5.2 / Kotlin 2.0.21）
├── gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
└── app/
    ├── build.gradle.kts         依赖与编译配置（compileSdk 35 / targetSdk 34 / minSdk 26，versionName 1.4.0）
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml           权限、Activity、五个小部件 Receiver、两个常驻服务、FileProvider
        │   ├── java/com/widgetbox/app/
        │   │   ├── MainActivity.kt           唯一的 Activity，承载 Compose
        │   │   ├── WidgetBoxApplication.kt   进程级入口：深浅色切换时刷新小部件
        │   │   ├── data/
        │   │   │   ├── WidgetStyle.kt        四种背景样式（黑/白/透明/跟随系统）
        │   │   │   ├── WidgetSettings.kt     DataStore 配置（套餐、周期、样式）
        │   │   │   ├── UsagePeriod.kt        计费周期起止时间计算
        │   │   │   └── TrafficRepository.kt  读系统流量 + 权限判断
        │   │   ├── service/
        │   │   │   ├── KeepScreenController.kt   屏幕常亮：开关、权限和状态的统一入口
        │   │   │   ├── KeepScreenService.kt      屏幕常亮：前台通知、锁屏暂停和解锁恢复
        │   │   │   ├── KeepUnlockedController.kt 不锁屏：开关与状态的统一入口
        │   │   │   ├── KeepUnlockedService.kt    不锁屏：暗屏唤醒锁 + 厂商兼容窗口
        │   │   │   ├── ScreenOnOverlay.kt        1×1 透明窗口（常亮 / 兼容两种用途）
        │   │   │   └── BootReceiver.kt           开机和覆盖安装后尽力恢复两个功能的开关
        │   │   ├── widget/
        │   │   │   ├── TrafficWidget.kt          2×1 流量小部件界面（Glance）
        │   │   │   ├── TrafficWidgetReceiver.kt
        │   │   │   ├── KeepScreenWidget.kt       1×1 屏幕常亮开关小部件
        │   │   │   ├── KeepScreenWidgetReceiver.kt
        │   │   │   ├── ToggleKeepScreenAction.kt 小部件点击 → 开/关常亮服务
        │   │   │   ├── KeepUnlockedWidget.kt     1×1 不锁屏开关小部件
        │   │   │   ├── KeepUnlockedWidgetReceiver.kt
        │   │   │   ├── ToggleKeepUnlockedAction.kt
        │   │   │   ├── WidgetRefresh.kt          三个小部件的统一刷新入口
        │   │   │   ├── WidgetPalette.kt          各背景的文字/进度条配色 + 共用背景
        │   │   │   ├── SystemTheme.kt            读系统深色模式（ui_night_mode + Configuration）
        │   │   │   ├── ThemeState.kt             记录上次渲染时的深浅色，避免白刷
        │   │   │   ├── ThemeJobScheduler.kt      15 分钟周期任务，兜底检查深浅色变化
        │   │   │   ├── NightModeJobService.kt
        │   │   │   ├── ThemeChangeReceiver.kt    静态广播兜底（多数 ROM 收不到，见说明）
        │   │   │   ├── WallpaperTone.kt          判断壁纸明暗，决定字色与薄雾深浅
        │   │   │   └── UsageFormat.kt            字节 → GB/MB 格式化（数值与单位分开返回）
        │   │   └── ui/
        │   │       ├── AppNav.kt                 导航与路由（默认进功能列表）
        │   │       ├── WidgetViewModel.kt        共享状态：配置 + 统计结果 + 常亮开关
        │   │       ├── FeatureListScreen.kt      首页：功能列表 + 公共设置（背景样式）
        │   │       ├── TrafficScreen.kt          流量查看：预览 + 数据 + 套餐/周期设置
        │   │       ├── KeepScreenScreen.kt       屏幕常亮：开关 + 说明
        │   │       ├── KeepUnlockedScreen.kt     不锁屏：开关 + 说明
        │   │       ├── PermissionScreen.kt       权限引导页
        │   │       ├── AboutScreen.kt            关于/帮助
        │   │       ├── components/StyleSelector.kt   公共背景样式选择器
        │   │       ├── components/WidgetPreview.kt   所见即所得预览
        │   │       ├── components/OnResumeEffect.kt  回到前台时重新检测
        │   │       ├── components/PinWidget.kt       「添加到桌面」统一回执逻辑
        │   │       └── theme/Theme.kt            深/浅两套极简配色
        │   └── res/
        │       ├── drawable/widget_bg_black.xml      黑色圆角背景（16dp 圆角）
        │       ├── drawable/widget_bg_white.xml      白色圆角背景
        │       ├── drawable/widget_bg_trans_dark.xml 透明样式·深色壁纸的极淡黑雾
        │       ├── drawable/widget_bg_trans_light.xml透明样式·浅色壁纸的极淡白雾
        │       ├── drawable/ic_keep_screen.xml       太阳图标（运行时染成琥珀/灰色）
        │       ├── drawable/ic_keep_unlocked.xml     开锁图标
        │       ├── drawable/ic_launcher_foreground.xml
        │       ├── layout/widget_preview.xml         流量小部件面板缩略图
        │       ├── layout/keep_screen_preview.xml    屏幕常亮 1×1 面板缩略图
        │       ├── layout/keep_unlocked_preview.xml  不锁屏 1×1 面板缩略图
        │       ├── mipmap-anydpi-v26/ic_launcher*.xml
        │       ├── values/{strings,keep_unlocked_strings,colors,themes}.xml
        │       ├── xml/traffic_widget_info.xml       2×1 尺寸与刷新周期声明
        │       ├── xml/keep_screen_widget_info.xml   1×1 尺寸声明
        │       └── xml/keep_unlocked_widget_info.xml 1×1 尺寸声明
        └── test/java/com/widgetbox/app/service/
            ├── KeepScreenTest.kt      常亮开关 / 权限 / 唤醒锁 / 恢复路径（Robolectric，7 项）
            └── KeepUnlockedTest.kt    不锁屏唤醒锁 / 兼容窗口 / 暂停恢复（11 项）
```

古诗词功能（v1.4 新增）的源码位置：

- `app/src/main/java/com/widgetbox/app/poem/`：抓取客户端（`GushiciClient`）、四种页面解析（`GushiciParser`）、筛选池构建（`PoemPoolService` + `PoolFilter`）、随机抽取（`RollingSelector`）、每日调度（`DaySchedule` + `DailyContentWorker`）、今日内容状态机（`PoemContentUpdater`）、诗词 DataStore（`PoemRepository`）、五态背景（`PoemStyle`）、宣纸分享图（`ShareCardRenderer`）、内置名单（`PoemCatalog`）
- `app/src/main/java/com/widgetbox/app/widget/`：`PoemWidget` / `MingjuWidget` 及接收器、`PoemActions`（星标/换一首/换一句）、`PoemPalette`（五态配色）
- `app/src/main/java/com/widgetbox/app/ui/`：`PoetryScreen`（筛选/背景/文字样式/状态/收藏入口）、`PoetryFavoritesScreen`、`PoetryShareScreen`、`PoemViewModel`、`components/PoemWidgetPreview`（部件效果预览 + 文字颜色选择器）、`components/PoemColorPicker`（色盘）
- `app/src/test/java/com/widgetbox/app/poem/`：解析（4 个 HTML fixture）、交集语义、抽取去重、跨日边界、请求预算、内容状态机、DataStore 往返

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

# 跑单元测试（Robolectric）
./gradlew :app:testDebugUnitTest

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
| 跟随系统 | 深色 → 黑卡，浅色 → 白卡 | 文字/进度条配色整套跟着换，三个小部件共用同一份样式设置 |

1×1 的两个开关部件（屏幕常亮 / 不锁屏）共用同一套背景：图标 20dp + 标题 11sp + 状态 9sp；开启时图标与标题变成琥珀色（黑卡 `#FFC24D` / 白卡 `#C97600`），关闭时是常规文字色。

**华为桌面高度对齐**：EMUI 14 会把 1 列部件铺到整格（实测 1×1 宿主约 68.7×100.4dp），而同一行的 2×1 部件按标准公式留边（约 130.4×92.1dp），三个部件并排时 1×1 的卡片上下各多出约 4dp。默认桌面是华为桌面（`com.huawei.android.launcher`）时，两个 1×1 部件把卡片上下各内缩 4dp（`tileVerticalInset`），与流量部件等高；其他桌面（1×1 与 2×1 宿主高度一致）不受影响。provider 元数据改不动这个差异：实测 `resizeMode`、`targetCellWidth` 均不影响 EMUI 的 1 列默认尺寸，`LocalSize` 在 EMUI 上只返回 provider 最小值（40×40dp）而非真实宿主尺寸。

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
3. 在首页「公共设置」里选背景样式（三个小部件共用，点选即生效）；返回「流量查看」页，填套餐总量（如 20 GB）和起始日 → 保存
4. 点「添加到桌面」（或长按桌面空白处手动添加）
5. 需要屏幕常亮时：功能列表 →「屏幕常亮」→ 打开开关 → 首次允许「显示在其他应用上层」，返回后自动开启。可选允许通知，方便在通知栏关闭。
6. 需要不锁屏时：功能列表 →「不锁屏」→ 打开开关。小米 / 红米 / POCO 首次还需允许「显示在其他应用上层」（兼容窗口用），其他机型直接开启。
7. 两个开关功能互斥：开一个会关掉另一个。三个部件都可以在对应功能页一键添加到桌面。

## 「屏幕常亮」的行为与限制

- 常亮使用一个 1×1 透明小窗口（`TYPE_APPLICATION_OVERLAY`），设置 `FLAG_KEEP_SCREEN_ON | FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE`，窗口透明度 0.01 保证系统不把它当完全不可见。小米 / 华为等系统不采信后台应用窗口的常亮标记，因此亮屏解锁期间同时持有 `SCREEN_BRIGHT_WAKE_LOCK` 兜底（锁屏立即释放）。不修改系统亮度、不叠加全屏遮罩，也不读取屏幕或其它应用的触摸。
- 需要「显示在其他应用上层」权限；缺权限时明确显示待授权，窗口挂载成功才显示已开启。前台服务同时监听该权限的 AppOps 变化，授权返回后自动继续用户尚未取消的开启请求。
- 开启期间运行前台服务，通知渠道「屏幕常亮」，通知中可一键关闭。手动锁屏（`ACTION_SCREEN_OFF`）时移除窗口、释放唤醒锁并暂停，解锁（`ACTION_SCREEN_ON` / `ACTION_USER_PRESENT`）后恢复。接收器显式注册为 EXPORTED：华为等 ROM 的解锁广播由 SystemUI 发出，NOT_EXPORTED 的动态接收器会被拒绝投递。若解锁广播仍因厂商后台限制丢失，状态停留在「已暂停」，打开 App 或点通知会重新武装。
- 开关意图保存在本机；开机、覆盖安装、系统重启服务或重新进入应用时会尝试恢复。系统强行停止和厂商后台限制可能阻止恢复，需要重新打开应用。
- 不申请精确闹钟权限、不周期唤醒进程。普通进程被杀时来不及发送最后一次状态，桌面显示可能暂时停留在旧值，下一次点击或刷新会同步。
- 1×1 小部件正常时直接切换；缺权限或失败时用 Activity PendingIntent 打开功能页，避免通过广播间接启动页面。
- 与「不锁屏」互斥：开启屏幕常亮会关闭不锁屏，反之亦然，避免常亮窗口抑制系统闲置变暗。
- 长时间常亮会增加耗电；关闭后立即移除窗口，恢复系统的熄屏行为。

## 「不锁屏」的行为与限制

- 使用前台服务持有 `SCREEN_DIM_WAKE_LOCK`：用户正常操作时由系统管理亮度，闲置后系统仍可变暗，暗亮后阻止自动熄屏进入锁屏。不修改系统亮度、自动亮度模式或熄屏时间，不模拟触摸，也不主动唤醒屏幕。
- 小米 / 红米 / POCO 上额外挂一个 1 像素、透明、不可触摸、不带 `FLAG_KEEP_SCREEN_ON` 的兼容窗口：这些 ROM 会对没有可见窗口的后台应用禁用屏幕唤醒锁（实测 Xiaomi Android 17），窗口可见性可让唤醒锁在后台保持生效。此类机型需要「显示在其他应用上层」权限。
- Android 13+ 通过 `WakeLock.setStateListener` 监听唤醒锁是否被系统禁用；被禁用或兼容窗口被移除时状态变为「受系统限制」，通知同步提示“当前仍可能自动锁屏”。
- 按电源键仍可手动锁屏，屏幕关闭时释放唤醒锁；手动解锁后恢复。不会绕过密码、指纹或已有锁屏，也不会主动唤醒屏幕。不会在锁屏界面上保持不锁屏。
- `SCREEN_DIM_WAKE_LOCK` 是已弃用的 Android 接口，普通应用没有替代的全局「仅禁自动锁屏且保留闲置变暗」接口。设备必须支持此唤醒锁；厂商电源策略、设备管理策略和后台清理仍可能使效果中断，需要在目标手机验证。
- 服务停止时立即释放；手机重启、覆盖安装、系统重启服务或重新打开应用时按用户意图尝试恢复。长期开启会增加耗电。
- 与「屏幕常亮」互斥，避免常亮窗口阻止系统闲置变暗。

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

## 真机验证

- Xiaomi 25053RT47C（Android 17 / HyperOS 4.0）：不锁屏的后台保持、闲置变暗、电源键锁屏、解锁恢复、关闭后恢复自动锁屏均已验收；屏幕常亮验证过常亮、手动锁屏与恢复。
- 华为 JAD-AL00（Android 12 / EMUI）：三个部件的一键添加、流量显示、屏幕常亮的前台/后台常亮、电源键暂停与解锁恢复、不锁屏的后台变暗、互斥与覆盖安装恢复均通过；期间发现并修复了解锁广播被 SystemUI 拦截、PAUSED 无法重新武装、后台常亮标记不被采信三个问题（修复说明见 `device-test-report.md`）。
- 完整记录与证据（截图、dumpsys 采样）见 `device-test-report.md` 与 `test-evidence/`。
