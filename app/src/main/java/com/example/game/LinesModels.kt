package com.example.game

import androidx.compose.ui.graphics.Color

const val BOARD_SIZE = 9
const val CELL_COUNT = BOARD_SIZE * BOARD_SIZE
const val LINE_MIN_LENGTH = 5
const val SPAWN_COUNT = 3
const val INITIAL_BALLS = 5

data class GridPos(val row: Int, val col: Int) {
    val index: Int get() = row * BOARD_SIZE + col

    companion object {
        fun fromIndex(idx: Int): GridPos = GridPos(idx / BOARD_SIZE, idx % BOARD_SIZE)
    }
}

/**
 * 8 carefully separated jewel-marble colors for Color Lines 98.
 * Index 0 is reserved for empty cell; colors use IDs 1..8.
 */
enum class BallColor(
    val id: Int,
    val highlight: Color,
    val base: Color,
    val deep: Color,
    val glow: Color,
) {
    RUBY(
        id = 1,
        highlight = Color(0xFFFFD6DF),
        base = Color(0xFFFF1F5A),
        deep = Color(0xFFB50036),
        glow = Color(0xFFFF386E),
    ),
    SAPPHIRE(
        id = 2,
        highlight = Color(0xFFC7E6FF),
        base = Color(0xFF1F7BFF),
        deep = Color(0xFF003CC2),
        glow = Color(0xFF3E9AFF),
    ),
    EMERALD(
        id = 3,
        highlight = Color(0xFFD4FFE1),
        base = Color(0xFF00EB6B),
        deep = Color(0xFF00853B),
        glow = Color(0xFF2EFF8C),
    ),
    AMBER(
        id = 4,
        highlight = Color(0xFFFFF7C2),
        base = Color(0xFFFFBF00),
        deep = Color(0xFFBD6B00),
        glow = Color(0xFFFFD22B),
    ),
    AQUA(
        id = 5,
        highlight = Color(0xFFD6FFFF),
        base = Color(0xFF00E5FF),
        deep = Color(0xFF007A94),
        glow = Color(0xFF3DF2FF),
    ),
    AMETHYST(
        id = 6,
        highlight = Color(0xFFF3D4FF),
        base = Color(0xFFBE3BFF),
        deep = Color(0xFF6800B8),
        glow = Color(0xFFD46BFF),
    ),
    ROSE(
        id = 7,
        highlight = Color(0xFFFFDAF0),
        base = Color(0xFFFF3EA5),
        deep = Color(0xFFA80D62),
        glow = Color(0xFFFF66BC),
    ),
    PEARL(
        id = 8,
        highlight = Color(0xFFFFFFFF),
        base = Color(0xFFFF7A33),
        deep = Color(0xFFB83200),
        glow = Color(0xFFFF9654),
    );

    companion object {
        fun fromId(id: Int): BallColor? = entries.firstOrNull { it.id == id }
    }
}

data class MatchResult(
    val clearedCells: Set<GridPos>,
    val lineCount: Int,
    val maxLineLength: Int,
    val points: Int,
) {
    val hasMatches: Boolean get() = clearedCells.isNotEmpty()
}

data class UndoSnapshot(
    val board: IntArray,
    val nextColors: List<Int>,
    val nextSpots: List<GridPos>,
    val score: Int,
    val linesCleared: Int,
    val maxLineInGame: Int,
)

data class SavedGameState(
    val board: IntArray,
    val nextColors: List<Int>,
    val nextSpots: List<GridPos>,
    val score: Int,
    val linesCleared: Int,
    val maxLineInGame: Int,
    val colorCount: Int,
    val isGameOver: Boolean,
)

data class LinesStats(
    val bestScore: Int = 0,
    val totalLines: Int = 0,
    val totalBalls: Int = 0,
    val maxLineEver: Int = 0,
    val gamesPlayed: Int = 0,
    val colorCount: Int = 7,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val showSpawnDots: Boolean = true,
    val showSymbols: Boolean = false,
)

data class ShockwaveRing(
    var x: Float, // grid units [0..9]
    var y: Float,
    var radius: Float, // grid units
    var life: Float,
    val maxLife: Float,
    val color: Color,
)

data class BoardParticle(
    var x: Float, // normalized in grid units [0..9]
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val radius: Float,
    val color: Color,
    val isSpark: Boolean = false,
)

data class ScorePopup(
    var x: Float, // grid units [0..9]
    var y: Float,
    var life: Float,
    val maxLife: Float,
    val text: String,
    val color: Color,
)

data class LinesUiState(
    val board: List<Int> = List(CELL_COUNT) { 0 },
    val nextColors: List<Int> = emptyList(),
    val nextSpots: List<GridPos> = emptyList(),
    val selectedCell: GridPos? = null,
    val score: Int = 0,
    val linesCleared: Int = 0,
    val maxLineInGame: Int = 0,
    val activeColorCount: Int = 7,
    val canUndo: Boolean = false,
    val isGameOver: Boolean = false,
    val isNewRecord: Boolean = false,
    val isBusy: Boolean = false,
    val blockedToastVisible: Boolean = false,
    val emptyCount: Int = CELL_COUNT,
    val stats: LinesStats = LinesStats(),

    // Animation snapshots
    val movingColorId: Int = 0,
    val movingPath: List<GridPos> = emptyList(),
    val movingProgress: Float = 0f, // [0..path.size-1]
    val poppingCells: Map<GridPos, Int> = emptyMap(),
    val popProgress: Float = 0f, // [0..1]
    val spawningCells: Set<GridPos> = emptySet(),
    val spawnProgress: Float = 1f, // [0..1]
    val blockedCell: GridPos? = null,
    val blockedAlpha: Float = 0f,
    val boardShake: Float = 0f,
    val flashAlpha: Float = 0f,
    val flashColor: Color = Color.White,
    val tileWakeGlows: Map<GridPos, Pair<Int, Float>> = emptyMap(),
    val landingCell: GridPos? = null,
    val landingProgress: Float = 1f,
    val shockwaves: List<ShockwaveRing> = emptyList(),
    val particles: List<BoardParticle> = emptyList(),
    val popups: List<ScorePopup> = emptyList(),
)
