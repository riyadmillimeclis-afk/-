package com.example

import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.BoardClubViewModel
import com.example.game.BoardGameType
import com.example.game.BoardHaptic
import com.example.game.GameMode
import com.example.online.OnlineGameRepository
import com.example.online.OnlineLobbyScreen
import com.example.online.OnlineLobbyState
import com.example.online.OnlineMatchBanner
import com.example.online.OnlineRoom
import com.example.online.attemptAutoSignIn
import com.example.online.signInWithGoogle
import com.example.online.signOutGoogle
import com.example.ui.BackgammonScreen
import com.example.ui.BoardHubScreen
import com.example.ui.BoardSettingsSheet
import com.example.ui.BoardStatsSheet
import com.example.ui.BurkozelScreen
import com.example.ui.CheckersScreen
import com.example.ui.ChessScreen
import com.example.ui.DurakScreen
import com.example.ui.theme.OrbitaTheme
import com.example.ui.theme.WalnutDark
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            OrbitaTheme {
                RiyadBoardClubApp()
            }
        }
    }
}

private enum class ClubSheet {
    NONE,
    STATS,
    SETTINGS,
}

@Composable
private fun RiyadBoardClubApp(viewModel: BoardClubViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    var activeSheet by remember { mutableStateOf(ClubSheet.NONE) }

    val onlineRepo = remember(context) { OnlineGameRepository(context) }
    var lobbyState by remember { mutableStateOf(OnlineLobbyState()) }

    // Keep Firebase Auth state strictly synchronized
    DisposableEffect(context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            return@DisposableEffect onDispose {}
        }
        val auth = Firebase.auth
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            lobbyState = lobbyState.copy(
                signedInUid = user?.uid,
                signedInName = user?.displayName?.takeIf { it.isNotBlank() } ?: "Игрок",
                openRooms = if (user == null) emptyList() else lobbyState.openRooms,
                waitingRoom = if (user == null) null else lobbyState.waitingRoom,
            )
            if (user == null && uiState.isOnlineActive) {
                viewModel.returnToHub()
            }
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    // Attempt silent Google credential restore only when user enters Online Lobby
    LaunchedEffect(lobbyState.visibleForGame) {
        if (lobbyState.visibleForGame != null && lobbyState.signedInUid == null) {
            attemptAutoSignIn(context)
        }
    }

    // Keyed Firestore listeners — completely torn down on sign-out or account switch
    val signedInUid = lobbyState.signedInUid
    val lobbyGame = lobbyState.visibleForGame
    val waitingRoomId = lobbyState.waitingRoom?.id
    val activeOnlineRoomId = uiState.onlineRoom?.id

    if (signedInUid != null) {
        key(signedInUid) {
            // 1) Observe live open WAITING rooms for the selected game
            LaunchedEffect(lobbyGame) {
                if (lobbyGame != null) {
                    onlineRepo.observeOpenRooms(lobbyGame).collect { rooms ->
                        lobbyState = lobbyState.copy(openRooms = rooms)
                    }
                } else {
                    lobbyState = lobbyState.copy(openRooms = emptyList())
                }
            }

            // 2) Host waits until guest joins -> automatically start the live match
            LaunchedEffect(waitingRoomId) {
                if (waitingRoomId != null) {
                    onlineRepo.observeRoom(waitingRoomId).collect { room ->
                        if (room == null) {
                            lobbyState = lobbyState.copy(waitingRoom = null)
                        } else if (room.status == OnlineRoom.STATUS_PLAYING && room.guestUid.isNotBlank()) {
                            lobbyState = lobbyState.copy(
                                visibleForGame = null,
                                waitingRoom = null,
                                activeRoom = room,
                                errorMessage = null,
                            )
                            viewModel.startOnlineMatch(room, signedInUid)
                        } else {
                            lobbyState = lobbyState.copy(waitingRoom = room)
                        }
                    }
                }
            }

            // 3) Sync active online match room snapshots in real time
            LaunchedEffect(activeOnlineRoomId) {
                if (activeOnlineRoomId != null) {
                    onlineRepo.observeRoom(activeOnlineRoomId).collect { room ->
                        if (room != null) {
                            viewModel.applyRemoteRoom(room, signedInUid)
                        }
                    }
                }
            }

            // 4) Flush outgoing local moves to Firestore
            LaunchedEffect(viewModel, onlineRepo) {
                viewModel.onlineOutbox.collect { payload ->
                    val res = onlineRepo.submitMove(
                        roomId = payload.roomId,
                        nextTurnUid = payload.nextTurnUid,
                        nextMoveSeq = payload.nextMoveSeq,
                        stateData = payload.stateData,
                        summary = payload.summary,
                        winnerUid = payload.winnerUid,
                        finished = payload.finished,
                    )
                    res.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.message ?: "Ошибка отправки хода",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.haptics.collect { kind ->
            val type = when (kind) {
                BoardHaptic.LIGHT -> HapticFeedbackType.TextHandleMove
                BoardHaptic.MEDIUM -> HapticFeedbackType.LongPress
                BoardHaptic.HEAVY -> HapticFeedbackType.LongPress
            }
            haptics.performHapticFeedback(type)
        }
    }

    val exitOnlineOrReturn: () -> Unit = {
        viewModel.returnToHub()
        lobbyState = lobbyState.copy(activeRoom = null, waitingRoom = null, visibleForGame = null, errorMessage = null)
    }

    val resignOnlineMatch: () -> Unit = {
        val room = uiState.onlineRoom
        val myUid = uiState.onlineUid
        if (room != null && myUid != null && room.status == OnlineRoom.STATUS_PLAYING) {
            val opponentUid = if (room.isHost(myUid)) room.guestUid else room.hostUid
            scope.launch {
                onlineRepo.resignRoom(room.id, opponentUid.ifBlank { myUid })
            }
        }
        exitOnlineOrReturn()
    }

    val openLobby = lobbyState.visibleForGame
    if (openLobby != null) {
        OnlineLobbyScreen(
            gameType = openLobby,
            lobbyState = lobbyState,
            onSignInClick = {
                scope.launch {
                    lobbyState = lobbyState.copy(authLoading = true, errorMessage = null)
                    val res = signInWithGoogle(context)
                    lobbyState = res.fold(
                        onSuccess = { name ->
                            lobbyState.copy(
                                authLoading = false,
                                signedInUid = Firebase.auth.currentUser?.uid,
                                signedInName = name,
                                errorMessage = null,
                            )
                        },
                        onFailure = { err ->
                            val msg = if (err is GetCredentialCancellationException) null else (err.message ?: "Не удалось войти")
                            lobbyState.copy(authLoading = false, errorMessage = msg)
                        },
                    )
                }
            },
            onSignOutClick = {
                scope.launch {
                    val waitId = lobbyState.waitingRoom?.id
                    if (waitId != null) onlineRepo.cancelWaitingRoom(waitId)
                    signOutGoogle(context)
                    lobbyState = lobbyState.copy(
                        signedInUid = null,
                        signedInName = "",
                        openRooms = emptyList(),
                        waitingRoom = null,
                        activeRoom = null,
                        errorMessage = null,
                    )
                }
            },
            onSelectBgVariant = { v ->
                lobbyState = lobbyState.copy(selectedBgVariant = v)
            },
            onCreateRoom = {
                val uid = lobbyState.signedInUid ?: return@OnlineLobbyScreen
                val name = lobbyState.signedInName.ifBlank { "Игрок" }
                scope.launch {
                    lobbyState = lobbyState.copy(busy = true, errorMessage = null)
                    val res = onlineRepo.createRoom(
                        gameType = openLobby,
                        variant = lobbyState.selectedBgVariant,
                        hostUid = uid,
                        hostName = name,
                    )
                    lobbyState = res.fold(
                        onSuccess = { room -> lobbyState.copy(busy = false, waitingRoom = room, errorMessage = null) },
                        onFailure = { err -> lobbyState.copy(busy = false, errorMessage = err.message ?: "Не удалось создать комнату") },
                    )
                }
            },
            onJoinByCode = { code ->
                val uid = lobbyState.signedInUid ?: return@OnlineLobbyScreen
                val name = lobbyState.signedInName.ifBlank { "Игрок" }
                scope.launch {
                    lobbyState = lobbyState.copy(busy = true, errorMessage = null)
                    val res = onlineRepo.joinRoomByCode(code, uid, name)
                    res.fold(
                        onSuccess = { room ->
                            lobbyState = lobbyState.copy(
                                busy = false,
                                visibleForGame = null,
                                waitingRoom = null,
                                activeRoom = room,
                                errorMessage = null,
                            )
                            viewModel.startOnlineMatch(room, uid)
                        },
                        onFailure = { err ->
                            lobbyState = lobbyState.copy(busy = false, errorMessage = err.message ?: "Не удалось войти в комнату")
                        },
                    )
                }
            },
            onCancelWaitingRoom = {
                val waitId = lobbyState.waitingRoom?.id
                lobbyState = lobbyState.copy(waitingRoom = null, errorMessage = null)
                if (waitId != null) {
                    scope.launch { onlineRepo.cancelWaitingRoom(waitId) }
                }
            },
            onBack = {
                lobbyState = lobbyState.copy(visibleForGame = null, errorMessage = null)
            },
        )
        return
    }

    val activeOnlineRoom = uiState.onlineRoom
    val activeOnlineUid = uiState.onlineUid
    val showOnlineBanner = uiState.activeGame != null && uiState.mode == GameMode.ONLINE &&
        activeOnlineRoom != null && activeOnlineUid != null

    Column(modifier = Modifier.fillMaxSize().background(WalnutDark)) {
        if (showOnlineBanner && activeOnlineRoom != null && activeOnlineUid != null) {
            Box(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                OnlineMatchBanner(
                    room = activeOnlineRoom,
                    myUid = activeOnlineUid,
                    onResign = resignOnlineMatch,
                )
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            when (uiState.activeGame) {
                null -> BoardHubScreen(
                    uiState = uiState,
                    onSelectGame = { game ->
                        if (uiState.mode == GameMode.ONLINE) {
                            lobbyState = lobbyState.copy(
                                visibleForGame = game,
                                selectedBgVariant = uiState.bgVariant,
                                errorMessage = null,
                            )
                        } else {
                            viewModel.openGame(game)
                        }
                    },
                    onSelectMode = viewModel::setMode,
                    onSelectDifficulty = viewModel::setDifficulty,
                    onOpenStats = { activeSheet = ClubSheet.STATS },
                    onOpenSettings = { activeSheet = ClubSheet.SETTINGS },
                )
                BoardGameType.CHECKERS -> CheckersScreen(
                    uiState = uiState,
                    onCellTap = viewModel::onCheckersCellTap,
                    onUndo = viewModel::undoCheckers,
                    onRestart = viewModel::restartCheckers,
                    onToggleSound = viewModel::toggleSound,
                    onBack = exitOnlineOrReturn,
                )
                BoardGameType.CHESS -> ChessScreen(
                    uiState = uiState,
                    onCellTap = viewModel::onChessCellTap,
                    onSelectPromotion = viewModel::completePromotion,
                    onCancelPromotion = viewModel::cancelPromotion,
                    onUndo = viewModel::undoChess,
                    onRestart = viewModel::restartChess,
                    onToggleSound = viewModel::toggleSound,
                    onBack = exitOnlineOrReturn,
                )
                BoardGameType.BACKGAMMON -> BackgammonScreen(
                    uiState = uiState,
                    onSelectVariant = viewModel::setBackgammonVariant,
                    onPointTap = viewModel::onBackgammonPointTap,
                    onRollDice = viewModel::rollBackgammonDice,
                    onBearOff = viewModel::bearOffSelectedBackgammon,
                    onPassTurn = viewModel::passBackgammonTurn,
                    onUndo = viewModel::undoBackgammon,
                    onRestart = viewModel::restartBackgammon,
                    onToggleSound = viewModel::toggleSound,
                    onBack = exitOnlineOrReturn,
                )
                BoardGameType.DURAK -> DurakScreen(
                    uiState = uiState,
                    onPlayCard = viewModel::onDurakPlayCard,
                    onTake = viewModel::onDurakTake,
                    onBito = viewModel::onDurakBito,
                    onRestart = viewModel::restartDurak,
                    onToggleSound = viewModel::toggleSound,
                    onBack = exitOnlineOrReturn,
                )
                BoardGameType.BURKOZEL -> BurkozelScreen(
                    uiState = uiState,
                    onToggleCard = viewModel::onBurkozelToggleCard,
                    onSubmit = viewModel::onBurkozelSubmit,
                    onNextDeal = viewModel::onBurkozelNextDeal,
                    onRestartMatch = viewModel::restartBurkozel,
                    onToggleSound = viewModel::toggleSound,
                    onBack = exitOnlineOrReturn,
                )
            }
        }
    }

    when (activeSheet) {
        ClubSheet.STATS -> BoardStatsSheet(
            stats = uiState.stats,
            onResetStats = viewModel::resetStats,
            onDismiss = { activeSheet = ClubSheet.NONE },
        )
        ClubSheet.SETTINGS -> BoardSettingsSheet(
            stats = uiState.stats,
            onSelectTheme = viewModel::setTheme,
            onToggleSound = viewModel::toggleSound,
            onToggleHaptics = viewModel::toggleHaptics,
            onToggleHints = viewModel::toggleHints,
            onDismiss = { activeSheet = ClubSheet.NONE },
        )
        ClubSheet.NONE -> Unit
    }
}
