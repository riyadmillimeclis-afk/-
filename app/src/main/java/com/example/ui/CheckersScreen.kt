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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BoardPos
import com.example.game.CheckersEngine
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
fun CheckersScreen(
    uiState: ClubUiState,
    onCellTap: (BoardPos) -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onToggleSound: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val state = uiState.checkers
    val theme = uiState.stats.theme
    val mustCapture = state.winner == null && CheckersEngine.hasMandatoryCapture(state)

    // Smooth sliding arc + landing shockwave/sparkle animation for every player & AI move
    val moveAnim = remember { Animatable(1f) }
    val lastMove = state.lastMove
    LaunchedEffect(lastMove) {
        if (lastMove != null) {
            moveAnim.snapTo(0f)
            moveAnim.animateTo(
                1f,
                tween(durationMillis = if (lastMove.isCapture) 560 else 440, easing = FastOutSlowInEasing),
            )
        }
    }

    // Living ambient breathing pulse for selected piece & kings
    val infiniteTransition = rememberInfiniteTransition(label = "checkers_life")
    val lifePulse = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "checkers_pulse",
    ).value
    val shimmerPhase = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "checkers_shimmer",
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
                title = stringResource(R.string.game_checkers),
                soundEnabled = uiState.stats.soundEnabled,
                onBack = onBack,
                onToggleSound = onToggleSound,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Player status strip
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
                    countText = "${state.countPieces(Side.BLACK)}",
                    isActive = state.turn == Side.BLACK && state.winner == null,
                    isWhite = false,
                    modifier = Modifier.weight(1f),
                )
                PlayerStatusPill(
                    label = stringResource(R.string.turn_white),
                    countText = "${state.countPieces(Side.WHITE)}",
                    isActive = state.turn == Side.WHITE && state.winner == null,
                    isWhite = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.height(28.dp), contentAlignment = Alignment.Center) {
                when {
                    state.winner != null -> {
                        val txt = if (state.winner == Side.WHITE) R.string.status_white_won else R.string.status_black_won
                        StatusBadge(stringResource(txt), BrassGold)
                    }
                    mustCapture -> StatusBadge(stringResource(R.string.status_must_capture), RubyAccent)
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Carved wooden 8×8 board
            val hintTargets = if (uiState.stats.showHints) uiState.checkersHints.associateBy { it.to } else emptyMap()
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
                    .testTag("checkers_board"),
            ) {
                val w = size.width
                if (w <= 0f || !w.isFinite()) return@Canvas
                val pad = w * 0.045f
                val inner = w - pad * 2f
                val cell = inner / 8f
                val p = moveAnim.value
                val isAnimatingMove = lastMove != null && p < 1f
                // Split timeline: 0..0.48 glide flight, 0.35..1.0 landing shockwave & sparkles
                val slideT = (p / 0.48f).coerceIn(0f, 1f)
                val burstT = ((p - 0.32f) / 0.68f).coerceIn(0f, 1f)

                // Outer frame with brass inlay trim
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

                // Squares & stationary pieces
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

                        // Last move highlight
                        if (lastMove != null && (lastMove.from == pos || lastMove.to == pos)) {
                            drawRect(
                                color = BrassGold.copy(alpha = 0.30f),
                                topLeft = Offset(x, y),
                                size = Size(cell, cell),
                            )
                        }

                        // Selected square highlight
                        if (uiState.checkersSelected == pos) {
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

                        // Move / capture hint
                        val moveHint = hintTargets[pos]
                        if (moveHint != null) {
                            val center = Offset(x + cell * 0.5f, y + cell * 0.5f)
                            if (moveHint.isCapture) {
                                drawCircle(
                                    color = RubyAccent.copy(alpha = 0.88f),
                                    radius = cell * 0.36f,
                                    center = center,
                                    style = Stroke(width = cell * 0.09f),
                                )
                            } else {
                                drawCircle(
                                    color = theme.accent.copy(alpha = 0.85f),
                                    radius = cell * 0.17f,
                                    center = center,
                                )
                            }
                        }

                        // Draw stationary checker piece (skip destination piece while it's flying in!)
                        val piece = state.board[r][c]
                        val hideForFlight = isAnimatingMove && lastMove?.to == pos && slideT < 1f
                        if (piece != null && !hideForFlight) {
                            val isSelected = uiState.checkersSelected == pos
                            val centerPt = Offset(x + cell * 0.5f, y + cell * 0.5f)
                            val breatheScale = when {
                                isSelected -> 1.03f + lifePulse * 0.06f
                                piece.isKing -> 1.0f + lifePulse * 0.025f
                                else -> 1f
                            }
                            drawCheckerPiece3D(
                                center = centerPt,
                                radius = cell * 0.41f,
                                side = piece.side,
                                isKing = piece.isKing,
                                selected = isSelected,
                                scale = breatheScale,
                            )
                            // Gentle traveling golden sparkle on Kings so they feel alive
                            if (piece.isKing) {
                                val sparkleT = (shimmerPhase + (r * 0.17f + c * 0.23f)) % 1f
                                val sparkleAlpha = sin(sparkleT * Math.PI).toFloat().coerceIn(0f, 1f) * 0.85f
                                val sx = centerPt.x + (sparkleT - 0.5f) * cell * 0.38f
                                val sy = centerPt.y - cell * 0.14f - sparkleAlpha * cell * 0.06f
                                drawCircle(
                                    color = Color(0xFFFFF6B3).copy(alpha = sparkleAlpha),
                                    radius = (cell * 0.055f * sparkleAlpha).coerceAtLeast(1f),
                                    center = Offset(sx, sy),
                                )
                            }
                        }
                    }
                }

                // Subtle crimson flash border on capture impact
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

                // Magical glowing energy trail + flying lifted piece + capture explosion!
                if (isAnimatingMove && lastMove != null) {
                    val fromCenter = Offset(pad + (lastMove.from.col + 0.5f) * cell, pad + (lastMove.from.row + 0.5f) * cell)
                    val toCenter = Offset(pad + (lastMove.to.col + 0.5f) * cell, pad + (lastMove.to.row + 0.5f) * cell)
                    val movedPiece = state.board[lastMove.to.row][lastMove.to.col]

                    // Enchanted curved neon comet beam with swirling stardust
                    drawMagicalMoveTrail(
                        from = fromCenter,
                        to = toCenter,
                        cellSize = cell,
                        progress = p,
                        isCapture = lastMove.isCapture,
                    )

                    // Dramatic fiery explosion with flying shards on the captured piece's square!
                    val capPos = lastMove.captured
                    if (capPos != null && p < 1f) {
                        val capCenter = Offset(pad + (capPos.col + 0.5f) * cell, pad + (capPos.row + 0.5f) * cell)
                        drawCaptureExplosionEffect(
                            center = capCenter,
                            baseRadius = cell * 0.56f,
                            progress = p,
                            primaryColor = RubyAccent,
                            secondaryColor = Color(0xFFFFD86B),
                        )
                    }

                    // Smoothly gliding checker with lift arc & scale pop
                    if (slideT < 1f && movedPiece != null) {
                        val easeSlide = 1f - (1f - slideT) * (1f - slideT) * (1f - slideT)
                        val lift = sin(slideT * Math.PI).toFloat()
                        val curX = fromCenter.x + (toCenter.x - fromCenter.x) * easeSlide
                        val curY = fromCenter.y + (toCenter.y - fromCenter.y) * easeSlide - lift * cell * 0.28f
                        drawCheckerPiece3D(
                            center = Offset(curX, curY),
                            radius = cell * 0.41f,
                            side = movedPiece.side,
                            isKing = movedPiece.isKing,
                            selected = true,
                            scale = 1f + lift * 0.18f,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            BoardBottomActions(
                canUndo = uiState.checkersCanUndo && !uiState.aiThinking,
                onUndo = onUndo,
                onRestart = onRestart,
            )
        }
    }
}

@Composable
fun GameTopBar(
    title: String,
    soundEnabled: Boolean,
    onBack: () -> Unit,
    onToggleSound: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = WalnutSurface,
            border = BorderStroke(1.dp, WalnutOutline),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("game_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = IvoryText)
            }
        }
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleLarge.copy(
                color = BrassGold,
                letterSpacing = 1.6.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = WalnutSurface,
            border = BorderStroke(1.dp, WalnutOutline),
        ) {
            IconButton(onClick = onToggleSound, modifier = Modifier.testTag("game_sound_button")) {
                Icon(
                    imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = stringResource(R.string.cd_sound),
                    tint = if (soundEnabled) BrassGold else IvoryText.copy(alpha = 0.45f),
                )
            }
        }
    }
}

@Composable
fun PlayerStatusPill(
    label: String,
    countText: String,
    isActive: Boolean,
    isWhite: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) WalnutSurface else WalnutDark,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) BrassGold else WalnutOutline.copy(alpha = 0.6f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(if (isWhite) Color(0xFFF5F7FA) else Color(0xFF0E1014), RoundedCornerShape(50)),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (isActive) IvoryText else IvoryText.copy(alpha = 0.6f),
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
            Text(
                text = countText,
                style = MaterialTheme.typography.titleSmall.copy(color = BrassGold, fontWeight = FontWeight.ExtraBold),
            )
        }
    }
}

@Composable
fun StatusBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.2f),
        border = BorderStroke(1.dp, color),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(color = color, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun BoardBottomActions(
    canUndo: Boolean,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedButton(
            onClick = onUndo,
            enabled = canUndo,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, if (canUndo) BrassGold.copy(alpha = 0.7f) else WalnutOutline.copy(alpha = 0.4f)),
            modifier = Modifier.weight(1f).height(52.dp).testTag("undo_button"),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.cd_undo), modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_undo), fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = onRestart,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WalnutSurface, contentColor = IvoryText),
            border = BorderStroke(1.dp, WalnutOutline),
            modifier = Modifier.weight(1f).height(52.dp).testTag("restart_button"),
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_new_game), tint = BrassGold, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_new_game), fontWeight = FontWeight.Bold)
        }
    }
}
