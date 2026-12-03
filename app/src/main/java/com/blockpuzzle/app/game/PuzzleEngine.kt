package com.blockpuzzle.app.game

import kotlin.random.Random

/**
 * Escalas disponibles en Block Puzzle.
 */
enum class BoardScale(
    val size: Int,
    val label: String,
    val difficulty: String
) {
    THREE(3, "3×3", "Fácil"),
    FOUR(4, "4×4", "Clásico"),
    FIVE(5, "5×5", "Difícil"),
    SIX(6, "6×6", "Experto");

    val tileCount: Int get() = size * size - 1

    companion object {
        fun fromSize(size: Int): BoardScale =
            entries.firstOrNull { it.size == size } ?: FOUR
    }
}

/**
 * Resultado de un movimiento válido sobre el tablero.
 */
data class MoveResult(
    val newBoard: List<Int>,
    val movedTiles: Int
)

/**
 * Motor matemático puro del juego Block Puzzle.
 * Garantiza que todo tablero generado sea 100 % resoluble en cualquier escala N×N.
 */
object PuzzleEngine {

    /**
     * Genera el estado resuelto para un tablero de [size] × [size]:
     * [1, 2, ..., N*N - 1, 0], donde 0 representa el espacio vacío.
     */
    fun solvedBoard(size: Int): List<Int> {
        val total = size * size
        return List(total) { index -> if (index == total - 1) 0 else index + 1 }
    }

    /**
     * Verifica si el tablero está completamente ordenado.
     */
    fun isSolved(board: List<Int>): Boolean {
        if (board.isEmpty()) return false
        for (i in 0 until board.size - 1) {
            if (board[i] != i + 1) return false
        }
        return board.last() == 0
    }

    /**
     * Cuenta las inversiones (pares fuera de orden ignorando el 0).
     */
    fun countInversions(board: List<Int>): Int {
        var inversions = 0
        for (i in board.indices) {
            val a = board[i]
            if (a == 0) continue
            for (j in i + 1 until board.size) {
                val b = board[j]
                if (b != 0 && a > b) {
                    inversions++
                }
            }
        }
        return inversions
    }

    /**
     * Validación matemática exacta de resolubilidad para cualquier cuadrícula N×N:
     * - Si N es impar (3×3, 5×5): resoluble si y solo si el número de inversiones es par.
     * - Si N es par (4×4, 6×6): resoluble si y solo si (inversiones + filaDelVacioDesdeAbajo) es impar,
     *   donde filaDelVacioDesdeAbajo es 1 para la fila inferior y N para la superior.
     */
    fun isSolvable(board: List<Int>, size: Int): Boolean {
        if (board.size != size * size) return false
        val emptyIndex = board.indexOf(0)
        if (emptyIndex < 0) return false

        val inversions = countInversions(board)
        return if (size % 2 == 1) {
            inversions % 2 == 0
        } else {
            val emptyRowFromTop = emptyIndex / size
            val emptyRowFromBottom = size - emptyRowFromTop
            (inversions + emptyRowFromBottom) % 2 == 1
        }
    }

    /**
     * Genera un tablero mezclado aleatoriamente que es garantizado 100 % resoluble
     * y nunca inicia ya resuelto.
     */
    fun generateSolvableBoard(size: Int, random: Random = Random.Default): List<Int> {
        val list = solvedBoard(size).toMutableList()
        do {
            list.shuffle(random)
            if (!isSolvable(list, size)) {
                // Intercambiar dos fichas no vacías invierte la paridad y vuelve el tablero resoluble
                val first = if (list[0] != 0) 0 else 1
                val second = if (list[1] != 0 && first != 1) 1 else 2
                val tmp = list[first]
                list[first] = list[second]
                list[second] = tmp
            }
        } while (isSolved(list))

        check(isSolvable(list, size)) { "Se generó un tablero no resoluble inesperadamente." }
        return list.toList()
    }

    /**
     * Mueve la ficha en [tileIndex] hacia el espacio vacío.
     * Si hay varias fichas alineadas entre [tileIndex] y el espacio vacío,
     * desliza toda la fila o columna en un solo movimiento fluido.
     */
    fun moveTile(board: List<Int>, size: Int, tileIndex: Int): MoveResult? {
        if (tileIndex !in board.indices || board[tileIndex] == 0) return null
        val emptyIndex = board.indexOf(0)
        if (emptyIndex < 0) return null

        val tileRow = tileIndex / size
        val tileCol = tileIndex % size
        val emptyRow = emptyIndex / size
        val emptyCol = emptyIndex % size

        if (tileRow != emptyRow && tileCol != emptyCol) return null

        val mutable = board.toMutableList()
        var moved = 0

        if (tileRow == emptyRow) {
            val step = if (tileCol < emptyCol) -1 else 1
            var col = emptyCol
            while (col != tileCol) {
                val nextCol = col + step
                mutable[tileRow * size + col] = mutable[tileRow * size + nextCol]
                col = nextCol
                moved++
            }
            mutable[tileIndex] = 0
        } else {
            val step = if (tileRow < emptyRow) -1 else 1
            var row = emptyRow
            while (row != tileRow) {
                val nextRow = row + step
                mutable[row * size + tileCol] = mutable[nextRow * size + tileCol]
                row = nextRow
                moved++
            }
            mutable[tileIndex] = 0
        }

        return MoveResult(newBoard = mutable.toList(), movedTiles = moved)
    }

    /**
     * Mueve la ficha en [tileIndex] únicamente si la dirección del gesto ([deltaRow], [deltaCol])
     * apunta hacia el espacio vacío (para sensación física de empujar fichas con el dedo).
     */
    fun moveInDirection(
        board: List<Int>,
        size: Int,
        tileIndex: Int,
        deltaRow: Int,
        deltaCol: Int
    ): MoveResult? {
        if (tileIndex !in board.indices || board[tileIndex] == 0) return null
        val emptyIndex = board.indexOf(0)
        if (emptyIndex < 0) return null

        val tileRow = tileIndex / size
        val tileCol = tileIndex % size
        val emptyRow = emptyIndex / size
        val emptyCol = emptyIndex % size

        val validHorizontal = deltaRow == 0 && tileRow == emptyRow &&
            ((deltaCol > 0 && emptyCol > tileCol) || (deltaCol < 0 && emptyCol < tileCol))
        val validVertical = deltaCol == 0 && tileCol == emptyCol &&
            ((deltaRow > 0 && emptyRow > tileRow) || (deltaRow < 0 && emptyRow < tileRow))

        return if (validHorizontal || validVertical) {
            moveTile(board, size, tileIndex)
        } else {
            null
        }
    }

    /**
     * Indica si la ficha en [index] ya se encuentra en su posición correcta.
     */
    fun isTileInCorrectPlace(board: List<Int>, index: Int): Boolean {
        val value = board.getOrNull(index) ?: return false
        return value != 0 && value == index + 1
    }
}

