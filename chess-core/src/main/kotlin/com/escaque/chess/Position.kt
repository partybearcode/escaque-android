package com.escaque.chess

class Position private constructor(
    private val board: Array<Piece?>,
    val sideToMove: Side,
    val castling: Int,
    val epSquare: Int?,
    val halfmoveClock: Int,
    val fullmoveNumber: Int,
) {
    /** Devuelve la pieza de una casilla. */
    operator fun get(sq: Int): Piece? = board[sq]

    private var cachedLegal: List<Move>? = null

    /** Todas las jugadas legales del bando que mueve. */
    fun legalMoves(): List<Move> =
        cachedLegal ?: pseudoMoves().filter { !play(it).isKingAttacked(sideToMove) }.also { cachedLegal = it }

    /** Devuelve las jugadas legales desde una casilla. */
    fun legalMovesFrom(sq: Int): List<Move> = legalMoves().filter { it.from == sq }

    /** Indica si una jugada es legal. */
    fun isLegal(move: Move): Boolean = move in legalMoves()

    /** Devuelve la casilla del rey de un bando. */
    fun kingSquare(side: Side): Int = board.indices.first { board[it] == Piece(PieceType.KING, side) }

    /** Indica si el bando que mueve está en jaque. */
    fun isCheck(): Boolean = isKingAttacked(sideToMove)
    /** Indica si es jaque mate. */
    fun isCheckmate(): Boolean = isCheck() && legalMoves().isEmpty()
    /** Indica si es ahogado. */
    fun isStalemate(): Boolean = !isCheck() && legalMoves().isEmpty()

    /** Material insuficiente para dar mate (K-K, K+menor-K, K+A-K+A del mismo color). */
    fun isInsufficientMaterial(): Boolean {
        val rest = board.withIndex().filter { it.value != null && it.value!!.type != PieceType.KING }
        if (rest.isEmpty()) return true
        if (rest.any { it.value!!.type in setOf(PieceType.PAWN, PieceType.ROOK, PieceType.QUEEN) }) return false
        if (rest.size == 1) return true
        return rest.all { it.value!!.type == PieceType.BISHOP } &&
            rest.map { Square.isLight(it.index) }.distinct().size == 1
    }

    val repetitionKey: String get() = toFen().split(' ').take(4).joinToString(" ")

    /** Aplica una jugada (se supone pseudolegal) y devuelve la nueva posición. */
    fun play(move: Move): Position {
        val b = board.copyOf()
        val piece = b[move.from] ?: error("No hay pieza en ${Square.name(move.from)}")
        val captured = b[move.to]
        var newEp: Int? = null
        var castle = castling

        b[move.to] = if (move.promotion != null) Piece(move.promotion, piece.side) else piece
        b[move.from] = null

        if (piece.type == PieceType.PAWN) {
            if (move.to == epSquare) {
                val capSq = if (piece.side == Side.WHITE) move.to - 8 else move.to + 8
                b[capSq] = null
            }
            if (kotlin.math.abs(move.to - move.from) == 16) newEp = (move.from + move.to) / 2
        }
        if (piece.type == PieceType.KING && kotlin.math.abs(move.to - move.from) == 2) {
            val rank = Square.rank(move.from)
            if (move.to > move.from) {
                b[Square.of(5, rank)] = b[Square.of(7, rank)]; b[Square.of(7, rank)] = null
            } else {
                b[Square.of(3, rank)] = b[Square.of(0, rank)]; b[Square.of(0, rank)] = null
            }
        }
        castle = castle and CASTLE_MASK[move.from] and CASTLE_MASK[move.to]

        val resetClock = piece.type == PieceType.PAWN || captured != null || move.to == epSquare && piece.type == PieceType.PAWN
        return Position(
            b, sideToMove.opposite, castle, newEp,
            if (resetClock) 0 else halfmoveClock + 1,
            if (sideToMove == Side.BLACK) fullmoveNumber + 1 else fullmoveNumber,
        )
    }

    /** Pasa el turno sin mover (solo para análisis de amenazas). */
    fun withSideToMove(side: Side): Position = Position(
        board.copyOf(), side, castling, null, halfmoveClock,
        if (sideToMove == Side.BLACK && side == Side.WHITE) fullmoveNumber + 1 else fullmoveNumber,
    )

    /** Indica si el rey de un bando está atacado. */
    fun isKingAttacked(side: Side): Boolean {
        val k = board.indices.firstOrNull { board[it] == Piece(PieceType.KING, side) } ?: return false
        return isAttacked(k, side.opposite)
    }

    /** ¿Ataca algún peón/pieza de [by] la casilla [sq]? */
    fun isAttacked(sq: Int, by: Side): Boolean {
        val f = Square.file(sq)
        val r = Square.rank(sq)
        val pr = if (by == Side.WHITE) r - 1 else r + 1
        for (df in intArrayOf(-1, 1)) {
            if (Square.isValid(f + df, pr) && board[Square.of(f + df, pr)] == Piece(PieceType.PAWN, by)) return true
        }
        for ((df, dr) in KNIGHT_DIRS) {
            if (Square.isValid(f + df, r + dr) && board[Square.of(f + df, r + dr)] == Piece(PieceType.KNIGHT, by)) return true
        }
        for ((df, dr) in KING_DIRS) {
            if (Square.isValid(f + df, r + dr) && board[Square.of(f + df, r + dr)] == Piece(PieceType.KING, by)) return true
        }
        for ((df, dr) in ROOK_DIRS) {
            if (slideHits(f, r, df, dr, by, PieceType.ROOK)) return true
        }
        for ((df, dr) in BISHOP_DIRS) {
            if (slideHits(f, r, df, dr, by, PieceType.BISHOP)) return true
        }
        return false
    }

    /** Indica si una pieza de largo alcance ataca en una dirección. */
    private fun slideHits(f: Int, r: Int, df: Int, dr: Int, by: Side, type: PieceType): Boolean {
        var x = f + df
        var y = r + dr
        while (Square.isValid(x, y)) {
            val p = board[Square.of(x, y)]
            if (p != null) return p.side == by && (p.type == type || p.type == PieceType.QUEEN)
            x += df; y += dr
        }
        return false
    }

    /** Genera las jugadas sin comprobar el jaque. */
    private fun pseudoMoves(): List<Move> {
        val moves = ArrayList<Move>(48)
        for (sq in 0 until 64) {
            val p = board[sq] ?: continue
            if (p.side != sideToMove) continue
            val f = Square.file(sq)
            val r = Square.rank(sq)
            when (p.type) {
                PieceType.PAWN -> pawnMoves(sq, f, r, moves)
                PieceType.KNIGHT -> stepMoves(sq, f, r, KNIGHT_DIRS, moves)
                PieceType.BISHOP -> slideMoves(sq, f, r, BISHOP_DIRS, moves)
                PieceType.ROOK -> slideMoves(sq, f, r, ROOK_DIRS, moves)
                PieceType.QUEEN -> slideMoves(sq, f, r, KING_DIRS, moves)
                PieceType.KING -> {
                    stepMoves(sq, f, r, KING_DIRS, moves)
                    castleMoves(sq, moves)
                }
            }
        }
        return moves
    }

    /** Genera las jugadas de un peón. */
    private fun pawnMoves(sq: Int, f: Int, r: Int, out: MutableList<Move>) {
        val dir = if (sideToMove == Side.WHITE) 1 else -1
        val startRank = if (sideToMove == Side.WHITE) 1 else 6
        val lastRank = if (sideToMove == Side.WHITE) 7 else 0
        /** Añade la jugada o sus cuatro coronaciones. */
        fun add(to: Int) {
            if (Square.rank(to) == lastRank) PieceType.PROMOTIONS.forEach { out += Move(sq, to, it) }
            else out += Move(sq, to)
        }
        val one = Square.of(f, r + dir)
        if (Square.isValid(f, r + dir) && board[one] == null) {
            add(one)
            val two = Square.of(f, r + 2 * dir)
            if (r == startRank && board[two] == null) out += Move(sq, two)
        }
        for (df in intArrayOf(-1, 1)) {
            if (!Square.isValid(f + df, r + dir)) continue
            val to = Square.of(f + df, r + dir)
            val target = board[to]
            if (target != null && target.side != sideToMove || to == epSquare) add(to)
        }
    }

    /** Genera las jugadas de rey o caballo. */
    private fun stepMoves(sq: Int, f: Int, r: Int, dirs: Array<IntArray>, out: MutableList<Move>) {
        for ((df, dr) in dirs) {
            if (!Square.isValid(f + df, r + dr)) continue
            val to = Square.of(f + df, r + dr)
            val t = board[to]
            if (t == null || t.side != sideToMove) out += Move(sq, to)
        }
    }

    /** Genera las jugadas de alfil, torre o dama. */
    private fun slideMoves(sq: Int, f: Int, r: Int, dirs: Array<IntArray>, out: MutableList<Move>) {
        for ((df, dr) in dirs) {
            var x = f + df
            var y = r + dr
            while (Square.isValid(x, y)) {
                val to = Square.of(x, y)
                val t = board[to]
                if (t == null) out += Move(sq, to)
                else {
                    if (t.side != sideToMove) out += Move(sq, to)
                    break
                }
                x += df; y += dr
            }
        }
    }

    /** Genera los enroques posibles. */
    private fun castleMoves(sq: Int, out: MutableList<Move>) {
        val white = sideToMove == Side.WHITE
        val home = if (white) 4 else 60
        if (sq != home) return
        val enemy = sideToMove.opposite
        val kBit = if (white) 1 else 4
        val qBit = if (white) 2 else 8
        if (castling and kBit != 0 && board[home + 1] == null && board[home + 2] == null &&
            board[home + 3] == Piece(PieceType.ROOK, sideToMove) &&
            !isAttacked(home, enemy) && !isAttacked(home + 1, enemy) && !isAttacked(home + 2, enemy)
        ) out += Move(home, home + 2)
        if (castling and qBit != 0 && board[home - 1] == null && board[home - 2] == null && board[home - 3] == null &&
            board[home - 4] == Piece(PieceType.ROOK, sideToMove) &&
            !isAttacked(home, enemy) && !isAttacked(home - 1, enemy) && !isAttacked(home - 2, enemy)
        ) out += Move(home, home - 2)
    }

    /** Notación algebraica estándar (SAN) en inglés: Nf3, exd5, O-O, e8=Q+. */
    fun toSan(move: Move): String {
        val piece = this[move.from] ?: return move.uci
        val sb = StringBuilder()
        if (piece.type == PieceType.KING && kotlin.math.abs(move.to - move.from) == 2) {
            sb.append(if (move.to > move.from) "O-O" else "O-O-O")
        } else {
            val capture = this[move.to] != null || (piece.type == PieceType.PAWN && move.to == epSquare)
            if (piece.type == PieceType.PAWN) {
                if (capture) sb.append('a' + Square.file(move.from))
            } else {
                sb.append(piece.type.letter.uppercaseChar())
                val rivals = legalMoves().filter {
                    it.to == move.to && it.from != move.from && this[it.from]?.type == piece.type
                }
                if (rivals.isNotEmpty()) {
                    val sameFile = rivals.any { Square.file(it.from) == Square.file(move.from) }
                    val sameRank = rivals.any { Square.rank(it.from) == Square.rank(move.from) }
                    when {
                        !sameFile -> sb.append('a' + Square.file(move.from))
                        !sameRank -> sb.append('1' + Square.rank(move.from))
                        else -> sb.append(Square.name(move.from))
                    }
                }
            }
            if (capture) sb.append('x')
            sb.append(Square.name(move.to))
            if (move.promotion != null) sb.append('=').append(move.promotion.letter.uppercaseChar())
        }
        val next = play(move)
        if (next.isCheckmate()) sb.append('#') else if (next.isCheck()) sb.append('+')
        return sb.toString()
    }

    /** Interpreta una jugada en SAN (tolera "0-0", falta de "=", desambiguación de más y !?+#). */
    fun parseSan(san: String): Move? {
        val clean = normalizeSan(san)
        if (clean == "O-O" || clean == "O-O-O") {
            return legalMoves().firstOrNull {
                this[it.from]?.type == PieceType.KING && kotlin.math.abs(it.to - it.from) == 2 && (it.to > it.from) == (clean == "O-O")
            }
        }
        val m = SAN_REGEX.matchEntire(clean) ?: return null
        return legalMoves().filter { matches(it, m) }.singleOrNull()
    }

    /** Comprueba si una jugada encaja con una SAN leída. */
    private fun matches(move: Move, m: MatchResult): Boolean {
        val piece = this[move.from] ?: return false
        val (letter, fromFile, fromRank, _, dest, promo) = m.destructured
        val type = if (letter.isEmpty()) PieceType.PAWN else PieceType.fromLetter(letter[0]) ?: return false
        if (piece.type != type || Square.name(move.to) != dest) return false
        if (fromFile.isNotEmpty() && 'a' + Square.file(move.from) != fromFile[0]) return false
        if (fromRank.isNotEmpty() && '1' + Square.rank(move.from) != fromRank[0]) return false
        val promoType = promo.lastOrNull()?.let { PieceType.fromLetter(it) }
        return promoType == move.promotion
    }

    /** Convierte una jugada UCI en jugada legal. */
    fun parseUci(uci: String): Move? = Move.fromUci(uci)?.takeIf { isLegal(it) }

    /** Escribe la posición en FEN. */
    fun toFen(): String {
        val sb = StringBuilder()
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0..7) {
                val p = board[Square.of(file, rank)]
                if (p == null) empty++ else {
                    if (empty > 0) { sb.append(empty); empty = 0 }
                    sb.append(p.fenChar)
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        sb.append(if (sideToMove == Side.WHITE) " w " else " b ")
        val c = buildString {
            if (castling and 1 != 0) append('K')
            if (castling and 2 != 0) append('Q')
            if (castling and 4 != 0) append('k')
            if (castling and 8 != 0) append('q')
        }
        sb.append(c.ifEmpty { "-" })
        sb.append(' ').append(epSquare?.let { Square.name(it) } ?: "-")
        sb.append(' ').append(halfmoveClock).append(' ').append(fullmoveNumber)
        return sb.toString()
    }

    /** Devuelve el FEN de la posición. */
    override fun toString(): String = toFen()

    companion object {
        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        private val KNIGHT_DIRS = arrayOf(
            intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
            intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2),
        )
        private val ROOK_DIRS = arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1))
        private val BISHOP_DIRS = arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))
        private val KING_DIRS = ROOK_DIRS + BISHOP_DIRS

        private val CASTLE_MASK = IntArray(64) { 15 }.also {
            it[0] = 15 and 2.inv(); it[4] = 15 and 3.inv(); it[7] = 15 and 1.inv()
            it[56] = 15 and 8.inv(); it[60] = 15 and 12.inv(); it[63] = 15 and 4.inv()
        }

        private val SAN_REGEX = Regex("([NBRQK]?)([a-h]?)([1-8]?)(x?)([a-h][1-8])((?:=?[NBRQ])?)")

        /** Quita de la SAN los signos que no cambian la jugada. */
        private fun normalizeSan(san: String): String =
            san.trim().replace("0-0-0", "O-O-O").replace("0-0", "O-O")
                .trimEnd('+', '#', '!', '?').replace("=", "").replace("e.p.", "").trim()

        /** Devuelve la posición inicial. */
        fun startPosition(): Position = fromFen(START_FEN)

        /** Lee una posición FEN. Lanza [IllegalArgumentException] si no es válida. */
        fun fromFen(fen: String): Position {
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.size >= 2) { "FEN incompleto: $fen" }
            val board = arrayOfNulls<Piece>(64)
            val rows = parts[0].split('/')
            require(rows.size == 8) { "FEN debe tener 8 filas: $fen" }
            for ((i, row) in rows.withIndex()) {
                val rank = 7 - i
                var file = 0
                for (c in row) {
                    if (c.isDigit()) file += c - '0'
                    else {
                        require(file < 8) { "Fila demasiado larga en FEN: $fen" }
                        board[Square.of(file, rank)] = Piece.fromFenChar(c) ?: throw IllegalArgumentException("Pieza '$c' no válida")
                        file++
                    }
                }
                require(file == 8) { "Fila ${8 - i} con $file casillas: $fen" }
            }
            val side = when (parts[1]) {
                "w" -> Side.WHITE
                "b" -> Side.BLACK
                else -> throw IllegalArgumentException("Turno no válido: ${parts[1]}")
            }
            var castling = 0
            parts.getOrNull(2)?.forEach {
                when (it) { 'K' -> castling = castling or 1; 'Q' -> castling = castling or 2; 'k' -> castling = castling or 4; 'q' -> castling = castling or 8 }
            }
            if (board[4] != Piece(PieceType.KING, Side.WHITE)) castling = castling and 3.inv()
            if (board[7] != Piece(PieceType.ROOK, Side.WHITE)) castling = castling and 1.inv()
            if (board[0] != Piece(PieceType.ROOK, Side.WHITE)) castling = castling and 2.inv()
            if (board[60] != Piece(PieceType.KING, Side.BLACK)) castling = castling and 12.inv()
            if (board[63] != Piece(PieceType.ROOK, Side.BLACK)) castling = castling and 4.inv()
            if (board[56] != Piece(PieceType.ROOK, Side.BLACK)) castling = castling and 8.inv()
            val ep = parts.getOrNull(3)?.let { if (it == "-") null else Square.parse(it) }
            val half = parts.getOrNull(4)?.toIntOrNull() ?: 0
            val full = parts.getOrNull(5)?.toIntOrNull() ?: 1
            require(board.count { it == Piece(PieceType.KING, Side.WHITE) } == 1 &&
                board.count { it == Piece(PieceType.KING, Side.BLACK) } == 1) { "Debe haber un rey de cada color" }
            return Position(board, side, castling, ep, half, full)
        }
    }
}
