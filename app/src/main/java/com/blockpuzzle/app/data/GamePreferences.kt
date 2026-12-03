package com.blockpuzzle.app.data

import android.content.Context
import com.blockpuzzle.app.game.BoardScale
import com.blockpuzzle.app.game.PuzzleEngine

/**
 * Récord guardado localmente para una escala específica.
 */
data class ScaleRecord(
    val bestTimeSeconds: Int?,
    val bestMoves: Int?
)

/**
 * Partida guardada en curso para continuar al volver a abrir la app.
 */
data class SavedGame(
    val scale: BoardScale,
    val board: List<Int>,
    val moves: Int,
    val elapsedSeconds: Int
)

/**
 * Persistencia local segura en SharedPreferences.
 * Mantiene claves estables para no perder récords al actualizar el APK (Regla 11).
 */
class GamePreferences(context: Context) {

    private val prefs = context.getSharedPreferences("block_puzzle_prefs", Context.MODE_PRIVATE)

    var isDarkMode: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()
        }

    var isSoundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()
        }

    var isHapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, value).apply()
        }

    fun getRecord(scale: BoardScale): ScaleRecord {
        val time = prefs.getInt(bestTimeKey(scale.size), -1).takeIf { it >= 0 }
        val moves = prefs.getInt(bestMovesKey(scale.size), -1).takeIf { it >= 0 }
        return ScaleRecord(bestTimeSeconds = time, bestMoves = moves)
    }

    /**
     * Actualiza el récord de la escala si el tiempo o los movimientos fueron mejores.
     * Retorna true si se rompió algún récord.
     */
    fun updateRecordIfBetter(scale: BoardScale, elapsedSeconds: Int, moves: Int): Boolean {
        val current = getRecord(scale)
        var isNewRecord = false
        val editor = prefs.edit()

        if (current.bestTimeSeconds == null || elapsedSeconds < current.bestTimeSeconds) {
            editor.putInt(bestTimeKey(scale.size), elapsedSeconds)
            isNewRecord = true
        }
        if (current.bestMoves == null || moves < current.bestMoves) {
            editor.putInt(bestMovesKey(scale.size), moves)
            isNewRecord = true
        }
        if (isNewRecord) {
            editor.apply()
        }
        return isNewRecord
    }

    fun saveInProgressGame(scale: BoardScale, board: List<Int>, moves: Int, elapsedSeconds: Int) {
        prefs.edit()
            .putInt(KEY_SAVED_SIZE, scale.size)
            .putString(KEY_SAVED_BOARD, board.joinToString(","))
            .putInt(KEY_SAVED_MOVES, moves)
            .putInt(KEY_SAVED_SECONDS, elapsedSeconds)
            .apply()
    }

    fun loadInProgressGame(): SavedGame? {
        val size = prefs.getInt(KEY_SAVED_SIZE, -1)
        val rawBoard = prefs.getString(KEY_SAVED_BOARD, null) ?: return null
        if (size !in listOf(3, 4, 5, 6)) return null

        val board = rawBoard.split(",").mapNotNull { it.toIntOrNull() }
        if (board.size != size * size || !PuzzleEngine.isSolvable(board, size) || PuzzleEngine.isSolved(board)) {
            return null
        }
        return SavedGame(
            scale = BoardScale.fromSize(size),
            board = board,
            moves = prefs.getInt(KEY_SAVED_MOVES, 0).coerceAtLeast(0),
            elapsedSeconds = prefs.getInt(KEY_SAVED_SECONDS, 0).coerceAtLeast(0)
        )
    }

    fun clearInProgressGame() {
        prefs.edit()
            .remove(KEY_SAVED_SIZE)
            .remove(KEY_SAVED_BOARD)
            .remove(KEY_SAVED_MOVES)
            .remove(KEY_SAVED_SECONDS)
            .apply()
    }

    private fun bestTimeKey(size: Int) = "best_time_$size"
    private fun bestMovesKey(size: Int) = "best_moves_$size"

    companion object {
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_SAVED_SIZE = "saved_size"
        private const val KEY_SAVED_BOARD = "saved_board"
        private const val KEY_SAVED_MOVES = "saved_moves"
        private const val KEY_SAVED_SECONDS = "saved_seconds"
    }
}

