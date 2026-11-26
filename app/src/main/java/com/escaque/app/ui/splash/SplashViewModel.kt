package com.escaque.app.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.app.data.AuthRepository
import com.escaque.app.ui.base.factory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SplashDestination { HOME, WELCOME }

class SplashViewModel(private val auth: AuthRepository) : ViewModel() {

    private val _destination = MutableStateFlow<SplashDestination?>(null)
    val destination: StateFlow<SplashDestination?> = _destination.asStateFlow()

    private var hasSession: Boolean? = null
    private var permissionDone = false

    init {
        viewModelScope.launch {
            val restored = auth.restore()
            delay(ANIMATION_MS)
            hasSession = restored
            decide()
        }
    }

    /** Avisa de que el usuario ya ha respondido al permiso de red local. */
    fun onPermissionHandled() {
        permissionDone = true
        decide()
    }

    /** Elige la siguiente pantalla cuando ya se ha cargado la sesión y se ha pedido el permiso. */
    private fun decide() {
        val session = hasSession ?: return
        if (!permissionDone) return
        _destination.value = if (session) SplashDestination.HOME else SplashDestination.WELCOME
    }

    companion object {
        private const val ANIMATION_MS = 1200L
        val Factory = factory { c, _ -> SplashViewModel(c.auth) }
    }
}
