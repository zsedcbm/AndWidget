package com.widgetbox.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.widgetbox.app.poem.DailyScheduler
import com.widgetbox.app.poem.FavoritePoem
import com.widgetbox.app.poem.FilterSelection
import com.widgetbox.app.poem.PoemPoolService
import com.widgetbox.app.poem.PoemRepository
import com.widgetbox.app.poem.PoemStyle
import com.widgetbox.app.poem.PoemTextColor
import com.widgetbox.app.widget.WidgetRefresh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 诗词功能页状态：已保存筛选 + 页面上正在编辑的草稿 + 池状态 + 收藏数 + 文字样式。 */
data class PoetryUiState(
    val loaded: Boolean = false,
    val saved: FilterSelection = FilterSelection(),
    val draftAuthors: Set<Int> = emptySet(),
    val draftDynasties: Set<String> = emptySet(),
    val draftTypes: Set<Int> = emptySet(),
    val style: PoemStyle = PoemStyle.BLACK,
    val textScale: Float = 1f,
    val textColor: PoemTextColor = PoemTextColor.AUTO,
    val textColorCustom: Long = 0xFFFFFFFF,
    val poolSize: Int = 0,
    val fetchedAt: Long = 0,
    val pending: Boolean = false,
    val error: String? = null,
    val favoritesCount: Int = 0,
    val todayTitle: String = "",
    val todayMeta: String = "",
    val todayLines: List<String> = emptyList(),
) {
    val draft: FilterSelection get() = FilterSelection(draftAuthors, draftDynasties, draftTypes)
    val dirty: Boolean get() = draft != saved
}

class PoemViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = PoemRepository.get(app)
    private val _uiState = MutableStateFlow(PoetryUiState())
    val uiState: StateFlow<PoetryUiState> = _uiState.asStateFlow()

    /** 收藏列表（收藏页 / 分享页共用） */
    val favorites: StateFlow<List<FavoritePoem>> = repo.state
        .map { it.favoritesSorted }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var draftsInitialized = false

    init {
        viewModelScope.launch {
            repo.state.collect { s ->
                val init = !draftsInitialized
                if (init) draftsInitialized = true
                _uiState.update { st ->
                    st.copy(
                        loaded = true,
                        saved = s.selection,
                        draftAuthors = if (init) s.selection.authors else st.draftAuthors,
                        draftDynasties = if (init) s.selection.dynasties else st.draftDynasties,
                        draftTypes = if (init) s.selection.types else st.draftTypes,
                        style = s.style,
                        // 字号是滑杆草稿：仅首次加载从库里取，拖动过程不被其他写库事件覆盖
                        textScale = if (init) s.textScale else st.textScale,
                        textColor = s.textColor,
                        textColorCustom = s.textColorCustom,
                        poolSize = s.pool.size,
                        fetchedAt = s.poolFetchedAt,
                        pending = s.pending,
                        error = s.poolError,
                        favoritesCount = s.favorites.size,
                        todayTitle = s.today?.title.orEmpty(),
                        todayMeta = s.today?.let { p ->
                            listOf(p.dynasty, p.author).filter { it.isNotEmpty() }.joinToString(" · ")
                        }.orEmpty(),
                        todayLines = s.today?.lines.orEmpty(),
                    )
                }
            }
        }
    }

    fun toggleAuthor(id: Int) = _uiState.update { st ->
        val cur = st.draftAuthors
        st.copy(
            draftAuthors = when {
                id in cur -> cur - id
                cur.size >= PoemPoolService.MAX_AUTHORS -> cur
                else -> cur + id
            }
        )
    }

    fun toggleDynasty(name: String) = _uiState.update { st ->
        val cur = st.draftDynasties
        st.copy(draftDynasties = if (name in cur) cur - name else cur + name)
    }

    fun toggleType(id: Int) = _uiState.update { st ->
        val cur = st.draftTypes
        st.copy(
            draftTypes = when {
                id in cur -> cur - id
                cur.size >= PoemPoolService.MAX_TYPES -> cur
                else -> cur + id
            }
        )
    }

    fun clearAuthors() = _uiState.update { it.copy(draftAuthors = emptySet()) }
    fun clearDynasties() = _uiState.update { it.copy(draftDynasties = emptySet()) }
    fun clearTypes() = _uiState.update { it.copy(draftTypes = emptySet()) }

    /** 保存筛选：写库 → 清空旧池并挂起 → 立即调度抓取 → 刷新部件。 */
    fun saveSelection() {
        val draft = _uiState.value.draft
        viewModelScope.launch {
            repo.saveSelection(draft)
            repo.resetForNewSelection()
            DailyScheduler.runNow(getApplication())
            WidgetRefresh.poemAll(getApplication())
        }
    }

    fun setStyle(style: PoemStyle) {
        viewModelScope.launch {
            repo.saveStyle(style)
            WidgetRefresh.poemAll(getApplication())
        }
    }

    /** 拖滑杆时只改草稿（预览实时），松手才落库并刷新部件。 */
    fun updateTextScaleDraft(scale: Float) = _uiState.update {
        it.copy(textScale = scale.coerceIn(PoemRepository.MIN_TEXT_SCALE, PoemRepository.MAX_TEXT_SCALE))
    }

    fun commitTextScale() {
        val scale = _uiState.value.textScale
        viewModelScope.launch {
            repo.saveTextScale(scale)
            WidgetRefresh.poemAll(getApplication())
        }
    }

    fun setTextColor(color: PoemTextColor) {
        viewModelScope.launch {
            repo.saveTextColor(color)
            WidgetRefresh.poemAll(getApplication())
        }
    }

    /** 色盘拖动中只改草稿（预览实时），松手才落库并刷新部件。 */
    fun updateCustomColorDraft(argb: Long) = _uiState.update {
        it.copy(textColorCustom = argb and 0xFFFFFFFFL)
    }

    fun commitCustomColor() {
        val argb = _uiState.value.textColorCustom
        viewModelScope.launch {
            repo.saveTextColorCustom(argb)
            repo.saveTextColor(PoemTextColor.CUSTOM)
            WidgetRefresh.poemAll(getApplication())
        }
    }

    /** 手动重新抓取（状态区按钮）。 */
    fun refetchNow() {
        viewModelScope.launch {
            repo.setPending(true)
            DailyScheduler.runNow(getApplication())
            WidgetRefresh.poemAll(getApplication())
        }
    }

    fun removeFavorite(url: String) {
        viewModelScope.launch {
            repo.removeFavorite(url)
            WidgetRefresh.poemAll(getApplication())
        }
    }
}
