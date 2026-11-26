package com.escaque.chess

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PositionTest {

    /** Cuenta las posiciones posibles hasta una profundidad. */
    private fun perft(pos: Position, depth: Int): Long {
        if (depth == 0) return 1
        val moves = pos.legalMoves()
        if (depth == 1) return moves.size.toLong()
        return moves.sumOf { perft(pos.play(it), depth - 1) }
    }

    /** Comprueba el perft de la posición inicial. */
    @Test fun perftInicial() = assertEquals(197_281, perft(Position.startPosition(), 4))

    /** Comprueba el perft de la posición Kiwipete. */
    @Test fun perftKiwipete() = assertEquals(
        97_862,
        perft(Position.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"), 3),
    )

    /** Comprueba el perft de la posición 3. */
    @Test fun perftPosicion3() = assertEquals(43_238, perft(Position.fromFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1"), 4))

    /** Comprueba el perft de la posición 4. */
    @Test fun perftPosicion4() = assertEquals(
        9_467,
        perft(Position.fromFen("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1"), 3),
    )

    /** Comprueba el perft de la posición 5. */
    @Test fun perftPosicion5() = assertEquals(
        62_379,
        perft(Position.fromFen("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8"), 3),
    )

    /** Comprueba que un FEN se lee y se escribe igual. */
    @Test fun fenIdaYVuelta() {
        val fen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
        assertEquals(fen, Position.fromFen(fen).toFen())
    }

    /** Comprueba la notación SAN y la detección de mate. */
    @Test fun sanYMate() {
        val g = Game()
        listOf("f3", "e5", "g4", "Qh4#").forEach { assertNotNull(g.playSan(it), it) }
        assertEquals("Qh4#", g.lastMove!!.san)
        assertEquals(GameStatus.CHECKMATE, g.status())
        assertEquals(Side.BLACK, g.winner())
    }

    /** Comprueba el enroque y la captura al paso. */
    @Test fun enroqueYAlPaso() {
        val g = Game("r3k2r/8/8/8/3p4/8/4P3/R3K2R w KQkq - 0 1")
        assertEquals("e4", g.playSan("e4")!!.san)
        assertEquals("dxe3", g.playSan("dxe3")!!.san)
        assertEquals("O-O", g.playSan("0-0")!!.san)
        assertEquals("O-O-O", g.playSan("O-O-O")!!.san)
    }

    /** Comprueba la coronación y la desambiguación en SAN. */
    @Test fun coronacionYDesambiguacion() {
        val p = Position.fromFen("4k3/1P6/8/8/8/8/4K3/R6R w - - 0 1")
        assertEquals("b8=Q+", p.toSan(Move.fromUci("b7b8q")!!))
        assertEquals("Rad1", p.toSan(Move.fromUci("a1d1")!!))
        assertEquals(Move.fromUci("b7b8n"), p.parseSan("b8N"))
    }

    /** Comprueba el ahogado y el material insuficiente. */
    @Test fun ahogadoYMaterial() {
        assertTrue(Position.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1").isStalemate())
        assertTrue(Position.fromFen("8/8/4k3/8/8/2B5/4K3/8 w - - 0 1").isInsufficientMaterial())
        assertFalse(Position.fromFen("8/8/4k3/8/8/2R5/4K3/8 w - - 0 1").isInsufficientMaterial())
    }
}
