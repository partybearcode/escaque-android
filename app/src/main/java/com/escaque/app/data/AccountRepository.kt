package com.escaque.app.data

import com.escaque.api.ApiResult
import com.escaque.api.EscaqueApi
import com.escaque.api.apiCall
import com.escaque.api.apiCallNoBody
import com.escaque.api.dto.ActualizarUsuarioRequest
import com.escaque.api.dto.CambiarContrasenaRequest
import com.escaque.api.dto.EstadisticasDto
import com.escaque.api.dto.LogroDto
import com.escaque.api.dto.Nivel
import com.escaque.api.dto.UsuarioDto
import com.escaque.app.data.local.JsonFileStore
import com.escaque.app.data.session.SessionStore

class AccountRepository(
    private val api: () -> EscaqueApi,
    private val session: SessionStore,
    private val cache: JsonFileStore,
) {
    /** Usuario con sesión o null si es invitado. */
    fun currentUser(): UsuarioDto? = session.user

    /** Pide al servidor los datos del usuario y los guarda en la sesión. */
    suspend fun refresh(): ApiResult<UsuarioDto> =
        apiCall { api().yo() }.also { if (it is ApiResult.Ok) session.updateUser(it.value) }

    /** Estadísticas del perfil. */
    suspend fun stats(): ApiResult<EstadisticasDto> = apiCall { api().estadisticas() }

    /** Logros conseguidos. */
    suspend fun achievements(): ApiResult<List<LogroDto>> = apiCall { api().logros() }

    /** Cambia nombre, correo y nivel preferido. */
    suspend fun update(username: String, email: String, level: Nivel): ApiResult<UsuarioDto> =
        apiCall { api().actualizarYo(ActualizarUsuarioRequest(username.trim(), email.trim(), level)) }
            .also { if (it is ApiResult.Ok) session.updateUser(it.value) }

    /** Cambia la contraseña. */
    suspend fun changePassword(current: String, new: String): ApiResult<Unit> =
        apiCallNoBody { api().cambiarContrasena(CambiarContrasenaRequest(current, new)) }

    /** Borra la cuenta en el servidor y cierra la sesión. */
    suspend fun delete(): ApiResult<Unit> =
        apiCallNoBody { api().borrarYo() }.also {
            if (it is ApiResult.Ok) {
                cache.clear()
                session.logout()
            }
        }
}
