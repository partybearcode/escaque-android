package com.escaque.chess

enum class Goal { WIN, DRAW }

enum class PuzzleKind { STUDY, EXERCISE }

class Puzzle(
    val id: String,
    val number: Int,
    val goal: Goal,
    val difficulty: Int,
    val kind: PuzzleKind,
    val parentId: String?,
    val root: PgnNode,
    val rating: Int? = null,
) {
    val fen: String get() = root.position.toFen()
    val start: Position get() = root.position
    val player: Side get() = root.position.sideToMove

    val playerMoves: Int get() = (root.mainline().size + 1) / 2

    /** Solución principal en SAN con numeración. */
    fun solutionText(): String = Game.formatMoves(start, root.mainline().map { it.displaySan })

    companion object {
        /** Convierte las partidas del PGN de Escaque (con etiquetas EscaqueId, Goal...) en puzzles. */
        fun fromPgn(text: String): List<Puzzle> = PgnParser.parseAll(text).mapIndexedNotNull { i, g -> fromGame(g, i + 1) }

        /** Crea un puzzle del servidor a partir de su FEN y su solución en UCI. */
        fun fromUci(id: String, number: Int, fen: String, solution: String, rating: Int): Puzzle? {
            val start = runCatching { Position.fromFen(fen) }.getOrNull() ?: return null
            val root = PgnNode(null, null, null, start)
            var node = root
            for (uci in solution.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }) {
                val move = node.position.parseUci(uci) ?: return null
                val child = PgnNode(node, move, node.position.toSan(move), node.position.play(move))
                node.children += child
                node = child
            }
            if (root.children.isEmpty()) return null
            return Puzzle(
                id = id,
                number = number,
                goal = Goal.WIN,
                difficulty = ((rating - 400) / 250).coerceIn(1, 10),
                kind = PuzzleKind.EXERCISE,
                parentId = null,
                root = root,
                rating = rating,
            )
        }

        /** Crea un final a partir de una partida PGN. */
        fun fromGame(game: PgnGame, number: Int): Puzzle? {
            if (game.root.children.isEmpty()) return null
            return Puzzle(
                id = game["EscaqueId"] ?: "P-%04d".format(number),
                number = game["Round"]?.toIntOrNull() ?: number,
                goal = if (game["Goal"] == "draw") Goal.DRAW else Goal.WIN,
                difficulty = game["Difficulty"]?.toIntOrNull()?.coerceIn(1, 10) ?: 1,
                kind = if (game["Kind"] == "exercise") PuzzleKind.EXERCISE else PuzzleKind.STUDY,
                parentId = game["Parent"],
                root = game.root,
            )
        }
    }
}

sealed class Attempt {
    data class Correct(
        val node: PgnNode,
        val reply: PgnNode?,
        val solved: Boolean,
        val alternative: Boolean,
    ) : Attempt()

    data class KnownMistake(val node: PgnNode, val refutation: PgnNode?) : Attempt()

    data object Wrong : Attempt()

    data object Illegal : Attempt()
}

class PuzzleSession(val puzzle: Puzzle) {
    var current: PgnNode = puzzle.root
        private set
    var mistakes = 0
        private set
    var hintsUsed = 0
        private set
    var solutionShown = false
        private set

    val position: Position get() = current.position
    val isSolved: Boolean get() = current !== puzzle.root && current.children.none { !it.isMistake }
    val isPlayerTurn: Boolean get() = position.sideToMove == puzzle.player

    val playedLine: List<PgnNode>
        get() = generateSequence(current) { it.parent }.takeWhile { !it.isRoot }.toList().reversed()

    /** Comprueba la jugada del usuario contra la solución. */
    fun attempt(move: Move): Attempt {
        if (!isPlayerTurn || isSolved) return Attempt.Illegal
        if (!position.isLegal(move)) return Attempt.Illegal
        val match = current.children.firstOrNull { it.move == move } ?: alternativeMate(move)
        if (match == null) {
            mistakes++
            return Attempt.Wrong
        }
        if (match.isMistake) {
            mistakes++
            return Attempt.KnownMistake(match, match.mainChild)
        }
        current = match
        val reply = match.mainChild
        if (reply != null) current = reply
        val alternative = match !== match.parent?.mainChild || match.isAlternative
        return Attempt.Correct(match, reply, isSolved, alternative)
    }

    /** Acepta otro mate cuando la solución también da mate. */
    private fun alternativeMate(move: Move): PgnNode? {
        val expected = expectedMove() ?: return null
        if (!expected.position.isCheckmate()) return null
        val after = position.play(move)
        if (!after.isCheckmate()) return null
        return PgnNode(current, move, position.toSan(move), after).also {
            it.comment = "[%alt]"
            current.children += it
        }
    }

    /** Jugada que se espera ahora (para la pista o para mostrar la solución). */
    fun expectedMove(): PgnNode? = current.children.firstOrNull { !it.isMistake }

    /** Cuenta una pista y devuelve la jugada esperada. */
    fun useHint(): PgnNode? = expectedMove()?.also { hintsUsed++ }

    /** Avanza una jugada de la solución (jugador + respuesta) y la marca como vista. */
    fun showNextSolutionStep(): List<PgnNode> {
        val mine = expectedMove() ?: return emptyList()
        solutionShown = true
        current = mine
        val reply = mine.mainChild
        if (reply != null) current = reply
        return listOfNotNull(mine, reply)
    }

    /** Deshace la última jugada del jugador (y la respuesta del rival). */
    fun undo(): Boolean {
        if (current === puzzle.root) return false
        current = current.parent ?: puzzle.root
        while (!isPlayerTurn && current.parent != null) current = current.parent!!
        return true
    }

    /** Vuelve a empezar el puzzle. */
    fun reset() {
        current = puzzle.root
    }

    /** Puntuación sencilla: 3 estrellas sin errores ni pistas, 1 si se vio la solución. */
    fun stars(): Int = when {
        solutionShown -> 0
        mistakes == 0 && hintsUsed == 0 -> 3
        mistakes + hintsUsed <= 2 -> 2
        else -> 1
    }
}
