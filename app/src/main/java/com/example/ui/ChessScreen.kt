package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.BoardPos
import com.example.game.ChessEngine
import com.example.game.ChessGameStatus
import com.example.game.ChessPieceType
import com.example.game.ClubUiState
import com.example.game.GameMode
import com.example.game.Side
import com.example.ui.theme.BrassGold
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EspressoBg
import com.example.ui.theme.IvoryText
import com.example.ui.theme.RubyAccent
import com.example.ui.theme.WalnutDark
import com.example.ui.theme.WalnutOutline
import com.example.ui.theme.WalnutSurface
import kotlin.math.floor
import kotlin.math.sin

@Composable
fun ChessScreen(
    uiState: ClubUiState,
    onCellTap: (BoardPos) -> Unit,
    onSelectPromotion: (ChessPieceType) -> Unit,
    onCancelPromotion: () -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onToggleSound: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val state = uiState.chess
    val theme = uiState.stats.theme
    val checkedKing = if (state.status == ChessGameStatus.CHECK || state.status == ChessGameStatus.CHECKMATE) {
        ChessEngine.findKing(state.board, state.turn)
    } else {
        null
    }

    // Smooth chess piece glide + sparkle burst animation
    val moveAnim = remember { Animatable(1f) }
    val lastMove = state.lastMove
    LaunchedEffect(lastMove) {
        if (lastMove != null) {
            moveAnim.snapTo(0f)
            moveAnim.animateTo(
                1f,
                tween(durationMillis = if (lastMove.isCapture) 560 else 420, easing = FastOutSlowInEasing),
            )
        }
    }

    // Living ambient breathing pulse & royal crown shimmer
    val infiniteTransition = rememberInfiniteTransition(label = "chess_life")
    val lifePulse = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "chess_pulse",
    ).value
    val shimmerPhase = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "chess_shimmer",
    ).value

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(WalnutDark, EspressoBg))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GameTopBar(
                title = stringResource(R.string.game_chess),
                soundEnabled = uiState.stats.soundEnabled,
                onBack = onBack,
                onToggleSound = onToggleSound,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PlayerStatusPill(
                    label = if (uiState.mode == GameMode.VS_AI && uiState.aiThinking && state.turn == Side.BLACK) {
                        stringResource(R.string.turn_ai_thinking)
                    } else {
                        stringResource(R.string.turn_black)
                    },
                    countText = "+${state.capturedByBlack.sumOf { it.value } / 100}",
                    isActive = state.turn == Side.BLACK && state.status in listOf(ChessGameStatus.ONGOING, ChessGameStatus.CHECK),
                    isWhite = false,
                    modifier = Modifier.weight(1f),
                )
                PlayerStatusPill(
                    label = stringResource(R.string.turn_white),
                    countText = "+${state.capturedByWhite.sumOf { it.value } / 100}",
                    isActive = state.turn == Side.WHITE && state.status in listOf(ChessGameStatus.ONGOING, ChessGameStatus.CHECK),
                    isWhite = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.height(28.dp), contentAlignment = Alignment.Center) {
                when (state.status) {
                    ChessGameStatus.CHECK -> StatusBadge(stringResource(R.string.status_check), RubyAccent)
                    ChessGameStatus.CHECKMATE -> {
                        val txt = if (state.winner == Side.WHITE) R.string.status_white_won else R.string.status_black_won
                        StatusBadge("${stringResource(R.string.status_checkmate)} ${stringResource(txt)}", BrassGold)
                    }
                    ChessGameStatus.STALEMATE -> StatusBadge(stringResource(R.string.status_stalemate), BrassGold)
                    ChessGameStatus.ONGOING -> Unit
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            val hintsMap = if (uiState.stats.showHints) uiState.chessHints.groupBy { it.to } else emptyMap()
            val pShake = moveAnim.value
            val shakeOffsetPx = if (lastMove?.isCapture == true && pShake < 0.55f) {
                val decay = (1f - pShake / 0.55f)
                sin(pShake * 52f) * 10f * decay
            } else {
                0f
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .graphicsLayer { translationX = shakeOffsetPx }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            if (size.width <= 0) return@detectTapGestures
                            val pad = size.width * 0.045f
                            val span = size.width - pad * 2f
                            if (span <= 0f) return@detectTapGestures
                            val cell = span / 8f
                            val col = floor((offset.x - pad) / cell).toInt()
                            val row = floor((offset.y - pad) / cell).toInt()
                            if (row in 0..7 && col in 0..7) {
                                onCellTap(BoardPos(row, col))
                            }
                        }
                    }
                    .testTag("chess_board"),
            ) {
                val w = size.width
                if (w <= 0f || !w.isFinite()) return@Canvas
                val pad = w * 0.045f
                val inner = w - pad * 2f
                val cell = inner / 8f
                val p = moveAnim.value
                val isAnimatingMove = lastMove != null && p < 1f
                val slideT = (p / 0.48f).coerceIn(0f, 1f)
                val burstT = ((p - 0.30f) / 0.70f).coerceIn(0f, 1f)

                drawRoundRect(
                    color = theme.frameOuter,
                    topLeft = Offset.Zero,
                    size = Size(w, w),
                    cornerRadius = CornerRadius(w * 0.04f),
                )
                drawRoundRect(
                    color = theme.accent.copy(alpha = 0.65f),
                    topLeft = Offset(pad * 0.45f, pad * 0.45f),
                    size = Size(w - pad * 0.9f, w - pad * 0.9f),
                    cornerRadius = CornerRadius(w * 0.025f),
                    style = Stroke(width = 2.5f),
                )

                for (r in 0 until 8) {
                    for (c in 0 until 8) {
                        val pos = BoardPos(r, c)
                        val x = pad + c * cell
                        val y = pad + r * cell
                        val isDark = (r + c) % 2 == 1
                        drawRect(
                            color = if (isDark) theme.darkSquare else theme.lightSquare,
                            topLeft = Offset(x, y),
                            size = Size(cell, cell),
                        )

                        // Last move warm golden tint
                        if (lastMove != null && (lastMove.from == pos || lastMove.to == pos)) {
                            drawRect(
                                color = BrassGold.copy(alpha = 0.30f),
                                topLeft = Offset(x, y),
                                size = Size(cell, cell),
                            )
                        }

                        // King in check ruby halo
                        if (checkedKing == pos) {
                            val center = Offset(x + cell * 0.5f, y + cell * 0.5f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(RubyAccent.copy(alpha = 0.85f), Color.Transparent),
                                    center = center,
                                    radius = (cell * 0.62f).coerceAtLeast(1f),
                                ),
                                radius = (cell * 0.62f).coerceAtLeast(1f),
                                center = center,
                            )
                        }

                        // Selected piece highlight
                        if (uiState.chessSelected == pos) {
                            drawRect(
                                color = BrassGold.copy(alpha = 0.42f),
                                topLeft = Offset(x, y),
                                size = Size(cell, cell),
                            )
                            drawRect(
                                color = BrassGold,
                                topLeft = Offset(x + 2f, y + 2f),
                                size = Size(cell - 4f, cell - 4f),
                                style = Stroke(width = 3f),
                            )
                        }

                        // Piece (hide destination while animating glide)
                        val piece = state.board[r][c]
                        val hideForFlight = isAnimatingMove && lastMove?.to == pos && slideT < 1f
                        if (piece != null && !hideForFlight) {
                            val isSelected = uiState.chessSelected == pos
                            val isCheckedKing = checkedKing == pos
                            val isRoyal = piece.type == ChessPieceType.KING || piece.type == ChessPieceType.QUEEN
                            val breatheScale = when {
                                isSelected -> 1.04f + lifePulse * 0.06f
                                isCheckedKing -> 1.02f + lifePulse * 0.06f
                                isRoyal -> 1.0f + lifePulse * 0.02f
                                else -> 1f
                            }
                            val centerPt = Offset(x + cell * 0.5f, y + cell * 0.5f)
                            drawChessPiece3D(
                                type = piece.type,
                                side = piece.side,
                                center = centerPt,
                                cellSize = cell,
                                selected = isSelected,
                                scale = breatheScale,
                            )
                            // Gentle living crown sparkle on Queen & King
                            if (isRoyal) {
                                val sparkleT = (shimmerPhase + (r * 0.19f + c * 0.31f)) % 1f
                                val sparkleAlpha = sin(sparkleT * Math.PI).toFloat().coerceIn(0f, 1f) * 0.85f
                                drawCircle(
                                    color = Color(0xFFFFF6B3).copy(alpha = sparkleAlpha),
                                    radius = (cell * 0.048f * sparkleAlpha).coerceAtLeast(1f),
                                    center = Offset(centerPt.x + (sparkleT - 0.5f) * cell * 0.32f, centerPt.y - cell * 0.28f),
                                )
                            }
                        }

                        // Move hint overlay
                        val destMoves = hintsMap[pos]
                        if (!destMoves.isNullOrEmpty()) {
                            val center = Offset(x + cell * 0.5f, y + cell * 0.5f)
                            if (destMoves.any { it.isCapture }) {
                                drawCircle(
                                    color = RubyAccent.copy(alpha = 0.88f),
                                    radius = cell * 0.40f,
                                    center = center,
                                    style = Stroke(width = cell * 0.08f),
                                )
                            } else {
                                drawCircle(
                                    color = Color(0xFF1F160E).copy(alpha = 0.42f),
                                    radius = cell * 0.16f,
                                    center = center,
                                )
                                drawCircle(
                                    color = theme.accent.copy(alpha = 0.88f),
                                    radius = cell * 0.11f,
                                    center = center,
                                )
                            }
                        }
                    }
                }

                // Subtle ruby flash border on capture impact
                if (isAnimatingMove && lastMove?.isCapture == true && p < 0.45f) {
                    val flashA = (1f - p / 0.45f) * 0.65f
                    drawRoundRect(
                        color = RubyAccent.copy(alpha = flashA),
                        topLeft = Offset.Zero,
                        size = Size(w, w),
                        cornerRadius = CornerRadius(w * 0.04f),
                        style = Stroke(width = (w * 0.022f).coerceAtLeast(4f)),
                    )
                }

                // Move flight animation, trail & dramatic capture explosion
                if (isAnimatingMove && lastMove != null) {
                    val fromCenter = Offset(pad + (lastMove.from.col + 0.5f) * cell, pad + (lastMove.from.row + 0.5f) * cell)
                    val toCenter = Offset(pad + (lastMove.to.col + 0.5f) * cell, pad + (lastMove.to.row + 0.5f) * cell)
                    val movedPiece = state.board[lastMove.to.row][lastMove.to.col]

                    drawLine(
                        color = (if (lastMove.isCapture) RubyAccent else BrassGold).copy(alpha = (1f - p) * 0.65f),
                        start = fromCenter,
                        end = toCenter,
                        strokeWidth = (cell * 0.10f * (1f - p * 0.5f)).coerceAtLeast(2f),
                        cap = StrokeCap.Round,
                    )

                    if (slideT < 1f && movedPiece != null) {
                        val easeSlide = 1f - (1f - slideT) * (1f - slideT) * (1f - slideT)
                        val lift = sin(slideT * Math.PI).toFloat()
                        val curX = fromCenter.x + (toCenter.x - fromCenter.x) * easeSlide
                        val curY = fromCenter.y + (toCenter.y - fromCenter.y) * easeSlide - lift * cell * 0.24f
                        drawChessPiece3D(
                            type = movedPiece.type,
                            side = movedPiece.side,
                            center = Offset(curX, curY),
                            cellSize = cell,
                            selected = true,
                            scale = 1f + lift * 0.16f,
                        )
                    }

                    if (lastMove.isCapture && p < 1f) {
                        drawCaptureExplosionEffect(
                            center = toCenter,
                            baseRadius = cell * 0.58f,
                            progress = p,
                            primaryColor = RubyAccent,
                            secondaryColor = Color(0xFFFFD86B),
                        )
                    } else if (burstT > 0f && burstT < 1f) {
                        drawMoveBurstEffect(
                            center = toCenter,
                            baseRadius = cell * 0.48f,
                            progress = burstT,
                            primaryColor = if (state.status == ChessGameStatus.CHECK) Color(0xFFFFC145) else EmeraldAccent,
                            accentColor = if (state.status == ChessGameStatus.CHECK) RubyAccent else Color.White,
                            isCapture = state.status == ChessGameStatus.CHECK,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            BoardBottomActions(
                canUndo = uiState.chessCanUndo && !uiState.aiThinking,
                onUndo = onUndo,
                onRestart = onRestart,
            )
        }
    }

    // Pawn promotion dialog with colorful carved 3D piece previews
    if (uiState.pendingPromotion != null) {
        AlertDialog(
            onDismissRequest = onCancelPromotion,
            containerColor = WalnutSurface,
            title = { Text(stringResource(R.string.status_pick_promo), color = IvoryText) },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    for (pt in listOf(ChessPieceType.QUEEN, ChessPieceType.ROOK, ChessPieceType.BISHOP, ChessPieceType.KNIGHT)) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WalnutDark,
                            border = BorderStroke(1.dp, WalnutOutline),
                            modifier = Modifier
                                .size(62.dp)
                                .clickable { onSelectPromotion(pt) },
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                                drawChessPiece3D(
                                    type = pt,
                                    side = state.turn,
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    cellSize = size.minDimension * 0.92f,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onCancelPromotion) {
                    Text(stringResource(R.string.action_cancel), color = BrassGold)
                }
            },
        )
    }
}
