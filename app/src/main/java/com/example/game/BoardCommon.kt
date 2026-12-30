package com.example.game

import androidx.compose.ui.graphics.Color

enum class BoardGameType {
    CHESS,
    CHECKERS,
    BACKGAMMON,
    DURAK,
    BURKOZEL,
}

enum class GameMode {
    VS_AI,
    VS_HUMAN,
    ONLINE,
}

enum class Difficulty(val depth: Int) {
    EASY(1),
    MEDIUM(2),
    HARD(3),
}

enum class Side {
    WHITE,
    BLACK;

    val opposite: Side get() = if (this == WHITE) BLACK else WHITE
}

enum class BoardHaptic {
    LIGHT,
    MEDIUM,
    HEAVY,
}

enum class BoardTheme(
    val lightSquare: Color,
    val darkSquare: Color,
    val frameOuter: Color,
    val frameInner: Color,
    val feltBg: Color,
    val pointLight: Color,
    val pointDark: Color,
    val accent: Color,
) {
    WALNUT(
        lightSquare = Color(0xFFE8CE9F),
        darkSquare = Color(0xFF7B4A2B),
        frameOuter = Color(0xFF6B4423),     // Deeper warm honey oak furniture border
        frameInner = Color(0xFF9C6E42),     // Rich golden beech bevel
        feltBg = Color(0xFFC2996B),         // Slightly darker natural furniture wood field
        pointLight = Color(0xFFF6E7CE),     // Warm creamy birch veneer
        pointDark = Color(0xFF7A3B1E),      // Rich cognac/walnut inlay
        accent = Color(0xFFD5A03D),         // Burnished antique brass
    ),
    EMERALD(
        lightSquare = Color(0xFFECE6D1),
        darkSquare = Color(0xFF1F664D),
        frameOuter = Color(0xFF28170F),
        frameInner = Color(0xFF4A2E1E),
        feltBg = Color(0xFF113158),        // Deep royal sapphire velvet
        pointLight = Color(0xFFF4E6C5),    // Pearl ivory
        pointDark = Color(0xFFB87424),     // Burnished amber gold
        accent = Color(0xFFF7D57E),
    ),
    MARBLE(
        lightSquare = Color(0xFFEAE8E3),
        darkSquare = Color(0xFF526273),
        frameOuter = Color(0xFF231F2B),
        frameInner = Color(0xFF3E354D),
        feltBg = Color(0xFF4B1A2C),        // Rich velvet burgundy plum
        pointLight = Color(0xFFEEE8DC),    // Alabaster cream
        pointDark = Color(0xFF2E5C6E),     // Teal slate
        accent = Color(0xFFE9C97B),
    ),
}

data class ClubStats(
    val chessWins: Int = 0,
    val chessGames: Int = 0,
    val checkersWins: Int = 0,
    val checkersGames: Int = 0,
    val backgammonWins: Int = 0,
    val backgammonGames: Int = 0,
    val durakWins: Int = 0,
    val durakGames: Int = 0,
    val burkozelWins: Int = 0,
    val burkozelGames: Int = 0,
    val theme: BoardTheme = BoardTheme.WALNUT,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val showHints: Boolean = true,
) {
    fun winsFor(type: BoardGameType): Int = when (type) {
        BoardGameType.CHESS -> chessWins
        BoardGameType.CHECKERS -> checkersWins
        BoardGameType.BACKGAMMON -> backgammonWins
        BoardGameType.DURAK -> durakWins
        BoardGameType.BURKOZEL -> burkozelWins
    }

    fun gamesFor(type: BoardGameType): Int = when (type) {
        BoardGameType.CHESS -> chessGames
        BoardGameType.CHECKERS -> checkersGames
        BoardGameType.BACKGAMMON -> backgammonGames
        BoardGameType.DURAK -> durakGames
        BoardGameType.BURKOZEL -> burkozelGames
    }
}
