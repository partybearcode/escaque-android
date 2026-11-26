package com.escaque.chess

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerPuzzleTest {

    private val fen = "6k1/5ppp/8/8/8/8/5PPP/R5K1 w - - 0 1"

    /** Comprueba que un puzzle del servidor se crea con FEN y UCI. */
    @Test fun seCreaDesdeFenYUci() {
        val p = Puzzle.fromUci("S-1", 1, fen, "a1a8", 820)!!
        assertEquals(Side.WHITE, p.player)
        assertEquals(820, p.rating)
        assertEquals("1. Ra8#", p.solutionText())
        val s = PuzzleSession(p)
        assertIs<Attempt.Wrong>(s.attempt(Move.fromUci("a1a7")!!))
        val ok = s.attempt(Move.fromUci("a1a8")!!)
        assertIs<Attempt.Correct>(ok)
        assertTrue(ok.solved)
    }

    /** Comprueba que una solución ilegal no crea puzzle. */
    @Test fun jugadaIlegalEnLaSolucionDaNull() {
        assertNull(Puzzle.fromUci("S-2", 2, fen, "a1a8 e1e2", 900))
        assertNull(Puzzle.fromUci("S-3", 3, "esto no es un fen", "a1a8", 900))
    }

    /** Comprueba que otro mate también resuelve el puzzle. */
    @Test fun otroMateTambienVale() {
        val twoRooks = "6k1/5ppp/8/8/8/8/1R3PPP/R5K1 w - - 0 1"
        val p = Puzzle.fromUci("S-4", 4, twoRooks, "b2b8", 900)!!
        val s = PuzzleSession(p)
        val r = s.attempt(Move.fromUci("a1a8")!!)
        assertIs<Attempt.Correct>(r)
        assertTrue(r.alternative)
        assertTrue(s.isSolved)
        assertTrue(s.undo())
        assertIs<Attempt.Correct>(s.attempt(Move.fromUci("b2b8")!!))
    }
}
