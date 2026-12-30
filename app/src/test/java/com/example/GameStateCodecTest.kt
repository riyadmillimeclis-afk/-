package com.example

import com.example.game.BackgammonEngine
import com.example.game.BackgammonVariant
import com.example.game.BurkozelEngine
import com.example.game.CheckersEngine
import com.example.game.ChessEngine
import com.example.game.DurakEngine
import com.example.online.GameStateCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import kotlin.random.Random

class GameStateCodecTest {

    @Test
    fun checkersStateRoundTrips() {
        val initial = CheckersEngine.initialState()
        val encoded = GameStateCodec.encodeCheckers(initial)
        val decoded = GameStateCodec.decodeCheckers(encoded)
        assertNotNull(decoded)
        assertEquals(initial.board, decoded!!.board)
        assertEquals(initial.turn, decoded.turn)
        assertEquals(initial.whiteCaptured, decoded.whiteCaptured)
        assertEquals(initial.blackCaptured, decoded.blackCaptured)
    }

    @Test
    fun chessStateRoundTrips() {
        val initial = ChessEngine.initialState()
        val firstMove = ChessEngine.legalMoves(initial).first()
        val moved = ChessEngine.applyMove(initial, firstMove)
        val encoded = GameStateCodec.encodeChess(moved)
        val decoded = GameStateCodec.decodeChess(encoded)
        assertNotNull(decoded)
        assertEquals(moved.board, decoded!!.board)
        assertEquals(moved.turn, decoded.turn)
        assertEquals(moved.castling, decoded.castling)
        assertEquals(moved.lastMove?.from, decoded.lastMove?.from)
        assertEquals(moved.lastMove?.to, decoded.lastMove?.to)
    }

    @Test
    fun backgammonShortAndLongRoundTrip() {
        for (variant in BackgammonVariant.entries) {
            val initial = BackgammonEngine.initialState(variant)
            val rolled = BackgammonEngine.rollDice(initial, Random(42))
            val encoded = GameStateCodec.encodeBackgammon(rolled)
            val decoded = GameStateCodec.decodeBackgammon(encoded)
            assertNotNull(decoded)
            assertEquals(rolled.variant, decoded!!.variant)
            assertEquals(rolled.points, decoded.points)
            assertEquals(rolled.dice, decoded.dice)
            assertEquals(rolled.turn, decoded.turn)
        }
    }

    @Test
    fun durakRoundTripsAndFlipsPerspective() {
        val initial = DurakEngine.newGame(Random(7))
        val encoded = GameStateCodec.encodeDurak(initial)
        val decoded = GameStateCodec.decodeDurak(encoded)
        assertNotNull(decoded)
        assertEquals(initial.deck, decoded!!.deck)
        assertEquals(initial.trumpCard, decoded.trumpCard)
        assertEquals(initial.playerHand, decoded.playerHand)
        assertEquals(initial.aiHand, decoded.aiHand)

        val flipped = GameStateCodec.flipDurakPerspective(decoded)
        assertEquals(initial.aiHand, flipped.playerHand)
        assertEquals(initial.playerHand, flipped.aiHand)
        assertEquals(!initial.isPlayerTurn, flipped.isPlayerTurn)
    }

    @Test
    fun burkozelRoundTripsAndFlipsPerspective() {
        val initial = BurkozelEngine.newMatch(Random(19))
        val encoded = GameStateCodec.encodeBurkozel(initial)
        val decoded = GameStateCodec.decodeBurkozel(encoded)
        assertNotNull(decoded)
        assertEquals(initial.deck, decoded!!.deck)
        assertEquals(initial.trumpSuit, decoded.trumpSuit)
        assertEquals(initial.playerHand, decoded.playerHand)
        assertEquals(initial.aiHand, decoded.aiHand)

        val flipped = GameStateCodec.flipBurkozelPerspective(decoded)
        assertEquals(initial.aiHand, flipped.playerHand)
        assertEquals(initial.playerHand, flipped.aiHand)
        assertEquals(!initial.isPlayerLeading, flipped.isPlayerLeading)
    }
}
