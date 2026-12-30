package com.example.game

import kotlin.random.Random

enum class CardSuit(val symbol: String, val isRed: Boolean) {
    SPADES("♠", false),
    CLUBS("♣", false),
    HEARTS("♥", true),
    DIAMONDS("♦", true),
}

enum class CardRank(val label: String, val durakOrder: Int, val burkozelOrder: Int, val burkozelPoints: Int) {
    SIX("6", 6, 6, 0),
    SEVEN("7", 7, 7, 0),
    EIGHT("8", 8, 8, 0),
    NINE("9", 9, 9, 0),
    TEN("10", 10, 13, 10),   // In Burkozel, 10 beats King (13 > 12)!
    JACK("В", 11, 10, 2),
    QUEEN("Д", 12, 11, 3),
    KING("К", 13, 12, 4),
    ACE("Т", 14, 14, 11),
}

data class PlayingCard(
    val suit: CardSuit,
    val rank: CardRank,
) {
    val id: String get() = "${rank.name}_${suit.name}"
}

object DeckBuilder {
    fun shuffled36(random: Random = Random.Default): MutableList<PlayingCard> {
        val deck = mutableListOf<PlayingCard>()
        for (suit in CardSuit.entries) {
            for (rank in CardRank.entries) {
                deck.add(PlayingCard(suit, rank))
            }
        }
        deck.shuffle(random)
        return deck
    }
}
