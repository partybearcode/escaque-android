package com.escaque.app.ui.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.app.data.BoardPrefs
import com.escaque.app.data.CollectionRepository
import com.escaque.app.data.CollectionSnapshot
import com.escaque.app.data.Settings
import com.escaque.app.data.session.SessionStore
import com.escaque.app.ui.base.factory
import com.escaque.app.ui.common.CollectionRow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MineFilter { ALL, CREATED, IMPORTED }

data class MyCollectionsState(
    val all: List<CollectionRow.Item> = emptyList(),
    val filter: MineFilter = MineFilter.ALL,
    val loading: Boolean = false,
    val needsAccount: Boolean = false,
    val offline: Boolean = false,
    val error: ApiError? = null,
    val board: BoardPrefs = BoardPrefs(),
) {
    val rows: List<CollectionRow.Item>
        get() = when (filter) {
            MineFilter.ALL -> all
            MineFilter.CREATED -> all.filter { !it.collection.importada }
            MineFilter.IMPORTED -> all.filter { it.collection.importada }
        }
}

sealed interface MyCollectionsEvent {
    data object Restored : MyCollectionsEvent
    data class Failed(val error: ApiError) : MyCollectionsEvent
}

class MyCollectionsViewModel(
    private val collections: CollectionRepository,
    private val session: SessionStore,
    private val settings: Settings,
) : ViewModel() {

    private val _state = MutableStateFlow(MyCollectionsState())
    val state: StateFlow<MyCollectionsState> = _state.asStateFlow()

    private val _events = Channel<MyCollectionsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** Carga las colecciones del usuario o marca que hace falta una cuenta. */
    fun load() {
        _state.update { it.copy(board = settings.boardPrefs()) }
        if (!session.isLoggedIn) {
            _state.update { MyCollectionsState(needsAccount = true, filter = it.filter, board = it.board) }
            return
        }
        _state.update { it.copy(loading = true, needsAccount = false, error = null) }
        viewModelScope.launch {
            when (val r = collections.mine()) {
                is ApiResult.Ok -> _state.update {
                    it.copy(all = r.value.data.map { c -> CollectionRow.Item(c, r.value.offline) }, loading = false, offline = r.value.offline)
                }
                is ApiResult.Fail -> _state.update {
                    it.copy(loading = false, error = r.error, needsAccount = r.error == ApiError.Unauthorized)
                }
            }
        }
    }

    /** Cambia el filtro Todas, Creadas o Importadas. */
    fun setFilter(filter: MineFilter) = _state.update { it.copy(filter = filter) }

    /** Deshace el borrado de una colección. */
    fun restore(snapshot: CollectionSnapshot) {
        viewModelScope.launch {
            when (val r = collections.restore(snapshot)) {
                is ApiResult.Ok -> _events.send(MyCollectionsEvent.Restored)
                is ApiResult.Fail -> _events.send(MyCollectionsEvent.Failed(r.error))
            }
            load()
        }
    }

    /** Deshace el alta de una colección recién creada. */
    fun undoCreate(id: Long) {
        viewModelScope.launch {
            val collection = when (val r = collections.get(id)) {
                is ApiResult.Ok -> r.value.data
                is ApiResult.Fail -> return@launch
            }
            (collections.delete(collection) as? ApiResult.Fail)?.let { _events.send(MyCollectionsEvent.Failed(it.error)) }
            load()
        }
    }

    companion object {
        val Factory = factory { c, _ -> MyCollectionsViewModel(c.collections, c.session, c.settings) }
    }
}
