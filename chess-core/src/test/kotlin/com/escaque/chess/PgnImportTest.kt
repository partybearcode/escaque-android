package com.escaque.chess

import kotlin.test.Test
import kotlin.test.assertEquals

class PgnImportTest {

    private val pgn = """
        [Event "Ejercicio 1"]
        [FEN "rnbqkbnr/ppppp2p/8/5pp1/4P3/2N5/PPPP1PPP/R1BQKBNR w - - 0 1"]

        1.Qh5# 1-0

        [Event "Ejercicio 1 repetido"]
        [FEN "rnbqkbnr/ppppp2p/8/5pp1/4P3/2N5/PPPP1PPP/R1BQKBNR w - - 0 1"]

        1.Qh5# 1-0

        [Event "Partida completa"]

        1.e4 e5 2.Nf3 *

        [Event "Mate en 2"]
        [PuzzleRating "1450"]
        [FEN "6k1/5pp1/7p/8/8/8/5PPP/R5K1 w - - 0 1"]

        1.Ra8+ (1.Kf1 h6) Kh7 *

        [Event "FEN roto"]
        [FEN "esto no es un fen"]

        1.e4 *
    """.trimIndent()

    /** Comprueba que solo se importan partidas con FEN y jugadas. */
    @Test
    fun leeSoloLosEjerciciosConFen() {
        val r = PgnImport.read(pgn)
        assertEquals(5, r.games)
        assertEquals(2, r.puzzles.size)
        assertEquals(1, r.withoutFen)
        assertEquals(1, r.duplicates)
        assertEquals(1, r.invalid)
    }

    /** Comprueba que la solución pasa a UCI. */
    @Test
    fun convierteLaLineaPrincipalAUci() {
        val first = PgnImport.read(pgn).puzzles[0]
        assertEquals("d1h5", first.solution)
        assertEquals(1000, first.rating)
        assertEquals("Ejercicio 1", first.source)

        val second = PgnImport.read(pgn).puzzles[1]
        assertEquals("a1a8 g8h7", second.solution)
        assertEquals(1450, second.rating)
    }
}

class PgnExportTest {

    /** Comprueba que un PGN exportado se vuelve a leer igual. */
    @Test
    fun exportaYSeVuelveALeerIgual() {
        val original = listOf(
            ExportPuzzle("rnbqkbnr/ppppp2p/8/5pp1/4P3/2N5/PPPP1PPP/R1BQKBNR w - - 0 1", "d1h5", "Mate en 1"),
            ExportPuzzle("6k1/5pp1/7p/8/8/8/5PPP/R5K1 b - - 0 1", "g8h7 a1a8", "Negras empiezan"),
        )
        val text = PgnExport.write(original)
        kotlin.test.assertTrue("1...Kh7 2.Ra8" in text)
        val again = PgnImport.read(text).puzzles
        assertEquals(original.map { it.solution }, again.map { it.solution })
        assertEquals(original.map { it.title }, again.map { it.source })
    }
}
