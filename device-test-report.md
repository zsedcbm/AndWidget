# 真机验证记录

## 每日诗词部件：红米 25053RT47C 正文不显示修复（2026-12-15）

- 红米设备：Redmi 25053RT47C，Android 17 / SDK 37，HyperOS 4.0（V816），1280×2772 / 520dpi；桌面为 `com.miui.home`。
- 现象：诗词部件仅显示题名、朝代·作者与三个图标，正文区域空白；DataStore 中 `poem_today` 的 `lines` 正常存在。
- 根因：HyperOS 桌面用 Flutter 自定义渲染 RemoteViews，`LazyColumn` 直接携带 `defaultWeight()`（生成的 `glance_list_wrapwidth_expandheight` 为 ListView `height=0dp + weight=1`）时高度塌为 0；ListView 适配器本身可正常渲染。
- 修复：`PoemWidget` 中用外层 `Box(defaultWeight)` 承接权重，`LazyColumn` 改为 `fillMaxSize()` 填满 Box（`PoemWidget.kt:220`）。
- 红米验证：`:app:testDebugUnitTest :app:assembleDebug` 通过；真机覆盖安装后短诗（《绝句》）正文正常显示，长诗（《卖炭翁》10 句）正文可滚动查看全文；刷新换诗与收藏星标操作正常。
- 华为回连复测（华为 JAD-AL00，Android 12 / SDK 31，1228×2700 / 540dpi，EMUI 14.0.1.421）：原桌面无诗词部件，经应用内「添加」重新固定后，覆盖安装修复版渲染正常——题名/朝代·作者/正文完整，右侧滚动条可见；刷新按钮换诗成功（《春望》→《琵琶行 / 琵琶引》45 句），长诗可在部件内滑动查看后续诗句；原有名句部件显示不受影响。

---

## 古诗词部件：华为 JAD-AL00 v1.4.0（2026-12-14 15:34–15:45）

### 环境

- 设备：华为 JAD-AL00，Android 12 / SDK 31，1228×2700 / 540dpi；EMUI 桌面 14.0.1.421。
- APK：versionName 1.4.0 / versionCode 10（debug），覆盖安装于 1.3.0 之上；`INTERNET` 为普通权限，无需手动授予。
- 构建：`./gradlew :app:testDebugUnitTest :app:assembleDebug` 成功；本地回归 56 项全绿（新增诗词相关 31 项：解析 ×5、交集 ×6、抽取 ×5、跨日 ×5、请求预算 ×6、内容状态机 ×4）。
- 数据源实测：仅访问 `www.gushici.net`（Cloudflare 正常放行移动 UA），未出现挑战页。

### 验证项与证据

| 验收项 | 结果与证据 |
| --- | --- |
| 首页入口 | 「古诗词 4×2~4×4 · 名句 4×1」卡片正常，点击进入诗词功能页。见 `poem-widget/home-entry.png`。 |
| 诗词功能页 | 部件添加入口、三组筛选（作者 0/8、朝代不限、类型 0/8）、五态背景、抓取状态、收藏入口均正常渲染。见 `poem-widget/poetry-page-top.png`。 |
| 真实抓取链路 | 强制运行 WorkManager 每日任务（`cmd jobscheduler run -f`）：DataStore 写入 10 首筛选池、今日诗词=桃花源记（魏晋·陶渊明）、今日名句=苏轼《念奴娇·赤壁怀古》句；无失败标记；任务自续约到次日 00:05（latency +8h38m）。页面状态卡同步显示「筛选池 10 首 / 上次抓取 12月14日 15:35 / 今日诗词」。见 `poem-widget/poetry-page-status.png`。 |
| 诗词部件添加 | 应用内「添加」→ 华为桌面确认框（每日诗词 4×2）→ 落库渲染。见 `poem-widget/pin-dialog-poem.png`。 |
| 部件渲染 | 题名、朝代·作者、正文（段落分行）、收藏/刷新/链接三按钮；正文超长时出现滚动条并可手动滑动（月下独酌四首场景）。见 `poem-widget/filter-libai-widget.png`。 |
| 收藏星标 | 点击后星标点亮为金色实心，DataStore 收藏表写入对应诗词快照。见 `poem-widget/widget-favorited.png`。 |
| 刷新换一首 | 点击刷新：桃花源记 → 陋室铭（唐代·刘禹锡），星标按新诗 URL 正确回空心。见 `poem-widget/widget-refreshed.png`。 |
| 链接按钮 | 点击打开系统浏览器到对应诗词详情页（`com.huawei.browser/.BrowserMainActivity` 前台）。 |
| 尺寸调整 | 长按出现上下拖拽手柄（resizeMode=vertical 生效），拖拽后布局随高度扩展为大尺寸。见 `poem-widget/widget-resized-4x4.png`。 |
| 名句部件 | 应用内添加 → 4×1 卡片显示今日名句 + 作者《出处》 + 刷新按钮。见 `poem-widget/mingju-widget.png`。 |
| 名句换一句 | 点击刷新：羽扇纶巾句 → 烹羊宰牛且为乐句（李白《将进酒》），最近记录同步追加，去重生效。 |
| 名句点击 | 点名句正文 → 系统浏览器打开站点名句详情页。 |
| 筛选联动 | 作者=李白 → 保存并应用 → 立即重抓李白标签页，今日诗词换成《月下独酌四首》，部件同步。见 `poem-widget/filter-author-chips.png`、`poem-widget/filter-libai-widget.png`。 |
| 收藏列表 | 「我的收藏 2 首」→ 列表显示陋室铭/桃花源记（标题、朝代·作者、摘要、取消收藏星标）。见 `poem-widget/favorites-list.png`。 |
| 宣纸分享图 | 点击收藏条目 → 预览页渲染 1080px 宣纸长图（米色纸底、内框细线、衬线题名、朝代·作者、完整正文、落款「小部件盒子 · 古诗词」、红底「诗」印章）。见 `poem-widget/share-preview.png`。 |
| 系统分享 | 点「分享图片」→ 华为分享面板，PNG 388KB 预览正常。见 `poem-widget/share-sheet.png`。 |
| 背景·半透明 | 选中后半透明黑卡（45%）透出壁纸，白字可读。见 `poem-widget/style-semi.png`。 |
| 背景·无色 | 选中后无底色、文字直接浮在壁纸上；星标/收藏状态保持。见 `poem-widget/style-none.png`。 |

### 现场状态与限制

- 设备保留：桌面一个诗词部件（4×4）+ 名句部件；诗词专属背景=半透明；筛选=李白；收藏 2 首。均为本次验证现场状态。
- 布局微调复验（同日 15:52，v1.4.0 二次构建）：
  - 大尺寸（高 ≥3 行）标题/作者/正文居中显示，4×2 仍左对齐。见 `poem-widget/layout-centered-mingju-right.png`。
  - 名句部件作者《出处》改为靠右对齐。见同图。
  - 诗词部件宽度可调范围改为 4~5 列：长按后左右横向拖拽手柄出现；本机 EMUI 为 4 列网格，现场只能验证到满宽 4 列，5 列需 5 列网格的桌面。见 `poem-widget/resize-handles-horizontal.png`。
  - 名句部件同步支持横向拉伸至 5 列（`resizeMode=horizontal`，高度锁定 1 行）：长按后仅左右两侧出现拖拽手柄、上下无手柄，配置生效。同上 4 列网格限制。见 `poem-widget/resize-handles-mingju-horizontal.png`。
  - 文字样式区（同日 16:08–16:12，v1.4.0 三次构建）：配置页「专属背景」下方新增「文字样式」卡片——4×3 效果预览按今日诗词实时渲染；字号滑杆拖到 140% 预览同步放大、松手持久化；点选鎏金/竹青后预览与桌面两个部件同步变色（星标保持金色点缀）；切颜色/字号不触发换诗（今日诗词保持《渡荆门送别》）。见 `poem-widget/text-style-section.png`、`text-style-scale-140.png`、`text-style-gold.png`、`text-style-celadon-widget.png`。恢复默认（跟随背景 + 100%）后部件为常态自适应配色。见 `text-style-default-widget.png`。
  - 测试期间误触「立即重新抓取」（poem_now 任务 16:10 重抓 10 首池并重抽为《黄鹤楼送孟浩然之广陵》，名句不受影响），属刷新按钮正常语义；文字样式操作不会换诗已单独复验。
  - 字号档位与色盘（同日 16:20–16:25，v1.4.0 四次构建）：字号滑杆改为档位吸附（80%~150% 每 10% + 200/250/300%），300% 档预览只显 2 行、部件标题/正文显著放大且正文仍可滚动；文字颜色新增「纯白」预设与彩虹「自定义」入口，色盘（饱和度/明度方块 + 色相条 + HEX 显示）选色 #2E26EB 后预览与桌面部件同步变蓝。验证后恢复为跟随背景 + 150%。见 `poem-widget/text-style-v2-options.png`、`text-style-scale-300.png`、`text-style-color-panel.png`、`text-style-custom-blue.png`、`text-style-widget-300-custom.png`。
- 未覆盖（需人工补充）：
  - 真实 0 点跨天换诗（已通过强制任务与过期 dayKey 逻辑验证，但未跨真实午夜等待）；
  - 断网/风控降级路径（代码路径与单测覆盖，本轮未切飞行模式）；
  - `黑色/白色/跟随系统` 三态本轮未逐一切换（与旧部件同机制）；
  - 多诗词部件同屏同步（仅单实例验证）；
  - 空交集提示（需窄筛选组合）。
- 发现并确认的点：华为桌面初始放置的部件高度偏大（4×2 声明下宿主给的高度大于 110dp），部件按 SizeMode 取最近档位渲染，正常。

---

## 新机验证：华为 JAD-AL00（2026-12-14 13:55–14:15）

### 环境

- 设备：华为 JAD-AL00，Android 12 / SDK 31，1228×2700 / 540dpi；EMUI 桌面 14.0.1.421。
- APK：versionName 1.3.0 / versionCode 9，覆盖安装；`GET_USAGE_STATS` 与 `SYSTEM_ALERT_WINDOW` 通过 `appops` 授予。
- 系统原始熄屏时间 30000ms，充电不休眠关闭（`stay_on_while_plugged_in=0`、`mStayOn=false`），测试未修改。
- 部件通过应用内「添加到桌面」逐一固定，华为桌面弹出确认框并正常落库。

### 发现并修复的问题

1. **解锁广播被系统拒绝**：日志 `Permission Denial: broadcasting ... USER_PRESENT ... requires com.widgetbox.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`。此 ROM 的 `USER_PRESENT` 由 SystemUI 发出，而两个服务的接收器注册为 `RECEIVER_NOT_EXPORTED`，解锁后永远收不到恢复信号。修复：两个服务的屏幕广播接收器改为 `RECEIVER_EXPORTED`（只处理 SCREEN_OFF / SCREEN_ON / USER_PRESENT 三个固定 action）。
2. **暂停状态无法重新武装**：解锁广播丢失或回到前台时，`KeepScreenController.start` / `KeepUnlockedController.start` 因 `requested=true` 直接早退，状态永远停在「已暂停」。修复：`PAUSED` 状态下允许重新启动服务恢复窗口/唤醒锁，并补充两项回归测试。
3. **后台常亮失效**：EMUI 不采信后台应用悬浮窗的 `FLAG_KEEP_SCREEN_ON`——窗口已挂载、屏幕仍在 30s 系统超时后熄灭（`Going to sleep due to timeout`）。修复：屏幕常亮在亮屏解锁期间补持 `SCREEN_BRIGHT_WAKE_LOCK`，锁屏立即释放；不锁屏的 `SCREEN_DIM_WAKE_LOCK` 实测本就被系统采信，无需额外处理。

### 测试结果（修复后的安装包）

| 验收项 | 结果与证据 |
| --- | --- |
| 本地回归 | 18 项全部通过：KeepScreenTest 7 项、KeepUnlockedTest 11 项（含新增 PAUSED 重新武装、常亮唤醒锁获取/释放断言）。 |
| 构建 | `:app:testDebugUnitTest :app:assembleDebug` 成功，BUILD SUCCESSFUL。 |
| 三个部件添加 | 应用内一键添加均弹出华为确认框并成功落库；桌面渲染正常（流量 2×1、屏幕常亮 1×1、不锁屏 1×1）。见 `hw-home-all-widgets.png`。 |
| 流量查看 | 权限页不再出现（appops 已授），显示「本月剩余 20.0 GB / 已用 0 MB」，统计区间 12月1日–12月31日；点部件直达流量页。见 `hw-traffic-page.png`、`hw-traffic-widget-tap.png`。 |
| 屏幕常亮（前台） | 开关开启后静置 45s（超时 30s）仍 `mWakefulness=Awake`、`mScreenState=ON`。 |
| 屏幕常亮（后台） | 桌面静置 45s：窗口 + `SCREEN_BRIGHT_WAKE_LOCK` 持续 ACQ，屏幕保持 ON。见 `hw-fix-keepscreen-bg-45s.png`。 |
| 屏幕常亮（锁屏/解锁） | 电源键后窗口移除、唤醒锁释放、状态暂停；解锁后窗口重新挂载、唤醒锁重新 ACQ、屏幕保持点亮。见 `hw-fix-keepscreen-resume.png`。 |
| 不锁屏（后台变暗） | 桌面静置 40s：`mBrightnessReason=automatic [ dim ]`、`mWakefulness=Awake`，不熄屏不锁屏。见 `hw-fix-keepunlocked-dim.png`。 |
| 不锁屏（锁屏/解锁） | 电源键后释放 `SCREEN_DIM_WAKE_LOCK`；解锁后不打开应用即重新 ACQ。见 `hw-fix-keepunlocked-resume.png`。 |
| 互斥 | 桌面先开屏幕常亮再开不锁屏，前者自动关闭、其唤醒锁释放；反向同样成立。 |
| 覆盖安装恢复 | 升级安装后 `MY_PACKAGE_REPLACED` 按持久化意图自动恢复不锁屏（新进程重新持有暗屏锁）。 |
| 现场恢复 | 测试结束两个功能均关闭，无唤醒锁与悬浮窗残留；`screen_off_timeout` 保持 30000ms。 |

### 限制

- 本轮覆盖单台华为设备与上述时长；重启后恢复、系统强杀、其他 ROM 仍需相应验证。
- 流量统计显示 0 MB 与系统记录一致（测试机当期无移动数据用量），未构造流量消耗场景。
- 华为首次开启功能时会弹系统级通知授权框，允许后常驻通知才可见。

---

## 不自动锁屏：小米验收（2026-12-14 10:32–11:09）

本轮当前构建已通过所连接 Xiaomi 25053RT47C（Android 17 / SDK 37 / OS4.0）核心验收。下方 09:xx 的失败结论保留为修复前历史，不代表当前安装版本。

### 根因和修复

- 原安装版本在 Activity 退到桌面后约 20 秒，SCREEN_DIM_WAKE_LOCK 被系统置为 DISABLED，尽管前台服务存活、WAKE_LOCK 已获准；原复现脚本本轮再次返回 `FAIL: background screen wake lock DISABLED`。
- 工作区已有针对 Xiaomi / Redmi / POCO 的透明兼容窗口实现，但尚未形成可构建、完整释放的版本。补齐首页 RESTRICTED / NEED_PERMISSION 分支，修复编译错误；在暂停、停止和销毁路径移除兼容窗口，两个新增回归测试先失败、修复后通过。
- 当前组合为 1×1 不接收触摸、不获取焦点的透明窗口，加 SCREEN_DIM_WAKE_LOCK；窗口没有 FLAG_KEEP_SCREEN_ON，也不覆盖亮度。不修改屏幕超时，不模拟用户活动，不唤醒设备或绕过安全锁屏。
- 补齐权限引导，修正“无需悬浮窗权限”的说明。此设备已有悬浮窗权限，本轮未修改授权。
- 原版与修复版的真机差异支持“后台窗口可见性参与厂商屏幕唤醒锁限制”这一判断；没有把它泛化为所有 Android 或所有厂商的规则，也没有声称已定位厂商私有源码。

### 测试结果

| 验收项 | 结果与证据 |
| --- | --- |
| 本地回归 | 16 项通过：KeepUnlockedTest 10 项、KeepScreenTest 6 项；新增停止/手动锁屏/销毁时移除兼容窗口与解锁恢复断言；窗口标志不含常亮、不覆盖亮度。 |
| 构建和检查 | `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug` 成功；Lint 无错误，26 条警告、1 条信息；`git diff --check` 通过。 |
| 桌面后台闲置 | 10:54:24–10:55:29 共 13 次采样；最后用户活动时间固定 215925661，最终闲置 64514ms，超过原有 30000ms 超时；锁保持 ACQ，未 DISABLED，屏幕始终 Awake / ON。见 [后台证据](test-evidence/fixed-background.txt)。 |
| 系统闲置变暗 | 从 BRIGHT 进入 DIM；约 21 秒起 `mBrightnessReason=automatic [ dim ]`、`mScreenState=ON`，后续持续。采样仅只读，没有重置用户活动时间。 |
| 独立电源键锁屏 | 10:55:55 从 Awake / 有效锁 / 未锁屏状态发送 KEYCODE_POWER；3 秒后 Dozing、`mLastSleepReason=power_button`、Keyguard showing=true；唤醒锁和兼容窗口均消失，后续 8 秒未自行唤醒。见 [手动锁屏证据](test-evidence/fixed-manual-lock.txt)。 |
| 解锁恢复 | 用户正常解锁后，不打开应用即重新持有有效暗屏锁。见 [解锁恢复证据](test-evidence/fixed-unlock-resume.txt)。 |
| 关闭恢复自动锁屏 | 通过应用开关确认 desired_on=false，返回桌面后无输入。用户活动时间固定 216306943，先 DIM，随后在 216336943 因 timeout 休眠，恰差 30000ms；Keyguard showing=true，最后屏幕 OFF；服务、兼容窗口、唤醒锁均无残留。见 [关闭闲置证据](test-evidence/fixed-off-idle.txt)。 |

关闭测试最初两次点击未使持久化开关关闭，均判为无效样本，不作为验收。脚本现会核对持久化状态，并在首次触摸只解除 DIM 时受控重试，确认关闭后才开始无输入采样。首次安装后等待解锁超时的一轮也未进入验收，随后正常解锁重跑通过。

### 现场恢复

本轮入口基线与更早 09:xx 测试不同：不自动锁屏 desired_on=true、不自动熄屏 desired_on=false、设备安全锁屏。已通过应用界面恢复原开关，并将设备重新置于安全锁屏。最终审计确认无暗屏唤醒锁和兼容窗口残留，保留暂停的前台服务以在下次正常解锁恢复功能。

系统 screen_off_timeout=30000、screen_brightness_mode=1、stay_on_while_plugged_in=0、SYSTEM_ALERT_WINDOW=allow 均保持原值。修复后的 debug APK 保留在手机上。见 [入口基线](test-evidence/session-baseline.txt)、[最终恢复审计](test-evidence/session-restored.txt)。本轮未重置或覆盖既有未提交工作，未加入临时 DEBUG 日志。

### 复测命令

```powershell
# 正常解锁手机后执行；脚本不会绕过安全锁屏
& .\test-evidence\repro-background.ps1 -OutputName fixed-background.txt -Samples 12 -RequireDimming
& .\test-evidence\verify-manual-lock.ps1
# 再正常解锁，确认恢复后执行
& .\test-evidence\verify-off-idle.ps1
```

本轮真机验收覆盖此台设备和上述时长；其他 ROM、撤销权限、长时间后台或系统强制清理后的行为仍需相应设备验证。

---

## 修复前历史记录

日期：2026-12-14（Asia/Shanghai）

## 环境

- 设备：Xiaomi，型号代码 25053RT47C；Android 17 / SDK 37；OS4.0。
- APK：本次构建的 debug 版本，包名 com.widgetbox.app，覆盖安装成功。
- 系统原始熄屏时间 30000ms，自动亮度模式 1；充电不休眠设置关闭（mStayOn=false）。
- 应用已在系统电池优化白名单中，厂商省电策略原本为“无限制”。测试没有修改这些设置。

## 结论

当前实现未通过桌面/后台“不自动锁屏”的核心验收，不能宣称在此设备上可用。

| 场景 | 观察结果 | 判定 |
| --- | --- | --- |
| 前台闲置 | 用户活动时间保持不变；显示从 BRIGHT 变为 DIM；超过30秒仍 Awake / ON；唤醒锁保持有效 | 通过 |
| 返回桌面后闲置 | 前台服务仍存活且 isForeground=true、WAKE_LOCK 权限已授予，但屏幕唤醒锁被系统标记为 DISABLED；随后因 timeout 进入 Dozing / OFF | 失败，两次观察一致 |
| 用户解锁后恢复 | ACTION_USER_PRESENT 后重新获取唤醒锁，前台恢复有效 | 通过 |
| 手动电源键锁屏 | 曾发送 KEYCODE_SLEEP，但采样时设备已因 timeout 锁屏，mLastSleepReason=timeout；不能将该次采样当作独立手动锁屏验证 | 未充分验证 |
| 关闭恢复 | 两个功能 desired_on=false，相关服务未运行；连续只读采样中用户活动时间固定为212265597，屏幕从BRIGHT进入DIM，随后在212295597因timeout休眠（差值恰为30000ms）；Keyguard从showing=false变为true、inputRestricted=true | 通过：关闭后恢复原始30秒自动熄屏和锁屏 |

## 关键证据

- 09:40:43、09:40:53、09:41:03、09:41:13：mWakefulness=Awake，SCREEN_DIM_WAKE_LOCK 'WidgetBox:KeepUnlocked' ACQ；policy=DIM，mBrightnessReason=automatic [ dim ]，mScreenState=ON，mScreenBrightness=8.54597E-4。用户活动时间固定为211476157，超过原有30秒超时。
- 09:36:17：同一唤醒锁被标记 DISABLED，随后屏幕关闭；09:42:14后台复测再次看到 DISABLED / Dozing。
- 服务仍为前台服务：isForeground=true foregroundId=42 types=0x40000000。
- 系统包权限：android.permission.WAKE_LOCK: granted=true；appops WAKE_LOCK: allow。
- 应用厂商设置页面显示“无限制”被选中，系统电池优化白名单包含 com.widgetbox.app。

## 继续验证：关闭后自动锁屏及现场恢复（09:51–09:54）

- 开始时核对两个功能的持久化开关均为 `desired_on=false`，没有运行 KeepUnlockedService / KeepScreenService。系统设置为熄屏30000ms、自动亮度模式1、充电保持唤醒0。
- 09:51和09:52的亮屏采样仅发送 `KEYCODE_WAKEUP`，未发送休眠键或电源键；安全锁屏仍显示，系统窗口覆盖超时为10000ms。观察到自行因timeout进入Dozing，随后屏幕OFF。这些样本只证明锁屏界面可自动熄屏。
- 约09:53:00设备被外部唤醒并解锁，非本次测试命令触发。后续仅执行只读采样，未发送任何触摸或按键。09:53:41起最后用户活动时间固定为212265597，窗口超时覆盖为-1，有效超时恢复为30000ms。
- 09:53:41：BRIGHT / ON，Keyguard showing=false；09:53:47及09:53:52：DIM / ON，亮度原因为 `automatic [ dim ]`。
- 09:53:57：Dozing，`mLastSleepReason=timeout`，`mLastSleepTime=212295597`。与最后用户活动时间相差恰为30000ms；Keyguard showing=true、inputRestricted=true，证明解锁后自动锁屏已经恢复。
- 连续采样和现场审计保存在 `test-evidence/off-unlocked-idle.txt`、`test-evidence/off-wake-to-sleep.txt`、`test-evidence/restored-state.txt`；初始开关快照保存在同目录的baseline XML中。
- 本轮没有修改系统熄屏时间、亮度模式、电池白名单或应用开关；收尾保持两个功能关闭、相关服务停止，设备自然回到锁屏熄屏状态。本轮只更新验证记录与证据，没有修改应用代码。
- 本项通过不改变前述后台核心场景失败的结论；手动电源键锁屏仍缺少独立有效样本。

## 限制与后续

证据证明此系统在应用后台时禁用了屏幕唤醒锁；未定位到厂商内部禁用规则的具体实现，不能断言所有Android系统都如此。当前普通暗屏唤醒锁方案不足以在该设备满足需求。改为常亮窗口或周期模拟交互会改变系统原有闲置变暗行为，不能视作本需求已实现。
