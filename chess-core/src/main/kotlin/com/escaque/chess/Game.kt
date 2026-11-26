package com.escaque.chess

enum class GameStatus {
    ONGOING, CHECKMATE, STALEMATE, INSUFFICIENT_MATERIAL, FIFTY_MOVES, THREEFOLD_REPETITION;

    val isOver: Boolean get() = this != ONGOING
}

data class PlayedMove(val move: Move, val san: String, val before: Position, val after: Position) {
    val isCapture: Boolean get() = san.contains('x')
    val isCheck: Boolean get() = san.endsWith('+') || san.endsWith('#')
}

class Game(startFen: String = Position.START_FEN) {
    val start: Position = Position.fromFen(startFen)
    private val _moves = mutableListOf<PlayedMove>()
    val moves: List<PlayedMove> get() = _moves

    val position: Position get() = _moves.lastOrNull()?.after ?: start
    val lastMove: PlayedMove? get() = _moves.lastOrNull()

    /** Juega una jugada legal y la guarda. */
    fun play(move: Move): PlayedMove? {
        val pos = position
        if (!pos.isLegal(move)) return null
        val played = PlayedMove(move, pos.toSan(move), pos, pos.play(move))
        _moves += played
        return played
    }

    /** Juega una jugada escrita en SAN. */
    fun playSan(san: String): PlayedMove? = position.parseSan(san)?.let { play(it) }
    /** Juega una jugada escrita en UCI. */
    fun playUci(uci: String): PlayedMove? = position.parseUci(uci)?.let { play(it) }

    /** Deshace la última jugada. */
    fun undo(): PlayedMove? = _moves.removeLastOrNull()

    /** Devuelve si la partida sigue o cómo ha terminado. */
    fun status(): GameStatus {
        val pos = position
        return when {
            pos.isCheckmate() -> GameStatus.CHECKMATE
            pos.isStalemate() -> GameStatus.STALEMATE
            pos.isInsufficientMaterial() -> GameStatus.INSUFFICIENT_MATERIAL
            pos.halfmoveClock >= 100 -> GameStatus.FIFTY_MOVES
            repetitions() >= 3 -> GameStatus.THREEFOLD_REPETITION
            else -> GameStatus.ONGOING
        }
    }

    /** Ganador si la partida acabó en mate; null en tablas o en curso. */
    fun winner(): Side? = if (status() == GameStatus.CHECKMATE) position.sideToMove.opposite else null

    /** Cuenta cuántas veces se ha repetido la posición actual. */
    private fun repetitions(): Int {
        val key = position.repetitionKey
        return (listOf(start) + _moves.map { it.after }).count { it.repetitionKey == key }
    }

    /** Lista de jugadas en formato "1. e4 e5 2. Nf3". */
    fun moveText(): String = formatMoves(start, _moves.map { it.san })

    /** Jugadas en UCI desde la posición inicial, para "position fen ... moves ...". */
    fun uciMoves(): List<String> = _moves.map { it.move.uci }

    companion object {
        /** Escribe las jugadas con su número de turno. */
        fun formatMoves(start: Position, sans: List<String>): String {
            val sb = StringBuilder()
            var number = start.fullmoveNumber
            var white = start.sideToMove == Side.WHITE
            for ((i, san) in sans.withIndex()) {
                if (white) sb.append(number).append(". ")
                else if (i == 0) sb.append(number).append("... ")
                sb.append(san).append(' ')
                if (!white) number++
                white = !white
            }
            return sb.toString().trim()
        }
    }
}
