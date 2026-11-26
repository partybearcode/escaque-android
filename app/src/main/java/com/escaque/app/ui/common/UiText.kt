package com.escaque.app.ui.common

import android.content.Context
import androidx.annotation.StringRes

data class UiText(@StringRes val id: Int, val args: List<Any> = emptyList()) {

    /** Devuelve el texto ya traducido con sus valores. */
    fun get(context: Context): String = context.getString(id, *args.toTypedArray())

    companion object {
        /** Crea un texto a partir de un recurso y sus valores. */
        fun of(@StringRes id: Int, vararg args: Any) = UiText(id, args.toList())
    }
}
