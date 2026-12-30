package com.example.game

import kotlin.random.Random

enum class BurkozelOutcome {
    ONGOING,
    PLAYER_WON_MATCH,
    AI_WON_MATCH,
}

/**
 * Classic Russian Burkozel (Буркозёл) 1v1 engine (36 cards, 4 cards in hand, 10 > K).
 * - Scoring per deal (total 120 points): A=11, 10=10, K=4, Q=3, J=2, 6..9=0.
 * - Penalty points (Козёл) up to 12: 0 pts => +6 penalty, <31 => +4, 31..59 => +2, >=60 => 0.
 * - Instant win of a deal with БУРА (4 trumps in hand)!
 */
data class BurkozelState(
    val deck: List<PlayingCard> = emptyList(),
    val trumpCard: PlayingCard? = null,
    val trumpSuit: CardSuit = CardSuit.SPADES,
    val playerHand: List<PlayingCard> = emptyList(),
    val aiHand: List<PlayingCard> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val tableAttack: List<PlayingCard> = emptyList(),
    val tableDefense: List<PlayingCard> = emptyList(),
    val isPlayerLeading: Boolean = true,
    val isPlayerTurn: Boolean = true,
    val playerDealPts: Int = 0,
    val aiDealPts: Int = 0,
    val playerPenalty: Int = 0,
    val aiPenalty: Int = 0,
    val dealBanner: String? = null,
    val outcome: BurkozelOutcome = BurkozelOutcome.ONGOING,
    val lastMessage: String = "",
    val actionSeq: Int = 0,
    val lastActionWasTrickWin: Boolean = false,
)

object BurkozelEngine {

    fun newMatch(random: Random = Random.Default): BurkozelState =
        startDeal(playerPenalty = 0, aiPenalty = 0, playerLeads = true, random = random)

    fun startDeal(
        playerPenalty: Int,
        aiPenalty: Int,
        playerLeads: Boolean,
        random: Random = Random.Default,
    ): BurkozelState {
        val deck = DeckBuilder.shuffled36(random)
        val pHand = MutableList(4) { deck.removeAt(0) }
        val aHand = MutableList(4) { deck.removeAt(0) }
        val trumpCard = deck.last()
        val trumpSuit = trumpCard.suit

        return BurkozelState(
            deck = deck,
            trumpCard = trumpCard,
            trumpSuit = trumpSuit,
            playerHand = sortHand(pHand, trumpSuit),
            aiHand = sortHand(aHand, trumpSuit),
            isPlayerLeading = playerLeads,
            isPlayerTurn = playerLeads,
            playerPenalty = playerPenalty,
            aiPenalty = aiPenalty,
            lastMessage = if (playerLeads) "Выберите 1 или более карт одной масти" else "Ходит соперник…",
        )
    }

    fun sortHand(hand: List<PlayingCard>, trumpSuit: CardSuit): List<PlayingCard> =
        hand.sortedWith(
            compareBy<PlayingCard> { if (it.suit == trumpSuit) 1 else 0 }
                .thenBy { it.suit.ordinal }
                .thenBy { it.rank.burkozelOrder },
        )

    fun hasBura(hand: List<PlayingCard>, trumpSuit: CardSuit): Boolean =
        hand.size == 4 && hand.all { it.suit == trumpSuit }

    fun canBeatCard(attack: PlayingCard, defense: PlayingCard, trumpSuit: CardSuit): Boolean {
        if (defense.suit == attack.suit) return defense.rank.burkozelOrder > attack.rank.burkozelOrder
        return defense.suit == trumpSuit && attack.suit != trumpSuit
    }

    /**
     * Checks whether a defending list of cards can beat all attacking cards 1-to-1.
     */
    fun canDefenseBeatAttack(attack: List<PlayingCard>, defense: List<PlayingCard>, trumpSuit: CardSuit): Boolean {
        if (defense.size != attack.size || attack.isEmpty()) return false
        val sortedAtk = attack.sortedBy { it.rank.burkozelOrder }
        val pool = defense.toMutableList()
        for (a in sortedAtk) {
            val match = pool
                .filter { canBeatCard(a, it, trumpSuit) }
                .minByOrNull { (if (it.suit == trumpSuit && a.suit != trumpSuit) 100 else 0) + it.rank.burkozelOrder }
                ?: return false
            pool.remove(match)
        }
        return true
    }

    fun toggleSelectCard(state: BurkozelState, card: PlayingCard): BurkozelState {
        if (state.outcome != BurkozelOutcome.ONGOING || !state.isPlayerTurn || state.dealBanner != null) return state
        val sel = state.selectedIds.toMutableSet()
        if (card.id in sel) {
            sel.remove(card.id)
            return state.copy(selectedIds = sel)
        }
        if (state.isPlayerLeading) {
            // Leading: only cards of the SAME suit can be combined!
            val existingSuit = state.playerHand.firstOrNull { it.id in sel }?.suit
            if (existingSuit != null && existingSuit != card.suit) {
                return state.copy(selectedIds = setOf(card.id))
            }
            sel.add(card.id)
        } else {
            // Defending: select up to tableAttack.size cards of any suit
            if (sel.size >= state.tableAttack.size) {
                return state
            }
            sel.add(card.id)
        }
        return state.copy(selectedIds = sel)
    }

    fun canPlayerSubmit(state: BurkozelState): Boolean {
        if (state.outcome != BurkozelOutcome.ONGOING || !state.isPlayerTurn || state.dealBanner != null) return false
        return if (state.isPlayerLeading) {
            state.selectedIds.isNotEmpty()
        } else {
            state.selectedIds.size == state.tableAttack.size && state.tableAttack.isNotEmpty()
        }
    }

    fun playerSubmit(state: BurkozelState): BurkozelState {
        if (!canPlayerSubmit(state)) return state
        val cards = state.playerHand.filter { it.id in state.selectedIds }
        val newPlayerHand = state.playerHand.filterNot { it.id in state.selectedIds }

        if (state.isPlayerLeading) {
            // Check instant Бурa (4 trumps played or in hand)!
            if (cards.size == 4 && cards.all { it.suit == state.trumpSuit }) {
                return finishDeal(state, playerWonDealBura = true, aiWonDealBura = false)
            }
            return state.copy(
                playerHand = newPlayerHand,
                selectedIds = emptySet(),
                tableAttack = cards,
                tableDefense = emptyList(),
                isPlayerTurn = false,
                lastMessage = "Соперник отвечает…",
                actionSeq = state.actionSeq + 1,
                lastActionWasTrickWin = false,
            )
        } else {
            return resolveTrick(
                state.copy(playerHand = newPlayerHand, selectedIds = emptySet()),
                attack = state.tableAttack,
                defense = cards,
                attackerIsPlayer = false,
            )
        }
    }

    fun performAiStep(state: BurkozelState, difficulty: Difficulty): BurkozelState {
        if (state.outcome != BurkozelOutcome.ONGOING || state.isPlayerTurn || state.dealBanner != null) return state

        if (state.isPlayerLeading) {
            // AI defends against player's attack
            val atk = state.tableAttack
            val defense = chooseAiDefense(state.aiHand, atk, state.trumpSuit, difficulty)
            val newAiHand = state.aiHand.filterNot { c -> defense.any { it.id == c.id } }
            return resolveTrick(
                state.copy(aiHand = newAiHand),
                attack = atk,
                defense = defense,
                attackerIsPlayer = true,
            )
        } else {
            // AI leads a trick
            if (hasBura(state.aiHand, state.trumpSuit)) {
                return finishDeal(state, playerWonDealBura = false, aiWonDealBura = true)
            }
            val lead = chooseAiLead(state.aiHand, state.trumpSuit)
            if (lead.isEmpty()) return finishDeal(state, false, false)
            val newAiHand = state.aiHand.filterNot { c -> lead.any { it.id == c.id } }
            return state.copy(
                aiHand = newAiHand,
                tableAttack = lead,
                tableDefense = emptyList(),
                isPlayerTurn = true,
                selectedIds = emptySet(),
                lastMessage = "Отбейте ${lead.size} карт(ы) или сбросьте",
                actionSeq = state.actionSeq + 1,
                lastActionWasTrickWin = false,
            )
        }
    }

    fun nextDeal(state: BurkozelState, random: Random = Random.Default): BurkozelState {
        if (state.outcome != BurkozelOutcome.ONGOING) return newMatch(random)
        return startDeal(
            playerPenalty = state.playerPenalty,
            aiPenalty = state.aiPenalty,
            playerLeads = state.isPlayerLeading,
            random = random,
        )
    }

    private fun resolveTrick(
        state: BurkozelState,
        attack: List<PlayingCard>,
        defense: List<PlayingCard>,
        attackerIsPlayer: Boolean,
    ): BurkozelState {
        val defenseWins = canDefenseBeatAttack(attack, defense, state.trumpSuit)
        val playerWinsTrick = if (attackerIsPlayer) !defenseWins else defenseWins
        val pts = (attack + defense).sumOf { it.rank.burkozelPoints }

        val newPlayerPts = state.playerDealPts + if (playerWinsTrick) pts else 0
        val newAiPts = state.aiDealPts + if (!playerWinsTrick) pts else 0

        val d = state.deck.toMutableList()
        val p = state.playerHand.toMutableList()
        val a = state.aiHand.toMutableList()
        val order = if (playerWinsTrick) listOf(p, a) else listOf(a, p)
        for (hand in order) {
            while (hand.size < 4 && d.isNotEmpty()) {
                hand.add(d.removeAt(0))
            }
        }

        val updated = state.copy(
            deck = d,
            trumpCard = if (d.isEmpty()) null else state.trumpCard,
            playerHand = sortHand(p, state.trumpSuit),
            aiHand = sortHand(a, state.trumpSuit),
            tableAttack = emptyList(),
            tableDefense = emptyList(),
            playerDealPts = newPlayerPts,
            aiDealPts = newAiPts,
            isPlayerLeading = playerWinsTrick,
            isPlayerTurn = playerWinsTrick,
            lastMessage = if (playerWinsTrick) "Вы забрали взятку (+$pts)" else "Соперник забрал взятку (+$pts)",
            actionSeq = state.actionSeq + 1,
            lastActionWasTrickWin = true,
        )

        return if (p.isEmpty() && a.isEmpty() && d.isEmpty()) {
            finishDeal(updated, playerWonDealBura = false, aiWonDealBura = false)
        } else {
            updated
        }
    }

    private fun finishDeal(
        state: BurkozelState,
        playerWonDealBura: Boolean,
        aiWonDealBura: Boolean,
    ): BurkozelState {
        val pPenAdd: Int
        val aPenAdd: Int
        val banner: String

        when {
            playerWonDealBura -> {
                pPenAdd = 0
                aPenAdd = 6
                banner = "БУРА! +6 штрафа сопернику"
            }
            aiWonDealBura -> {
                pPenAdd = 6
                aPenAdd = 0
                banner = "У соперника БУРА! +6 штрафа"
            }
            state.playerDealPts > state.aiDealPts -> {
                pPenAdd = 0
                aPenAdd = penaltyForScore(state.aiDealPts)
                banner = "Раунд за вами! (${state.playerDealPts}:${state.aiDealPts}) · сопернику +$aPenAdd"
            }
            state.aiDealPts > state.playerDealPts -> {
                pPenAdd = penaltyForScore(state.playerDealPts)
                aPenAdd = 0
                banner = "Раунд сопернику (${state.playerDealPts}:${state.aiDealPts}) · вам +$pPenAdd"
            }
            else -> {
                pPenAdd = 0
                aPenAdd = 0
                banner = "Ничья 60:60 — штраф не начисляется"
            }
        }

        val newPPen = state.playerPenalty + pPenAdd
        val newAPen = state.aiPenalty + aPenAdd
        val outcome = when {
            newAPen >= 12 -> BurkozelOutcome.PLAYER_WON_MATCH
            newPPen >= 12 -> BurkozelOutcome.AI_WON_MATCH
            else -> BurkozelOutcome.ONGOING
        }

        return state.copy(
            selectedIds = emptySet(),
            tableAttack = emptyList(),
            tableDefense = emptyList(),
            playerPenalty = newPPen,
            aiPenalty = newAPen,
            dealBanner = banner,
            outcome = outcome,
            isPlayerLeading = state.playerDealPts >= state.aiDealPts,
            isPlayerTurn = true,
            lastMessage = when (outcome) {
                BurkozelOutcome.PLAYER_WON_MATCH -> "Победа! Соперник — Козёл!"
                BurkozelOutcome.AI_WON_MATCH -> "Вы набрали 12 штрафа"
                BurkozelOutcome.ONGOING -> banner
            },
            actionSeq = state.actionSeq + 1,
            lastActionWasTrickWin = true,
        )
    }

    private fun penaltyForScore(score: Int): Int = when {
        score == 0 -> 6
        score < 31 -> 4
        else -> 2
    }

    private fun chooseAiLead(hand: List<PlayingCard>, trumpSuit: CardSuit): List<PlayingCard> {
        if (hand.isEmpty()) return emptyList()
        val nonTrumpGroups = hand.filter { it.suit != trumpSuit }.groupBy { it.suit }.values
        val bestGroup = nonTrumpGroups.maxByOrNull { g -> g.size * 10 - g.sumOf { it.rank.burkozelPoints } }
        if (bestGroup != null) {
            return bestGroup.sortedBy { it.rank.burkozelOrder }.take(minOf(2, bestGroup.size))
        }
        return listOf(hand.minBy { it.rank.burkozelOrder })
    }

    private fun chooseAiDefense(
        hand: List<PlayingCard>,
        attack: List<PlayingCard>,
        trumpSuit: CardSuit,
        difficulty: Difficulty,
    ): List<PlayingCard> {
        val pool = hand.toMutableList()
        val chosen = mutableListOf<PlayingCard>()
        var allBeat = true
        for (a in attack.sortedBy { it.rank.burkozelOrder }) {
            val beater = pool
                .filter { canBeatCard(a, it, trumpSuit) }
                .minByOrNull { (if (it.suit == trumpSuit && a.suit != trumpSuit) 100 else 0) + it.rank.burkozelOrder }
            if (beater != null && difficulty != Difficulty.EASY) {
                chosen.add(beater)
                pool.remove(beater)
            } else {
                allBeat = false
                break
            }
        }
        if (allBeat && chosen.size == attack.size) {
            return chosen
        }
        // Otherwise dump lowest-point non-trump cards
        return hand
            .sortedWith(compareBy<PlayingCard> { if (it.suit == trumpSuit) 1 else 0 }.thenBy { it.rank.burkozelPoints }.thenBy { it.rank.burkozelOrder })
            .take(attack.size)
    }
}
