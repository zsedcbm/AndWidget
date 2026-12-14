package com.widgetbox.app.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.widgetbox.app.data.SettingsRepository
import com.widgetbox.app.data.TrafficRepository
import com.widgetbox.app.data.TrafficResult
import com.widgetbox.app.data.UsagePeriod
import com.widgetbox.app.data.WidgetSettings
import com.widgetbox.app.data.WidgetStyle
import com.widgetbox.app.service.KeepScreenController
import com.widgetbox.app.service.KeepScreenState
import com.widgetbox.app.ui.components.PinWidgetHelper
import com.widgetbox.app.widget.WidgetRefresh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 整个 App 的界面状态（首页和设置页共用一份）。 */
data class WidgetUiState(
    val loaded: Boolean = false,
    val settings: WidgetSettings = WidgetSettings(),
    val usedBytes: Long? = null,
    val periodText: String = "",
    val hasUsageAccess: Boolean = false,
    val errorMessage: String? = null,
    /** 当前「屏幕常亮」的状态（跟随常驻服务的真实运行状态） */
    val keepScreenState: KeepScreenState = KeepScreenState.OFF,
)

class WidgetViewModel(app: Application) : AndroidViewModel(app) {

    private val settingsRepo = SettingsRepository.get(app)
    private val trafficRepo = TrafficRepository(app)

    private val _uiState = MutableStateFlow(WidgetUiState())
    val uiState: StateFlow<WidgetUiState> = _uiState.asStateFlow()

    init {
        // 配置一变就同步到界面
        viewModelScope.launch {
            settingsRepo.settings.collect { settings ->
                _uiState.update { it.copy(settings = settings, loaded = true) }
            }
        }
        // 常亮开关跟随服务运行状态（可能在通知栏 / 小部件里被改掉）
        viewModelScope.launch {
            KeepScreenController.state.collect { state ->
                _uiState.update { it.copy(keepScreenState = state) }
            }
        }
        refresh()
    }

    /** 重新检测权限 + 重新统计流量（进入页面、从系统设置返回时都会调用） */
    fun refresh() {
        viewModelScope.launch {
            val settings = settingsRepo.settings.first()
            val hasAccess = withContext(Dispatchers.IO) { trafficRepo.hasUsageAccess() }
            if (!hasAccess) {
                _uiState.update {
                    it.copy(
                        hasUsageAccess = false,
                        usedBytes = null,
                        errorMessage = null,
                        periodText = periodLabel(settings),
                    )
                }
                return@launch
            }
            val period = UsagePeriod.current(settings.cycleStartDay)
            val result = withContext(Dispatchers.IO) { trafficRepo.queryUsage(period) }
            _uiState.update {
                it.copy(
                    hasUsageAccess = true,
                    usedBytes = (result as? TrafficResult.Available)?.usedBytes,
                    errorMessage = (result as? TrafficResult.Unavailable)?.reason,
                    periodText = periodLabel(settings),
                )
            }
        }
    }

    /**
     * 开 / 关「屏幕常亮」。
     * 开启需要「显示在其他应用上层」权限，缺权限时返回 NEED_PERMISSION，由页面引导授权。
     */
    fun setKeepScreen(enable: Boolean, onResult: (KeepScreenState) -> Unit = {}) {
        if (enable) {
            onResult(KeepScreenController.start(getApplication()))
        } else {
            KeepScreenController.stop(getApplication())
            onResult(KeepScreenState.OFF)
        }
    }

    /** 保存套餐与周期 → 立刻刷新桌面小部件（背景样式是公共配置，由首页单独保存） */
    fun save(planGb: Double, startDay: Int, onSaved: () -> Unit) {
        viewModelScope.launch {
            val current = settingsRepo.settings.first()
            val settings = current.copy(
                planBytes = (planGb * WidgetSettings.GB).toLong().coerceAtLeast(0L),
                cycleStartDay = startDay.coerceIn(1, 28),
            )
            settingsRepo.save(settings)
            updateWidgets()
            refresh()
            onSaved()
        }
    }

    /** 公共背景样式：三个小部件共用，点选即保存并刷新全部小部件 */
    fun setStyle(style: WidgetStyle) {
        viewModelScope.launch {
            val current = settingsRepo.settings.first()
            if (current.style == style) return@launch
            settingsRepo.save(current.copy(style = style))
            updateWidgets()
        }
    }

    /**
     * 请求“添加到桌面”。
     *
     * 注意：这里返回的 Boolean **只表示请求是否交给了系统桌面**，不代表用户已经看到确认框。
     * 桌面是否真的弹框只会回执到 App 的 receiver（[PinWidgetHelper.ACTION_PIN_RESULT]），
     * 页面必须用 [com.widgetbox.app.ui.components.rememberPinWidgetRequest] 等回执再提示，
     * 不要拿这里的返回值直接弹“已弹出确认框”。
     *
     * @param receiver 要添加的小部件接收器：TrafficWidgetReceiver / KeepScreenWidgetReceiver
     * @return false = 系统 / 桌面明确不支持 pin，调用方应立即给出手动添加引导
     */
    fun requestPin(context: Context, receiver: Class<*>, requestId: String): Boolean =
        PinWidgetHelper.request(context, receiver, requestId)

    fun openUsageAccessSettings() = trafficRepo.openUsageAccessSettings()

    private suspend fun updateWidgets() {
        // 统一走 WidgetRefresh：三个小部件共用背景样式，改样式时全部一起刷新
        WidgetRefresh.all(getApplication())
    }

    private fun periodLabel(settings: WidgetSettings): String {
        val period = UsagePeriod.current(settings.cycleStartDay)
        val formatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
        val zone = ZoneId.systemDefault()
        val start = Instant.ofEpochMilli(period.startMillis).atZone(zone).toLocalDate()
        // 结束时间是下个周期起点，显示时减一天更贴近“账单截止日”
        val end = Instant.ofEpochMilli(period.endMillis).atZone(zone).toLocalDate().minusDays(1)
        return "${start.format(formatter)} - ${end.format(formatter)}"
    }
}
