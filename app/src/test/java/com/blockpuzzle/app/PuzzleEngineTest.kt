package com.blockpuzzle.app

import com.blockpuzzle.app.game.BoardScale
import com.blockpuzzle.app.game.PuzzleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Pruebas unitarias obligatorias (Regla 11):
 * Verifican la garantía matemática de resolubilidad y las mecánicas de movimiento en todas las escalas.
 */
class PuzzleEngineTest {

    @Test
    fun solvedBoardsAreRecognizedAndSolvable() {
        for (scale in BoardScale.entries) {
            val solved = PuzzleEngine.solvedBoard(scale.size)
            assertTrue("El tablero resuelto ${scale.label} debe detectarse como ganado", PuzzleEngine.isSolved(solved))
            assertTrue("El tablero resuelto ${scale.label} debe ser resoluble", PuzzleEngine.isSolvable(solved, scale.size))
        }
    }

    @Test
    fun classicImpossible15PuzzleIsRejected() {
        // Caso clásico imposible de Sam Loyd: fichas 14 y 15 intercambiadas
        val impossible4x4 = listOf(
            1, 2, 3, 4,
            5, 6, 7, 8,
            9, 10, 11, 12,
            13, 15, 14, 0
        )
        assertFalse("El tablero 4x4 con 14 y 15 intercambiados NO es resoluble", PuzzleEngine.isSolvable(impossible4x4, 4))

        // Caso imposible 3x3: 7 y 8 intercambiados
        val impossible3x3 = listOf(
            1, 2, 3,
            4, 5, 6,
            8, 7, 0
        )
        assertFalse("El tablero 3x3 con 7 y 8 intercambiados NO es resoluble", PuzzleEngine.isSolvable(impossible3x3, 3))
    }

    @Test
    fun generatedBoardsAreAlwaysSolvableAcrossAllScales() {
        val random = Random(2026)
        for (scale in BoardScale.entries) {
            repeat(50) {
                val board = PuzzleEngine.generateSolvableBoard(scale.size, random)
                assertEquals(scale.size * scale.size, board.size)
                assertTrue("Todo tablero generado ${scale.label} debe ser resoluble", PuzzleEngine.isSolvable(board, scale.size))
                assertFalse("Un tablero recién mezclado ${scale.label} no debe iniciar ya resuelto", PuzzleEngine.isSolved(board))
            }
        }
    }

    @Test
    fun singleAndMultiTileSlideWorkCorrectly() {
        // 3x3 con hueco en la esquina inferior derecha (índice 8)
        val board = listOf(
            1, 2, 3,
            4, 5, 6,
            7, 8, 0
        )
        // Deslizar toda la fila inferior empujando la ficha 7 (índice 6)
        val result = PuzzleEngine.moveTile(board, 3, 6)
        assertNotNull(result)
        assertEquals(2, result!!.movedTiles)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 0, 7, 8), result.newBoard)

        // Mover una ficha no alineada (índice 4 -> ficha 5) no debe permitir movimiento
        val invalid = PuzzleEngine.moveTile(board, 3, 4)
        assertNull(invalid)
    }

    @Test
    fun directionalSwipeOnlyMovesTowardEmptySlot() {
        val board = listOf(
            1, 2, 3,
            4, 5, 6,
            7, 8, 0
        )
        // Empujar ficha 8 (índice 7) hacia la derecha (+1 col) -> válido
        val validSwipe = PuzzleEngine.moveInDirection(board, 3, 7, deltaRow = 0, deltaCol = 1)
        assertNotNull(validSwipe)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 0, 8), validSwipe!!.newBoard)

        // Empujar ficha 8 hacia la izquierda (-1 col) -> inválido
        val wrongSwipe = PuzzleEngine.moveInDirection(board, 3, 7, deltaRow = 0, deltaCol = -1)
        assertNull(wrongSwipe)
    }
}

