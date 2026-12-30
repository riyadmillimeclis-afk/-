package com.example.game

import kotlin.math.abs
import kotlin.random.Random

data class BoardPos(val row: Int, val col: Int)

data class CheckerPiece(val side: Side, val isKing: Boolean = false)

data class CheckerMove(
    val from: BoardPos,
    val to: BoardPos,
    val captured: BoardPos? = null,
) {
    val isCapture: Boolean get() = captured != null
}

data class CheckersState(
    val board: List<List<CheckerPiece?>>,
    val turn: Side = Side.WHITE,
    val chainPos: BoardPos? = null,
    val winner: Side? = null,
    val lastMove: CheckerMove? = null,
    val whiteCaptured: Int = 0,
    val blackCaptured: Int = 0,
) {
    fun at(pos: BoardPos): CheckerPiece? = board.getOrNull(pos.row)?.getOrNull(pos.col)

    fun countPieces(side: Side): Int = board.sumOf { row -> row.count { it?.side == side } }
}

/**
 * Complete Russian Checkers (Русские шашки 8×8) rules engine:
 * - Men move diagonally forward, capture diagonally forward & backward
 * - Flying Kings slide any distance along diagonals and capture from afar
 * - Mandatory captures & continuous multi-jump chains
 * - Alpha-beta / heuristic AI
 */
object CheckersEngine {
    const val SIZE = 8
    private val DIAG_DIRS = arrayOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)

    fun inBounds(r: Int, c: Int): Boolean = r in 0 until SIZE && c in 0 until SIZE

    fun initialState(): CheckersState {
        val grid = MutableList(SIZE) { MutableList<CheckerPiece?>(SIZE) { null } }
        for (r in 0 until 3) {
            for (c in 0 until SIZE) {
                if ((r + c) % 2 == 1) grid[r][c] = CheckerPiece(Side.BLACK)
            }
        }
        for (r in 5 until 8) {
            for (c in 0 until SIZE) {
                if ((r + c) % 2 == 1) grid[r][c] = CheckerPiece(Side.WHITE)
            }
        }
        return CheckersState(board = grid.map { it.toList() }, turn = Side.WHITE)
    }

    fun legalMoves(state: CheckersState): List<CheckerMove> {
        if (state.winner != null) return emptyList()
        val chain = state.chainPos
        if (chain != null) {
            val piece = state.at(chain) ?: return emptyList()
            return capturesForPiece(state, chain, piece)
        }

        val captures = mutableListOf<CheckerMove>()
        val quiets = mutableListOf<CheckerMove>()

        for (r in 0 until SIZE) {
            for (c in 0 until SIZE) {
                val p = state.board[r][c] ?: continue
                if (p.side != state.turn) continue
                val from = BoardPos(r, c)
                captures.addAll(capturesForPiece(state, from, p))
                if (captures.isEmpty()) {
                    quiets.addAll(quietMovesForPiece(state, from, p))
                }
            }
        }
        return if (captures.isNotEmpty()) captures else quiets
    }

    fun hasMandatoryCapture(state: CheckersState): Boolean =
        legalMoves(state).any { it.isCapture }

    private fun capturesForPiece(state: CheckersState, from: BoardPos, piece: CheckerPiece): List<CheckerMove> {
        val result = mutableListOf<CheckerMove>()
        if (!piece.isKing) {
            for ((dr, dc) in DIAG_DIRS) {
                val mr = from.row + dr
                val mc = from.col + dc
                val tr = from.row + dr * 2
                val tc = from.col + dc * 2
                if (!inBounds(tr, tc)) continue
                val mid = state.board[mr][mc]
                if (mid != null && mid.side != piece.side && state.board[tr][tc] == null) {
                    result.add(CheckerMove(from, BoardPos(tr, tc), BoardPos(mr, mc)))
                }
            }
        } else {
            for ((dr, dc) in DIAG_DIRS) {
                var r = from.row + dr
                var c = from.col + dc
                var enemyPos: BoardPos? = null
                while (inBounds(r, c)) {
                    val cell = state.board[r][c]
                    if (cell == null) {
                        if (enemyPos != null) {
                            result.add(CheckerMove(from, BoardPos(r, c), enemyPos))
                        }
                    } else if (cell.side == piece.side) {
                        break
                    } else {
                        if (enemyPos != null) break
                        enemyPos = BoardPos(r, c)
                    }
                    r += dr
                    c += dc
                }
            }
        }
        return result
    }

    private fun quietMovesForPiece(state: CheckersState, from: BoardPos, piece: CheckerPiece): List<CheckerMove> {
        val result = mutableListOf<CheckerMove>()
        if (!piece.isKing) {
            val dr = if (piece.side == Side.WHITE) -1 else 1
            for (dc in listOf(-1, 1)) {
                val nr = from.row + dr
                val nc = from.col + dc
                if (inBounds(nr, nc) && state.board[nr][nc] == null) {
                    result.add(CheckerMove(from, BoardPos(nr, nc)))
                }
            }
        } else {
            for ((dr, dc) in DIAG_DIRS) {
                var r = from.row + dr
                var c = from.col + dc
                while (inBounds(r, c) && state.board[r][c] == null) {
                    result.add(CheckerMove(from, BoardPos(r, c)))
                    r += dr
                    c += dc
                }
            }
        }
        return result
    }

    fun applyMove(state: CheckersState, move: CheckerMove): CheckersState {
        val grid = state.board.map { it.toMutableList() }
        val moving = grid[move.from.row][move.from.col] ?: return state
        grid[move.from.row][move.from.col] = null

        var wCap = state.whiteCaptured
        var bCap = state.blackCaptured
        if (move.captured != null) {
            grid[move.captured.row][move.captured.col] = null
            if (moving.side == Side.WHITE) wCap++ else bCap++
        }

        val promoted = !moving.isKing && (
            (moving.side == Side.WHITE && move.to.row == 0) ||
                (moving.side == Side.BLACK && move.to.row == SIZE - 1)
            )
        val landedPiece = moving.copy(isKing = moving.isKing || promoted)
        grid[move.to.row][move.to.col] = landedPiece

        val tempState = state.copy(
            board = grid.map { it.toList() },
            lastMove = move,
            whiteCaptured = wCap,
            blackCaptured = bCap,
        )

        // Check if continuous capture chain is available (Russian rule: continues even after promotion!)
        if (move.isCapture) {
            val nextCaptures = capturesForPiece(tempState, move.to, landedPiece)
            if (nextCaptures.isNotEmpty()) {
                return tempState.copy(chainPos = move.to)
            }
        }

        val nextTurn = state.turn.opposite
        val nextState = tempState.copy(turn = nextTurn, chainPos = null)
        val nextMoves = legalMoves(nextState)
        val winner = if (nextMoves.isEmpty()) state.turn else null
        return nextState.copy(winner = winner)
    }

    fun chooseAiMove(state: CheckersState, difficulty: Difficulty, random: Random = Random.Default): CheckerMove? {
        val moves = legalMoves(state)
        if (moves.isEmpty()) return null
        if (moves.size == 1) return moves.first()
        if (difficulty == Difficulty.EASY && random.nextFloat() < 0.45f) {
            return moves[random.nextInt(moves.size)]
        }

        val aiSide = state.turn
        val depth = when (difficulty) {
            Difficulty.EASY -> 1
            Difficulty.MEDIUM -> 2
            Difficulty.HARD -> 3
        }

        var bestScore = Int.MIN_VALUE
        val bestMoves = mutableListOf<CheckerMove>()

        for (move in moves) {
            val next = applyMove(state, move)
            val s = minimax(next, if (next.chainPos != null) depth else depth - 1, Int.MIN_VALUE, Int.MAX_VALUE, aiSide)
            if (s > bestScore) {
                bestScore = s
                bestMoves.clear()
                bestMoves.add(move)
            } else if (s == bestScore) {
                bestMoves.add(move)
            }
        }
        return bestMoves[random.nextInt(bestMoves.size)]
    }

    private fun minimax(state: CheckersState, depth: Int, alphaIn: Int, betaIn: Int, maxSide: Side): Int {
        if (state.winner != null) {
            return if (state.winner == maxSide) 10_000 + depth else -10_000 - depth
        }
        if (depth <= 0) return evaluate(state, maxSide)

        val moves = legalMoves(state)
        if (moves.isEmpty()) {
            return if (state.turn == maxSide) -10_000 else 10_000
        }

        var alpha = alphaIn
        var beta = betaIn
        return if (state.turn == maxSide) {
            var best = Int.MIN_VALUE
            for (m in moves) {
                val next = applyMove(state, m)
                val nextDepth = if (next.chainPos != null) depth else depth - 1
                best = maxOf(best, minimax(next, nextDepth, alpha, beta, maxSide))
                alpha = maxOf(alpha, best)
                if (beta <= alpha) break
            }
            best
        } else {
            var best = Int.MAX_VALUE
            for (m in moves) {
                val next = applyMove(state, m)
                val nextDepth = if (next.chainPos != null) depth else depth - 1
                best = minOf(best, minimax(next, nextDepth, alpha, beta, maxSide))
                beta = minOf(beta, best)
                if (beta <= alpha) break
            }
            best
        }
    }

    private fun evaluate(state: CheckersState, maxSide: Side): Int {
        var score = 0
        for (r in 0 until SIZE) {
            for (c in 0 until SIZE) {
                val p = state.board[r][c] ?: continue
                val base = if (p.isKing) 36 else 10
                val advance = if (p.isKing) 0 else if (p.side == Side.WHITE) (7 - r) else r
                val center = if (c in 2..5 && r in 2..5) 2 else 0
                val total = base + advance + center
                if (p.side == maxSide) score += total else score -= total
            }
        }
        return score
    }
}
