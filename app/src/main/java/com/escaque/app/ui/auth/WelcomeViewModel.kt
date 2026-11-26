package com.escaque.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.app.data.AuthRepository
import com.escaque.app.ui.base.factory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class WelcomeViewModel(private val auth: AuthRepository) : ViewModel() {

    private val _guestReady = Channel<Unit>(Channel.BUFFERED)
    val guestReady = _guestReady.receiveAsFlow()

    /** Entra como invitado y avisa a la pantalla para ir al Inicio. */
    fun continueAsGuest() {
        viewModelScope.launch {
            auth.continueAsGuest()
            _guestReady.send(Unit)
        }
    }

    companion object {
        val Factory = factory { c, _ -> WelcomeViewModel(c.auth) }
    }
}
