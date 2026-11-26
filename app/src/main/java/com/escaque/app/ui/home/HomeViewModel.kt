package com.escaque.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiResult
import com.escaque.api.dto.ColeccionDto
import com.escaque.api.dto.UsuarioDto
import com.escaque.app.data.AccountRepository
import com.escaque.app.data.BoardPrefs
import com.escaque.app.data.CollectionRepository
import com.escaque.app.data.PuzzleRepository
import com.escaque.app.data.Settings
import com.escaque.app.data.local.LocalPuzzleSource
import com.escaque.app.ui.base.factory
import com.escaque.chess.Puzzle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeState(
    val user: UsuarioDto? = null,
    val daily: Puzzle? = null,
    val continueWith: ColeccionDto? = null,
    val forYou: ColeccionDto? = null,
    val localTotal: Int = 0,
    val localSolved: Int = 0,
    val offline: Boolean = false,
    val board: BoardPrefs = BoardPrefs(),
)

class HomeViewModel(
    private val account: AccountRepository,
    private val collections: CollectionRepository,
    private val puzzles: PuzzleRepository,
    private val localPuzzles: LocalPuzzleSource,
    private val settings: Settings,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    private val _pendingSent = Channel<Int>(Channel.BUFFERED)
    val pendingSent = _pendingSent.receiveAsFlow()

    /** Carga el usuario, el puzzle del día y las colecciones sugeridas. */
    fun load() {
        _state.update { it.copy(user = account.currentUser(), board = settings.boardPrefs()) }
        viewModelScope.launch { loadLocal() }
        viewModelScope.launch { loadServer() }
    }

    /** Lee el estudio del día y el progreso de los finales. */
    private suspend fun loadLocal() {
        val total = localPuzzles.all().size
        _state.update { it.copy(daily = localPuzzles.daily(), localTotal = total, localSolved = localPuzzles.solvedCount()) }
    }

    /** Refresca el usuario, envía intentos pendientes y elige las colecciones de las tarjetas. */
    private suspend fun loadServer() {
        if (account.currentUser() != null) {
            (account.refresh() as? ApiResult.Ok)?.let { r -> _state.update { it.copy(user = r.value) } }
            puzzles.flushPending().takeIf { it > 0 }?.let { _pendingSent.send(it) }
        }
        val lastId = settings.lastCollectionId
        val last = if (lastId != 0L) (collections.get(lastId) as? ApiResult.Ok)?.value?.data else null
        when (val r = collections.explore(null, null, null, 0)) {
            is ApiResult.Ok -> {
                val list = r.value.content.filter { it.id != last?.id }
                val suggestion = list.firstOrNull { (it.resueltos ?: 0) == 0 && it.numPuzzles > 0 } ?: list.firstOrNull()
                _state.update { it.copy(continueWith = last, forYou = suggestion, offline = false) }
            }
            is ApiResult.Fail -> _state.update {
                it.copy(continueWith = last, forYou = collections.cachedExplore().firstOrNull(), offline = true)
            }
        }
    }

    companion object {
        val Factory = factory { c, _ -> HomeViewModel(c.account, c.collections, c.puzzles, c.localPuzzles, c.settings) }
    }
}
