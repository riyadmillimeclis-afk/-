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
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.clubDataStore: DataStore<Preferences> by preferencesDataStore(name = "riyad_board_club_prefs")

class BoardPreferencesRepository(private val context: Context) {

    private object Keys {
        val CHESS_WINS = intPreferencesKey("chess_wins")
        val CHESS_GAMES = intPreferencesKey("chess_games")
        val CHECKERS_WINS = intPreferencesKey("checkers_wins")
        val CHECKERS_GAMES = intPreferencesKey("checkers_games")
        val BG_WINS = intPreferencesKey("bg_wins")
        val BG_GAMES = intPreferencesKey("bg_games")
        val DURAK_WINS = intPreferencesKey("durak_wins")
        val DURAK_GAMES = intPreferencesKey("durak_games")
        val BURKOZEL_WINS = intPreferencesKey("burkozel_wins")
        val BURKOZEL_GAMES = intPreferencesKey("burkozel_games")
        val BOARD_THEME = stringPreferencesKey("board_theme")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SHOW_HINTS = booleanPreferencesKey("show_hints")
    }

    val statsFlow: Flow<ClubStats> = context.clubDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val themeName = prefs[Keys.BOARD_THEME] ?: BoardTheme.WALNUT.name
            val theme = runCatching { BoardTheme.valueOf(themeName) }.getOrDefault(BoardTheme.WALNUT)
            ClubStats(
                chessWins = prefs[Keys.CHESS_WINS] ?: 0,
                chessGames = prefs[Keys.CHESS_GAMES] ?: 0,
                checkersWins = prefs[Keys.CHECKERS_WINS] ?: 0,
                checkersGames = prefs[Keys.CHECKERS_GAMES] ?: 0,
                backgammonWins = prefs[Keys.BG_WINS] ?: 0,
                backgammonGames = prefs[Keys.BG_GAMES] ?: 0,
                durakWins = prefs[Keys.DURAK_WINS] ?: 0,
                durakGames = prefs[Keys.DURAK_GAMES] ?: 0,
                burkozelWins = prefs[Keys.BURKOZEL_WINS] ?: 0,
                burkozelGames = prefs[Keys.BURKOZEL_GAMES] ?: 0,
                theme = theme,
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                showHints = prefs[Keys.SHOW_HINTS] ?: true,
            )
        }

    suspend fun recordResult(game: BoardGameType, playerWon: Boolean) {
        runCatching {
            context.clubDataStore.edit { prefs ->
                when (game) {
                    BoardGameType.CHESS -> {
                        prefs[Keys.CHESS_GAMES] = (prefs[Keys.CHESS_GAMES] ?: 0) + 1
                        if (playerWon) prefs[Keys.CHESS_WINS] = (prefs[Keys.CHESS_WINS] ?: 0) + 1
                    }
                    BoardGameType.CHECKERS -> {
                        prefs[Keys.CHECKERS_GAMES] = (prefs[Keys.CHECKERS_GAMES] ?: 0) + 1
                        if (playerWon) prefs[Keys.CHECKERS_WINS] = (prefs[Keys.CHECKERS_WINS] ?: 0) + 1
                    }
                    BoardGameType.BACKGAMMON -> {
                        prefs[Keys.BG_GAMES] = (prefs[Keys.BG_GAMES] ?: 0) + 1
                        if (playerWon) prefs[Keys.BG_WINS] = (prefs[Keys.BG_WINS] ?: 0) + 1
                    }
                    BoardGameType.DURAK -> {
                        prefs[Keys.DURAK_GAMES] = (prefs[Keys.DURAK_GAMES] ?: 0) + 1
                        if (playerWon) prefs[Keys.DURAK_WINS] = (prefs[Keys.DURAK_WINS] ?: 0) + 1
                    }
                    BoardGameType.BURKOZEL -> {
                        prefs[Keys.BURKOZEL_GAMES] = (prefs[Keys.BURKOZEL_GAMES] ?: 0) + 1
                        if (playerWon) prefs[Keys.BURKOZEL_WINS] = (prefs[Keys.BURKOZEL_WINS] ?: 0) + 1
                    }
                }
            }
        }
    }

    suspend fun setTheme(theme: BoardTheme) {
        runCatching { context.clubDataStore.edit { it[Keys.BOARD_THEME] = theme.name } }
    }

    suspend fun setSound(enabled: Boolean) {
        runCatching { context.clubDataStore.edit { it[Keys.SOUND_ENABLED] = enabled } }
    }

    suspend fun setHaptics(enabled: Boolean) {
        runCatching { context.clubDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled } }
    }

    suspend fun setHints(enabled: Boolean) {
        runCatching { context.clubDataStore.edit { it[Keys.SHOW_HINTS] = enabled } }
    }

    suspend fun resetStats() {
        runCatching {
            context.clubDataStore.edit { prefs ->
                prefs[Keys.CHESS_WINS] = 0
                prefs[Keys.CHESS_GAMES] = 0
                prefs[Keys.CHECKERS_WINS] = 0
                prefs[Keys.CHECKERS_GAMES] = 0
                prefs[Keys.BG_WINS] = 0
                prefs[Keys.BG_GAMES] = 0
                prefs[Keys.DURAK_WINS] = 0
                prefs[Keys.DURAK_GAMES] = 0
                prefs[Keys.BURKOZEL_WINS] = 0
                prefs[Keys.BURKOZEL_GAMES] = 0
            }
        }
    }
}
