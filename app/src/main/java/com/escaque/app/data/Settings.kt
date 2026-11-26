package com.escaque.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import com.escaque.app.BuildConfig
import com.escaque.app.ui.board.BoardTheme

data class BoardPrefs(
    val theme: BoardTheme = BoardTheme.CLUB,
    val coordinates: Boolean = true,
    val legalMoves: Boolean = true,
    val animations: Boolean = true,
)

class Settings(context: Context) {
    private val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)

    val darkMode: Boolean get() = prefs.getBoolean(KEY_DARK_MODE, false)
    val largeText: Boolean get() = prefs.getBoolean(KEY_LARGE_TEXT, false)
    val boardReader: Boolean get() = prefs.getBoolean(KEY_BOARD_READER, false)
    val reduceAnimations: Boolean get() = prefs.getBoolean(KEY_REDUCE_ANIMATIONS, false)
    val soundEnabled: Boolean get() = prefs.getBoolean(KEY_SOUND, true)
    val vibrationEnabled: Boolean get() = prefs.getBoolean(KEY_VIBRATION, true)
    val engineSkill: Int get() = prefs.getInt(KEY_ENGINE_SKILL, 8)
    val engineMoveTime: Long get() = prefs.getString(KEY_ENGINE_TIME, "800")?.toLongOrNull() ?: 800L
    val engineCheckWrongMoves: Boolean get() = prefs.getBoolean(KEY_ENGINE_CHECK, true)

    val apiUrl: String
        get() = prefs.getString(KEY_API_URL, null)?.trim()?.takeIf { it.startsWith("http") }
            ?.let { if (it.endsWith("/")) it else "$it/" }
            ?: BuildConfig.API_URL

    var lastCollectionId: Long
        get() = prefs.getLong(KEY_LAST_COLLECTION, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_COLLECTION, value).apply()

    /** Preferencias del tablero que usan todas las pantallas con tablero. */
    fun boardPrefs(): BoardPrefs = BoardPrefs(
        theme = BoardTheme.fromKey(prefs.getString(KEY_BOARD_THEME, null)),
        coordinates = prefs.getBoolean(KEY_COORDINATES, true),
        legalMoves = prefs.getBoolean(KEY_LEGAL_MOVES, true),
        animations = !reduceAnimations,
    )

    companion object {
        const val KEY_DARK_MODE = "dark_mode"
        const val KEY_LARGE_TEXT = "large_text"
        const val KEY_BOARD_READER = "board_reader"
        const val KEY_REDUCE_ANIMATIONS = "reduce_animations"
        const val KEY_SOUND = "sound"
        const val KEY_VIBRATION = "vibration"
        const val KEY_COORDINATES = "coordinates"
        const val KEY_LEGAL_MOVES = "legal_moves"
        const val KEY_BOARD_THEME = "board_theme"
        const val KEY_ENGINE_SKILL = "engine_skill"
        const val KEY_ENGINE_TIME = "engine_time"
        const val KEY_ENGINE_CHECK = "engine_check"
        const val KEY_API_URL = "api_url"
        private const val KEY_LAST_COLLECTION = "last_collection"
    }
}
