# 不自动锁屏：真机验证记录

## 本轮修复与最终验收（2026-12-14 10:32–11:09）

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
