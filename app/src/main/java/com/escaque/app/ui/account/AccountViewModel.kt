package com.escaque.app.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.api.dto.Nivel
import com.escaque.app.data.AccountRepository
import com.escaque.app.ui.auth.Validators
import com.escaque.app.ui.base.factory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountForm(val username: String = "", val email: String = "", val level: Nivel = Nivel.MEDIA)

data class AccountErrors(
    val username: Boolean = false,
    val usernameTaken: Boolean = false,
    val email: Validators.EmailError? = null,
    val emailTaken: String? = null,
) {
    val any: Boolean get() = username || usernameTaken || email != null || emailTaken != null
}

data class PasswordForm(val current: String = "", val new: String = "", val repeat: String = "")

data class PasswordErrors(
    val current: Boolean = false,
    val wrongCurrent: Boolean = false,
    val new: Validators.PasswordError? = null,
    val repeat: Boolean = false,
) {
    val any: Boolean get() = current || wrongCurrent || new != null || repeat
}

data class AccountState(
    val form: AccountForm = AccountForm(),
    val errors: AccountErrors = AccountErrors(),
    val password: PasswordForm = PasswordForm(),
    val passwordErrors: PasswordErrors = PasswordErrors(),
    val showPasswordErrors: Boolean = false,
    val working: Boolean = false,
    val error: ApiError? = null,
)

sealed interface AccountEvent {
    data object Saved : AccountEvent
    data object PasswordChanged : AccountEvent
    data object Deleted : AccountEvent
}

class AccountViewModel(private val account: AccountRepository) : ViewModel() {

    private val _state = MutableStateFlow(AccountState())
    val state: StateFlow<AccountState> = _state.asStateFlow()

    private val _events = Channel<AccountEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        account.currentUser()?.let { u ->
            _state.update { it.copy(form = AccountForm(u.nombreUsuario, u.email, u.nivelPreferido)) }
        }
    }

    val username: String get() = account.currentUser()?.nombreUsuario.orEmpty()

    /** Guarda lo escrito en los datos de la cuenta y lo valida. */
    fun updateForm(form: AccountForm) = _state.update { it.copy(form = form, errors = validate(form), error = null) }

    /** Guarda lo escrito en el cambio de contraseña y lo valida. */
    fun updatePassword(form: PasswordForm) = _state.update { it.copy(password = form, passwordErrors = validate(form), error = null) }

    /** Envía el nombre, el correo y el nivel al servidor. */
    fun save() {
        val s = _state.value
        val errors = validate(s.form)
        _state.update { it.copy(errors = errors) }
        if (errors.any || s.working) return
        _state.update { it.copy(working = true) }
        viewModelScope.launch {
            when (val r = account.update(s.form.username, s.form.email, s.form.level)) {
                is ApiResult.Ok -> {
                    _state.update { it.copy(working = false) }
                    _events.send(AccountEvent.Saved)
                }
                is ApiResult.Fail -> _state.update { it.copy(working = false, errors = withServerError(it.errors, r.error), error = r.error) }
            }
        }
    }

    /** Cambia la contraseña si los tres campos son correctos. */
    fun changePassword() {
        val s = _state.value
        val errors = validate(s.password)
        _state.update { it.copy(passwordErrors = errors, showPasswordErrors = true) }
        if (errors.any || s.working) return
        _state.update { it.copy(working = true) }
        viewModelScope.launch {
            when (val r = account.changePassword(s.password.current, s.password.new)) {
                is ApiResult.Ok -> {
                    _state.update { it.copy(working = false, password = PasswordForm(), showPasswordErrors = false) }
                    _events.send(AccountEvent.PasswordChanged)
                }
                is ApiResult.Fail -> {
                    val wrong = (r.error as? ApiError.Validation)?.fields?.containsKey("contrasenaActual") == true
                    _state.update {
                        it.copy(working = false, passwordErrors = it.passwordErrors.copy(wrongCurrent = wrong), error = if (wrong) null else r.error)
                    }
                }
            }
        }
    }

    /** Borra la cuenta y cierra la sesión. */
    fun delete() {
        if (_state.value.working) return
        _state.update { it.copy(working = true) }
        viewModelScope.launch {
            when (val r = account.delete()) {
                is ApiResult.Ok -> _events.send(AccountEvent.Deleted)
                is ApiResult.Fail -> _state.update { it.copy(working = false, error = r.error) }
            }
        }
    }

    /** Marca el nombre o el correo repetido que devuelve el servidor. */
    private fun withServerError(errors: AccountErrors, error: ApiError): AccountErrors = when (error) {
        is ApiError.Conflict -> {
            val msg = error.message.orEmpty().lowercase()
            if (msg.contains("email") || msg.contains("correo")) errors.copy(emailTaken = error.message)
            else errors.copy(usernameTaken = true)
        }
        is ApiError.Validation -> errors.copy(
            username = errors.username || "nombreUsuario" in error.fields,
            emailTaken = error.fields["email"],
        )
        else -> errors
    }

    /** Valida el nombre y el correo. */
    private fun validate(f: AccountForm) = AccountErrors(
        username = !Validators.username(f.username),
        email = Validators.email(f.email),
    )

    /** Valida la contraseña actual, la nueva y su repetición. */
    private fun validate(f: PasswordForm) = PasswordErrors(
        current = f.current.isEmpty(),
        new = Validators.password(f.new),
        repeat = f.repeat != f.new,
    )

    companion object {
        val Factory = factory { c, _ -> AccountViewModel(c.account) }
    }
}
