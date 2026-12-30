package com.example.online

import com.example.game.BackgammonState
import com.example.game.BackgammonVariant
import com.example.game.BgMove
import com.example.game.BoardPos
import com.example.game.BurkozelOutcome
import com.example.game.BurkozelState
import com.example.game.CardRank
import com.example.game.CardSuit
import com.example.game.CheckerMove
import com.example.game.CheckerPiece
import com.example.game.CheckersState
import com.example.game.ChessCastling
import com.example.game.ChessGameStatus
import com.example.game.ChessMove
import com.example.game.ChessPiece
import com.example.game.ChessPieceType
import com.example.game.ChessState
import com.example.game.DurakOutcome
import com.example.game.DurakState
import com.example.game.PlayingCard
import com.example.game.Side
import com.example.game.TableBout

/**
 * Compact native Firestore Map/List codec for all 5 games.
 * Uses only Firestore-native primitives (String, Long, Boolean, List, Map) — zero JSON strings.
 */
object GameStateCodec {

    private fun Map<String, Any?>.intVal(key: String, default: Int = 0): Int =
        (this[key] as? Number)?.toInt() ?: default

    private fun Map<String, Any?>.strVal(key: String, default: String = ""): String =
        this[key] as? String ?: default

    private fun Map<String, Any?>.boolVal(key: String, default: Boolean = false): Boolean =
        this[key] as? Boolean ?: default

    private fun Map<String, Any?>.strList(key: String): List<String> =
        (this[key] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

    private fun Map<String, Any?>.intList(key: String): List<Int> =
        (this[key] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList()

    private fun encodePos(pos: BoardPos?): String =
        if (pos == null) "" else "${pos.row},${pos.col}"

    private fun decodePos(raw: String): BoardPos? {
        if (raw.isBlank()) return null
        val parts = raw.split(",")
        if (parts.size != 2) return null
        val r = parts[0].toIntOrNull() ?: return null
        val c = parts[1].toIntOrNull() ?: return null
        return BoardPos(r, c)
    }

    private fun encodeCard(card: PlayingCard?): String =
        if (card == null) "" else "${card.rank.name}_${card.suit.name}"

    private fun decodeCard(raw: String): PlayingCard? {
        if (raw.isBlank()) return null
        val idx = raw.lastIndexOf('_')
        if (idx <= 0 || idx >= raw.lastIndex) return null
        val rank = CardRank.entries.firstOrNull { it.name == raw.substring(0, idx) } ?: return null
        val suit = CardSuit.entries.firstOrNull { it.name == raw.substring(idx + 1) } ?: return null
        return PlayingCard(suit, rank)
    }

    private fun sideFrom(raw: String): Side =
        if (raw == Side.BLACK.name) Side.BLACK else Side.WHITE

    private fun nullableSideFrom(raw: String): Side? = when (raw) {
        Side.WHITE.name -> Side.WHITE
        Side.BLACK.name -> Side.BLACK
        else -> null
    }

    // ------------------- CHECKERS -------------------

    fun encodeCheckers(state: CheckersState): Map<String, Any> {
        val cells = ArrayList<String>(64)
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = state.board[r][c]
                cells.add(
                    when {
                        p == null -> "."
                        p.side == Side.WHITE && p.isKing -> "W"
                        p.side == Side.WHITE -> "w"
                        p.isKing -> "B"
                        else -> "b"
                    },
                )
            }
        }
        val lm = state.lastMove
        return mapOf(
            "cells" to cells,
            "turn" to state.turn.name,
            "chain" to encodePos(state.chainPos),
            "winner" to (state.winner?.name ?: ""),
            "wc" to state.whiteCaptured,
            "bc" to state.blackCaptured,
            "lmFrom" to encodePos(lm?.from),
            "lmTo" to encodePos(lm?.to),
            "lmCap" to encodePos(lm?.captured),
        )
    }

    fun decodeCheckers(data: Map<String, Any?>): CheckersState? {
        val cells = data.strList("cells")
        if (cells.size != 64) return null
        val grid = List(8) { r ->
            List(8) { c ->
                when (cells[r * 8 + c]) {
                    "w" -> CheckerPiece(Side.WHITE, isKing = false)
                    "W" -> CheckerPiece(Side.WHITE, isKing = true)
                    "b" -> CheckerPiece(Side.BLACK, isKing = false)
                    "B" -> CheckerPiece(Side.BLACK, isKing = true)
                    else -> null
                }
            }
        }
        val from = decodePos(data.strVal("lmFrom"))
        val to = decodePos(data.strVal("lmTo"))
        val lastMove = if (from != null && to != null) {
            CheckerMove(from, to, decodePos(data.strVal("lmCap")))
        } else {
            null
        }
        return CheckersState(
            board = grid,
            turn = sideFrom(data.strVal("turn", Side.WHITE.name)),
            chainPos = decodePos(data.strVal("chain")),
            winner = nullableSideFrom(data.strVal("winner")),
            lastMove = lastMove,
            whiteCaptured = data.intVal("wc"),
            blackCaptured = data.intVal("bc"),
        )
    }

    // ------------------- CHESS -------------------

    private fun chessTypeCode(t: ChessPieceType): String = when (t) {
        ChessPieceType.PAWN -> "P"
        ChessPieceType.KNIGHT -> "N"
        ChessPieceType.BISHOP -> "B"
        ChessPieceType.ROOK -> "R"
        ChessPieceType.QUEEN -> "Q"
        ChessPieceType.KING -> "K"
    }

    private fun chessTypeFromCode(code: String): ChessPieceType? = when (code) {
        "P" -> ChessPieceType.PAWN
        "N" -> ChessPieceType.KNIGHT
        "B" -> ChessPieceType.BISHOP
        "R" -> ChessPieceType.ROOK
        "Q" -> ChessPieceType.QUEEN
        "K" -> ChessPieceType.KING
        else -> null
    }

    fun encodeChess(state: ChessState): Map<String, Any> {
        val cells = ArrayList<String>(64)
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = state.board[r][c]
                cells.add(
                    if (p == null) "." else (if (p.side == Side.WHITE) "w" else "b") + chessTypeCode(p.type),
                )
            }
        }
        val c = state.castling
        val castlingStr = buildString {
            if (c.whiteKing) append('K')
            if (c.whiteQueen) append('Q')
            if (c.blackKing) append('k')
            if (c.blackQueen) append('q')
        }
        val lm = state.lastMove
        return mapOf(
            "cells" to cells,
            "turn" to state.turn.name,
            "castle" to castlingStr,
            "ep" to encodePos(state.enPassantTarget),
            "status" to state.status.name,
            "winner" to (state.winner?.name ?: ""),
            "capW" to state.capturedByWhite.map { chessTypeCode(it) },
            "capB" to state.capturedByBlack.map { chessTypeCode(it) },
            "lmFrom" to encodePos(lm?.from),
            "lmTo" to encodePos(lm?.to),
            "lmPromo" to (lm?.promotion?.let { chessTypeCode(it) } ?: ""),
            "lmCap" to (lm?.isCapture ?: false),
            "lmEp" to (lm?.isEnPassant ?: false),
            "lmCK" to (lm?.isCastleKing ?: false),
            "lmCQ" to (lm?.isCastleQueen ?: false),
        )
    }

    fun decodeChess(data: Map<String, Any?>): ChessState? {
        val cells = data.strList("cells")
        if (cells.size != 64) return null
        val grid = List(8) { r ->
            List(8) { c ->
                val tok = cells[r * 8 + c]
                if (tok.length == 2) {
                    val side = if (tok[0] == 'w') Side.WHITE else Side.BLACK
                    chessTypeFromCode(tok.substring(1))?.let { ChessPiece(it, side) }
                } else {
                    null
                }
            }
        }
        val castleStr = data.strVal("castle", "KQkq")
        val from = decodePos(data.strVal("lmFrom"))
        val to = decodePos(data.strVal("lmTo"))
        val lastMove = if (from != null && to != null) {
            ChessMove(
                from = from,
                to = to,
                promotion = chessTypeFromCode(data.strVal("lmPromo")),
                isCastleKing = data.boolVal("lmCK"),
                isCastleQueen = data.boolVal("lmCQ"),
                isEnPassant = data.boolVal("lmEp"),
                isCapture = data.boolVal("lmCap"),
            )
        } else {
            null
        }
        val status = ChessGameStatus.entries.firstOrNull { it.name == data.strVal("status") }
            ?: ChessGameStatus.ONGOING
        return ChessState(
            board = grid,
            turn = sideFrom(data.strVal("turn", Side.WHITE.name)),
            castling = ChessCastling(
                whiteKing = 'K' in castleStr,
                whiteQueen = 'Q' in castleStr,
                blackKing = 'k' in castleStr,
                blackQueen = 'q' in castleStr,
            ),
            enPassantTarget = decodePos(data.strVal("ep")),
            lastMove = lastMove,
            status = status,
            winner = nullableSideFrom(data.strVal("winner")),
            capturedByWhite = data.strList("capW").mapNotNull { chessTypeFromCode(it) },
            capturedByBlack = data.strList("capB").mapNotNull { chessTypeFromCode(it) },
        )
    }

    // ------------------- BACKGAMMON -------------------

    fun encodeBackgammon(state: BackgammonState): Map<String, Any> {
        val lm = state.lastMove
        return mapOf(
            "pts" to state.points,
            "variant" to state.variant.name,
            "wBar" to state.whiteBar,
            "bBar" to state.blackBar,
            "wOff" to state.whiteOff,
            "bOff" to state.blackOff,
            "turn" to state.turn.name,
            "dice" to state.dice,
            "lastDice" to state.lastDice,
            "winner" to (state.winner?.name ?: ""),
            "mustPass" to state.mustPassMessage,
            "headUsed" to state.headMovesUsed,
            "wFirst" to state.whiteFirstTurn,
            "bFirst" to state.blackFirstTurn,
            "lmFrom" to (lm?.from ?: -99),
            "lmTo" to (lm?.to ?: -99),
            "lmDie" to (lm?.die ?: 0),
            "seq" to state.moveSeq,
        )
    }

    fun decodeBackgammon(data: Map<String, Any?>): BackgammonState? {
        val pts = data.intList("pts")
        if (pts.size != 24) return null
        val variant = BackgammonVariant.entries.firstOrNull { it.name == data.strVal("variant") }
            ?: BackgammonVariant.SHORT
        val lmFrom = data.intVal("lmFrom", -99)
        val lmTo = data.intVal("lmTo", -99)
        val lmDie = data.intVal("lmDie", 0)
        val lastMove = if (lmFrom != -99 && lmTo != -99 && lmDie > 0) BgMove(lmFrom, lmTo, lmDie) else null
        return BackgammonState(
            points = pts,
            variant = variant,
            whiteBar = data.intVal("wBar"),
            blackBar = data.intVal("bBar"),
            whiteOff = data.intVal("wOff"),
            blackOff = data.intVal("bOff"),
            turn = sideFrom(data.strVal("turn", Side.WHITE.name)),
            dice = data.intList("dice"),
            lastDice = data.intList("lastDice"),
            winner = nullableSideFrom(data.strVal("winner")),
            selectedPoint = null,
            mustPassMessage = data.boolVal("mustPass"),
            headMovesUsed = data.intVal("headUsed"),
            whiteFirstTurn = data.boolVal("wFirst", true),
            blackFirstTurn = data.boolVal("bFirst", true),
            lastMove = lastMove,
            moveSeq = data.intVal("seq"),
        )
    }

    // ------------------- DURAK -------------------

    fun encodeDurak(state: DurakState): Map<String, Any> {
        val tableEnc = state.table.map { bout ->
            "${encodeCard(bout.attack)}|${encodeCard(bout.defense)}"
        }
        return mapOf(
            "deck" to state.deck.map { encodeCard(it) },
            "trump" to encodeCard(state.trumpCard),
            "trumpSuit" to state.trumpSuit.name,
            "pHand" to state.playerHand.map { encodeCard(it) },
            "aHand" to state.aiHand.map { encodeCard(it) },
            "table" to tableEnc,
            "pAtk" to state.isPlayerAttacking,
            "pTurn" to state.isPlayerTurn,
            "pTake" to state.playerTaking,
            "aTake" to state.aiTaking,
            "outcome" to state.outcome.name,
            "msg" to state.lastMessage.take(80),
            "seq" to state.actionSeq,
            "cap" to state.lastActionWasCapture,
        )
    }

    fun decodeDurak(data: Map<String, Any?>): DurakState? {
        val suit = CardSuit.entries.firstOrNull { it.name == data.strVal("trumpSuit") } ?: return null
        val table = data.strList("table").mapNotNull { entry ->
            val parts = entry.split("|")
            val atk = decodeCard(parts.getOrElse(0) { "" }) ?: return@mapNotNull null
            val def = parts.getOrNull(1)?.let { decodeCard(it) }
            TableBout(atk, def)
        }
        val outcome = DurakOutcome.entries.firstOrNull { it.name == data.strVal("outcome") }
            ?: DurakOutcome.ONGOING
        return DurakState(
            deck = data.strList("deck").mapNotNull { decodeCard(it) },
            trumpCard = decodeCard(data.strVal("trump")),
            trumpSuit = suit,
            playerHand = data.strList("pHand").mapNotNull { decodeCard(it) },
            aiHand = data.strList("aHand").mapNotNull { decodeCard(it) },
            table = table,
            isPlayerAttacking = data.boolVal("pAtk", true),
            isPlayerTurn = data.boolVal("pTurn", true),
            playerTaking = data.boolVal("pTake"),
            aiTaking = data.boolVal("aTake"),
            outcome = outcome,
            lastMessage = data.strVal("msg"),
            actionSeq = data.intVal("seq"),
            lastActionWasCapture = data.boolVal("cap"),
        )
    }

    /** Swaps Player 1 (Host) and Player 2 (Guest) perspectives for Durak. */
    fun flipDurakPerspective(state: DurakState): DurakState = state.copy(
        playerHand = state.aiHand,
        aiHand = state.playerHand,
        isPlayerAttacking = !state.isPlayerAttacking,
        isPlayerTurn = !state.isPlayerTurn,
        playerTaking = state.aiTaking,
        aiTaking = state.playerTaking,
        outcome = when (state.outcome) {
            DurakOutcome.PLAYER_WON -> DurakOutcome.AI_WON
            DurakOutcome.AI_WON -> DurakOutcome.PLAYER_WON
            else -> state.outcome
        },
    )

    // ------------------- BURKOZEL -------------------

    fun encodeBurkozel(state: BurkozelState): Map<String, Any> = mapOf(
        "deck" to state.deck.map { encodeCard(it) },
        "trump" to encodeCard(state.trumpCard),
        "trumpSuit" to state.trumpSuit.name,
        "pHand" to state.playerHand.map { encodeCard(it) },
        "aHand" to state.aiHand.map { encodeCard(it) },
        "tAtk" to state.tableAttack.map { encodeCard(it) },
        "tDef" to state.tableDefense.map { encodeCard(it) },
        "pLead" to state.isPlayerLeading,
        "pTurn" to state.isPlayerTurn,
        "pPts" to state.playerDealPts,
        "aPts" to state.aiDealPts,
        "pPen" to state.playerPenalty,
        "aPen" to state.aiPenalty,
        "banner" to (state.dealBanner ?: ""),
        "outcome" to state.outcome.name,
        "msg" to state.lastMessage.take(80),
        "seq" to state.actionSeq,
        "win" to state.lastActionWasTrickWin,
    )

    fun decodeBurkozel(data: Map<String, Any?>): BurkozelState? {
        val suit = CardSuit.entries.firstOrNull { it.name == data.strVal("trumpSuit") } ?: return null
        val outcome = BurkozelOutcome.entries.firstOrNull { it.name == data.strVal("outcome") }
            ?: BurkozelOutcome.ONGOING
        val banner = data.strVal("banner").takeIf { it.isNotBlank() }
        return BurkozelState(
            deck = data.strList("deck").mapNotNull { decodeCard(it) },
            trumpCard = decodeCard(data.strVal("trump")),
            trumpSuit = suit,
            playerHand = data.strList("pHand").mapNotNull { decodeCard(it) },
            aiHand = data.strList("aHand").mapNotNull { decodeCard(it) },
            selectedIds = emptySet(),
            tableAttack = data.strList("tAtk").mapNotNull { decodeCard(it) },
            tableDefense = data.strList("tDef").mapNotNull { decodeCard(it) },
            isPlayerLeading = data.boolVal("pLead", true),
            isPlayerTurn = data.boolVal("pTurn", true),
            playerDealPts = data.intVal("pPts"),
            aiDealPts = data.intVal("aPts"),
            playerPenalty = data.intVal("pPen"),
            aiPenalty = data.intVal("aPen"),
            dealBanner = banner,
            outcome = outcome,
            lastMessage = data.strVal("msg"),
            actionSeq = data.intVal("seq"),
            lastActionWasTrickWin = data.boolVal("win"),
        )
    }

    /** Swaps Player 1 (Host) and Player 2 (Guest) perspectives for Burkozel. */
    fun flipBurkozelPerspective(state: BurkozelState): BurkozelState = state.copy(
        playerHand = state.aiHand,
        aiHand = state.playerHand,
        selectedIds = emptySet(),
        isPlayerLeading = !state.isPlayerLeading,
        isPlayerTurn = !state.isPlayerTurn,
        playerDealPts = state.aiDealPts,
        aiDealPts = state.playerDealPts,
        playerPenalty = state.aiPenalty,
        aiPenalty = state.playerPenalty,
        outcome = when (state.outcome) {
            BurkozelOutcome.PLAYER_WON_MATCH -> BurkozelOutcome.AI_WON_MATCH
            BurkozelOutcome.AI_WON_MATCH -> BurkozelOutcome.PLAYER_WON_MATCH
            BurkozelOutcome.ONGOING -> BurkozelOutcome.ONGOING
        },
    )
}
