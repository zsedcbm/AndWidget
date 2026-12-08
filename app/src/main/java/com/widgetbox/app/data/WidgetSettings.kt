package com.widgetbox.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 小部件的全部可配置项，一次存进 DataStore，App 与小部件共享。 */
data class WidgetSettings(
    val planBytes: Long = DEFAULT_PLAN_BYTES,
    val cycleStartDay: Int = 1,
    val style: WidgetStyle = WidgetStyle.BLACK,
) {
    companion object {
        /** 默认 20 GB，用户第一次进来就能看到一个合理数字 */
        const val DEFAULT_PLAN_BYTES: Long = 20L * 1024 * 1024 * 1024
        const val GB: Double = 1024.0 * 1024.0 * 1024.0
    }
}

// DataStore 实例必须是顶层扩展属性，全局唯一
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "widget_settings")

class SettingsRepository private constructor(private val context: Context) {

    private object Keys {
        val PLAN_BYTES = longPreferencesKey("plan_bytes")
        val CYCLE_START_DAY = intPreferencesKey("cycle_start_day")
        val STYLE = stringPreferencesKey("style")
    }

    /** 持续观察配置变化：App 内改完，小部件刷新读到的就是新值 */
    val settings: Flow<WidgetSettings> = context.settingsDataStore.data.map { prefs ->
        WidgetSettings(
            planBytes = prefs[Keys.PLAN_BYTES] ?: WidgetSettings.DEFAULT_PLAN_BYTES,
            cycleStartDay = prefs[Keys.CYCLE_START_DAY] ?: 1,
            style = WidgetStyle.fromKey(prefs[Keys.STYLE]),
        )
    }

    suspend fun save(settings: WidgetSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PLAN_BYTES] = settings.planBytes
            prefs[Keys.CYCLE_START_DAY] = settings.cycleStartDay.coerceIn(1, 28)
            prefs[Keys.STYLE] = settings.style.key
        }
    }

    companion object {
        @Volatile
        private var instance: SettingsRepository? = null

        fun get(context: Context): SettingsRepository =
            instance ?: synchronized(this) {
                instance ?: SettingsRepository(context.applicationContext).also { instance = it }
            }
    }
}
