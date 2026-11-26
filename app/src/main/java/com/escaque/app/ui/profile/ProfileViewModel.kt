package com.escaque.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiResult
import com.escaque.api.dto.EstadisticasDto
import com.escaque.api.dto.LogroDto
import com.escaque.api.dto.UsuarioDto
import com.escaque.app.data.AccountRepository
import com.escaque.app.data.AuthRepository
import com.escaque.app.ui.base.factory
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileState(
    val user: UsuarioDto? = null,
    val stats: EstadisticasDto? = null,
    val achievements: List<LogroDto> = emptyList(),
    val loading: Boolean = false,
    val offline: Boolean = false,
)

class ProfileViewModel(private val account: AccountRepository, private val auth: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = _state.asStateFlow()

    private val _loggedOut = Channel<Unit>(Channel.BUFFERED)
    val loggedOut = _loggedOut.receiveAsFlow()

    /** Carga el usuario, sus estadísticas y sus logros. */
    fun load() {
        val user = account.currentUser()
        _state.update { it.copy(user = user) }
        if (user == null) return
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val stats = async { account.stats() }
            val achievements = async { account.achievements() }
            val me = account.refresh()
            val s = stats.await()
            val a = achievements.await()
            _state.update { st ->
                st.copy(
                    user = (me as? ApiResult.Ok)?.value ?: st.user,
                    stats = (s as? ApiResult.Ok)?.value ?: st.stats,
                    achievements = (a as? ApiResult.Ok)?.value ?: st.achievements,
                    loading = false,
                    offline = s is ApiResult.Fail,
                )
            }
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
        val Factory = factory { c, _ -> ProfileViewModel(c.account, c.auth) }
    }
}
