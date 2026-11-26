package com.escaque.app.ui.importpgn

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.app.data.PgnRepository
import com.escaque.app.data.session.SessionStore
import com.escaque.app.ui.auth.Validators
import com.escaque.app.ui.base.factory
import com.escaque.chess.PgnImportResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportState(
    val fileName: String? = null,
    val result: PgnImportResult? = null,
    val reading: Boolean = false,
    val uploading: Boolean = false,
    val fileError: String? = null,
    val nameError: Boolean = false,
    val error: ApiError? = null,
    val needsAccount: Boolean = false,
    val toServer: Boolean = false,
)

class ImportPgnViewModel(private val pgn: PgnRepository, session: SessionStore) : ViewModel() {

    private val _state = MutableStateFlow(ImportState(needsAccount = !session.isLoggedIn, toServer = pgn.importsToServer()))
    val state: StateFlow<ImportState> = _state.asStateFlow()

    private val _created = Channel<Long>(Channel.BUFFERED)
    val created = _created.receiveAsFlow()

    /** Lee el fichero elegido y cuenta los puzzles que tiene. */
    fun open(uri: Uri) {
        _state.update { ImportState(reading = true, needsAccount = it.needsAccount, toServer = it.toServer) }
        viewModelScope.launch {
            try {
                val file = pgn.open(uri)
                val result = pgn.read(file)
                _state.update { it.copy(fileName = file.name, result = result, reading = false) }
            } catch (e: Exception) {
                _state.update { it.copy(reading = false, fileError = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    /** Crea la colección con los puzzles leídos. */
    fun import(name: String, description: String) {
        val s = _state.value
        val result = s.result ?: return
        if (s.uploading) return
        if (!Validators.collectionName(name)) {
            _state.update { it.copy(nameError = true) }
            return
        }
        _state.update { it.copy(uploading = true, nameError = false, error = null) }
        viewModelScope.launch {
            when (val r = pgn.import(name, description, s.fileName.orEmpty(), result)) {
                is ApiResult.Ok -> {
                    _state.update { it.copy(uploading = false) }
                    _created.send(r.value)
                }
                is ApiResult.Fail -> _state.update {
                    it.copy(uploading = false, error = r.error, needsAccount = r.error == ApiError.Unauthorized)
                }
            }
        }
    }

    companion object {
        val Factory = factory { c, _ -> ImportPgnViewModel(c.pgn, c.session) }
    }
}
