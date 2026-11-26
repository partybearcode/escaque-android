package com.escaque.chess

enum class Side {
    WHITE, BLACK;

    val opposite: Side get() = if (this == WHITE) BLACK else WHITE
}

enum class PieceType(val letter: Char) {
    PAWN('p'), KNIGHT('n'), BISHOP('b'), ROOK('r'), QUEEN('q'), KING('k');

    companion object {
        /** Devuelve el tipo de pieza de una letra. */
        fun fromLetter(c: Char): PieceType? = entries.firstOrNull { it.letter == c.lowercaseChar() }

        val PROMOTIONS = listOf(QUEEN, ROOK, BISHOP, KNIGHT)
    }
}

data class Piece(val type: PieceType, val side: Side) {
    val fenChar: Char get() = if (side == Side.WHITE) type.letter.uppercaseChar() else type.letter

    companion object {
        /** Devuelve la pieza de un carácter FEN. */
        fun fromFenChar(c: Char): Piece? {
            val type = PieceType.fromLetter(c) ?: return null
            return Piece(type, if (c.isUpperCase()) Side.WHITE else Side.BLACK)
        }
    }
}

object Square {
    /** Devuelve el número de casilla de una columna y una fila. */
    fun of(file: Int, rank: Int): Int = rank * 8 + file
    /** Devuelve la columna de una casilla. */
    fun file(sq: Int): Int = sq and 7
    /** Devuelve la fila de una casilla. */
    fun rank(sq: Int): Int = sq shr 3
    /** Indica si la columna y la fila están dentro del tablero. */
    fun isValid(file: Int, rank: Int): Boolean = file in 0..7 && rank in 0..7
    /** Devuelve el nombre de la casilla, como e4. */
    fun name(sq: Int): String = "${'a' + file(sq)}${'1' + rank(sq)}"
    /** Indica si la casilla es clara. */
    fun isLight(sq: Int): Boolean = (file(sq) + rank(sq)) % 2 == 1

    /** Convierte un nombre como e4 en número de casilla. */
    fun parse(text: String): Int? {
        if (text.length != 2) return null
        val f = text[0] - 'a'
        val r = text[1] - '1'
        return if (isValid(f, r)) of(f, r) else null
    }
}

data class Move(val from: Int, val to: Int, val promotion: PieceType? = null) {
    val uci: String get() = Square.name(from) + Square.name(to) + (promotion?.letter ?: "")

    /** Devuelve la jugada en UCI. */
    override fun toString(): String = uci

    companion object {
        /** Convierte un texto UCI en jugada. */
        fun fromUci(text: String): Move? {
            if (text.length !in 4..5) return null
            val from = Square.parse(text.substring(0, 2)) ?: return null
            val to = Square.parse(text.substring(2, 4)) ?: return null
            val promo = if (text.length == 5) PieceType.fromLetter(text[4]) ?: return null else null
            return Move(from, to, promo)
        }
    }
}
