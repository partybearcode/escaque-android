package com.escaque.app.data

import com.escaque.api.ApiResult
import com.escaque.api.EscaqueApi
import com.escaque.api.apiCall
import com.escaque.api.dto.LoginRequest
import com.escaque.api.dto.RegistroRequest
import com.escaque.api.dto.UsuarioDto
import com.escaque.api.map
import com.escaque.app.data.local.JsonFileStore
import com.escaque.app.data.session.Session
import com.escaque.app.data.session.SessionStore

class AuthRepository(
    private val api: () -> EscaqueApi,
    private val session: SessionStore,
    private val cache: JsonFileStore,
) {
    /** Carga la sesión guardada y dice si hay alguien (usuario o invitado). */
    suspend fun restore(): Boolean {
        session.restore()
        return session.session.value != Session.None
    }

    /** Inicia sesión y guarda el token. */
    suspend fun login(email: String, password: String, remember: Boolean): ApiResult<UsuarioDto> =
        apiCall { api().login(LoginRequest(email.trim(), password)) }.also { r ->
            if (r is ApiResult.Ok) {
                cache.clear()
                session.login(r.value.token, r.value.usuario, remember)
            }
        }.map { it.usuario }

    /** Crea la cuenta y deja la sesión iniciada. */
    suspend fun register(username: String, email: String, password: String): ApiResult<UsuarioDto> =
        apiCall { api().registro(RegistroRequest(username.trim(), email.trim(), password)) }.also { r ->
            if (r is ApiResult.Ok) {
                cache.clear()
                session.login(r.value.token, r.value.usuario, remember = true)
            }
        }.map { it.usuario }

    /** Entra como invitado. */
    suspend fun continueAsGuest() = session.continueAsGuest()

    /** Cierra la sesión y borra la caché. */
    suspend fun logout() {
        cache.clear()
        session.logout()
    }
}
