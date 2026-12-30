package com.example

import com.example.game.BackgammonEngine
import com.example.game.BoardPos
import com.example.game.CheckersEngine
import com.example.game.ChessEngine
import com.example.game.ChessPieceType
import com.example.game.Difficulty
import com.example.game.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BoardEnginesTest {

    @Test
    fun `checkers initial state has 12 pieces per side and 7 opening white moves`() {
        val state = CheckersEngine.initialState()
        assertEquals(12, state.countPieces(Side.WHITE))
        assertEquals(12, state.countPieces(Side.BLACK))
        assertEquals(7, CheckersEngine.legalMoves(state).size)
    }

    @Test
    fun `checkers mandatory capture enforced`() {
        val empty = List(8) { MutableList<com.example.game.CheckerPiece?>(8) { null } }
        empty[4][3] = com.example.game.CheckerPiece(Side.WHITE)
        empty[3][4] = com.example.game.CheckerPiece(Side.BLACK)
        empty[5][0] = com.example.game.CheckerPiece(Side.WHITE)
        val state = com.example.game.CheckersState(board = empty.map { it.toList() }, turn = Side.WHITE)
        val moves = CheckersEngine.legalMoves(state)
        assertTrue(moves.all { it.isCapture })
        assertEquals(1, moves.size)
        assertEquals(BoardPos(2, 5), moves.first().to)
    }

    @Test
    fun `chess initial position has 20 legal moves and AI responds`() {
        val state = ChessEngine.initialState()
        assertEquals(20, ChessEngine.legalMoves(state).size)
        val e4 = ChessEngine.legalMovesFrom(state, BoardPos(6, 4)).first { it.to == BoardPos(4, 4) }
        val after = ChessEngine.applyMove(state, e4)
        assertEquals(Side.BLACK, after.turn)
        val reply = ChessEngine.chooseAiMove(after, Difficulty.EASY, Random(42))
        assertNotNull(reply)
    }

    @Test
    fun `backgammon initial layout sums to 15 checkers per side and rolls dice`() {
        val state = BackgammonEngine.initialState()
        val whiteSum = (0..23).sumOf { state.checkerCount(it, Side.WHITE) }
        val blackSum = (0..23).sumOf { state.checkerCount(it, Side.BLACK) }
        assertEquals(15, whiteSum)
        assertEquals(15, blackSum)

        val rolled = BackgammonEngine.rollDice(state, Random(7))
        assertTrue(rolled.dice.size == 2 || rolled.dice.size == 4)
        assertTrue(BackgammonEngine.legalMoves(rolled).isNotEmpty())
    }

    @Test
    fun `long backgammon starts with 15 on each head and enforces single head move`() {
        val state = BackgammonEngine.initialState(com.example.game.BackgammonVariant.LONG)
        assertEquals(15, state.checkerCount(23, Side.WHITE))
        assertEquals(15, state.checkerCount(11, Side.BLACK))

        // Force a non-double roll (2, 5)
        val rolled = state.copy(dice = listOf(2, 5), lastDice = listOf(2, 5))
        val firstMoves = BackgammonEngine.legalMoves(rolled)
        assertTrue(firstMoves.all { it.from == 23 })
        assertEquals(2, firstMoves.size)

        val move2 = firstMoves.first { it.die == 2 }
        val afterFirst = BackgammonEngine.applyMove(rolled, move2)
        // After moving 1 checker from head, only that moved checker (at point 21) can move with die 5!
        val secondMoves = BackgammonEngine.legalMoves(afterFirst)
        assertEquals(1, secondMoves.size)
        assertEquals(21, secondMoves.first().from)
        assertEquals(16, secondMoves.first().to)
    }

    @Test
    fun `long backgammon forbids landing on single opponent checker`() {
        val pts = MutableList(24) { 0 }
        pts[23] = 14
        pts[20] = 1
        pts[18] = -1 // single black checker at 18
        val state = com.example.game.BackgammonState(
            points = pts,
            variant = com.example.game.BackgammonVariant.LONG,
            turn = Side.WHITE,
            dice = listOf(2),
            lastDice = listOf(2, 3),
            headMovesUsed = 1,
        )
        val moves = BackgammonEngine.legalMoves(state)
        assertTrue(moves.isEmpty())
    }

    @Test
    fun `durak deals 6 cards each and trump beats non-trump`() {
        val state = com.example.game.DurakEngine.newGame(Random(11))
        assertEquals(6, state.playerHand.size)
        assertEquals(6, state.aiHand.size)
        assertEquals(24, state.deck.size)

        val attack = com.example.game.PlayingCard(com.example.game.CardSuit.HEARTS, com.example.game.CardRank.ACE)
        val trumpSix = com.example.game.PlayingCard(com.example.game.CardSuit.SPADES, com.example.game.CardRank.SIX)
        assertTrue(com.example.game.DurakEngine.canBeat(attack, trumpSix, com.example.game.CardSuit.SPADES))
    }

    @Test
    fun `burkozel deck sums to 120 points and ten beats king`() {
        val deck = com.example.game.DeckBuilder.shuffled36(Random(5))
        assertEquals(36, deck.size)
        assertEquals(120, deck.sumOf { it.rank.burkozelPoints })

        val king = com.example.game.PlayingCard(com.example.game.CardSuit.CLUBS, com.example.game.CardRank.KING)
        val ten = com.example.game.PlayingCard(com.example.game.CardSuit.CLUBS, com.example.game.CardRank.TEN)
        assertTrue(com.example.game.BurkozelEngine.canBeatCard(king, ten, com.example.game.CardSuit.HEARTS))

        val buraHand = listOf(
            com.example.game.PlayingCard(com.example.game.CardSuit.HEARTS, com.example.game.CardRank.SIX),
            com.example.game.PlayingCard(com.example.game.CardSuit.HEARTS, com.example.game.CardRank.SEVEN),
            com.example.game.PlayingCard(com.example.game.CardSuit.HEARTS, com.example.game.CardRank.JACK),
            com.example.game.PlayingCard(com.example.game.CardSuit.HEARTS, com.example.game.CardRank.ACE),
        )
        assertTrue(com.example.game.BurkozelEngine.hasBura(buraHand, com.example.game.CardSuit.HEARTS))
    }
}
