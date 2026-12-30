package com.example.game

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.linesDataStore: DataStore<Preferences> by preferencesDataStore(name = "riyadium_lines_prefs")

class LinesPreferencesRepository(private val context: Context) {

    private object Keys {
        val BEST_SCORE = intPreferencesKey("best_score")
        val TOTAL_LINES = intPreferencesKey("total_lines")
        val TOTAL_BALLS = intPreferencesKey("total_balls")
        val MAX_LINE_EVER = intPreferencesKey("max_line_ever")
        val GAMES_PLAYED = intPreferencesKey("games_played")
        val COLOR_COUNT = intPreferencesKey("color_count")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SHOW_SPAWN_DOTS = booleanPreferencesKey("show_spawn_dots")
        val SHOW_SYMBOLS = booleanPreferencesKey("show_symbols")

        // Saved active game snapshot
        val SAVED_BOARD = stringPreferencesKey("saved_board")
        val SAVED_NEXT_COLORS = stringPreferencesKey("saved_next_colors")
        val SAVED_NEXT_SPOTS = stringPreferencesKey("saved_next_spots")
        val SAVED_SCORE = intPreferencesKey("saved_score")
        val SAVED_LINES = intPreferencesKey("saved_lines")
        val SAVED_MAX_LINE = intPreferencesKey("saved_max_line")
        val SAVED_COLOR_COUNT = intPreferencesKey("saved_color_count")
        val SAVED_GAME_OVER = booleanPreferencesKey("saved_game_over")
    }

    val statsFlow: Flow<LinesStats> = context.linesDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            LinesStats(
                bestScore = prefs[Keys.BEST_SCORE] ?: 0,
                totalLines = prefs[Keys.TOTAL_LINES] ?: 0,
                totalBalls = prefs[Keys.TOTAL_BALLS] ?: 0,
                maxLineEver = prefs[Keys.MAX_LINE_EVER] ?: 0,
                gamesPlayed = prefs[Keys.GAMES_PLAYED] ?: 0,
                colorCount = (prefs[Keys.COLOR_COUNT] ?: 7).coerceIn(6, 8),
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                showSpawnDots = prefs[Keys.SHOW_SPAWN_DOTS] ?: true,
                showSymbols = prefs[Keys.SHOW_SYMBOLS] ?: false,
            )
        }

    suspend fun loadSavedGame(): SavedGameState? {
        val prefs = runCatching { context.linesDataStore.data.first() }.getOrNull() ?: return null
        val board = LinesEngine.deserializeBoard(prefs[Keys.SAVED_BOARD]) ?: return null
        val nextColors = LinesEngine.deserializeInts(prefs[Keys.SAVED_NEXT_COLORS])
        val nextSpots = LinesEngine.deserializeSpots(prefs[Keys.SAVED_NEXT_SPOTS])
        return SavedGameState(
            board = board,
            nextColors = nextColors,
            nextSpots = nextSpots,
            score = prefs[Keys.SAVED_SCORE] ?: 0,
            linesCleared = prefs[Keys.SAVED_LINES] ?: 0,
            maxLineInGame = prefs[Keys.SAVED_MAX_LINE] ?: 0,
            colorCount = (prefs[Keys.SAVED_COLOR_COUNT] ?: 7).coerceIn(6, 8),
            isGameOver = prefs[Keys.SAVED_GAME_OVER] ?: false,
        )
    }

    suspend fun saveGame(state: SavedGameState) {
        context.linesDataStore.edit { prefs ->
            prefs[Keys.SAVED_BOARD] = LinesEngine.serializeBoard(state.board)
            prefs[Keys.SAVED_NEXT_COLORS] = LinesEngine.serializeInts(state.nextColors)
            prefs[Keys.SAVED_NEXT_SPOTS] = LinesEngine.serializeSpots(state.nextSpots)
            prefs[Keys.SAVED_SCORE] = state.score
            prefs[Keys.SAVED_LINES] = state.linesCleared
            prefs[Keys.SAVED_MAX_LINE] = state.maxLineInGame
            prefs[Keys.SAVED_COLOR_COUNT] = state.colorCount
            prefs[Keys.SAVED_GAME_OVER] = state.isGameOver

            val currentBest = prefs[Keys.BEST_SCORE] ?: 0
            if (state.score > currentBest) {
                prefs[Keys.BEST_SCORE] = state.score
            }
        }
    }

    suspend fun recordLineClear(linesAdded: Int, ballsAdded: Int, maxLine: Int) {
        context.linesDataStore.edit { prefs ->
            prefs[Keys.TOTAL_LINES] = (prefs[Keys.TOTAL_LINES] ?: 0) + linesAdded
            prefs[Keys.TOTAL_BALLS] = (prefs[Keys.TOTAL_BALLS] ?: 0) + ballsAdded
            val prevMax = prefs[Keys.MAX_LINE_EVER] ?: 0
            if (maxLine > prevMax) {
                prefs[Keys.MAX_LINE_EVER] = maxLine
            }
        }
    }

    suspend fun incrementGamesPlayed() {
        context.linesDataStore.edit { prefs ->
            prefs[Keys.GAMES_PLAYED] = (prefs[Keys.GAMES_PLAYED] ?: 0) + 1
        }
    }

    suspend fun setColorCount(count: Int) {
        context.linesDataStore.edit { prefs ->
            prefs[Keys.COLOR_COUNT] = count.coerceIn(6, 8)
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.linesDataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.linesDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setShowSpawnDots(enabled: Boolean) {
        context.linesDataStore.edit { prefs ->
            prefs[Keys.SHOW_SPAWN_DOTS] = enabled
        }
    }

    suspend fun setShowSymbols(enabled: Boolean) {
        context.linesDataStore.edit { prefs ->
            prefs[Keys.SHOW_SYMBOLS] = enabled
        }
    }

    suspend fun resetStats() {
        context.linesDataStore.edit { prefs ->
            prefs[Keys.BEST_SCORE] = 0
            prefs[Keys.TOTAL_LINES] = 0
            prefs[Keys.TOTAL_BALLS] = 0
            prefs[Keys.MAX_LINE_EVER] = 0
            prefs[Keys.GAMES_PLAYED] = 0
        }
    }
}
