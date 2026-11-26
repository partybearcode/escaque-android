package com.escaque.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class EscaqueApp : Application() {

    lateinit var container: AppContainer
        private set

    /** Crea las dependencias y aplica el modo oscuro guardado. */
    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        applyDarkMode(container.settings.darkMode)
    }

    companion object {
        /** Activa o quita el modo oscuro en toda la app. */
        fun applyDarkMode(dark: Boolean) {
            AppCompatDelegate.setDefaultNightMode(
                if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO,
            )
        }
    }
}
