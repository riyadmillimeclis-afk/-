package com.example.game

import kotlin.random.Random

/**
 * A pair of cards on the table during a Durak bout.
 * `defense == null` means the attacking card is currently uncovered.
 */
data class TableBout(
    val attack: PlayingCard,
    val defense: PlayingCard? = null,
)

enum class DurakOutcome {
    ONGOING,
    PLAYER_WON,
    AI_WON,
    DRAW,
}

data class DurakState(
    val deck: List<PlayingCard> = emptyList(),
    val trumpCard: PlayingCard? = null,
    val trumpSuit: CardSuit = CardSuit.SPADES,
    val playerHand: List<PlayingCard> = emptyList(),
    val aiHand: List<PlayingCard> = emptyList(),
    val table: List<TableBout> = emptyList(),
    val isPlayerAttacking: Boolean = true,
    val isPlayerTurn: Boolean = true,
    val playerTaking: Boolean = false,
    val aiTaking: Boolean = false,
    val outcome: DurakOutcome = DurakOutcome.ONGOING,
    val lastMessage: String = "",
    val actionSeq: Int = 0,
    val lastActionWasCapture: Boolean = false,
) {
    val uncoveredCount: Int get() = table.count { it.defense == null }
    val tableRanks: Set<CardRank> get() = table.flatMap { listOfNotNull(it.attack.rank, it.defense?.rank) }.toSet()
}

object DurakEngine {

    fun newGame(random: Random = Random.Default): DurakState {
        val deck = DeckBuilder.shuffled36(random)
        val playerHand = MutableList(6) { deck.removeAt(0) }
        val aiHand = MutableList(6) { deck.removeAt(0) }
        val trumpCard = deck.last()
        val trumpSuit = trumpCard.suit

        val pMinTrump = playerHand.filter { it.suit == trumpSuit }.minByOrNull { it.rank.durakOrder }
        val aMinTrump = aiHand.filter { it.suit == trumpSuit }.minByOrNull { it.rank.durakOrder }
        val playerStarts = when {
            pMinTrump != null && aMinTrump != null -> pMinTrump.rank.durakOrder <= aMinTrump.rank.durakOrder
            pMinTrump != null -> true
            aMinTrump != null -> false
            else -> true
        }

        return DurakState(
            deck = deck,
            trumpCard = trumpCard,
            trumpSuit = trumpSuit,
            playerHand = sortHand(playerHand, trumpSuit),
            aiHand = sortHand(aiHand, trumpSuit),
            isPlayerAttacking = playerStarts,
            isPlayerTurn = playerStarts,
            lastMessage = if (playerStarts) "Ваш ход — атакуйте" else "Ходит соперник",
        )
    }

    fun sortHand(hand: List<PlayingCard>, trumpSuit: CardSuit): List<PlayingCard> =
        hand.sortedWith(
            compareBy<PlayingCard> { if (it.suit == trumpSuit) 1 else 0 }
                .thenBy { it.suit.ordinal }
                .thenBy { it.rank.durakOrder },
        )

    fun canBeat(attack: PlayingCard, defense: PlayingCard, trumpSuit: CardSuit): Boolean {
        if (defense.suit == attack.suit) {
            return defense.rank.durakOrder > attack.rank.durakOrder
        }
        return defense.suit == trumpSuit && attack.suit != trumpSuit
    }

    fun canAttackWith(state: DurakState, card: PlayingCard, defenderHandSize: Int): Boolean {
        if (state.outcome != DurakOutcome.ONGOING) return false
        if (state.table.size >= 6) return false
        if (state.uncoveredCount >= defenderHandSize) return false
        if (state.table.isEmpty()) return true
        return card.rank in state.tableRanks
    }

    fun legalPlayerCards(state: DurakState): Set<String> {
        if (state.outcome != DurakOutcome.ONGOING || !state.isPlayerTurn) return emptySet()
        return if (state.isPlayerAttacking) {
            if (state.aiTaking) return emptySet()
            state.playerHand
                .filter { canAttackWith(state, it, state.aiHand.size) }
                .map { it.id }
                .toSet()
        } else {
            val uncovered = state.table.firstOrNull { it.defense == null }?.attack ?: return emptySet()
            state.playerHand
                .filter { canBeat(uncovered, it, state.trumpSuit) }
                .map { it.id }
                .toSet()
        }
    }

    fun playerPlayCard(state: DurakState, card: PlayingCard): DurakState {
        if (state.outcome != DurakOutcome.ONGOING || !state.isPlayerTurn) return state
        return if (state.isPlayerAttacking) {
            if (!canAttackWith(state, card, state.aiHand.size)) return state
            val newHand = state.playerHand.filterNot { it.id == card.id }
            state.copy(
                playerHand = newHand,
                table = state.table + TableBout(attack = card),
                isPlayerTurn = false,
                lastMessage = "Защита соперника…",
                actionSeq = state.actionSeq + 1,
                lastActionWasCapture = false,
            )
        } else {
            val idx = state.table.indexOfFirst { it.defense == null }
            if (idx == -1) return state
            val attack = state.table[idx].attack
            if (!canBeat(attack, card, state.trumpSuit)) return state
            val newHand = state.playerHand.filterNot { it.id == card.id }
            val newTable = state.table.toMutableList()
            newTable[idx] = newTable[idx].copy(defense = card)
            val allCovered = newTable.none { it.defense == null }
            state.copy(
                playerHand = newHand,
                table = newTable,
                isPlayerTurn = !allCovered,
                lastMessage = if (allCovered) "Соперник подкидывает…" else "Отбейте следующую карту",
                actionSeq = state.actionSeq + 1,
                lastActionWasCapture = true,
            )
        }
    }

    fun playerTake(state: DurakState): DurakState {
        if (state.outcome != DurakOutcome.ONGOING || state.isPlayerAttacking || state.table.isEmpty()) return state
        val taken = state.table.flatMap { listOfNotNull(it.attack, it.defense) }
        val newPlayerHand = state.playerHand + taken
        val refilled = refillHands(state.deck, newPlayerHand, state.aiHand, firstRefillPlayer = false, state.trumpSuit)
        val outcome = checkOutcome(refilled.deck, refilled.playerHand, refilled.aiHand)
        return state.copy(
            deck = refilled.deck,
            trumpCard = if (refilled.deck.isEmpty()) null else state.trumpCard,
            playerHand = refilled.playerHand,
            aiHand = refilled.aiHand,
            table = emptyList(),
            isPlayerAttacking = false,
            isPlayerTurn = false,
            playerTaking = false,
            aiTaking = false,
            outcome = outcome,
            lastMessage = outcomeMessage(outcome, "Вы взяли карты — ход соперника"),
            actionSeq = state.actionSeq + 1,
            lastActionWasCapture = false,
        )
    }

    fun playerBito(state: DurakState): DurakState {
        if (state.outcome != DurakOutcome.ONGOING || !state.isPlayerAttacking || state.table.isEmpty() || state.uncoveredCount > 0) {
            return state
        }
        val refilled = refillHands(state.deck, state.playerHand, state.aiHand, firstRefillPlayer = true, state.trumpSuit)
        val outcome = checkOutcome(refilled.deck, refilled.playerHand, refilled.aiHand)
        return state.copy(
            deck = refilled.deck,
            trumpCard = if (refilled.deck.isEmpty()) null else state.trumpCard,
            playerHand = refilled.playerHand,
            aiHand = refilled.aiHand,
            table = emptyList(),
            isPlayerAttacking = false,
            isPlayerTurn = false,
            playerTaking = false,
            aiTaking = false,
            outcome = outcome,
            lastMessage = outcomeMessage(outcome, "Бито! Ход соперника"),
            actionSeq = state.actionSeq + 1,
            lastActionWasCapture = false,
        )
    }

    fun performAiStep(state: DurakState, difficulty: Difficulty): DurakState {
        if (state.outcome != DurakOutcome.ONGOING || state.isPlayerTurn) return state
        return if (state.isPlayerAttacking) {
            // AI is defending against player's attack
            val idx = state.table.indexOfFirst { it.defense == null }
            if (idx == -1) return state.copy(isPlayerTurn = true)
            val attack = state.table[idx].attack
            val candidates = state.aiHand.filter { canBeat(attack, it, state.trumpSuit) }
            val chosen = chooseDefenseCard(candidates, state.trumpSuit, state.deck.size, difficulty)
            if (chosen == null) {
                // AI takes all cards
                val taken = state.table.flatMap { listOfNotNull(it.attack, it.defense) }
                val newAiHand = state.aiHand + taken
                val refilled = refillHands(state.deck, state.playerHand, newAiHand, firstRefillPlayer = true, state.trumpSuit)
                val outcome = checkOutcome(refilled.deck, refilled.playerHand, refilled.aiHand)
                state.copy(
                    deck = refilled.deck,
                    trumpCard = if (refilled.deck.isEmpty()) null else state.trumpCard,
                    playerHand = refilled.playerHand,
                    aiHand = refilled.aiHand,
                    table = emptyList(),
                    isPlayerAttacking = true,
                    isPlayerTurn = true,
                    outcome = outcome,
                    lastMessage = outcomeMessage(outcome, "Соперник взял! Ваш ход"),
                    actionSeq = state.actionSeq + 1,
                    lastActionWasCapture = false,
                )
            } else {
                val newHand = state.aiHand.filterNot { it.id == chosen.id }
                val newTable = state.table.toMutableList()
                newTable[idx] = newTable[idx].copy(defense = chosen)
                val outcome = checkOutcome(state.deck, state.playerHand, newHand)
                state.copy(
                    aiHand = newHand,
                    table = newTable,
                    isPlayerTurn = true,
                    outcome = outcome,
                    lastMessage = outcomeMessage(outcome, "Подкиньте карту или нажмите «Бито»"),
                    actionSeq = state.actionSeq + 1,
                    lastActionWasCapture = true,
                )
            }
        } else {
            // AI is attacking player
            if (state.table.isEmpty()) {
                val card = chooseOpeningAttack(state.aiHand, state.trumpSuit)
                    ?: return state.copy(outcome = checkOutcome(state.deck, state.playerHand, state.aiHand))
                val newHand = state.aiHand.filterNot { it.id == card.id }
                state.copy(
                    aiHand = newHand,
                    table = listOf(TableBout(attack = card)),
                    isPlayerTurn = true,
                    lastMessage = "Отбейте карту или возьмите",
                    actionSeq = state.actionSeq + 1,
                    lastActionWasCapture = false,
                )
            } else {
                // Throw in matching non-trump (or trump in endgame) if possible
                val throwIn = state.aiHand
                    .filter { canAttackWith(state, it, state.playerHand.size) }
                    .filter { it.suit != state.trumpSuit || state.deck.isEmpty() }
                    .minByOrNull { (if (it.suit == state.trumpSuit) 100 else 0) + it.rank.durakOrder }

                if (throwIn != null && (difficulty != Difficulty.EASY || state.table.size < 2)) {
                    val newHand = state.aiHand.filterNot { it.id == throwIn.id }
                    state.copy(
                        aiHand = newHand,
                        table = state.table + TableBout(attack = throwIn),
                        isPlayerTurn = true,
                        lastMessage = "Подкинули! Отбейтесь или возьмите",
                        actionSeq = state.actionSeq + 1,
                        lastActionWasCapture = false,
                    )
                } else {
                    // AI calls БИТО
                    val refilled = refillHands(state.deck, state.playerHand, state.aiHand, firstRefillPlayer = false, state.trumpSuit)
                    val outcome = checkOutcome(refilled.deck, refilled.playerHand, refilled.aiHand)
                    state.copy(
                        deck = refilled.deck,
                        trumpCard = if (refilled.deck.isEmpty()) null else state.trumpCard,
                        playerHand = refilled.playerHand,
                        aiHand = refilled.aiHand,
                        table = emptyList(),
                        isPlayerAttacking = true,
                        isPlayerTurn = true,
                        outcome = outcome,
                        lastMessage = outcomeMessage(outcome, "Бито! Теперь ваш ход"),
                        actionSeq = state.actionSeq + 1,
                        lastActionWasCapture = false,
                    )
                }
            }
        }
    }

    private fun chooseOpeningAttack(hand: List<PlayingCard>, trumpSuit: CardSuit): PlayingCard? {
        val nonTrump = hand.filter { it.suit != trumpSuit }
        return (nonTrump.ifEmpty { hand }).minByOrNull { it.rank.durakOrder }
    }

    private fun chooseDefenseCard(
        candidates: List<PlayingCard>,
        trumpSuit: CardSuit,
        deckLeft: Int,
        difficulty: Difficulty,
    ): PlayingCard? {
        if (candidates.isEmpty()) return null
        val nonTrump = candidates.filter { it.suit != trumpSuit }
        val chosen = (nonTrump.ifEmpty { candidates }).minByOrNull { it.rank.durakOrder } ?: return null
        // Smart AI preserves high trumps while deck still has plenty of cards
        if (difficulty != Difficulty.EASY &&
            chosen.suit == trumpSuit &&
            deckLeft > 6 &&
            chosen.rank.durakOrder >= CardRank.KING.durakOrder
        ) {
            return null
        }
        return chosen
    }

    private data class RefillResult(
        val deck: List<PlayingCard>,
        val playerHand: List<PlayingCard>,
        val aiHand: List<PlayingCard>,
    )

    private fun refillHands(
        deck: List<PlayingCard>,
        playerHand: List<PlayingCard>,
        aiHand: List<PlayingCard>,
        firstRefillPlayer: Boolean,
        trumpSuit: CardSuit,
    ): RefillResult {
        val d = deck.toMutableList()
        val p = playerHand.toMutableList()
        val a = aiHand.toMutableList()
        val order = if (firstRefillPlayer) listOf(p, a) else listOf(a, p)
        for (hand in order) {
            while (hand.size < 6 && d.isNotEmpty()) {
                hand.add(d.removeAt(0))
            }
        }
        return RefillResult(d, sortHand(p, trumpSuit), sortHand(a, trumpSuit))
    }

    private fun checkOutcome(
        deck: List<PlayingCard>,
        playerHand: List<PlayingCard>,
        aiHand: List<PlayingCard>,
    ): DurakOutcome {
        if (deck.isNotEmpty()) return DurakOutcome.ONGOING
        return when {
            playerHand.isEmpty() && aiHand.isEmpty() -> DurakOutcome.DRAW
            playerHand.isEmpty() -> DurakOutcome.PLAYER_WON
            aiHand.isEmpty() -> DurakOutcome.AI_WON
            else -> DurakOutcome.ONGOING
        }
    }

    private fun outcomeMessage(outcome: DurakOutcome, fallback: String): String = when (outcome) {
        DurakOutcome.PLAYER_WON -> "Победа! Вы вышли первым"
        DurakOutcome.AI_WON -> "Вы остались в дураках"
        DurakOutcome.DRAW -> "Ничья — оба вышли!"
        DurakOutcome.ONGOING -> fallback
    }
}
