package com.escaque.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.app.data.AuthRepository
import com.escaque.app.ui.base.factory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginState(
    val loading: Boolean = false,
    val emailError: Validators.EmailError? = null,
    val passwordEmpty: Boolean = false,
    val error: ApiError? = null,
)

class LoginViewModel(private val auth: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = _state.asStateFlow()

    private val _loggedIn = Channel<Unit>(Channel.BUFFERED)
    val loggedIn = _loggedIn.receiveAsFlow()

    /** Valida el formulario e inicia sesión. */
    fun login(email: String, password: String, remember: Boolean) {
        val emailError = Validators.email(email)
        _state.update { it.copy(emailError = emailError, passwordEmpty = password.isEmpty(), error = null) }
        if (emailError != null || password.isEmpty()) return

        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            when (val r = auth.login(email, password, remember)) {
                is ApiResult.Ok -> _loggedIn.send(Unit)
                is ApiResult.Fail -> _state.update { it.copy(error = r.error) }
            }
            _state.update { it.copy(loading = false) }
        }
    }

    companion object {
        val Factory = factory { c, _ -> LoginViewModel(c.auth) }
    }
}
