package com.escaque.app.data.session

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.escaque.api.ApiClient
import com.escaque.api.dto.UsuarioDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

sealed interface Session {
    data object None : Session
    data object Guest : Session
    data class User(val token: String, val user: UsuarioDto) : Session
}

private val Context.dataStore by preferencesDataStore(name = "sesion")

class SessionStore(private val context: Context) {

    private val _session = MutableStateFlow<Session>(Session.None)
    val session: StateFlow<Session> = _session.asStateFlow()

    val token: String? get() = (_session.value as? Session.User)?.token
    val user: UsuarioDto? get() = (_session.value as? Session.User)?.user
    val isLoggedIn: Boolean get() = _session.value is Session.User
    val isAdmin: Boolean get() = user?.esAdmin == true

    /** Carga la sesión guardada en el móvil al abrir la app. */
    suspend fun restore() {
        val prefs = context.dataStore.data.first()
        val token = prefs[KEY_TOKEN]
        val user = prefs[KEY_USER]?.let { runCatching { ApiClient.json.decodeFromString(UsuarioDto.serializer(), it) }.getOrNull() }
        _session.value = when {
            token != null && user != null -> Session.User(token, user)
            prefs[KEY_GUEST] == true -> Session.Guest
            else -> Session.None
        }
    }

    /** Guarda la sesión del usuario; solo se escribe en disco si marca Recordarme. */
    suspend fun login(token: String, user: UsuarioDto, remember: Boolean) {
        _session.value = Session.User(token, user)
        context.dataStore.edit {
            it.clear()
            if (remember) {
                it[KEY_TOKEN] = token
                it[KEY_USER] = ApiClient.json.encodeToString(UsuarioDto.serializer(), user)
            }
        }
    }

    /** Actualiza los datos del usuario sin cambiar el token. */
    suspend fun updateUser(user: UsuarioDto) {
        val current = _session.value as? Session.User ?: return
        _session.value = current.copy(user = user)
        context.dataStore.edit {
            if (it[KEY_TOKEN] != null) it[KEY_USER] = ApiClient.json.encodeToString(UsuarioDto.serializer(), user)
        }
    }

    /** Entra como invitado. */
    suspend fun continueAsGuest() {
        _session.value = Session.Guest
        context.dataStore.edit {
            it.clear()
            it[KEY_GUEST] = true
        }
    }

    /** Cierra la sesión y borra lo guardado. */
    suspend fun logout() {
        _session.value = Session.None
        context.dataStore.edit { it.clear() }
    }

    /** Pasa a invitado cuando el servidor rechaza el token. */
    fun expire() {
        if (_session.value is Session.User) _session.value = Session.Guest
    }

    private companion object {
        val KEY_TOKEN = stringPreferencesKey("token")
        val KEY_USER = stringPreferencesKey("usuario")
        val KEY_GUEST = booleanPreferencesKey("invitado")
    }
}
