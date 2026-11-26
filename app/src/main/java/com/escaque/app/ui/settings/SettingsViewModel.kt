package com.escaque.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.api.dto.UsuarioDto
import com.escaque.app.data.AuthRepository
import com.escaque.app.data.PuzzleRepository
import com.escaque.app.data.Settings
import com.escaque.app.data.session.SessionStore
import com.escaque.app.ui.base.factory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ConnectionStatus {
    data object Idle : ConnectionStatus
    data class Testing(val url: String) : ConnectionStatus
    data class Ok(val url: String, val themes: Int) : ConnectionStatus
    data class Failed(val url: String, val error: ApiError) : ConnectionStatus
}

data class SettingsState(
    val user: UsuarioDto? = null,
    val apiUrl: String = "",
    val connection: ConnectionStatus = ConnectionStatus.Idle,
)

class SettingsViewModel(
    private val settings: Settings,
    private val session: SessionStore,
    private val auth: AuthRepository,
    private val puzzles: PuzzleRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    private val _loggedOut = Channel<Unit>(Channel.BUFFERED)
    val loggedOut = _loggedOut.receiveAsFlow()

    /** Vuelve a leer la cuenta y la dirección del servidor. */
    fun refresh() = _state.update { it.copy(user = session.user, apiUrl = settings.apiUrl) }

    /** Comprueba si el servidor responde. */
    fun testConnection() {
        val url = settings.apiUrl
        _state.update { it.copy(apiUrl = url, connection = ConnectionStatus.Testing(url)) }
        viewModelScope.launch {
            val result = when (val r = puzzles.ping()) {
                is ApiResult.Ok -> ConnectionStatus.Ok(url, r.value)
                is ApiResult.Fail -> ConnectionStatus.Failed(url, r.error)
            }
            _state.update { it.copy(connection = result) }
        }
    }

    /** Cierra la sesión. */
    fun logout() {
        viewModelScope.launch {
            auth.logout()
            _loggedOut.send(Unit)
        }
    }

    companion object {
        val Factory = factory { c, _ -> SettingsViewModel(c.settings, c.session, c.auth, c.puzzles) }
    }
}
