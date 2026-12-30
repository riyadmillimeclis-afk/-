package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.online.GameStateCodec
import com.example.online.OnlineRoom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class OnlineMovePayload(
    val roomId: String,
    val nextTurnUid: String,
    val nextMoveSeq: Int,
    val stateData: Map<String, Any>,
    val summary: String,
    val winnerUid: String = "",
    val finished: Boolean = false,
)

data class ClubUiState(
    val activeGame: BoardGameType? = null,
    val mode: GameMode = GameMode.VS_AI,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val stats: ClubStats = ClubStats(),
    val aiThinking: Boolean = false,

    // Online session metadata (null in offline modes)
    val onlineRoom: OnlineRoom? = null,
    val onlineUid: String? = null,

    // Checkers
    val checkers: CheckersState = CheckersEngine.initialState(),
    val checkersSelected: BoardPos? = null,
    val checkersHints: List<CheckerMove> = emptyList(),
    val checkersCanUndo: Boolean = false,

    // Chess
    val chess: ChessState = ChessEngine.initialState(),
    val chessSelected: BoardPos? = null,
    val chessHints: List<ChessMove> = emptyList(),
    val pendingPromotion: Pair<BoardPos, BoardPos>? = null,
    val chessCanUndo: Boolean = false,

    // Backgammon
    val bgVariant: BackgammonVariant = BackgammonVariant.SHORT,
    val backgammon: BackgammonState = BackgammonEngine.initialState(BackgammonVariant.SHORT),
    val bgHints: List<BgMove> = emptyList(),
    val bgRolling: Boolean = false,
    val bgCanUndo: Boolean = false,

    // Card games
    val durak: DurakState = DurakEngine.newGame(),
    val burkozel: BurkozelState = BurkozelEngine.newMatch(),
) {
    val isOnlineActive: Boolean
        get() = mode == GameMode.ONLINE && onlineRoom != null && onlineUid != null
}

class BoardClubViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BoardPreferencesRepository(application)
    val soundEngine = BoardSoundEngine()

    private val _uiState = MutableStateFlow(ClubUiState())
    val uiState: StateFlow<ClubUiState> = _uiState.asStateFlow()

    private val _haptics = MutableSharedFlow<BoardHaptic>(extraBufferCapacity = 12)
    val haptics: SharedFlow<BoardHaptic> = _haptics.asSharedFlow()

    private val _onlineOutbox = MutableSharedFlow<OnlineMovePayload>(extraBufferCapacity = 16)
    val onlineOutbox: SharedFlow<OnlineMovePayload> = _onlineOutbox.asSharedFlow()

    private val checkersHistory = ArrayDeque<CheckersState>()
    private val chessHistory = ArrayDeque<ChessState>()
    private val bgHistory = ArrayDeque<BackgammonState>()
    private var aiJob: Job? = null
    private var lastAppliedOnlineSeq: Int = -1

    init {
        viewModelScope.launch {
            repository.statsFlow.collect { stats ->
                soundEngine.enabled = stats.soundEnabled
                _uiState.update { it.copy(stats = stats) }
            }
        }
    }

    // ------------------- ONLINE SYNC -------------------

    fun startOnlineMatch(room: OnlineRoom, myUid: String) {
        cancelAi()
        checkersHistory.clear()
        chessHistory.clear()
        bgHistory.clear()
        lastAppliedOnlineSeq = -1
        _uiState.update {
            it.copy(
                activeGame = room.parsedGameType,
                mode = GameMode.ONLINE,
                onlineRoom = room,
                onlineUid = myUid,
                aiThinking = false,
                checkersSelected = null,
                checkersHints = emptyList(),
                checkersCanUndo = false,
                chessSelected = null,
                chessHints = emptyList(),
                pendingPromotion = null,
                chessCanUndo = false,
                bgVariant = room.parsedVariant,
                bgHints = emptyList(),
                bgRolling = false,
                bgCanUndo = false,
            )
        }
        applyRemoteRoom(room, myUid, forceInitial = true)
    }

    fun applyRemoteRoom(room: OnlineRoom, myUid: String, forceInitial: Boolean = false) {
        val currentRoom = _uiState.value.onlineRoom
        if (!forceInitial && currentRoom?.id == room.id) {
            _uiState.update { it.copy(onlineRoom = room) }
            if (room.moveSeq <= lastAppliedOnlineSeq) {
                if (room.status == OnlineRoom.STATUS_FINISHED && currentRoom.status != OnlineRoom.STATUS_FINISHED) {
                    soundEngine.playWin()
                    emitHaptic(BoardHaptic.HEAVY)
                }
                return
            }
        }
        val isHost = room.isHost(myUid)
        val isRemoteMove = !forceInitial && room.moveSeq > lastAppliedOnlineSeq
        lastAppliedOnlineSeq = room.moveSeq

        when (room.parsedGameType) {
            BoardGameType.CHECKERS -> {
                val decoded = GameStateCodec.decodeCheckers(room.stateData) ?: return
                _uiState.update {
                    it.copy(
                        onlineRoom = room,
                        checkers = decoded,
                        checkersSelected = decoded.chainPos?.takeIf { _ -> room.turnUid == myUid },
                        checkersHints = if (decoded.chainPos != null && room.turnUid == myUid) {
                            CheckersEngine.legalMoves(decoded).filter { m -> m.from == decoded.chainPos }
                        } else {
                            emptyList()
                        },
                    )
                }
                if (isRemoteMove) {
                    if (decoded.winner != null) soundEngine.playWin()
                    else if (decoded.lastMove?.isCapture == true) soundEngine.playCapture()
                    else soundEngine.playMove()
                }
            }
            BoardGameType.CHESS -> {
                val decoded = GameStateCodec.decodeChess(room.stateData) ?: return
                _uiState.update {
                    it.copy(
                        onlineRoom = room,
                        chess = decoded,
                        chessSelected = null,
                        chessHints = emptyList(),
                        pendingPromotion = null,
                    )
                }
                if (isRemoteMove) {
                    when {
                        decoded.status == ChessGameStatus.CHECKMATE || decoded.status == ChessGameStatus.STALEMATE -> soundEngine.playWin()
                        decoded.status == ChessGameStatus.CHECK -> soundEngine.playAlert()
                        decoded.lastMove?.isCapture == true -> soundEngine.playCapture()
                        else -> soundEngine.playMove()
                    }
                }
            }
            BoardGameType.BACKGAMMON -> {
                val decoded = GameStateCodec.decodeBackgammon(room.stateData) ?: return
                val autoBar = if (room.turnUid == myUid && decoded.dice.isNotEmpty() && decoded.barCount(decoded.turn) > 0) -1 else null
                val autoHints = if (autoBar != null) BackgammonEngine.legalMoves(decoded).filter { it.from == -1 } else emptyList()
                _uiState.update {
                    it.copy(
                        onlineRoom = room,
                        bgVariant = decoded.variant,
                        backgammon = decoded.copy(selectedPoint = autoBar),
                        bgHints = autoHints,
                        bgRolling = false,
                    )
                }
                if (isRemoteMove) {
                    if (decoded.winner != null) soundEngine.playWin()
                    else soundEngine.playMove()
                }
            }
            BoardGameType.DURAK -> {
                val decodedCanonical = GameStateCodec.decodeDurak(room.stateData) ?: return
                val viewState = if (isHost) decodedCanonical else GameStateCodec.flipDurakPerspective(decodedCanonical)
                _uiState.update {
                    it.copy(
                        onlineRoom = room,
                        durak = viewState,
                    )
                }
                if (isRemoteMove) {
                    if (viewState.outcome != DurakOutcome.ONGOING) soundEngine.playWin()
                    else if (viewState.lastActionWasCapture) soundEngine.playCapture()
                    else soundEngine.playMove()
                }
            }
            BoardGameType.BURKOZEL -> {
                val decodedCanonical = GameStateCodec.decodeBurkozel(room.stateData) ?: return
                val viewState = if (isHost) decodedCanonical else GameStateCodec.flipBurkozelPerspective(decodedCanonical)
                _uiState.update {
                    it.copy(
                        onlineRoom = room,
                        burkozel = viewState,
                    )
                }
                if (isRemoteMove) {
                    if (viewState.outcome != BurkozelOutcome.ONGOING) soundEngine.playWin()
                    else if (viewState.lastActionWasTrickWin) soundEngine.playCapture()
                    else soundEngine.playMove()
                }
            }
        }
    }

    fun clearOnlineMatch() {
        lastAppliedOnlineSeq = -1
        _uiState.update {
            it.copy(
                onlineRoom = null,
                onlineUid = null,
            )
        }
    }

    private fun isOnlineMyTurn(s: ClubUiState = _uiState.value): Boolean {
        val room = s.onlineRoom ?: return false
        val uid = s.onlineUid ?: return false
        return room.status == OnlineRoom.STATUS_PLAYING && room.turnUid == uid
    }

    private fun emitOnlineUpdate(
        nextTurnUid: String,
        stateData: Map<String, Any>,
        summary: String,
        winnerUid: String = "",
        finished: Boolean = false,
    ) {
        val room = _uiState.value.onlineRoom ?: return
        val nextSeq = room.moveSeq + 1
        lastAppliedOnlineSeq = nextSeq
        val updatedLocalRoom = room.copy(
            turnUid = nextTurnUid,
            winnerUid = winnerUid,
            status = if (finished) OnlineRoom.STATUS_FINISHED else OnlineRoom.STATUS_PLAYING,
            moveSeq = nextSeq,
            lastMoveSummary = summary,
            stateData = stateData,
        )
        _uiState.update { it.copy(onlineRoom = updatedLocalRoom) }
        _onlineOutbox.tryEmit(
            OnlineMovePayload(
                roomId = room.id,
                nextTurnUid = nextTurnUid,
                nextMoveSeq = nextSeq,
                stateData = stateData,
                summary = summary,
                winnerUid = winnerUid,
                finished = finished,
            ),
        )
    }

    // ------------------- NAVIGATION & SETTINGS -------------------

    fun openGame(game: BoardGameType) {
        cancelAi()
        _uiState.update {
            it.copy(
                activeGame = game,
                aiThinking = false,
                checkersSelected = null,
                checkersHints = emptyList(),
                chessSelected = null,
                chessHints = emptyList(),
                pendingPromotion = null,
                bgHints = emptyList(),
            )
        }
        if (_uiState.value.mode == GameMode.ONLINE) return
        if (game == BoardGameType.CHECKERS && _uiState.value.checkers.winner != null) {
            restartCheckers()
        } else if (game == BoardGameType.CHESS && _uiState.value.chess.status in listOf(ChessGameStatus.CHECKMATE, ChessGameStatus.STALEMATE)) {
            restartChess()
        } else if (game == BoardGameType.BACKGAMMON && _uiState.value.backgammon.winner != null) {
            restartBackgammon()
        } else if (game == BoardGameType.DURAK) {
            if (_uiState.value.durak.outcome != DurakOutcome.ONGOING) {
                restartDurak()
            } else if (!_uiState.value.durak.isPlayerTurn) {
                scheduleDurakAi()
            }
        } else if (game == BoardGameType.BURKOZEL) {
            if (_uiState.value.burkozel.outcome != BurkozelOutcome.ONGOING) {
                restartBurkozel()
            } else if (!_uiState.value.burkozel.isPlayerTurn && _uiState.value.burkozel.dealBanner == null) {
                scheduleBurkozelAi()
            }
        }
    }

    fun returnToHub() {
        cancelAi()
        lastAppliedOnlineSeq = -1
        _uiState.update {
            it.copy(
                activeGame = null,
                aiThinking = false,
                pendingPromotion = null,
                onlineRoom = null,
                onlineUid = null,
            )
        }
    }

    fun setMode(mode: GameMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun setDifficulty(difficulty: Difficulty) {
        _uiState.update { it.copy(difficulty = difficulty) }
    }

    fun toggleSound() {
        val next = !_uiState.value.stats.soundEnabled
        soundEngine.enabled = next
        viewModelScope.launch { repository.setSound(next) }
    }

    fun toggleHaptics() {
        val next = !_uiState.value.stats.hapticsEnabled
        viewModelScope.launch { repository.setHaptics(next) }
    }

    fun toggleHints() {
        val next = !_uiState.value.stats.showHints
        viewModelScope.launch { repository.setHints(next) }
    }

    fun setTheme(theme: BoardTheme) {
        viewModelScope.launch { repository.setTheme(theme) }
    }

    fun resetStats() {
        viewModelScope.launch { repository.resetStats() }
    }

    // ------------------- CHECKERS -------------------

    fun restartCheckers() {
        if (_uiState.value.mode == GameMode.ONLINE) return
        cancelAi()
        checkersHistory.clear()
        _uiState.update {
            it.copy(
                checkers = CheckersEngine.initialState(),
                checkersSelected = null,
                checkersHints = emptyList(),
                checkersCanUndo = false,
                aiThinking = false,
            )
        }
    }

    fun onCheckersCellTap(pos: BoardPos) {
        val s = _uiState.value
        val state = s.checkers
        if (s.aiThinking || state.winner != null) return
        if (s.mode == GameMode.VS_AI && state.turn == Side.BLACK) return
        if (s.mode == GameMode.ONLINE && !isOnlineMyTurn(s)) return

        val legal = CheckersEngine.legalMoves(state)
        val clickedMove = s.checkersHints.firstOrNull { it.to == pos }
        if (clickedMove != null) {
            if (s.mode != GameMode.ONLINE) {
                checkersHistory.addLast(state)
                if (checkersHistory.size > 30) checkersHistory.removeFirst()
            }
            applyCheckersMove(clickedMove)
            return
        }

        val piece = state.at(pos)
        if (piece != null && piece.side == state.turn) {
            val movesForPiece = legal.filter { it.from == pos }
            if (movesForPiece.isNotEmpty()) {
                _uiState.update { it.copy(checkersSelected = pos, checkersHints = movesForPiece) }
                emitHaptic(BoardHaptic.LIGHT)
            } else if (CheckersEngine.hasMandatoryCapture(state)) {
                soundEngine.playAlert()
                emitHaptic(BoardHaptic.MEDIUM)
            }
        } else {
            _uiState.update { it.copy(checkersSelected = null, checkersHints = emptyList()) }
        }
    }

    private fun applyCheckersMove(move: CheckerMove) {
        val s = _uiState.value
        val current = s.checkers
        val next = CheckersEngine.applyMove(current, move)
        if (move.isCapture) {
            soundEngine.playCapture()
            emitHaptic(BoardHaptic.MEDIUM)
        } else {
            soundEngine.playMove()
            emitHaptic(BoardHaptic.LIGHT)
        }

        val autoSelect = next.chainPos
        val nextHints = if (autoSelect != null && (s.mode == GameMode.VS_HUMAN || s.mode == GameMode.ONLINE || next.turn == Side.WHITE)) {
            CheckersEngine.legalMoves(next).filter { it.from == autoSelect }
        } else {
            emptyList()
        }

        _uiState.update {
            it.copy(
                checkers = next,
                checkersSelected = autoSelect,
                checkersHints = nextHints,
                checkersCanUndo = checkersHistory.isNotEmpty(),
            )
        }

        if (s.mode == GameMode.ONLINE) {
            val room = s.onlineRoom ?: return
            val nextTurnUid = if (next.turn == Side.WHITE) room.hostUid else room.guestUid
            val winnerUid = when (next.winner) {
                Side.WHITE -> room.hostUid
                Side.BLACK -> room.guestUid
                null -> ""
            }
            emitOnlineUpdate(
                nextTurnUid = nextTurnUid,
                stateData = GameStateCodec.encodeCheckers(next),
                summary = if (move.isCapture) "Взятие шашки" else "Ход шашкой",
                winnerUid = winnerUid,
                finished = next.winner != null,
            )
            if (next.winner != null) {
                soundEngine.playWin()
                emitHaptic(BoardHaptic.HEAVY)
                val won = (next.winner == Side.WHITE && room.isHost(s.onlineUid ?: "")) ||
                    (next.winner == Side.BLACK && !room.isHost(s.onlineUid ?: ""))
                viewModelScope.launch { repository.recordResult(BoardGameType.CHECKERS, won) }
            }
            return
        }

        if (next.winner != null) {
            soundEngine.playWin()
            emitHaptic(BoardHaptic.HEAVY)
            viewModelScope.launch { repository.recordResult(BoardGameType.CHECKERS, next.winner == Side.WHITE) }
            return
        }

        if (s.mode == GameMode.VS_AI && next.turn == Side.BLACK) {
            scheduleCheckersAi()
        }
    }

    private fun scheduleCheckersAi() {
        cancelAi()
        _uiState.update { it.copy(aiThinking = true) }
        aiJob = viewModelScope.launch {
            while (true) {
                val state = _uiState.value.checkers
                if (state.winner != null || state.turn != Side.BLACK) break
                delay(360L)
                val move = withContext(Dispatchers.Default) {
                    CheckersEngine.chooseAiMove(state, _uiState.value.difficulty)
                } ?: break
                applyCheckersMove(move)
                if (_uiState.value.checkers.chainPos == null) break
            }
            _uiState.update { it.copy(aiThinking = false) }
        }
    }

    fun undoCheckers() {
        if (_uiState.value.mode == GameMode.ONLINE) return
        cancelAi()
        val prev = checkersHistory.removeLastOrNull() ?: return
        _uiState.update {
            it.copy(
                checkers = prev,
                checkersSelected = null,
                checkersHints = emptyList(),
                checkersCanUndo = checkersHistory.isNotEmpty(),
                aiThinking = false,
            )
        }
    }

    // ------------------- CHESS -------------------

    fun restartChess() {
        if (_uiState.value.mode == GameMode.ONLINE) return
        cancelAi()
        chessHistory.clear()
        _uiState.update {
            it.copy(
                chess = ChessEngine.initialState(),
                chessSelected = null,
                chessHints = emptyList(),
                pendingPromotion = null,
                chessCanUndo = false,
                aiThinking = false,
            )
        }
    }

    fun onChessCellTap(pos: BoardPos) {
        val s = _uiState.value
        val state = s.chess
        if (s.aiThinking || s.pendingPromotion != null) return
        if (state.status == ChessGameStatus.CHECKMATE || state.status == ChessGameStatus.STALEMATE) return
        if (s.mode == GameMode.VS_AI && state.turn == Side.BLACK) return
        if (s.mode == GameMode.ONLINE && !isOnlineMyTurn(s)) return

        val matches = s.chessHints.filter { it.to == pos }
        if (matches.isNotEmpty()) {
            if (matches.size > 1 && matches.any { it.promotion != null }) {
                _uiState.update { it.copy(pendingPromotion = matches.first().from to pos) }
                return
            }
            if (s.mode != GameMode.ONLINE) {
                chessHistory.addLast(state)
                if (chessHistory.size > 30) chessHistory.removeFirst()
            }
            applyChessMove(matches.first())
            return
        }

        val piece = state.at(pos)
        if (piece != null && piece.side == state.turn) {
            val moves = ChessEngine.legalMovesFrom(state, pos)
            _uiState.update { it.copy(chessSelected = pos, chessHints = moves) }
            emitHaptic(BoardHaptic.LIGHT)
        } else {
            _uiState.update { it.copy(chessSelected = null, chessHints = emptyList()) }
        }
    }

    fun completePromotion(type: ChessPieceType) {
        val pending = _uiState.value.pendingPromotion ?: return
        val state = _uiState.value.chess
        val move = ChessEngine.legalMovesFrom(state, pending.first)
            .firstOrNull { it.to == pending.second && it.promotion == type }
            ?: return
        if (_uiState.value.mode != GameMode.ONLINE) {
            chessHistory.addLast(state)
        }
        _uiState.update { it.copy(pendingPromotion = null) }
        applyChessMove(move)
    }

    fun cancelPromotion() {
        _uiState.update { it.copy(pendingPromotion = null) }
    }

    private fun applyChessMove(move: ChessMove) {
        val s = _uiState.value
        val next = ChessEngine.applyMove(s.chess, move)
        when {
            next.status == ChessGameStatus.CHECKMATE || next.status == ChessGameStatus.STALEMATE -> {
                soundEngine.playWin()
                emitHaptic(BoardHaptic.HEAVY)
            }
            next.status == ChessGameStatus.CHECK -> {
                soundEngine.playAlert()
                emitHaptic(BoardHaptic.MEDIUM)
            }
            move.isCapture -> {
                soundEngine.playCapture()
                emitHaptic(BoardHaptic.MEDIUM)
            }
            else -> {
                soundEngine.playMove()
                emitHaptic(BoardHaptic.LIGHT)
            }
        }

        _uiState.update {
            it.copy(
                chess = next,
                chessSelected = null,
                chessHints = emptyList(),
                chessCanUndo = chessHistory.isNotEmpty(),
            )
        }

        val isOver = next.status == ChessGameStatus.CHECKMATE || next.status == ChessGameStatus.STALEMATE
        if (s.mode == GameMode.ONLINE) {
            val room = s.onlineRoom ?: return
            val nextTurnUid = if (next.turn == Side.WHITE) room.hostUid else room.guestUid
            val winnerUid = when {
                next.status == ChessGameStatus.STALEMATE -> OnlineRoom.WINNER_DRAW
                next.winner == Side.WHITE -> room.hostUid
                next.winner == Side.BLACK -> room.guestUid
                else -> ""
            }
            emitOnlineUpdate(
                nextTurnUid = nextTurnUid,
                stateData = GameStateCodec.encodeChess(next),
                summary = when {
                    next.status == ChessGameStatus.CHECKMATE -> "Мат!"
                    next.status == ChessGameStatus.STALEMATE -> "Пат — ничья"
                    next.status == ChessGameStatus.CHECK -> "Шах!"
                    move.isCapture -> "Взятие фигуры"
                    else -> "Ход фигурой"
                },
                winnerUid = winnerUid,
                finished = isOver,
            )
            if (isOver) {
                val won = (next.winner == Side.WHITE && room.isHost(s.onlineUid ?: "")) ||
                    (next.winner == Side.BLACK && !room.isHost(s.onlineUid ?: ""))
                viewModelScope.launch { repository.recordResult(BoardGameType.CHESS, won) }
            }
            return
        }

        if (isOver) {
            val won = next.winner == Side.WHITE
            viewModelScope.launch { repository.recordResult(BoardGameType.CHESS, won) }
            return
        }

        if (s.mode == GameMode.VS_AI && next.turn == Side.BLACK) {
            scheduleChessAi()
        }
    }

    private fun scheduleChessAi() {
        cancelAi()
        _uiState.update { it.copy(aiThinking = true) }
        aiJob = viewModelScope.launch {
            delay(320L)
            val state = _uiState.value.chess
            val move = withContext(Dispatchers.Default) {
                ChessEngine.chooseAiMove(state, _uiState.value.difficulty)
            }
            _uiState.update { it.copy(aiThinking = false) }
            if (move != null && _uiState.value.activeGame == BoardGameType.CHESS) {
                applyChessMove(move)
            }
        }
    }

    fun undoChess() {
        if (_uiState.value.mode == GameMode.ONLINE) return
        cancelAi()
        val prev = chessHistory.removeLastOrNull() ?: return
        _uiState.update {
            it.copy(
                chess = prev,
                chessSelected = null,
                chessHints = emptyList(),
                pendingPromotion = null,
                chessCanUndo = chessHistory.isNotEmpty(),
                aiThinking = false,
            )
        }
    }

    // ------------------- BACKGAMMON -------------------

    fun setBackgammonVariant(variant: BackgammonVariant) {
        if (_uiState.value.mode == GameMode.ONLINE) return
        if (_uiState.value.bgVariant == variant) return
        cancelAi()
        bgHistory.clear()
        _uiState.update {
            it.copy(
                bgVariant = variant,
                backgammon = BackgammonEngine.initialState(variant),
                bgHints = emptyList(),
                bgRolling = false,
                bgCanUndo = false,
                aiThinking = false,
            )
        }
        emitHaptic(BoardHaptic.LIGHT)
    }

    fun restartBackgammon() {
        if (_uiState.value.mode == GameMode.ONLINE) return
        cancelAi()
        bgHistory.clear()
        val variant = _uiState.value.bgVariant
        _uiState.update {
            it.copy(
                backgammon = BackgammonEngine.initialState(variant),
                bgHints = emptyList(),
                bgRolling = false,
                bgCanUndo = false,
                aiThinking = false,
            )
        }
    }

    fun rollBackgammonDice() {
        val s = _uiState.value
        val state = s.backgammon
        if (s.bgRolling || s.aiThinking || state.winner != null || state.dice.isNotEmpty()) return
        if (s.mode == GameMode.VS_AI && state.turn == Side.BLACK) return
        if (s.mode == GameMode.ONLINE && !isOnlineMyTurn(s)) return

        bgHistory.clear()
        soundEngine.playDiceRoll()
        emitHaptic(BoardHaptic.MEDIUM)
        viewModelScope.launch {
            _uiState.update { it.copy(bgRolling = true, bgCanUndo = false) }
            delay(280L)
            val rolled = BackgammonEngine.rollDice(_uiState.value.backgammon)
            val legal = BackgammonEngine.legalMoves(rolled)
            val autoBar = if (rolled.barCount(rolled.turn) > 0) -1 else null
            val autoHints = if (autoBar != null) legal.filter { it.from == -1 } else emptyList()
            _uiState.update {
                it.copy(
                    backgammon = rolled.copy(selectedPoint = autoBar),
                    bgHints = autoHints,
                    bgRolling = false,
                )
            }
            if (_uiState.value.mode == GameMode.ONLINE) {
                val room = _uiState.value.onlineRoom ?: return@launch
                val turnUid = if (rolled.turn == Side.WHITE) room.hostUid else room.guestUid
                emitOnlineUpdate(
                    nextTurnUid = turnUid,
                    stateData = GameStateCodec.encodeBackgammon(rolled),
                    summary = "Бросок: ${rolled.lastDice.joinToString("–")}",
                )
            }
        }
    }

    fun passBackgammonTurn() {
        val s = _uiState.value
        if (s.mode == GameMode.ONLINE && !isOnlineMyTurn(s)) return
        val state = s.backgammon
        val next = BackgammonEngine.passTurn(state)
        bgHistory.clear()
        _uiState.update {
            it.copy(backgammon = next, bgHints = emptyList(), bgCanUndo = false)
        }
        if (s.mode == GameMode.ONLINE) {
            val room = s.onlineRoom ?: return
            val nextTurnUid = if (next.turn == Side.WHITE) room.hostUid else room.guestUid
            emitOnlineUpdate(
                nextTurnUid = nextTurnUid,
                stateData = GameStateCodec.encodeBackgammon(next),
                summary = "Пропуск хода",
            )
            return
        }
        if (s.mode == GameMode.VS_AI && next.turn == Side.BLACK) {
            scheduleBackgammonAi()
        }
    }

    fun onBackgammonPointTap(pointIdx: Int) {
        val s = _uiState.value
        val state = s.backgammon
        if (s.bgRolling || s.aiThinking || state.winner != null || state.dice.isEmpty()) return
        if (s.mode == GameMode.VS_AI && state.turn == Side.BLACK) return
        if (s.mode == GameMode.ONLINE && !isOnlineMyTurn(s)) return

        val legal = BackgammonEngine.legalMoves(state)
        val moveMatch = s.bgHints.firstOrNull { it.to == pointIdx }
        if (moveMatch != null) {
            if (s.mode != GameMode.ONLINE) bgHistory.addLast(state)
            applyBgMove(moveMatch)
            return
        }

        if (state.barCount(state.turn) > 0) {
            val barMoves = legal.filter { it.from == -1 }
            _uiState.update { it.copy(backgammon = state.copy(selectedPoint = -1), bgHints = barMoves) }
            return
        }

        if (pointIdx in 0..23 && state.checkerCount(pointIdx, state.turn) > 0) {
            val pointMoves = legal.filter { it.from == pointIdx }
            if (pointMoves.isNotEmpty()) {
                _uiState.update { it.copy(backgammon = state.copy(selectedPoint = pointIdx), bgHints = pointMoves) }
                emitHaptic(BoardHaptic.LIGHT)
            }
        } else {
            _uiState.update { it.copy(backgammon = state.copy(selectedPoint = null), bgHints = emptyList()) }
        }
    }

    fun bearOffSelectedBackgammon() {
        val s = _uiState.value
        if (s.mode == GameMode.ONLINE && !isOnlineMyTurn(s)) return
        val move = s.bgHints.firstOrNull { it.to == -1 } ?: return
        if (s.mode != GameMode.ONLINE) bgHistory.addLast(s.backgammon)
        applyBgMove(move)
    }

    private fun applyBgMove(move: BgMove) {
        val s = _uiState.value
        val prev = s.backgammon
        val isHit = prev.variant == BackgammonVariant.SHORT &&
            move.to in 0..23 && prev.opponentCount(move.to, prev.turn) == 1
        val next = BackgammonEngine.applyMove(prev, move)
        if (isHit) {
            soundEngine.playCapture()
            emitHaptic(BoardHaptic.MEDIUM)
        } else {
            soundEngine.playMove()
            emitHaptic(BoardHaptic.LIGHT)
        }

        val autoBar = if (next.dice.isNotEmpty() && next.barCount(next.turn) > 0 && next.turn == prev.turn) -1 else null
        val autoHints = if (autoBar != null) BackgammonEngine.legalMoves(next).filter { it.from == -1 } else emptyList()

        _uiState.update {
            it.copy(
                backgammon = next.copy(selectedPoint = autoBar),
                bgHints = autoHints,
                bgCanUndo = bgHistory.isNotEmpty() && next.turn == prev.turn && next.winner == null,
            )
        }

        if (s.mode == GameMode.ONLINE) {
            val room = s.onlineRoom ?: return
            val nextTurnUid = if (next.turn == Side.WHITE) room.hostUid else room.guestUid
            val winnerUid = when (next.winner) {
                Side.WHITE -> room.hostUid
                Side.BLACK -> room.guestUid
                null -> ""
            }
            emitOnlineUpdate(
                nextTurnUid = nextTurnUid,
                stateData = GameStateCodec.encodeBackgammon(next),
                summary = if (isHit) "Удар шашки" else "Ход в нардах",
                winnerUid = winnerUid,
                finished = next.winner != null,
            )
            if (next.winner != null) {
                soundEngine.playWin()
                emitHaptic(BoardHaptic.HEAVY)
                val won = (next.winner == Side.WHITE && room.isHost(s.onlineUid ?: "")) ||
                    (next.winner == Side.BLACK && !room.isHost(s.onlineUid ?: ""))
                viewModelScope.launch { repository.recordResult(BoardGameType.BACKGAMMON, won) }
            }
            return
        }

        if (next.winner != null) {
            soundEngine.playWin()
            emitHaptic(BoardHaptic.HEAVY)
            viewModelScope.launch { repository.recordResult(BoardGameType.BACKGAMMON, next.winner == Side.WHITE) }
            return
        }

        if (s.mode == GameMode.VS_AI && next.turn == Side.BLACK) {
            scheduleBackgammonAi()
        }
    }

    private fun scheduleBackgammonAi() {
        cancelAi()
        bgHistory.clear()
        _uiState.update { it.copy(aiThinking = true, bgCanUndo = false) }
        aiJob = viewModelScope.launch {
            delay(450L)
            soundEngine.playDiceRoll()
            _uiState.update { it.copy(bgRolling = true) }
            delay(320L)
            var state = BackgammonEngine.rollDice(_uiState.value.backgammon)
            _uiState.update { it.copy(backgammon = state, bgRolling = false) }
            delay(350L)

            while (state.turn == Side.BLACK && state.winner == null && state.dice.isNotEmpty()) {
                val move = BackgammonEngine.chooseAiMove(state, _uiState.value.difficulty) ?: break
                val isHit = state.variant == BackgammonVariant.SHORT &&
                    move.to in 0..23 && state.opponentCount(move.to, Side.BLACK) == 1
                state = BackgammonEngine.applyMove(state, move)
                if (isHit) soundEngine.playCapture() else soundEngine.playMove()
                _uiState.update { it.copy(backgammon = state) }
                delay(380L)
                if (state.mustPassMessage) break
            }

            if (state.winner != null) {
                soundEngine.playWin()
                emitHaptic(BoardHaptic.HEAVY)
                repository.recordResult(BoardGameType.BACKGAMMON, state.winner == Side.WHITE)
            } else if (state.turn == Side.BLACK) {
                state = BackgammonEngine.passTurn(state)
                _uiState.update { it.copy(backgammon = state) }
            }
            _uiState.update { it.copy(aiThinking = false) }
        }
    }

    fun undoBackgammon() {
        if (_uiState.value.mode == GameMode.ONLINE) return
        val prev = bgHistory.removeLastOrNull() ?: return
        _uiState.update {
            it.copy(
                backgammon = prev.copy(selectedPoint = null),
                bgHints = emptyList(),
                bgCanUndo = bgHistory.isNotEmpty(),
            )
        }
    }

    // ------------------- DURAK -------------------

    fun restartDurak() {
        if (_uiState.value.mode == GameMode.ONLINE) return
        cancelAi()
        val fresh = DurakEngine.newGame()
        soundEngine.playDiceRoll()
        _uiState.update { it.copy(durak = fresh, aiThinking = false) }
        if (!fresh.isPlayerTurn) {
            scheduleDurakAi()
        }
    }

    fun onDurakPlayCard(card: PlayingCard) {
        val s = _uiState.value
        val prev = s.durak
        if (prev.outcome != DurakOutcome.ONGOING || !prev.isPlayerTurn) return
        if (s.mode == GameMode.ONLINE && !isOnlineMyTurn(s)) return
        val next = DurakEngine.playerPlayCard(prev, card)
        if (next.actionSeq == prev.actionSeq) return
        if (next.lastActionWasCapture) soundEngine.playCapture() else soundEngine.playMove()
        emitHaptic(if (next.lastActionWasCapture) BoardHaptic.MEDIUM else BoardHaptic.LIGHT)
        _uiState.update { it.copy(durak = next) }
        if (s.mode == GameMode.ONLINE) {
            pushDurakOnline(next, if (next.lastActionWasCapture) "Карта побита" else "Карта на стол")
            return
        }
        if (!next.isPlayerTurn && next.outcome == DurakOutcome.ONGOING) {
            scheduleDurakAi()
        }
    }

    fun onDurakTake() {
        val s = _uiState.value
        if (s.mode == GameMode.ONLINE && !isOnlineMyTurn(s)) return
        val prev = s.durak
        val next = DurakEngine.playerTake(prev)
        if (next.actionSeq == prev.actionSeq) return
        soundEngine.playAlert()
        emitHaptic(BoardHaptic.MEDIUM)
        _uiState.update { it.copy(durak = next) }
        if (s.mode == GameMode.ONLINE) {
            pushDurakOnline(next, "Забрал карты")
            return
        }
        handleDurakEndOrAi(next)
    }

    fun onDurakBito() {
        val s = _uiState.value
        if (s.mode == GameMode.ONLINE && !isOnlineMyTurn(s)) return
        val prev = s.durak
        val next = DurakEngine.playerBito(prev)
        if (next.actionSeq == prev.actionSeq) return
        soundEngine.playMove()
        emitHaptic(BoardHaptic.LIGHT)
        _uiState.update { it.copy(durak = next) }
        if (s.mode == GameMode.ONLINE) {
            pushDurakOnline(next, "Бито!")
            return
        }
        handleDurakEndOrAi(next)
    }

    private fun pushDurakOnline(localNext: DurakState, summary: String) {
        val s = _uiState.value
        val room = s.onlineRoom ?: return
        val uid = s.onlineUid ?: return
        val canonical = if (room.isHost(uid)) localNext else GameStateCodec.flipDurakPerspective(localNext)
        val nextTurnUid = if (canonical.isPlayerTurn) room.hostUid else room.guestUid
        val winnerUid = when (canonical.outcome) {
            DurakOutcome.PLAYER_WON -> room.hostUid
            DurakOutcome.AI_WON -> room.guestUid
            DurakOutcome.DRAW -> OnlineRoom.WINNER_DRAW
            DurakOutcome.ONGOING -> ""
        }
        val finished = canonical.outcome != DurakOutcome.ONGOING
        emitOnlineUpdate(
            nextTurnUid = nextTurnUid,
            stateData = GameStateCodec.encodeDurak(canonical),
            summary = summary,
            winnerUid = winnerUid,
            finished = finished,
        )
        if (finished) {
            soundEngine.playWin()
            emitHaptic(BoardHaptic.HEAVY)
            viewModelScope.launch { repository.recordResult(BoardGameType.DURAK, localNext.outcome == DurakOutcome.PLAYER_WON) }
        }
    }

    private fun handleDurakEndOrAi(state: DurakState) {
        if (state.outcome != DurakOutcome.ONGOING) {
            soundEngine.playWin()
            emitHaptic(BoardHaptic.HEAVY)
            viewModelScope.launch { repository.recordResult(BoardGameType.DURAK, state.outcome == DurakOutcome.PLAYER_WON) }
        } else if (!state.isPlayerTurn) {
            scheduleDurakAi()
        }
    }

    private fun scheduleDurakAi() {
        cancelAi()
        _uiState.update { it.copy(aiThinking = true) }
        aiJob = viewModelScope.launch {
            delay(520L)
            val current = _uiState.value.durak
            if (current.outcome != DurakOutcome.ONGOING || current.isPlayerTurn) {
                _uiState.update { it.copy(aiThinking = false) }
                return@launch
            }
            val next = withContext(Dispatchers.Default) {
                DurakEngine.performAiStep(current, _uiState.value.difficulty)
            }
            if (next.lastActionWasCapture) soundEngine.playCapture() else soundEngine.playMove()
            _uiState.update { it.copy(durak = next, aiThinking = false) }
            handleDurakEndOrAi(next)
        }
    }

    // ------------------- BURKOZEL -------------------

    fun restartBurkozel() {
        if (_uiState.value.mode == GameMode.ONLINE) return
        cancelAi()
        val fresh = BurkozelEngine.newMatch()
        soundEngine.playDiceRoll()
        _uiState.update { it.copy(burkozel = fresh, aiThinking = false) }
        if (!fresh.isPlayerTurn) scheduleBurkozelAi()
    }

    fun onBurkozelToggleCard(card: PlayingCard) {
        val s = _uiState.value
        if (s.mode == GameMode.ONLINE && !isOnlineMyTurn(s)) return
        val next = BurkozelEngine.toggleSelectCard(s.burkozel, card)
        _uiState.update { it.copy(burkozel = next) }
        emitHaptic(BoardHaptic.LIGHT)
    }

    fun onBurkozelSubmit() {
        val s = _uiState.value
        if (s.mode == GameMode.ONLINE && !isOnlineMyTurn(s)) return
        val prev = s.burkozel
        val next = BurkozelEngine.playerSubmit(prev)
        if (next.actionSeq == prev.actionSeq) return
        if (next.lastActionWasTrickWin) soundEngine.playCapture() else soundEngine.playMove()
        emitHaptic(if (next.lastActionWasTrickWin) BoardHaptic.MEDIUM else BoardHaptic.LIGHT)
        _uiState.update { it.copy(burkozel = next) }
        if (s.mode == GameMode.ONLINE) {
            pushBurkozelOnline(next, if (next.lastActionWasTrickWin) "Взятка забрана" else "Карты сыграны")
            return
        }
        handleBurkozelEndOrAi(next)
    }

    fun onBurkozelNextDeal() {
        val s = _uiState.value
        if (s.mode == GameMode.ONLINE) {
            if (!isOnlineMyTurn(s)) return
            val next = BurkozelEngine.nextDeal(s.burkozel)
            soundEngine.playDiceRoll()
            _uiState.update { it.copy(burkozel = next, aiThinking = false) }
            pushBurkozelOnline(next, "Новая сдача")
            return
        }
        cancelAi()
        val next = BurkozelEngine.nextDeal(s.burkozel)
        soundEngine.playDiceRoll()
        _uiState.update { it.copy(burkozel = next, aiThinking = false) }
        if (!next.isPlayerTurn) scheduleBurkozelAi()
    }

    private fun pushBurkozelOnline(localNext: BurkozelState, summary: String) {
        val s = _uiState.value
        val room = s.onlineRoom ?: return
        val uid = s.onlineUid ?: return
        val canonical = if (room.isHost(uid)) localNext else GameStateCodec.flipBurkozelPerspective(localNext)
        // If deal banner is showing, let whoever finished continue by pressing "Следующая сдача"
        val nextTurnUid = if (canonical.dealBanner != null && canonical.outcome == BurkozelOutcome.ONGOING) {
            uid
        } else if (canonical.isPlayerTurn) {
            room.hostUid
        } else {
            room.guestUid
        }
        val winnerUid = when (canonical.outcome) {
            BurkozelOutcome.PLAYER_WON_MATCH -> room.hostUid
            BurkozelOutcome.AI_WON_MATCH -> room.guestUid
            BurkozelOutcome.ONGOING -> ""
        }
        val finished = canonical.outcome != BurkozelOutcome.ONGOING
        emitOnlineUpdate(
            nextTurnUid = nextTurnUid,
            stateData = GameStateCodec.encodeBurkozel(canonical),
            summary = summary,
            winnerUid = winnerUid,
            finished = finished,
        )
        if (finished) {
            soundEngine.playWin()
            emitHaptic(BoardHaptic.HEAVY)
            viewModelScope.launch { repository.recordResult(BoardGameType.BURKOZEL, localNext.outcome == BurkozelOutcome.PLAYER_WON_MATCH) }
        }
    }

    private fun handleBurkozelEndOrAi(state: BurkozelState) {
        if (state.outcome != BurkozelOutcome.ONGOING) {
            soundEngine.playWin()
            emitHaptic(BoardHaptic.HEAVY)
            viewModelScope.launch { repository.recordResult(BoardGameType.BURKOZEL, state.outcome == BurkozelOutcome.PLAYER_WON_MATCH) }
        } else if (state.dealBanner == null && !state.isPlayerTurn) {
            scheduleBurkozelAi()
        }
    }

    private fun scheduleBurkozelAi() {
        cancelAi()
        _uiState.update { it.copy(aiThinking = true) }
        aiJob = viewModelScope.launch {
            delay(540L)
            val current = _uiState.value.burkozel
            if (current.outcome != BurkozelOutcome.ONGOING || current.isPlayerTurn || current.dealBanner != null) {
                _uiState.update { it.copy(aiThinking = false) }
                return@launch
            }
            val next = withContext(Dispatchers.Default) {
                BurkozelEngine.performAiStep(current, _uiState.value.difficulty)
            }
            if (next.lastActionWasTrickWin) soundEngine.playCapture() else soundEngine.playMove()
            _uiState.update { it.copy(burkozel = next, aiThinking = false) }
            handleBurkozelEndOrAi(next)
        }
    }

    private fun cancelAi() {
        aiJob?.cancel()
        aiJob = null
    }

    private fun emitHaptic(kind: BoardHaptic) {
        if (_uiState.value.stats.hapticsEnabled) {
            _haptics.tryEmit(kind)
        }
    }
}
