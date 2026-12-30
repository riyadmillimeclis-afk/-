package com.example.game

import java.util.ArrayDeque
import kotlin.random.Random

/**
 * Pure deterministic engine for Color Lines 98 (Риядиум):
 * - 4-directional BFS pathfinding
 * - Horizontal, vertical, and both diagonal 5+ match detection
 * - Authentic classic scoring & multi-line bonuses
 * - Board serialization for seamless resume across restarts
 */
object LinesEngine {

    private val DIRECTIONS = arrayOf(
        intArrayOf(0, 1),   // Horizontal —
        intArrayOf(1, 0),   // Vertical |
        intArrayOf(1, 1),   // Diagonal \
        intArrayOf(1, -1),  // Diagonal /
    )

    private val MOVE_DIRS = arrayOf(
        intArrayOf(-1, 0),
        intArrayOf(1, 0),
        intArrayOf(0, -1),
        intArrayOf(0, 1),
    )

    fun inBounds(row: Int, col: Int): Boolean =
        row in 0 until BOARD_SIZE && col in 0 until BOARD_SIZE

    /**
     * Returns shortest 4-directional path from [from] to [to] inclusive, or empty list if blocked.
     */
    fun findPath(board: IntArray, from: GridPos, to: GridPos): List<GridPos> {
        if (from == to) return emptyList()
        if (!inBounds(from.row, from.col) || !inBounds(to.row, to.col)) return emptyList()
        if (board[to.index] != 0) return emptyList()

        val visited = BooleanArray(CELL_COUNT)
        val parent = IntArray(CELL_COUNT) { -1 }
        val queue = ArrayDeque<Int>()

        visited[from.index] = true
        queue.add(from.index)

        var found = false
        while (queue.isNotEmpty()) {
            val currentIdx = queue.removeFirst()
            if (currentIdx == to.index) {
                found = true
                break
            }
            val cr = currentIdx / BOARD_SIZE
            val cc = currentIdx % BOARD_SIZE
            for (d in MOVE_DIRS) {
                val nr = cr + d[0]
                val nc = cc + d[1]
                if (inBounds(nr, nc)) {
                    val nIdx = nr * BOARD_SIZE + nc
                    if (!visited[nIdx] && board[nIdx] == 0) {
                        visited[nIdx] = true
                        parent[nIdx] = currentIdx
                        queue.add(nIdx)
                    }
                }
            }
        }

        if (!found) return emptyList()

        val path = mutableListOf<GridPos>()
        var cur = to.index
        while (cur != -1) {
            path.add(GridPos.fromIndex(cur))
            cur = parent[cur]
        }
        path.reverse()
        return path
    }

    /**
     * Finds all lines of 5+ matching balls across horizontal, vertical, and both diagonal axes.
     */
    fun findMatches(board: IntArray): MatchResult {
        val cleared = mutableSetOf<GridPos>()
        var lineCount = 0
        var maxLineLen = 0
        var basePoints = 0

        for (dir in DIRECTIONS) {
            val dr = dir[0]
            val dc = dir[1]

            for (row in 0 until BOARD_SIZE) {
                for (col in 0 until BOARD_SIZE) {
                    val color = board[row * BOARD_SIZE + col]
                    if (color == 0) continue

                    // Only start scanning at the beginning of a run in this direction
                    val prevR = row - dr
                    val prevC = col - dc
                    if (inBounds(prevR, prevC) && board[prevR * BOARD_SIZE + prevC] == color) {
                        continue
                    }

                    val run = mutableListOf<GridPos>()
                    var r = row
                    var c = col
                    while (inBounds(r, c) && board[r * BOARD_SIZE + c] == color) {
                        run.add(GridPos(r, c))
                        r += dr
                        c += dc
                    }

                    if (run.size >= LINE_MIN_LENGTH) {
                        cleared.addAll(run)
                        lineCount++
                        if (run.size > maxLineLen) maxLineLen = run.size
                        basePoints += scoreForLine(run.size)
                    }
                }
            }
        }

        val comboBonus = if (lineCount > 1) (lineCount - 1) * 10 else 0
        return MatchResult(
            clearedCells = cleared,
            lineCount = lineCount,
            maxLineLength = maxLineLen,
            points = basePoints + comboBonus,
        )
    }

    fun scoreForLine(length: Int): Int {
        if (length < LINE_MIN_LENGTH) return 0
        val extra = length - LINE_MIN_LENGTH
        // 5 -> 10, 6 -> 14, 7 -> 20, 8 -> 26, 9 -> 32 (plus classic combo feel)
        return 10 + extra * 6 + if (extra >= 2) (extra - 1) * 2 else 0
    }

    fun emptyCells(board: IntArray): List<GridPos> {
        val list = mutableListOf<GridPos>()
        for (idx in 0 until CELL_COUNT) {
            if (board[idx] == 0) list.add(GridPos.fromIndex(idx))
        }
        return list
    }

    fun pickRandomColors(count: Int, colorCount: Int, random: Random = Random.Default): List<Int> {
        val clamped = colorCount.coerceIn(6, 8)
        return List(count) { 1 + random.nextInt(clamped) }
    }

    fun pickSpawnSpots(
        board: IntArray,
        count: Int,
        preferred: List<GridPos> = emptyList(),
        random: Random = Random.Default,
    ): List<GridPos> {
        val empties = emptyCells(board).toMutableList()
        val chosen = mutableListOf<GridPos>()

        // Preserve any preferred preview positions that are still empty
        for (pos in preferred) {
            if (chosen.size >= count) break
            if (pos in empties) {
                chosen.add(pos)
                empties.remove(pos)
            }
        }

        while (chosen.size < count && empties.isNotEmpty()) {
            val pickIdx = random.nextInt(empties.size)
            chosen.add(empties.removeAt(pickIdx))
        }
        return chosen
    }

    fun createNewGame(colorCount: Int, random: Random = Random.Default): SavedGameState {
        val board = IntArray(CELL_COUNT)
        val initialSpots = pickSpawnSpots(board, INITIAL_BALLS, random = random)
        val initialColors = pickRandomColors(initialSpots.size, colorCount, random = random)
        for (i in initialSpots.indices) {
            board[initialSpots[i].index] = initialColors[i]
        }

        val nextColors = pickRandomColors(SPAWN_COUNT, colorCount, random = random)
        val nextSpots = pickSpawnSpots(board, SPAWN_COUNT, random = random)

        return SavedGameState(
            board = board,
            nextColors = nextColors,
            nextSpots = nextSpots,
            score = 0,
            linesCleared = 0,
            maxLineInGame = 0,
            colorCount = colorCount.coerceIn(6, 8),
            isGameOver = false,
        )
    }

    fun serializeBoard(board: IntArray): String = board.joinToString(",")

    fun deserializeBoard(raw: String?): IntArray? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(",")
        if (parts.size != CELL_COUNT) return null
        val arr = IntArray(CELL_COUNT)
        for (i in 0 until CELL_COUNT) {
            val v = parts[i].toIntOrNull() ?: return null
            if (v !in 0..8) return null
            arr[i] = v
        }
        return arr
    }

    fun serializeInts(values: List<Int>): String = values.joinToString(",")

    fun deserializeInts(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.toIntOrNull() }
    }

    fun serializeSpots(spots: List<GridPos>): String = spots.joinToString(",") { "${it.index}" }

    fun deserializeSpots(raw: String?): List<GridPos> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").mapNotNull {
            val idx = it.toIntOrNull() ?: return@mapNotNull null
            if (idx in 0 until CELL_COUNT) GridPos.fromIndex(idx) else null
        }
    }
}
