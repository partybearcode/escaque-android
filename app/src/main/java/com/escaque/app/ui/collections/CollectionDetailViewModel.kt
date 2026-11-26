package com.escaque.app.ui.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.api.dto.ColeccionDto
import com.escaque.api.dto.ColeccionPuzzleDto
import com.escaque.app.data.BoardPrefs
import com.escaque.app.data.CollectionRepository
import com.escaque.app.data.CollectionSnapshot
import com.escaque.app.data.PgnRepository
import com.escaque.app.data.PuzzleRepository
import com.escaque.app.data.Settings
import com.escaque.app.data.local.DeviceCollectionStore
import com.escaque.app.data.local.PuzzleStatus
import com.escaque.app.data.session.SessionStore
import com.escaque.app.ui.base.factory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class PuzzleRow(val item: ColeccionPuzzleDto, val status: PuzzleStatus)

data class DetailState(
    val collection: ColeccionDto? = null,
    val rows: List<PuzzleRow> = emptyList(),
    val mine: Boolean = false,
    val onDevice: Boolean = false,
    val loading: Boolean = true,
    val offline: Boolean = false,
    val notFound: Boolean = false,
    val error: ApiError? = null,
    val board: BoardPrefs = BoardPrefs(),
) {
    val solved: Int get() = rows.count { it.status == PuzzleStatus.SOLVED }
    val nextIndex: Int get() = rows.indexOfFirst { it.status != PuzzleStatus.SOLVED }.coerceAtLeast(0)
    val editable: Boolean get() = mine && !onDevice && !offline
    val deletable: Boolean get() = mine && (onDevice || !offline)
}

sealed interface DetailEvent {
    data class Deleted(val name: String, val snapshot: CollectionSnapshot?) : DetailEvent
    data class Removed(val row: PuzzleRow) : DetailEvent
    data class Play(val collectionId: Long, val index: Int) : DetailEvent
    data class Share(val file: File, val name: String) : DetailEvent
    data class Failed(val error: ApiError) : DetailEvent
}

class CollectionDetailViewModel(
    private val collections: CollectionRepository,
    private val puzzles: PuzzleRepository,
    private val pgn: PgnRepository,
    private val session: SessionStore,
    private val settings: Settings,
    private val id: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(DetailState(onDevice = DeviceCollectionStore.isDeviceId(id)))
    val state: StateFlow<DetailState> = _state.asStateFlow()

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** Carga la colección y sus puzzles. */
    fun load() {
        _state.update { it.copy(loading = true, error = null, board = settings.boardPrefs()) }
        viewModelScope.launch {
            val collection = when (val c = collections.get(id)) {
                is ApiResult.Ok -> c.value
                is ApiResult.Fail -> {
                    _state.update { it.copy(loading = false, notFound = c.error == ApiError.NotFound, error = c.error) }
                    return@launch
                }
            }
            val me = session.user?.id
            val mine = isMine(collection.data, me)
            _state.update { it.copy(collection = collection.data, mine = mine) }
            when (val p = collections.puzzles(id)) {
                is ApiResult.Ok -> {
                    collections.remember(collection.data)
                    _state.update { it.copy(rows = toRows(p.value.data), loading = false, offline = p.value.offline || collection.offline) }
                }
                is ApiResult.Fail -> _state.update { it.copy(loading = false, error = p.error) }
            }
        }
    }

    /** Vuelve a leer el estado de cada puzzle y las preferencias del tablero. */
    fun refresh() = _state.update { st -> st.copy(rows = toRows(st.rows.map { it.item }), board = settings.boardPrefs()) }

    /** Abre el puzzle indicado y recuerda la colección para Continuar. */
    fun play(index: Int) {
        val s = _state.value
        val c = s.collection ?: return
        if (s.rows.isEmpty()) return
        settings.lastCollectionId = c.id
        viewModelScope.launch { _events.send(DetailEvent.Play(c.id, index.coerceIn(0, s.rows.lastIndex))) }
    }

    /** Empieza por el primer puzzle sin resolver. */
    fun playNext() = play(_state.value.nextIndex)

    /** Prepara el fichero .pgn de la colección para compartirlo. */
    fun export() {
        val s = _state.value
        val c = s.collection ?: return
        viewModelScope.launch {
            runCatching { pgn.export(c, s.rows.map { it.item }) }
                .onSuccess { _events.send(DetailEvent.Share(it, c.nombre)) }
                .onFailure { _events.send(DetailEvent.Failed(ApiError.Network)) }
        }
    }

    /** Borra la colección. */
    fun delete() {
        val c = _state.value.collection ?: return
        viewModelScope.launch {
            when (val r = collections.delete(c)) {
                is ApiResult.Ok -> _events.send(DetailEvent.Deleted(c.nombre, r.value))
                is ApiResult.Fail -> _events.send(DetailEvent.Failed(r.error))
            }
        }
    }

    /** Cambia la posición y la nota de un puzzle. */
    fun editItem(puzzleId: Long, newPosition: Int, note: String?) {
        val rows = _state.value.rows.toMutableList()
        val from = rows.indexOfFirst { it.item.puzzleId == puzzleId }
        if (from < 0) return
        val moved = rows.removeAt(from)
        rows.add((newPosition - 1).coerceIn(0, rows.size), moved.copy(item = moved.item.copy(nota = note)))
        saveOrder(rows, changed = puzzleId)
    }

    /** Guarda el orden después de arrastrar en la lista. */
    fun reorder(newOrder: List<PuzzleRow>) = saveOrder(newOrder, changed = null)

    /** Quita un puzzle de la colección. */
    fun remove(row: PuzzleRow) {
        _state.update { st -> st.copy(rows = st.rows - row) }
        viewModelScope.launch {
            when (val r = collections.removePuzzle(id, row.item.puzzleId)) {
                is ApiResult.Ok -> _events.send(DetailEvent.Removed(row))
                is ApiResult.Fail -> {
                    _events.send(DetailEvent.Failed(r.error))
                    load()
                }
            }
        }
    }

    /** Vuelve a añadir un puzzle quitado en su posición y con su nota. */
    fun undoRemove(row: PuzzleRow) {
        viewModelScope.launch {
            val r = collections.addPuzzle(id, row.item.puzzleId, row.item.nota)
            if (r is ApiResult.Ok) collections.editPuzzle(id, row.item.puzzleId, row.item.orden, row.item.nota)
            load()
        }
    }

    /** Numera las filas de 1 a n y guarda las que han cambiado. */
    private fun saveOrder(rows: List<PuzzleRow>, changed: Long?) {
        _state.update { it.copy(rows = rows) }
        viewModelScope.launch {
            for ((i, row) in rows.withIndex()) {
                val order = i + 1
                if (row.item.orden == order && row.item.puzzleId != changed) continue
                val r = collections.editPuzzle(id, row.item.puzzleId, order, row.item.nota)
                if (r is ApiResult.Fail) {
                    _events.send(DetailEvent.Failed(r.error))
                    break
                }
            }
            load()
        }
    }

    /** Indica si la colección es del usuario con sesión. */
    private fun isMine(collection: ColeccionDto, me: Long?): Boolean =
        me != null && (collection.autorId == me || DeviceCollectionStore.isDeviceId(collection.id))

    /** Ordena los puzzles y les añade su estado. */
    private fun toRows(items: List<ColeccionPuzzleDto>) =
        items.sortedBy { it.orden }.map { PuzzleRow(it, puzzles.status(it.puzzleId)) }

    companion object {
        const val KEY_ID = "coleccion_id"

        val Factory = factory { c, handle ->
            CollectionDetailViewModel(c.collections, c.puzzles, c.pgn, c.session, c.settings, handle.get<Long>(KEY_ID) ?: 0L)
        }
    }
}
