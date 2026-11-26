package com.escaque.app.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.api.dto.Nivel
import com.escaque.api.dto.TemaDto
import com.escaque.app.data.BoardPrefs
import com.escaque.app.data.CollectionRepository
import com.escaque.app.data.PuzzleRepository
import com.escaque.app.data.Settings
import com.escaque.app.data.local.LocalPuzzleSource
import com.escaque.app.ui.base.factory
import com.escaque.app.ui.common.CollectionRow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExploreState(
    val query: String = "",
    val themes: List<TemaDto> = emptyList(),
    val theme: String? = null,
    val difficulty: Nivel? = null,
    val rows: List<CollectionRow> = emptyList(),
    val total: Long = 0,
    val loading: Boolean = false,
    val canLoadMore: Boolean = false,
    val offline: Boolean = false,
    val error: ApiError? = null,
    val board: BoardPrefs = BoardPrefs(),
) {
    val hasFilters: Boolean get() = query.isNotBlank() || theme != null || difficulty != null
}

class ExploreViewModel(
    private val collections: CollectionRepository,
    private val puzzles: PuzzleRepository,
    private val localPuzzles: LocalPuzzleSource,
    private val settings: Settings,
) : ViewModel() {

    private val _state = MutableStateFlow(ExploreState())
    val state: StateFlow<ExploreState> = _state.asStateFlow()

    private var page = 0
    private var searchJob: Job? = null

    init {
        viewModelScope.launch { _state.update { it.copy(themes = puzzles.themes()) } }
        reload()
    }

    /** Vuelve a leer los ajustes del tablero al volver a la pantalla. */
    fun refreshBoard() = _state.update { it.copy(board = settings.boardPrefs()) }

    /** Busca cuando se deja de escribir 300 ms. */
    fun search(text: String) {
        if (text == _state.value.query) return
        _state.update { it.copy(query = text) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            load(reset = true)
        }
    }

    /** Filtra por tema (null es Todos). */
    fun selectTheme(code: String?) {
        if (code == _state.value.theme) return
        _state.update { it.copy(theme = code) }
        reload()
    }

    /** Filtra por dificultad (null es Todas). */
    fun selectDifficulty(level: Nivel?) {
        if (level == _state.value.difficulty) return
        _state.update { it.copy(difficulty = level) }
        reload()
    }

    /** Quita la búsqueda y los filtros. */
    fun clearFilters() {
        _state.update { it.copy(query = "", theme = null, difficulty = null) }
        reload()
    }

    /** Carga otra vez la primera página. */
    fun reload() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch { load(reset = true) }
    }

    /** Carga la página siguiente al llegar al final de la lista. */
    fun loadMore() {
        val s = _state.value
        if (s.loading || !s.canLoadMore) return
        viewModelScope.launch { load(reset = false) }
    }

    /** Pide una página al servidor; sin conexión muestra las colecciones guardadas. */
    private suspend fun load(reset: Boolean) {
        if (reset) page = 0
        val s = _state.value
        _state.update { it.copy(loading = true, error = null) }
        when (val r = collections.explore(s.query, s.theme, s.difficulty, page)) {
            is ApiResult.Ok -> {
                val rows = r.value.content.map { CollectionRow.Item(it) }
                val first = if (reset && !s.hasFilters) listOf(finalesRow()) + rows else rows
                _state.update {
                    it.copy(
                        rows = if (reset) first else it.rows + rows,
                        total = r.value.totalElements,
                        canLoadMore = !r.value.esUltima,
                        loading = false,
                        offline = false,
                    )
                }
                page++
            }
            is ApiResult.Fail -> if (r.error == ApiError.Network) {
                val saved = collections.saved().values.map { CollectionRow.Item(it, savedOffline = true) }
                _state.update { it.copy(rows = listOf(finalesRow()) + saved, loading = false, offline = true, canLoadMore = false) }
            } else {
                _state.update { it.copy(rows = emptyList(), loading = false, error = r.error, canLoadMore = false) }
            }
        }
    }

    /** Fila de los finales incluidos en la app. */
    private suspend fun finalesRow() = CollectionRow.Finales(localPuzzles.all().size, localPuzzles.solvedCount())

    companion object {
        val Factory = factory { c, _ -> ExploreViewModel(c.collections, c.puzzles, c.localPuzzles, c.settings) }
    }
}
