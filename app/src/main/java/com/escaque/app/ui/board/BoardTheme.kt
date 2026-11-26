package com.escaque.app.ui.board

import androidx.annotation.ColorRes
import com.escaque.app.R

enum class BoardTheme(val key: String, @ColorRes val light: Int, @ColorRes val dark: Int) {
    CLUB("club", R.color.board_club_light, R.color.board_club_dark),
    WOOD("wood", R.color.board_wood_light, R.color.board_wood_dark),
    BLUE("blue", R.color.board_blue_light, R.color.board_blue_dark);

    companion object {
        /** Devuelve el tema guardado en Ajustes o el de por defecto. */
        fun fromKey(key: String?): BoardTheme = entries.firstOrNull { it.key == key } ?: CLUB
    }
}
