package com.example

import com.example.game.CELL_COUNT
import com.example.game.GridPos
import com.example.game.LinesEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LinesEngineTest {

    @Test
    fun findPath_findsRouteAroundWall() {
        val board = IntArray(CELL_COUNT)
        val from = GridPos(0, 0)
        val to = GridPos(0, 2)
        board[from.index] = 1
        board[GridPos(0, 1).index] = 2 // vertical blocker

        val path = LinesEngine.findPath(board, from, to)
        assertTrue(path.isNotEmpty())
        assertEquals(from, path.first())
        assertEquals(to, path.last())
        assertTrue(path.none { it == GridPos(0, 1) })
    }

    @Test
    fun findPath_returnsEmptyWhenCompletelyBlocked() {
        val board = IntArray(CELL_COUNT)
        val from = GridPos(0, 0)
        val to = GridPos(2, 2)
        board[from.index] = 1
        board[GridPos(0, 1).index] = 2
        board[GridPos(1, 0).index] = 3

        val path = LinesEngine.findPath(board, from, to)
        assertTrue(path.isEmpty())
    }

    @Test
    fun findMatches_detectsHorizontalFive() {
        val board = IntArray(CELL_COUNT)
        for (col in 1..5) {
            board[GridPos(4, col).index] = 3
        }
        val result = LinesEngine.findMatches(board)
        assertTrue(result.hasMatches)
        assertEquals(5, result.clearedCells.size)
        assertEquals(1, result.lineCount)
        assertEquals(5, result.maxLineLength)
        assertEquals(10, result.points)
    }

    @Test
    fun findMatches_detectsVerticalFive() {
        val board = IntArray(CELL_COUNT)
        for (row in 2..6) {
            board[GridPos(row, 7).index] = 2
        }
        val result = LinesEngine.findMatches(board)
        assertEquals(5, result.clearedCells.size)
        assertEquals(1, result.lineCount)
    }

    @Test
    fun findMatches_detectsBothDiagonalsAndCombo() {
        val board = IntArray(CELL_COUNT)
        // Diagonal \ through (4,4)
        for (d in -2..2) {
            board[GridPos(4 + d, 4 + d).index] = 1
        }
        // Diagonal / through (4,4)
        for (d in -2..2) {
            board[GridPos(4 + d, 4 - d).index] = 1
        }
        val result = LinesEngine.findMatches(board)
        assertEquals(9, result.clearedCells.size) // center counted once
        assertEquals(2, result.lineCount)
        assertEquals(30, result.points) // 10 + 10 + 10 combo bonus
    }

    @Test
    fun findMatches_ignoresFourInARow() {
        val board = IntArray(CELL_COUNT)
        for (col in 0..3) {
            board[GridPos(0, col).index] = 4
        }
        val result = LinesEngine.findMatches(board)
        assertTrue(!result.hasMatches)
    }

    @Test
    fun createNewGame_placesFiveBallsAndThreePreviews() {
        val state = LinesEngine.createNewGame(colorCount = 7, random = Random(99))
        assertEquals(5, state.board.count { it != 0 })
        assertEquals(3, state.nextColors.size)
        assertEquals(3, state.nextSpots.size)
        assertTrue(state.nextSpots.all { state.board[it.index] == 0 })
    }

    @Test
    fun serializeDeserialize_roundTripPreservesBoard() {
        val original = LinesEngine.createNewGame(colorCount = 7, random = Random(11)).board
        val serialized = LinesEngine.serializeBoard(original)
        val restored = LinesEngine.deserializeBoard(serialized)
        assertNotNull(restored)
        assertTrue(original.contentEquals(restored!!))
    }
}
