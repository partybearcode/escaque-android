package com.escaque.app.ui.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.api.dto.PuzzleDto
import com.escaque.api.dto.TemaDto
import com.escaque.app.data.BoardPrefs
import com.escaque.app.data.CollectionRepository
import com.escaque.app.data.PuzzleRepository
import com.escaque.app.data.Settings
import com.escaque.app.ui.base.factory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PickerState(
    val themes: List<TemaDto> = emptyList(),
    val theme: String? = null,
    val ratingMin: Int = 400,
    val ratingMax: Int = 2400,
    val puzzles: List<PuzzleDto> = emptyList(),
    val selected: Set<Long> = emptySet(),
    val loading: Boolean = false,
    val canLoadMore: Boolean = false,
    val saving: Boolean = false,
    val error: ApiError? = null,
    val board: BoardPrefs = BoardPrefs(),
)

class PuzzlePickerViewModel(
    private val collections: CollectionRepository,
    private val puzzles: PuzzleRepository,
    settings: Settings,
    private val collectionId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(PickerState(board = settings.boardPrefs()))
    val state: StateFlow<PickerState> = _state.asStateFlow()

    private val _added = Channel<Int>(Channel.BUFFERED)
    val added = _added.receiveAsFlow()

    private var page = 0
    private var alreadyIn: Set<Long> = emptySet()

    init {
        viewModelScope.launch {
            _state.update { it.copy(themes = puzzles.themes()) }
            alreadyIn = (collections.puzzles(collectionId) as? ApiResult.Ok)?.value?.data?.map { it.puzzleId }?.toSet().orEmpty()
            load(reset = true)
        }
    }

    /** Filtra por tema. */
    fun selectTheme(code: String?) {
        _state.update { it.copy(theme = code) }
        viewModelScope.launch { load(reset = true) }
    }

    /** Filtra por rango de rating. */
    fun setRating(min: Int, max: Int) {
        _state.update { it.copy(ratingMin = min, ratingMax = max) }
        viewModelScope.launch { load(reset = true) }
    }

    /** Marca o desmarca un puzzle. */
    fun toggle(id: Long) = _state.update { s ->
        s.copy(selected = if (id in s.selected) s.selected - id else s.selected + id)
    }

    /** Carga la página siguiente al llegar al final de la lista. */
    fun loadMore() {
        if (_state.value.loading || !_state.value.canLoadMore) return
        viewModelScope.launch { load(reset = false) }
    }

    /** Añade a la colección los puzzles marcados. */
    fun addSelected() {
        val ids = _state.value.selected.toList()
        if (ids.isEmpty() || _state.value.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            var count = 0
            for (id in ids) {
                when (val r = collections.addPuzzle(collectionId, id)) {
                    is ApiResult.Ok -> count++
                    is ApiResult.Fail -> if (r.error !is ApiError.Conflict) _state.update { it.copy(error = r.error) }
                }
            }
            _state.update { it.copy(saving = false) }
            _added.send(count)
        }
    }

    /** Pide al servidor una página de puzzles con los filtros actuales. */
    private suspend fun load(reset: Boolean) {
        if (reset) page = 0
        val s = _state.value
        _state.update { it.copy(loading = true, error = null) }
        when (val r = puzzles.search(s.theme, s.ratingMin, s.ratingMax, page)) {
            is ApiResult.Ok -> {
                val fresh = r.value.content.filter { it.id !in alreadyIn }
                _state.update { it.copy(puzzles = if (reset) fresh else it.puzzles + fresh, loading = false, canLoadMore = !r.value.esUltima) }
                page++
            }
            is ApiResult.Fail -> _state.update { it.copy(loading = false, error = r.error) }
        }
    }

    companion object {
        val Factory = factory { c, handle ->
            PuzzlePickerViewModel(c.collections, c.puzzles, c.settings, handle.get<Long>(CollectionDetailViewModel.KEY_ID) ?: 0L)
        }
    }
}
