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

data class RegisterForm(
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val repeat: String = "",
    val terms: Boolean = false,
)

data class RegisterErrors(
    val username: Boolean = false,
    val usernameTaken: Boolean = false,
    val email: Validators.EmailError? = null,
    val emailTaken: String? = null,
    val password: Validators.PasswordError? = null,
    val repeat: Boolean = false,
    val terms: Boolean = false,
) {
    val count: Int
        get() = listOf(username || usernameTaken, email != null || emailTaken != null, password != null, repeat, terms).count { it }
}

data class RegisterState(
    val form: RegisterForm = RegisterForm(),
    val errors: RegisterErrors = RegisterErrors(),
    val showErrors: Boolean = false,
    val loading: Boolean = false,
    val serverError: ApiError? = null,
) {
    val canSubmit: Boolean get() = errors.count == 0 && !loading
}

class RegisterViewModel(private val auth: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(RegisterState(errors = validate(RegisterForm())))
    val state: StateFlow<RegisterState> = _state.asStateFlow()

    private val _created = Channel<String>(Channel.BUFFERED)
    val created = _created.receiveAsFlow()

    /** Guarda lo escrito y vuelve a validar. */
    fun update(form: RegisterForm) {
        _state.update { it.copy(form = form, errors = validate(form), serverError = null) }
    }

    /** Muestra los errores y, si no hay, crea la cuenta. */
    fun submit() {
        val s = _state.value
        _state.update { it.copy(showErrors = true) }
        if (s.errors.count > 0) return
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            when (val r = auth.register(s.form.username, s.form.email, s.form.password)) {
                is ApiResult.Ok -> _created.send(r.value.nombreUsuario)
                is ApiResult.Fail -> _state.update { st -> st.copy(errors = withServerError(st.errors, r.error), serverError = r.error) }
            }
            _state.update { it.copy(loading = false) }
        }
    }

    /** Marca en su campo el nombre o el correo repetido que devuelve el servidor. */
    private fun withServerError(errors: RegisterErrors, error: ApiError): RegisterErrors = when (error) {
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

    /** Valida cada campo con las mismas reglas que el backend. */
    private fun validate(f: RegisterForm) = RegisterErrors(
        username = !Validators.username(f.username),
        email = Validators.email(f.email),
        password = Validators.password(f.password),
        repeat = f.repeat.isEmpty() || f.repeat != f.password,
        terms = !f.terms,
    )

    companion object {
        val Factory = factory { c, _ -> RegisterViewModel(c.auth) }
    }
}
