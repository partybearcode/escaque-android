package com.escaque.chess

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PuzzleTest {

    private val text = javaClass.getResource("/finales.pgn")!!.readText()

    /** Comprueba que todos los finales incluidos se leen. */
    @Test fun todasLasPartidasSeLeenSinErrores() {
        val games = PgnParser.parseAll(text)
        assertEquals(1864, games.size)
        val errores = games.flatMap { it.errors }
        assertTrue(errores.isEmpty(), errores.take(5).joinToString("\n"))
        val puzzles = Puzzle.fromPgn(text)
        assertEquals(1864, puzzles.size)
        assertEquals(puzzles.size, puzzles.map { it.id }.toSet().size)
    }

    /** Comprueba la resolución del primer estudio con errores y pistas. */
    @Test fun resolverElPrimerEstudio() {
        val p = Puzzle.fromPgn(text).first { it.id == "FIN-0001" }
        val s = PuzzleSession(p)
        assertIs<Attempt.Wrong>(s.attempt(Move.fromUci("h7f8")!!))
        assertIs<Attempt.Correct>(s.attempt(s.position.parseSan("Nf6")!!))
        assertIs<Attempt.Correct>(s.attempt(s.position.parseSan("Nd7")!!))
        val mistake = s.attempt(s.position.parseSan("cxd3")!!)
        assertIs<Attempt.KnownMistake>(mistake)
        assertIs<Attempt.Correct>(s.attempt(s.position.parseSan("c3")!!))
        assertIs<Attempt.Correct>(s.attempt(s.position.parseSan("Nc5")!!))
        val last = s.attempt(s.position.parseSan("Kxd3")!!)
        assertIs<Attempt.Correct>(last)
        assertTrue(last.solved)
        assertEquals(2, s.stars())
    }

    /** Comprueba que cada final se puede resolver con su solución. */
    @Test fun todosLosPuzzlesSePuedenResolver() {
        for (p in Puzzle.fromPgn(text)) {
            val s = PuzzleSession(p)
            var pasos = 0
            while (!s.isSolved) {
                val r = s.attempt(s.expectedMove()!!.move!!)
                assertIs<Attempt.Correct>(r, p.id)
                assertTrue(++pasos < 60, p.id)
            }
            assertEquals(3, s.stars(), p.id)
        }
    }

    /** Comprueba que se acepta una jugada alternativa. */
    @Test fun alternativaAceptada() {
        val p = Puzzle.fromPgn(text).first { p -> p.root.mainline().any { n -> n.parent!!.children.any { it.isAlternative } } }
        val s = PuzzleSession(p)
        while (true) {
            val alt = s.current.children.firstOrNull { it.isAlternative }
            if (alt != null) {
                val r = s.attempt(alt.move!!)
                assertIs<Attempt.Correct>(r)
                assertTrue(r.alternative)
                return
            }
            s.attempt(s.expectedMove()!!.move!!)
        }
    }

    /** Comprueba la lectura de líneas de análisis UCI. */
    @Test fun uci() {
        val info = UciParser.parseInfo("info depth 12 seldepth 20 multipv 1 score cp -35 nodes 1 pv e7e5 g1f3", Side.BLACK)!!
        assertEquals(35, info.score.centipawns)
        assertEquals("e7e5", info.bestMove)
        assertEquals("e2e4", UciParser.parseBestMove("bestmove e2e4 ponder e7e5"))
    }
}
