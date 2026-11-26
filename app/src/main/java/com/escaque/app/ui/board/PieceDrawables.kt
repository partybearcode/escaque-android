package com.escaque.app.ui.board

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources
import com.escaque.app.R
import com.escaque.chess.Piece
import com.escaque.chess.PieceType
import com.escaque.chess.Side

object PieceDrawables {
    /** Devuelve el dibujo de una pieza. */
    fun resource(piece: Piece): Int = when (piece.side) {
        Side.WHITE -> when (piece.type) {
            PieceType.PAWN -> R.drawable.piece_wpawn
            PieceType.KNIGHT -> R.drawable.piece_wknight
            PieceType.BISHOP -> R.drawable.piece_wbishop
            PieceType.ROOK -> R.drawable.piece_wrook
            PieceType.QUEEN -> R.drawable.piece_wqueen
            PieceType.KING -> R.drawable.piece_wking
        }
        Side.BLACK -> when (piece.type) {
            PieceType.PAWN -> R.drawable.piece_bpawn
            PieceType.KNIGHT -> R.drawable.piece_bknight
            PieceType.BISHOP -> R.drawable.piece_bbishop
            PieceType.ROOK -> R.drawable.piece_brook
            PieceType.QUEEN -> R.drawable.piece_bqueen
            PieceType.KING -> R.drawable.piece_bking
        }
    }

    /** Carga los 12 dibujos una vez por vista. */
    fun load(context: Context): Map<Piece, Drawable> =
        Side.entries.flatMap { s -> PieceType.entries.map { Piece(it, s) } }
            .associateWith { AppCompatResources.getDrawable(context, resource(it))!!.mutate() }
}
