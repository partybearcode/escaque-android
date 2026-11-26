package com.escaque.chess

class PgnNode(
    val parent: PgnNode?,
    val move: Move?,
    val san: String?,
    val position: Position,
) {
    val children = mutableListOf<PgnNode>()
    val nags = mutableSetOf<Int>()
    var comment: String = ""

    val isRoot: Boolean get() = parent == null
    val mainChild: PgnNode? get() = children.firstOrNull()

    val isMistake: Boolean get() = Nag.MISTAKE in nags || Nag.BLUNDER in nags

    val isAlternative: Boolean get() = comment.contains("[%alt]")

    val moveNumberLabel: String
        get() {
            val before = parent?.position ?: return ""
            return if (before.sideToMove == Side.WHITE) "${before.fullmoveNumber}." else "${before.fullmoveNumber}..."
        }

    /** La línea principal a partir de este nodo (sin incluirlo). */
    fun mainline(): List<PgnNode> = generateSequence(mainChild) { it.mainChild }.toList()

    val displaySan: String get() = (san ?: "") + Nag.symbolsFor(nags)
}

object Nag {
    const val GOOD = 1
    const val MISTAKE = 2
    const val BRILLIANT = 3
    const val BLUNDER = 4
    const val INTERESTING = 5
    const val DUBIOUS = 6
    const val DRAWISH = 10
    const val WHITE_WINS = 18
    const val BLACK_WINS = 19

    private val SYMBOLS = mapOf(1 to "!", 2 to "?", 3 to "!!", 4 to "??", 5 to "!?", 6 to "?!")
    private val SUFFIX = SYMBOLS.entries.associate { (k, v) -> v to k }

    /** Convierte códigos NAG en símbolos como ! o ?. */
    fun symbolsFor(nags: Set<Int>): String = nags.sorted().mapNotNull { SYMBOLS[it] }.joinToString("")
    /** Convierte un símbolo en su código NAG. */
    fun fromSuffix(suffix: String): Int? = SUFFIX[suffix]
}

class PgnGame(val headers: Map<String, String>, val root: PgnNode, val errors: List<String>) {
    /** Devuelve el valor de una etiqueta. */
    operator fun get(tag: String): String? = headers[tag]
}

object PgnParser {

    /** Lee todas las partidas de un texto PGN. */
    fun parseAll(text: String): List<PgnGame> {
        val games = mutableListOf<PgnGame>()
        val lexer = Lexer(text)
        while (true) {
            val game = parseGame(lexer) ?: break
            games += game
        }
        return games
    }

    /** Lee la primera partida de un texto PGN. */
    fun parseFirst(text: String): PgnGame? = parseGame(Lexer(text))

    /** Lee una partida con sus variantes y comentarios. */
    private fun parseGame(lx: Lexer): PgnGame? {
        val headers = linkedMapOf<String, String>()
        while (true) {
            lx.skipSpace()
            if (lx.peek() != '[') break
            lx.next()
            val line = lx.readUntil(']')
            val m = HEADER.matchEntire(line.trim())
            if (m != null) headers[m.groupValues[1]] = m.groupValues[2].replace("\\\"", "\"").replace("\\\\", "\\")
        }
        lx.skipSpace()
        if (headers.isEmpty() && lx.atEnd()) return null

        val errors = mutableListOf<String>()
        val start = try {
            headers["FEN"]?.let { Position.fromFen(it) } ?: Position.startPosition()
        } catch (e: IllegalArgumentException) {
            errors += "FEN no válido: ${e.message}"
            Position.startPosition()
        }
        val root = PgnNode(null, null, null, start)
        var current = root
        val stack = ArrayDeque<PgnNode>()
        var broken = false

        loop@ while (!lx.atEnd()) {
            val tok = lx.nextToken() ?: break
            when {
                tok == "(" -> {
                    stack.addLast(current)
                    current = current.parent ?: current
                }
                tok == ")" -> {
                    current = stack.removeLastOrNull() ?: current
                    broken = false
                }
                tok.startsWith("{") -> {
                    val c = tok.substring(1, tok.length - 1).trim()
                    if (c.isNotEmpty()) current.comment = if (current.comment.isEmpty()) c else current.comment + " " + c
                }
                tok.startsWith(";") -> Unit
                tok.startsWith("$") -> tok.substring(1).toIntOrNull()?.let { current.nags += it }
                tok in RESULTS -> if (stack.isEmpty()) break@loop
                MOVE_NUMBER.matches(tok) -> Unit
                tok == "--" || tok == "Z0" -> {
                    if (broken) continue@loop
                    val pos = current.position
                    val node = PgnNode(current, null, "--", pos.withSideToMove(pos.sideToMove.opposite))
                    current.children += node
                    current = node
                }
                else -> {
                    if (broken) continue@loop
                    var san = tok
                    val suffix = SUFFIX.find(san)?.value ?: ""
                    san = san.removeSuffix(suffix)
                    val move = current.position.parseSan(san)
                    if (move == null) {
                        errors += "Jugada ilegal o desconocida '$tok' en ${current.position.toFen()}"
                        broken = true
                        continue@loop
                    }
                    val node = PgnNode(current, move, san, current.position.play(move))
                    Nag.fromSuffix(suffix.trimStart('+', '#'))?.let { node.nags += it }
                    current.children += node
                    current = node
                }
            }
        }
        return PgnGame(headers, root, errors)
    }

    private val HEADER = Regex("""(\w+)\s+"(.*)"""")
    private val RESULTS = setOf("*", "1-0", "0-1", "1/2-1/2")
    private val MOVE_NUMBER = Regex("""\d+\.*""")
    private val SUFFIX = Regex("""[!?]+$""")

    private class Lexer(val s: String) {
        var i = 0
        /** Indica si se ha llegado al final del texto. */
        fun atEnd() = i >= s.length
        /** Devuelve el siguiente carácter sin avanzar. */
        fun peek(): Char? = if (i < s.length) s[i] else null
        /** Devuelve el siguiente carácter y avanza. */
        fun next(): Char = s[i++]
        /** Salta los espacios. */
        fun skipSpace() {
            while (i < s.length && (s[i].isWhitespace() || s[i] == '﻿')) i++
        }

        /** Lee hasta el carácter indicado. */
        fun readUntil(end: Char): String {
            val startIdx = i
            var inQuotes = false
            while (i < s.length) {
                val c = s[i]
                if (c == '"' && (i == 0 || s[i - 1] != '\\')) inQuotes = !inQuotes
                if (c == end && !inQuotes) break
                i++
            }
            val r = s.substring(startIdx, i)
            if (i < s.length) i++
            return r
        }

        /** Siguiente token de movimientos; null si empieza otra partida o se acaba el texto. */
        fun nextToken(): String? {
            skipSpace()
            val c = peek() ?: return null
            return when (c) {
                '[' -> null
                '(', ')' -> { i++; c.toString() }
                '{' -> { i++; "{" + readUntil('}') + "}" }
                ';' -> { i++; ";" + readUntilLineEnd() }
                '%' -> { readUntilLineEnd(); ";" }
                else -> {
                    val st = i
                    while (i < s.length && !s[i].isWhitespace() && s[i] !in "(){};[") {
                        i++
                        if (s[i - 1] == '.' && i < s.length && s[i] != '.' && s.substring(st, i).trimEnd('.').all { it.isDigit() }) break
                    }
                    s.substring(st, i)
                }
            }
        }

        /** Lee hasta el final de la línea. */
        private fun readUntilLineEnd(): String {
            val st = i
            while (i < s.length && s[i] != '\n') i++
            return s.substring(st, i)
        }
    }
}
