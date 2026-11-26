package com.escaque.chess

data class ImportedPuzzle(val fen: String, val solution: String, val rating: Int, val source: String?)

data class PgnImportResult(
    val puzzles: List<ImportedPuzzle>,
    val games: Int,
    val withoutFen: Int,
    val invalid: Int,
    val duplicates: Int,
)

object PgnImport {

    const val MAX_PUZZLES = 2000
    private const val MAX_FEN = 100
    private const val MAX_SOLUTION = 400

    /** Saca los puzzles de un texto PGN y cuenta los descartes. */
    fun read(text: String): PgnImportResult {
        val games = PgnParser.parseAll(text)
        val seen = HashSet<String>()
        val puzzles = mutableListOf<ImportedPuzzle>()
        var withoutFen = 0
        var invalid = 0
        var duplicates = 0
        for (game in games) {
            val fen = game["FEN"]?.trim()
            if (fen.isNullOrEmpty()) {
                withoutFen++
                continue
            }
            val puzzle = toPuzzle(game, fen)
            when {
                puzzle == null -> invalid++
                !seen.add(puzzle.fen + "|" + puzzle.solution) -> duplicates++
                else -> puzzles += puzzle
            }
        }
        return PgnImportResult(puzzles, games.size, withoutFen, invalid, duplicates)
    }

    /** Convierte una partida con FEN en un puzzle. */
    private fun toPuzzle(game: PgnGame, fen: String): ImportedPuzzle? {
        if (fen.length > MAX_FEN || game.errors.any { it.startsWith("FEN") }) return null
        val moves = game.root.mainline().takeWhile { it.move != null }.map { it.move!!.uci }
        if (moves.isEmpty()) return null
        var solution = ""
        for (uci in moves) {
            val next = if (solution.isEmpty()) uci else "$solution $uci"
            if (next.length > MAX_SOLUTION) break
            solution = next
        }
        return ImportedPuzzle(
            fen = game.root.position.toFen(),
            solution = solution,
            rating = ratingOf(game, moves.size),
            source = game["Event"]?.trim()?.takeIf { it.isNotEmpty() && it != "?" }?.take(100),
        )
    }

    /** Devuelve el rating del PGN o lo estima por la longitud de la solución. */
    private fun ratingOf(game: PgnGame, plies: Int): Int {
        val tagged = (game["PuzzleRating"] ?: game["Rating"])?.trim()?.toIntOrNull()
        if (tagged != null && tagged in 400..3000) return tagged
        return when ((plies + 1) / 2) {
            1 -> 1000
            2 -> 1300
            3 -> 1600
            else -> 1900
        }
    }
}
