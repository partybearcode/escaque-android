package com.escaque.app.ui.base

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.escaque.app.AppContainer
import com.escaque.app.EscaqueApp

/** Crea la Factory de un ViewModel pasándole las dependencias del contenedor y los extras del Intent. */
inline fun <reified VM : ViewModel> factory(crossinline create: (AppContainer, SavedStateHandle) -> VM): ViewModelProvider.Factory =
    viewModelFactory {
        initializer { create((this[APPLICATION_KEY] as EscaqueApp).container, createSavedStateHandle()) }
    }
