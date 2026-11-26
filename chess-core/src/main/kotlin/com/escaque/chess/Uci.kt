package com.escaque.chess

data class Score(val centipawns: Int?, val mate: Int?) {
    val pawns: Double
        get() = when {
            mate != null -> if (mate > 0) 20.0 else -20.0
            centipawns != null -> (centipawns / 100.0).coerceIn(-20.0, 20.0)
            else -> 0.0
        }

    val label: String
        get() = when {
            mate != null -> if (mate > 0) "M$mate" else "-M${-mate}"
            centipawns != null -> "%+.2f".format(java.util.Locale.ROOT, centipawns / 100.0)
            else -> "0.00"
        }

    /** Devuelve la puntuación vista desde el otro bando. */
    fun negate(): Score = Score(centipawns?.let { -it }, mate?.let { -it })
}

data class EngineInfo(
    val depth: Int,
    val multipv: Int,
    val score: Score,
    val pv: List<String>,
) {
    val bestMove: String? get() = pv.firstOrNull()
}

object UciParser {
    /** Lee una línea info de UCI y pasa la puntuación a blancas. */
    fun parseInfo(line: String, sideToMove: Side): EngineInfo? {
        if (!line.startsWith("info ") || " pv " !in line || " score " !in line) return null
        val t = line.split(' ')
        var depth = 0
        var multipv = 1
        var cp: Int? = null
        var mate: Int? = null
        var pv = emptyList<String>()
        var i = 1
        while (i < t.size) {
            when (t[i]) {
                "depth" -> depth = t.getOrNull(++i)?.toIntOrNull() ?: 0
                "multipv" -> multipv = t.getOrNull(++i)?.toIntOrNull() ?: 1
                "score" -> {
                    when (t.getOrNull(++i)) {
                        "cp" -> cp = t.getOrNull(++i)?.toIntOrNull()
                        "mate" -> mate = t.getOrNull(++i)?.toIntOrNull()
                    }
                }
                "pv" -> { pv = t.subList(i + 1, t.size).filter { it.isNotBlank() }; i = t.size }
            }
            i++
        }
        val score = Score(cp, mate).let { if (sideToMove == Side.BLACK) it.negate() else it }
        return EngineInfo(depth, multipv, score, pv)
    }

    /** De "bestmove e2e4 ponder e7e5" saca "e2e4"; null si no hay jugada ("(none)"). */
    fun parseBestMove(line: String): String? {
        if (!line.startsWith("bestmove")) return null
        return line.split(' ').getOrNull(1)?.takeIf { it != "(none)" && it.length >= 4 }
    }

    /** Convierte una variante UCI en SAN legible a partir de una posición. */
    fun pvToSan(start: Position, pv: List<String>, max: Int = 8): List<String> {
        var pos = start
        val out = mutableListOf<String>()
        for (uci in pv.take(max)) {
            val mv = pos.parseUci(uci) ?: break
            out += pos.toSan(mv)
            pos = pos.play(mv)
        }
        return out
    }
}
