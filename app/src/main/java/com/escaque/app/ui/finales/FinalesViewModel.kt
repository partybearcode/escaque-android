package com.escaque.app.ui.finales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.app.data.BoardPrefs
import com.escaque.app.data.Settings
import com.escaque.app.data.local.LocalPuzzleSource
import com.escaque.app.data.local.PuzzleFilter
import com.escaque.app.data.local.PuzzleStatus
import com.escaque.app.ui.base.factory
import com.escaque.chess.Puzzle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class FinalItem(val puzzle: Puzzle, val status: PuzzleStatus)

class FinalesViewModel(private val source: LocalPuzzleSource, private val settings: Settings) : ViewModel() {

    private val _filter = MutableStateFlow(source.currentFilter)
    val filter: StateFlow<PuzzleFilter> = _filter.asStateFlow()

    private val _board = MutableStateFlow(settings.boardPrefs())
    val board: StateFlow<BoardPrefs> = _board.asStateFlow()

    val items: StateFlow<List<FinalItem>?> = combine(_filter, source.progress) { f, _ ->
        source.filtered(f).map { FinalItem(it, source.status(it.id)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Cambia el filtro y lo recuerda para el botón Siguiente del puzzle. */
    fun setFilter(filter: PuzzleFilter) {
        _filter.value = filter
        source.currentFilter = filter
    }

    /** Vuelve a leer las preferencias del tablero. */
    fun refreshBoard() {
        _board.value = settings.boardPrefs()
    }

    companion object {
        val Factory = factory { c, _ -> FinalesViewModel(c.localPuzzles, c.settings) }
    }
}
