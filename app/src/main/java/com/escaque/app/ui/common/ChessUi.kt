package com.escaque.app.ui.common

import android.content.Context
import android.view.LayoutInflater
import com.escaque.app.R
import com.escaque.app.databinding.DialogPromotionBinding
import com.escaque.app.ui.board.PieceDrawables
import com.escaque.chess.Goal
import com.escaque.chess.Piece
import com.escaque.chess.PieceType
import com.escaque.chess.Puzzle
import com.escaque.chess.PuzzleKind
import com.escaque.chess.Side
import com.google.android.material.dialog.MaterialAlertDialogBuilder

object ChessUi {

    /** Devuelve el objetivo de un final según bando y resultado. */
    fun goalText(context: Context, puzzle: Puzzle): String = context.getString(
        when {
            puzzle.player == Side.WHITE && puzzle.goal == Goal.WIN -> R.string.goal_white_wins
            puzzle.player == Side.WHITE -> R.string.goal_white_draws
            puzzle.goal == Goal.WIN -> R.string.goal_black_wins
            else -> R.string.goal_black_draws
        },
    )

    /** Devuelve el título de un final. */
    fun title(context: Context, puzzle: Puzzle): String = context.getString(
        if (puzzle.kind == PuzzleKind.STUDY) R.string.study_number else R.string.exercise_number,
        puzzle.number,
    )

    /** Devuelve si el final es estudio o ejercicio. */
    fun kindLabel(context: Context, puzzle: Puzzle): String =
        context.getString(if (puzzle.kind == PuzzleKind.STUDY) R.string.kind_study else R.string.kind_exercise)

    /** Convierte milisegundos en minutos y segundos. */
    fun formatMillis(ms: Long): String {
        val s = ms / 1000
        return "%d:%02d".format(s / 60, s % 60)
    }

    /** Convierte una jugada en una frase para el lector de pantalla. */
    fun spokenMove(context: Context, san: String): String {
        val parts = mutableListOf<String>()
        val clean = san.trimEnd('+', '#', '!', '?')
        when {
            clean.startsWith("O-O-O") -> parts += context.getString(R.string.spoken_castle_long)
            clean.startsWith("O-O") -> parts += context.getString(R.string.spoken_castle_short)
            else -> {
                val promotion = clean.substringAfter('=', "").firstOrNull()
                val body = clean.substringBefore('=')
                val piece = pieceName(context, body.first())
                val target = body.takeLast(2)
                val words = StringBuilder(piece ?: context.getString(R.string.pawn))
                if (piece == null && 'x' in body) words.append(' ').append(body.first())
                if ('x' in body) words.append(' ').append(context.getString(R.string.spoken_capture))
                words.append(' ').append(target)
                parts += words.toString()
                if (promotion != null) {
                    pieceName(context, promotion)?.let { parts += context.getString(R.string.spoken_promotion, it) }
                }
            }
        }
        when {
            san.contains('#') -> parts += context.getString(R.string.spoken_mate)
            san.contains('+') -> parts += context.getString(R.string.spoken_check)
        }
        return parts.joinToString(", ")
    }

    /** Devuelve el nombre de la pieza de una letra SAN. */
    private fun pieceName(context: Context, letter: Char): String? = when (letter) {
        'K' -> context.getString(R.string.king)
        'Q' -> context.getString(R.string.queen)
        'R' -> context.getString(R.string.rook)
        'B' -> context.getString(R.string.bishop)
        'N' -> context.getString(R.string.knight)
        else -> null
    }

    /** Diálogo de coronación con las cuatro piezas posibles. */
    fun askPromotion(context: Context, side: Side, onChosen: (PieceType) -> Unit) {
        val binding = DialogPromotionBinding.inflate(LayoutInflater.from(context))
        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.promote_to)
            .setView(binding.root)
            .setCancelable(false)
            .create()
        listOf(
            binding.promoQueen to PieceType.QUEEN,
            binding.promoRook to PieceType.ROOK,
            binding.promoBishop to PieceType.BISHOP,
            binding.promoKnight to PieceType.KNIGHT,
        ).forEach { (button, type) ->
            button.setImageResource(PieceDrawables.resource(Piece(type, side)))
            button.setOnClickListener {
                dialog.dismiss()
                onChosen(type)
            }
        }
        dialog.show()
    }
}
