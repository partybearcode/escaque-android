package com.escaque.chess

data class ExportPuzzle(val fen: String, val solution: String, val title: String)

object PgnExport {

    /** Escribe los puzzles como partidas PGN. */
    fun write(puzzles: List<ExportPuzzle>, site: String = "Escaque"): String = buildString {
        for (p in puzzles) {
            val start = runCatching { Position.fromFen(p.fen) }.getOrNull() ?: continue
            val moves = movetext(start, p.solution) ?: continue
            appendLine("[Event \"${p.title.replace("\"", "'")}\"]")
            appendLine("[Site \"$site\"]")
            appendLine("[Result \"*\"]")
            appendLine("[SetUp \"1\"]")
            appendLine("[FEN \"${p.fen}\"]")
            appendLine()
            appendLine("$moves *")
            appendLine()
        }
    }

    /** "1.Qh5+ Kd7 2.Qf7#" a partir de las jugadas UCI; null si alguna no es legal. */
    private fun movetext(start: Position, solution: String): String? {
        val parts = mutableListOf<String>()
        var pos = start
        for ((i, uci) in solution.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.withIndex()) {
            val move = pos.parseUci(uci) ?: return null
            val san = pos.toSan(move)
            parts += when {
                pos.sideToMove == Side.WHITE -> "${pos.fullmoveNumber}.$san"
                i == 0 -> "${pos.fullmoveNumber}...$san"
                else -> san
            }
            pos = pos.play(move)
        }
        return parts.joinToString(" ").ifEmpty { null }
    }
}
