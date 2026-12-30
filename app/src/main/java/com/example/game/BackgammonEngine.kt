package com.example.game

import kotlin.random.Random

/**
 * Supported Backgammon variants:
 * - [SHORT]: Короткие нарды (classic hitting, bar re-entry, opposing directions)
 * - [LONG]: Длинные нарды (counter-clockwise race, no hitting, head move limit)
 */
enum class BackgammonVariant {
    SHORT,
    LONG,
}

/**
 * A single backgammon move.
 * - `from == -1` represents entering from the Bar (SHORT only).
 * - `to == -1` represents bearing off into the player's tray.
 */
data class BgMove(val from: Int, val to: Int, val die: Int)

/**
 * Backgammon board state supporting both Short and Long variants.
 *
 * Indexing (0..23):
 * - Top row (left -> right): 12..17 | BAR | 18..23
 * - Bottom row (left -> right): 11..6 | BAR | 5..0
 *
 * In [SHORT]:
 * - WHITE (+1..+15): moves 23 -> 0 (home 0..5), bears off past 0.
 * - BLACK (-1..-15): moves 0 -> 23 (home 18..23), bears off past 23.
 *
 * In [LONG]:
 * - Both players race counter-clockwise!
 * - WHITE (+1..+15): head = 23, path = 23 -> 22 -> ... -> 0 (home 0..5), bears off past 0.
 * - BLACK (-1..-15): head = 11, path = 11 -> 10 -> ... -> 0 -> 23 -> ... -> 12 (home 12..17), bears off past 12.
 */
data class BackgammonState(
    val points: List<Int>,
    val variant: BackgammonVariant = BackgammonVariant.SHORT,
    val whiteBar: Int = 0,
    val blackBar: Int = 0,
    val whiteOff: Int = 0,
    val blackOff: Int = 0,
    val turn: Side = Side.WHITE,
    val dice: List<Int> = emptyList(),
    val lastDice: List<Int> = emptyList(),
    val winner: Side? = null,
    val selectedPoint: Int? = null, // -1 means bar selected
    val mustPassMessage: Boolean = false,
    val headMovesUsed: Int = 0,
    val whiteFirstTurn: Boolean = true,
    val blackFirstTurn: Boolean = true,
    val lastMove: BgMove? = null,
    val moveSeq: Int = 0,
) {
    fun barCount(side: Side): Int = if (side == Side.WHITE) whiteBar else blackBar
    fun offCount(side: Side): Int = if (side == Side.WHITE) whiteOff else blackOff
    fun checkerCount(point: Int, side: Side): Int {
        val v = points.getOrElse(point) { 0 }
        return if (side == Side.WHITE) maxOf(0, v) else maxOf(0, -v)
    }
    fun opponentCount(point: Int, side: Side): Int = checkerCount(point, side.opposite)
    fun headPoint(side: Side): Int = if (side == Side.WHITE) 23 else 11
    fun isFirstTurn(side: Side): Boolean = if (side == Side.WHITE) whiteFirstTurn else blackFirstTurn
}

object BackgammonEngine {

    private val whiteLongPath: List<Int> = (23 downTo 0).toList()
    private val blackLongPath: List<Int> = (11 downTo 0).toList() + (23 downTo 12).toList()

    private fun pathForLong(side: Side): List<Int> =
        if (side == Side.WHITE) whiteLongPath else blackLongPath

    fun initialState(variant: BackgammonVariant = BackgammonVariant.SHORT): BackgammonState {
        val pts = IntArray(24)
        when (variant) {
            BackgammonVariant.SHORT -> {
                pts[23] = 2
                pts[12] = 5
                pts[7] = 3
                pts[5] = 5

                pts[0] = -2
                pts[11] = -5
                pts[16] = -3
                pts[18] = -5
            }
            BackgammonVariant.LONG -> {
                pts[23] = 15
                pts[11] = -15
            }
        }
        return BackgammonState(points = pts.toList(), variant = variant, turn = Side.WHITE)
    }

    fun rollDice(state: BackgammonState, random: Random = Random.Default): BackgammonState {
        val d1 = 1 + random.nextInt(6)
        val d2 = 1 + random.nextInt(6)
        val dice = if (d1 == d2) listOf(d1, d1, d1, d1) else listOf(d1, d2)
        val rolled = state.copy(
            dice = dice,
            lastDice = listOf(d1, d2),
            selectedPoint = null,
            mustPassMessage = false,
            headMovesUsed = 0,
        )
        return if (legalMoves(rolled).isEmpty()) {
            rolled.copy(mustPassMessage = true)
        } else {
            rolled
        }
    }

    fun canBearOff(state: BackgammonState, side: Side): Boolean {
        if (state.variant == BackgammonVariant.SHORT && state.barCount(side) > 0) return false
        for (i in 0..23) {
            val inHome = when (state.variant) {
                BackgammonVariant.SHORT -> if (side == Side.WHITE) i in 0..5 else i in 18..23
                BackgammonVariant.LONG -> if (side == Side.WHITE) i in 0..5 else i in 12..17
            }
            if (!inHome && state.checkerCount(i, side) > 0) return false
        }
        return true
    }

    private fun maxHeadMovesThisTurn(state: BackgammonState): Int {
        if (state.variant != BackgammonVariant.LONG) return Int.MAX_VALUE
        val isFirst = state.isFirstTurn(state.turn)
        val isOpeningDouble = state.lastDice.size == 2 &&
            state.lastDice[0] == state.lastDice[1] &&
            state.lastDice[0] in setOf(3, 4, 6)
        return if (isFirst && isOpeningDouble) 2 else 1
    }

    fun legalMoves(state: BackgammonState): List<BgMove> {
        if (state.winner != null || state.dice.isEmpty()) return emptyList()
        return when (state.variant) {
            BackgammonVariant.SHORT -> legalShortMoves(state)
            BackgammonVariant.LONG -> legalLongMoves(state)
        }
    }

    private fun legalShortMoves(state: BackgammonState): List<BgMove> {
        val side = state.turn
        val distinctDice = state.dice.distinct()
        val out = mutableListOf<BgMove>()

        if (state.barCount(side) > 0) {
            for (d in distinctDice) {
                val target = if (side == Side.WHITE) 24 - d else d - 1
                if (target in 0..23 && state.opponentCount(target, side) <= 1) {
                    out.add(BgMove(from = -1, to = target, die = d))
                }
            }
            return out
        }

        val bearingOff = canBearOff(state, side)
        for (from in 0..23) {
            if (state.checkerCount(from, side) <= 0) continue
            for (d in distinctDice) {
                val to = if (side == Side.WHITE) from - d else from + d
                if (to in 0..23) {
                    if (state.opponentCount(to, side) <= 1) {
                        out.add(BgMove(from = from, to = to, die = d))
                    }
                } else if (bearingOff) {
                    val exact = if (side == Side.WHITE) to == -1 else to == 24
                    if (exact || isFurthestShortChecker(state, from, side)) {
                        out.add(BgMove(from = from, to = -1, die = d))
                    }
                }
            }
        }
        return out
    }

    private fun legalLongMoves(state: BackgammonState): List<BgMove> {
        val side = state.turn
        val distinctDice = state.dice.distinct()
        val path = pathForLong(side)
        val head = state.headPoint(side)
        val headAllowed = state.headMovesUsed < maxHeadMovesThisTurn(state)
        val bearingOff = canBearOff(state, side)
        val out = mutableListOf<BgMove>()

        for (stepIdx in path.indices) {
            val from = path[stepIdx]
            if (state.checkerCount(from, side) <= 0) continue
            if (from == head && !headAllowed) continue

            for (d in distinctDice) {
                val targetIdx = stepIdx + d
                if (targetIdx in path.indices) {
                    val to = path[targetIdx]
                    // In Long Backgammon you cannot land on ANY opponent-occupied point
                    if (state.opponentCount(to, side) == 0) {
                        out.add(BgMove(from = from, to = to, die = d))
                    }
                } else if (bearingOff) {
                    val exact = targetIdx == 24
                    val furthest = (0 until stepIdx).none { state.checkerCount(path[it], side) > 0 }
                    if (exact || furthest) {
                        out.add(BgMove(from = from, to = -1, die = d))
                    }
                }
            }
        }
        return out
    }

    private fun isFurthestShortChecker(state: BackgammonState, point: Int, side: Side): Boolean {
        return if (side == Side.WHITE) {
            ((point + 1)..5).none { state.checkerCount(it, Side.WHITE) > 0 }
        } else {
            (18 until point).none { state.checkerCount(it, Side.BLACK) > 0 }
        }
    }

    fun applyMove(state: BackgammonState, move: BgMove): BackgammonState {
        val pts = state.points.toMutableList()
        val side = state.turn
        val sign = if (side == Side.WHITE) 1 else -1
        var wBar = state.whiteBar
        var bBar = state.blackBar
        var wOff = state.whiteOff
        var bOff = state.blackOff

        if (move.from == -1) {
            if (side == Side.WHITE) wBar-- else bBar--
        } else {
            pts[move.from] = pts[move.from] - sign
        }

        if (move.to == -1) {
            if (side == Side.WHITE) wOff++ else bOff++
        } else if (state.variant == BackgammonVariant.SHORT && state.opponentCount(move.to, side) == 1) {
            // Short backgammon blot hit
            pts[move.to] = sign
            if (side == Side.WHITE) bBar++ else wBar++
        } else {
            pts[move.to] = pts[move.to] + sign
        }

        val remDice = state.dice.toMutableList()
        remDice.remove(move.die)

        val nextHeadMoves = if (state.variant == BackgammonVariant.LONG && move.from == state.headPoint(side)) {
            state.headMovesUsed + 1
        } else {
            state.headMovesUsed
        }

        val winner = when {
            wOff >= 15 -> Side.WHITE
            bOff >= 15 -> Side.BLACK
            else -> null
        }

        val nextBase = state.copy(
            points = pts.toList(),
            whiteBar = wBar.coerceAtLeast(0),
            blackBar = bBar.coerceAtLeast(0),
            whiteOff = wOff,
            blackOff = bOff,
            dice = remDice,
            winner = winner,
            selectedPoint = null,
            mustPassMessage = false,
            headMovesUsed = nextHeadMoves,
            lastMove = move,
            moveSeq = state.moveSeq + 1,
        )

        if (winner != null) return nextBase

        return if (remDice.isEmpty()) {
            nextBase.copy(
                turn = side.opposite,
                headMovesUsed = 0,
                whiteFirstTurn = if (side == Side.WHITE) false else state.whiteFirstTurn,
                blackFirstTurn = if (side == Side.BLACK) false else state.blackFirstTurn,
            )
        } else if (legalMoves(nextBase).isEmpty()) {
            nextBase.copy(mustPassMessage = true)
        } else {
            nextBase
        }
    }

    fun passTurn(state: BackgammonState): BackgammonState {
        val side = state.turn
        return state.copy(
            turn = side.opposite,
            dice = emptyList(),
            selectedPoint = null,
            mustPassMessage = false,
            headMovesUsed = 0,
            whiteFirstTurn = if (side == Side.WHITE) false else state.whiteFirstTurn,
            blackFirstTurn = if (side == Side.BLACK) false else state.blackFirstTurn,
        )
    }

    fun chooseAiMove(state: BackgammonState, difficulty: Difficulty, random: Random = Random.Default): BgMove? {
        val moves = legalMoves(state)
        if (moves.isEmpty()) return null
        if (difficulty == Difficulty.EASY && random.nextFloat() < 0.45f) {
            return moves[random.nextInt(moves.size)]
        }

        val side = state.turn
        return moves.maxByOrNull { move ->
            val after = applyMove(state, move)
            var score = 0
            if (move.to == -1) score += 135

            if (state.variant == BackgammonVariant.SHORT) {
                val hitsBlot = move.to in 0..23 && state.opponentCount(move.to, side) == 1
                if (move.from == -1) score += 90
                if (hitsBlot) score += 85
                for (i in 0..23) {
                    val c = after.checkerCount(i, side)
                    if (c >= 2) score += 18
                    if (c == 1) {
                        val exposed = if (side == Side.WHITE) i > 5 else i < 18
                        score -= if (exposed) 14 else 6
                    }
                }
                val pipBonus = if (side == Side.WHITE) (24 - move.to.coerceAtLeast(0)) * 2 else move.to.coerceAtLeast(0) * 2
                score += pipBonus
            } else {
                // Long backgammon heuristic: advance far checkers, build safe stacks & consecutive prime points
                val path = pathForLong(side)
                val destProgress = if (move.to == -1) 25 else path.indexOf(move.to).coerceAtLeast(0)
                if (move.from == state.headPoint(side)) score += 28
                score += destProgress * 3
                var consecutive = 0
                for (pt in path) {
                    val c = after.checkerCount(pt, side)
                    if (c >= 1) {
                        consecutive++
                        if (consecutive >= 2) score += 8
                    } else {
                        consecutive = 0
                    }
                    if (c >= 2) score += 6
                }
            }
            score + random.nextInt(if (difficulty == Difficulty.HARD) 3 else 12)
        }
    }
}
