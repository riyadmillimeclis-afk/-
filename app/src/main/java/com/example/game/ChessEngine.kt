package com.example.game

import kotlin.math.abs
import kotlin.random.Random

enum class ChessPieceType(val value: Int) {
    PAWN(100),
    KNIGHT(320),
    BISHOP(330),
    ROOK(500),
    QUEEN(900),
    KING(20_000),
}

data class ChessPiece(val type: ChessPieceType, val side: Side)

data class ChessMove(
    val from: BoardPos,
    val to: BoardPos,
    val promotion: ChessPieceType? = null,
    val isCastleKing: Boolean = false,
    val isCastleQueen: Boolean = false,
    val isEnPassant: Boolean = false,
    val isCapture: Boolean = false,
)

data class ChessCastling(
    val whiteKing: Boolean = true,
    val whiteQueen: Boolean = true,
    val blackKing: Boolean = true,
    val blackQueen: Boolean = true,
)

enum class ChessGameStatus {
    ONGOING,
    CHECK,
    CHECKMATE,
    STALEMATE,
}

data class ChessState(
    val board: List<List<ChessPiece?>>,
    val turn: Side = Side.WHITE,
    val castling: ChessCastling = ChessCastling(),
    val enPassantTarget: BoardPos? = null,
    val lastMove: ChessMove? = null,
    val status: ChessGameStatus = ChessGameStatus.ONGOING,
    val winner: Side? = null,
    val capturedByWhite: List<ChessPieceType> = emptyList(),
    val capturedByBlack: List<ChessPieceType> = emptyList(),
) {
    fun at(r: Int, c: Int): ChessPiece? = board.getOrNull(r)?.getOrNull(c)
    fun at(pos: BoardPos): ChessPiece? = at(pos.row, pos.col)
}

/**
 * Complete Classic Chess 8×8 rules engine:
 * - Legal moves filtering self-check
 * - Castling, En Passant, Pawn Promotion
 * - Check / Checkmate / Stalemate
 * - Alpha-beta Minimax AI with positional bonuses
 */
object ChessEngine {
    const val SIZE = 8

    private val KNIGHT_OFFS = arrayOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
    private val BISHOP_DIRS = arrayOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
    private val ROOK_DIRS = arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
    private val QUEEN_DIRS = BISHOP_DIRS + ROOK_DIRS

    fun inBounds(r: Int, c: Int): Boolean = r in 0 until SIZE && c in 0 until SIZE

    fun initialState(): ChessState {
        val backRank = listOf(
            ChessPieceType.ROOK,
            ChessPieceType.KNIGHT,
            ChessPieceType.BISHOP,
            ChessPieceType.QUEEN,
            ChessPieceType.KING,
            ChessPieceType.BISHOP,
            ChessPieceType.KNIGHT,
            ChessPieceType.ROOK,
        )
        val grid = MutableList(SIZE) { MutableList<ChessPiece?>(SIZE) { null } }
        for (c in 0 until SIZE) {
            grid[0][c] = ChessPiece(backRank[c], Side.BLACK)
            grid[1][c] = ChessPiece(ChessPieceType.PAWN, Side.BLACK)
            grid[6][c] = ChessPiece(ChessPieceType.PAWN, Side.WHITE)
            grid[7][c] = ChessPiece(backRank[c], Side.WHITE)
        }
        return ChessState(board = grid.map { it.toList() })
    }

    fun legalMoves(state: ChessState): List<ChessMove> {
        if (state.status == ChessGameStatus.CHECKMATE || state.status == ChessGameStatus.STALEMATE) return emptyList()
        val pseudo = mutableListOf<ChessMove>()
        for (r in 0 until SIZE) {
            for (c in 0 until SIZE) {
                val p = state.board[r][c] ?: continue
                if (p.side != state.turn) continue
                pseudo.addAll(pseudoMovesFor(state, BoardPos(r, c), p))
            }
        }
        return pseudo.filter { move ->
            val after = applyMoveRaw(state, move)
            !isInCheck(after.board, state.turn)
        }
    }

    fun legalMovesFrom(state: ChessState, from: BoardPos): List<ChessMove> =
        legalMoves(state).filter { it.from == from }

    fun findKing(board: List<List<ChessPiece?>>, side: Side): BoardPos? {
        for (r in 0 until SIZE) {
            for (c in 0 until SIZE) {
                val p = board[r][c]
                if (p?.type == ChessPieceType.KING && p.side == side) return BoardPos(r, c)
            }
        }
        return null
    }

    fun isInCheck(board: List<List<ChessPiece?>>, side: Side): Boolean {
        val king = findKing(board, side) ?: return false
        return isSquareAttacked(board, king, side.opposite)
    }

    private fun isSquareAttacked(board: List<List<ChessPiece?>>, sq: BoardPos, bySide: Side): Boolean {
        val pawnRow = if (bySide == Side.WHITE) sq.row + 1 else sq.row - 1
        for (dc in listOf(-1, 1)) {
            val pc = sq.col + dc
            if (inBounds(pawnRow, pc)) {
                val p = board[pawnRow][pc]
                if (p?.side == bySide && p.type == ChessPieceType.PAWN) return true
            }
        }
        for ((dr, dc) in KNIGHT_OFFS) {
            val nr = sq.row + dr
            val nc = sq.col + dc
            if (inBounds(nr, nc)) {
                val p = board[nr][nc]
                if (p?.side == bySide && p.type == ChessPieceType.KNIGHT) return true
            }
        }
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = sq.row + dr
                val nc = sq.col + dc
                if (inBounds(nr, nc)) {
                    val p = board[nr][nc]
                    if (p?.side == bySide && p.type == ChessPieceType.KING) return true
                }
            }
        }
        for ((dr, dc) in BISHOP_DIRS) {
            var r = sq.row + dr
            var c = sq.col + dc
            while (inBounds(r, c)) {
                val p = board[r][c]
                if (p != null) {
                    if (p.side == bySide && (p.type == ChessPieceType.BISHOP || p.type == ChessPieceType.QUEEN)) return true
                    break
                }
                r += dr
                c += dc
            }
        }
        for ((dr, dc) in ROOK_DIRS) {
            var r = sq.row + dr
            var c = sq.col + dc
            while (inBounds(r, c)) {
                val p = board[r][c]
                if (p != null) {
                    if (p.side == bySide && (p.type == ChessPieceType.ROOK || p.type == ChessPieceType.QUEEN)) return true
                    break
                }
                r += dr
                c += dc
            }
        }
        return false
    }

    private fun pseudoMovesFor(state: ChessState, from: BoardPos, p: ChessPiece): List<ChessMove> {
        val list = mutableListOf<ChessMove>()
        when (p.type) {
            ChessPieceType.PAWN -> {
                val dir = if (p.side == Side.WHITE) -1 else 1
                val startRow = if (p.side == Side.WHITE) 6 else 1
                val promoRow = if (p.side == Side.WHITE) 0 else 7
                val oneR = from.row + dir
                if (inBounds(oneR, from.col) && state.board[oneR][from.col] == null) {
                    if (oneR == promoRow) {
                        for (pt in listOf(ChessPieceType.QUEEN, ChessPieceType.ROOK, ChessPieceType.BISHOP, ChessPieceType.KNIGHT)) {
                            list.add(ChessMove(from, BoardPos(oneR, from.col), promotion = pt))
                        }
                    } else {
                        list.add(ChessMove(from, BoardPos(oneR, from.col)))
                        val twoR = from.row + dir * 2
                        if (from.row == startRow && state.board[twoR][from.col] == null) {
                            list.add(ChessMove(from, BoardPos(twoR, from.col)))
                        }
                    }
                }
                for (dc in listOf(-1, 1)) {
                    val tc = from.col + dc
                    if (!inBounds(oneR, tc)) continue
                    val target = state.board[oneR][tc]
                    if (target != null && target.side != p.side) {
                        if (oneR == promoRow) {
                            for (pt in listOf(ChessPieceType.QUEEN, ChessPieceType.ROOK, ChessPieceType.BISHOP, ChessPieceType.KNIGHT)) {
                                list.add(ChessMove(from, BoardPos(oneR, tc), promotion = pt, isCapture = true))
                            }
                        } else {
                            list.add(ChessMove(from, BoardPos(oneR, tc), isCapture = true))
                        }
                    } else if (state.enPassantTarget == BoardPos(oneR, tc)) {
                        list.add(ChessMove(from, BoardPos(oneR, tc), isEnPassant = true, isCapture = true))
                    }
                }
            }
            ChessPieceType.KNIGHT -> {
                for ((dr, dc) in KNIGHT_OFFS) {
                    val nr = from.row + dr
                    val nc = from.col + dc
                    if (!inBounds(nr, nc)) continue
                    val t = state.board[nr][nc]
                    if (t == null || t.side != p.side) {
                        list.add(ChessMove(from, BoardPos(nr, nc), isCapture = t != null))
                    }
                }
            }
            ChessPieceType.BISHOP -> slideMoves(state, from, p, BISHOP_DIRS, list)
            ChessPieceType.ROOK -> slideMoves(state, from, p, ROOK_DIRS, list)
            ChessPieceType.QUEEN -> slideMoves(state, from, p, QUEEN_DIRS, list)
            ChessPieceType.KING -> {
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val nr = from.row + dr
                        val nc = from.col + dc
                        if (!inBounds(nr, nc)) continue
                        val t = state.board[nr][nc]
                        if (t == null || t.side != p.side) {
                            list.add(ChessMove(from, BoardPos(nr, nc), isCapture = t != null))
                        }
                    }
                }
                // Castling
                val homeRow = if (p.side == Side.WHITE) 7 else 0
                if (from.row == homeRow && from.col == 4 && !isInCheck(state.board, p.side)) {
                    val canK = if (p.side == Side.WHITE) state.castling.whiteKing else state.castling.blackKing
                    val canQ = if (p.side == Side.WHITE) state.castling.whiteQueen else state.castling.blackQueen
                    if (canK && state.board[homeRow][5] == null && state.board[homeRow][6] == null &&
                        state.board[homeRow][7]?.type == ChessPieceType.ROOK &&
                        state.board[homeRow][7]?.side == p.side &&
                        !isSquareAttacked(state.board, BoardPos(homeRow, 5), p.side.opposite) &&
                        !isSquareAttacked(state.board, BoardPos(homeRow, 6), p.side.opposite)
                    ) {
                        list.add(ChessMove(from, BoardPos(homeRow, 6), isCastleKing = true))
                    }
                    if (canQ && state.board[homeRow][3] == null && state.board[homeRow][2] == null && state.board[homeRow][1] == null &&
                        state.board[homeRow][0]?.type == ChessPieceType.ROOK &&
                        state.board[homeRow][0]?.side == p.side &&
                        !isSquareAttacked(state.board, BoardPos(homeRow, 3), p.side.opposite) &&
                        !isSquareAttacked(state.board, BoardPos(homeRow, 2), p.side.opposite)
                    ) {
                        list.add(ChessMove(from, BoardPos(homeRow, 2), isCastleQueen = true))
                    }
                }
            }
        }
        return list
    }

    private fun slideMoves(
        state: ChessState,
        from: BoardPos,
        p: ChessPiece,
        dirs: Array<Pair<Int, Int>>,
        out: MutableList<ChessMove>,
    ) {
        for ((dr, dc) in dirs) {
            var r = from.row + dr
            var c = from.col + dc
            while (inBounds(r, c)) {
                val t = state.board[r][c]
                if (t == null) {
                    out.add(ChessMove(from, BoardPos(r, c)))
                } else {
                    if (t.side != p.side) {
                        out.add(ChessMove(from, BoardPos(r, c), isCapture = true))
                    }
                    break
                }
                r += dr
                c += dc
            }
        }
    }

    private fun applyMoveRaw(state: ChessState, move: ChessMove): ChessState {
        val grid = state.board.map { it.toMutableList() }
        val moving = grid[move.from.row][move.from.col] ?: return state
        val capturedPiece = grid[move.to.row][move.to.col]
        val capW = state.capturedByWhite.toMutableList()
        val capB = state.capturedByBlack.toMutableList()

        if (capturedPiece != null) {
            if (moving.side == Side.WHITE) capW.add(capturedPiece.type) else capB.add(capturedPiece.type)
        }

        if (move.isEnPassant) {
            val epRow = move.from.row
            val epPawn = grid[epRow][move.to.col]
            if (epPawn != null) {
                if (moving.side == Side.WHITE) capW.add(epPawn.type) else capB.add(epPawn.type)
            }
            grid[epRow][move.to.col] = null
        }

        grid[move.from.row][move.from.col] = null
        val landed = if (move.promotion != null) ChessPiece(move.promotion, moving.side) else moving
        grid[move.to.row][move.to.col] = landed

        if (move.isCastleKing) {
            grid[move.to.row][5] = grid[move.to.row][7]
            grid[move.to.row][7] = null
        } else if (move.isCastleQueen) {
            grid[move.to.row][3] = grid[move.to.row][0]
            grid[move.to.row][0] = null
        }

        var cast = state.castling
        if (moving.type == ChessPieceType.KING) {
            cast = if (moving.side == Side.WHITE) cast.copy(whiteKing = false, whiteQueen = false) else cast.copy(blackKing = false, blackQueen = false)
        }
        if (move.from == BoardPos(7, 7) || move.to == BoardPos(7, 7)) cast = cast.copy(whiteKing = false)
        if (move.from == BoardPos(7, 0) || move.to == BoardPos(7, 0)) cast = cast.copy(whiteQueen = false)
        if (move.from == BoardPos(0, 7) || move.to == BoardPos(0, 7)) cast = cast.copy(blackKing = false)
        if (move.from == BoardPos(0, 0) || move.to == BoardPos(0, 0)) cast = cast.copy(blackQueen = false)

        val epTarget = if (moving.type == ChessPieceType.PAWN && abs(move.to.row - move.from.row) == 2) {
            BoardPos((move.from.row + move.to.row) / 2, move.from.col)
        } else {
            null
        }

        return state.copy(
            board = grid.map { it.toList() },
            turn = state.turn.opposite,
            castling = cast,
            enPassantTarget = epTarget,
            lastMove = move,
            capturedByWhite = capW,
            capturedByBlack = capB,
        )
    }

    fun applyMove(state: ChessState, move: ChessMove): ChessState {
        val next = applyMoveRaw(state, move)
        val inCheck = isInCheck(next.board, next.turn)
        val nextMoves = legalMoves(next)
        return when {
            nextMoves.isEmpty() && inCheck -> next.copy(status = ChessGameStatus.CHECKMATE, winner = state.turn)
            nextMoves.isEmpty() -> next.copy(status = ChessGameStatus.STALEMATE, winner = null)
            inCheck -> next.copy(status = ChessGameStatus.CHECK)
            else -> next.copy(status = ChessGameStatus.ONGOING)
        }
    }

    fun chooseAiMove(state: ChessState, difficulty: Difficulty, random: Random = Random.Default): ChessMove? {
        val moves = legalMoves(state)
        if (moves.isEmpty()) return null
        if (difficulty == Difficulty.EASY && random.nextFloat() < 0.40f) {
            return moves[random.nextInt(moves.size)]
        }

        val maxSide = state.turn
        val depth = when (difficulty) {
            Difficulty.EASY -> 1
            Difficulty.MEDIUM -> 2
            Difficulty.HARD -> 2 // fast crisp response on mobile with capture ordering!
        }

        // Order captures and promotions first for better alpha-beta pruning
        val ordered = moves.sortedByDescending {
            var k = 0
            if (it.isCapture) k += 200
            if (it.promotion != null) k += 500
            if (it.isCastleKing || it.isCastleQueen) k += 80
            k
        }

        var bestScore = Int.MIN_VALUE
        val best = mutableListOf<ChessMove>()
        for (m in ordered) {
            val next = applyMoveRaw(state, m)
            val s = alphaBeta(next, depth - 1, Int.MIN_VALUE + 1, Int.MAX_VALUE - 1, maxSide)
            if (s > bestScore) {
                bestScore = s
                best.clear()
                best.add(m)
            } else if (s == bestScore) {
                best.add(m)
            }
        }
        return best[random.nextInt(best.size)]
    }

    private fun alphaBeta(state: ChessState, depth: Int, alphaIn: Int, betaIn: Int, maxSide: Side): Int {
        if (depth <= 0) return evaluate(state, maxSide)
        val moves = legalMoves(state)
        if (moves.isEmpty()) {
            return if (isInCheck(state.board, state.turn)) {
                if (state.turn == maxSide) -50_000 - depth else 50_000 + depth
            } else {
                0
            }
        }
        var alpha = alphaIn
        var beta = betaIn
        return if (state.turn == maxSide) {
            var best = Int.MIN_VALUE
            for (m in moves) {
                val s = alphaBeta(applyMoveRaw(state, m), depth - 1, alpha, beta, maxSide)
                if (s > best) best = s
                if (best > alpha) alpha = best
                if (beta <= alpha) break
            }
            best
        } else {
            var best = Int.MAX_VALUE
            for (m in moves) {
                val s = alphaBeta(applyMoveRaw(state, m), depth - 1, alpha, beta, maxSide)
                if (s < best) best = s
                if (best < beta) beta = best
                if (beta <= alpha) break
            }
            best
        }
    }

    private fun evaluate(state: ChessState, maxSide: Side): Int {
        var score = 0
        for (r in 0 until SIZE) {
            for (c in 0 until SIZE) {
                val p = state.board[r][c] ?: continue
                val centerBonus = (3 - abs(c - 3.5f)).coerceAtLeast(0f).toInt() * 8 +
                    (3 - abs(r - 3.5f)).coerceAtLeast(0f).toInt() * 6
                val pawnAdvance = if (p.type == ChessPieceType.PAWN) {
                    if (p.side == Side.WHITE) (6 - r) * 10 else (r - 1) * 10
                } else 0
                val v = p.type.value + (if (p.type != ChessPieceType.KING) centerBonus else 0) + pawnAdvance
                if (p.side == maxSide) score += v else score -= v
            }
        }
        return score
    }
}
