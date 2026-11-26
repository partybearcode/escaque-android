package com.escaque.app.ui.common

import android.content.Context
import android.content.res.ColorStateList
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.escaque.api.dto.ColeccionDto
import com.escaque.api.dto.Nivel
import com.escaque.api.dto.PuzzleDto
import com.escaque.app.R
import com.escaque.app.ui.auth.Validators

object Labels {

    /** Nombre del grupo de niveles: 1 a 5 Peón, 6 a 10 Caballo y así hasta Rey. */
    fun levelName(context: Context, level: Int): String = context.getString(
        when ((level - 1) / 5) {
            0 -> R.string.level_peon
            1 -> R.string.level_caballo
            2 -> R.string.level_alfil
            3 -> R.string.level_torre
            4 -> R.string.level_dama
            else -> R.string.level_rey
        },
    )

    /** Nombre de un nivel de dificultad. */
    fun nivel(context: Context, nivel: Nivel): String = context.getString(
        when (nivel) {
            Nivel.FACIL -> R.string.difficulty_easy
            Nivel.MEDIA -> R.string.difficulty_medium
            Nivel.DIFICIL -> R.string.difficulty_hard
        },
    )

    /** Dificultad de un puzzle según su rating, con los mismos límites que el backend. */
    fun difficulty(context: Context, rating: Int): String = nivel(
        context,
        when {
            rating < 1200 -> Nivel.FACIL
            rating < 1350 -> Nivel.MEDIA
            else -> Nivel.DIFICIL
        },
    )

    /** Progreso de una colección: porcentaje, "7 de 18", "Nueva" o "Vacía". */
    fun progress(context: Context, total: Int, solved: Int): String = when {
        total == 0 -> context.getString(R.string.progress_empty)
        solved == 0 -> context.getString(R.string.progress_new)
        total <= 30 -> context.getString(R.string.progress_x_of_y, solved, total)
        else -> context.getString(R.string.progress_done, solved * 100 / total)
    }

    /** Oficial, Pública o Privada. */
    fun visibility(context: Context, c: ColeccionDto): String = context.getString(
        when {
            c.oficial -> R.string.collection_official
            c.publica -> R.string.collection_public
            else -> R.string.collection_private
        },
    )

    /** Temas de un puzzle separados por comas. */
    fun themes(context: Context, puzzle: PuzzleDto): String =
        puzzle.temas.joinToString(", ") { it.nombre }.ifEmpty { context.getString(R.string.theme_tactics) }

    /** Texto del error de un correo. */
    fun emailError(context: Context, error: Validators.EmailError): String = context.getString(
        when (error) {
            Validators.EmailError.EMPTY -> R.string.error_email_empty
            Validators.EmailError.NO_DOMAIN -> R.string.error_email_domain
            Validators.EmailError.FORMAT -> R.string.error_email_format
        },
    )

    /** Texto del error de una contraseña. */
    fun passwordError(context: Context, error: Validators.PasswordError): String = context.getString(
        when (error) {
            Validators.PasswordError.SHORT -> R.string.error_password_short
            Validators.PasswordError.LONG -> R.string.error_password_long
            Validators.PasswordError.WEAK -> R.string.error_password_weak
        },
    )

    /** Pinta una insignia con texto y borde del color indicado. */
    fun badge(view: TextView, text: String, @ColorRes color: Int) {
        val c = ContextCompat.getColor(view.context, color)
        view.text = text
        view.setTextColor(c)
        view.backgroundTintList = ColorStateList.valueOf(c)
    }
}
