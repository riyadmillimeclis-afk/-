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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Outbox
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BackgammonEngine
import com.example.game.BackgammonVariant
import com.example.game.ClubUiState
import com.example.game.GameMode
import com.example.game.Side
import com.example.ui.theme.BrassGold
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EspressoBg
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.RubyAccent
import com.example.ui.theme.WalnutDark
import com.example.ui.theme.WalnutOutline
import com.example.ui.theme.WalnutSurface
import kotlin.math.abs
import kotlin.math.sin

/**
 * Dual-variant Backgammon board (Short & Long):
 * - Top row (left -> right): points 12..17 | BAR | 18..23
 * - Bottom row (left -> right): points 11..6 | BAR | 5..0
 *
 * Short: White moves 23->0 (home 0..5), Black moves 0->23 (home 18..23).
 * Long: Both race counter-clockwise; White head 23 -> home 0..5, Black head 11 -> home 12..17.
 */
@Composable
fun BackgammonScreen(
    uiState: ClubUiState,
    onSelectVariant: (BackgammonVariant) -> Unit,
    onPointTap: (Int) -> Unit,
    onRollDice: () -> Unit,
    onBearOff: () -> Unit,
    onPassTurn: () -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onToggleSound: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val state = uiState.backgammon
    val theme = uiState.stats.theme
    val canBearOffNow = uiState.bgHints.any { it.to == -1 }
    val showRoll = state.winner == null && state.dice.isEmpty() && !uiState.aiThinking && !uiState.bgRolling &&
        (uiState.mode == GameMode.VS_HUMAN || state.turn == Side.WHITE)

    // Move effect burst animation + blot-hit detection
    val burstProgress = remember { Animatable(1f) }
    val prevBarTotal = remember { androidx.compose.runtime.mutableIntStateOf(state.whiteBar + state.blackBar) }
    val lastWasHit = remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(state.moveSeq) {
        val curBarTotal = state.whiteBar + state.blackBar
        lastWasHit.value = curBarTotal > prevBarTotal.intValue
        prevBarTotal.intValue = curBarTotal
        if (state.moveSeq > 0 && state.lastMove != null) {
            burstProgress.snapTo(0f)
            burstProgress.animateTo(1f, tween(durationMillis = if (lastWasHit.value) 560 else 460, easing = FastOutSlowInEasing))
        }
    }

    // Tactile dice shake animation while rolling
    val rollAnim = remember { Animatable(0f) }
    LaunchedEffect(uiState.bgRolling) {
        if (uiState.bgRolling) {
            rollAnim.snapTo(0f)
            rollAnim.animateTo(1f, tween(durationMillis = 280, easing = LinearEasing))
        } else {
            rollAnim.snapTo(0f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(WalnutDark, EspressoBg))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GameTopBar(
                title = stringResource(R.string.game_backgammon),
                soundEnabled = uiState.stats.soundEnabled,
                onBack = onBack,
                onToggleSound = onToggleSound,
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Variant selector: Короткие / Длинные нарды
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BackgammonVariantChip(
                    label = stringResource(R.string.bg_short),
                    selected = uiState.bgVariant == BackgammonVariant.SHORT,
                    onClick = { onSelectVariant(BackgammonVariant.SHORT) },
                    modifier = Modifier.weight(1f).testTag("bg_variant_short"),
                )
                BackgammonVariantChip(
                    label = stringResource(R.string.bg_long),
                    selected = uiState.bgVariant == BackgammonVariant.LONG,
                    onClick = { onSelectVariant(BackgammonVariant.LONG) },
                    modifier = Modifier.weight(1f).testTag("bg_variant_long"),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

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
                    countText = "${state.blackOff}/15",
                    isActive = state.turn == Side.BLACK && state.winner == null,
                    isWhite = false,
                    modifier = Modifier.weight(1f),
                )
                PlayerStatusPill(
                    label = stringResource(R.string.turn_white),
                    countText = "${state.whiteOff}/15",
                    isActive = state.turn == Side.WHITE && state.winner == null,
                    isWhite = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(modifier = Modifier.height(28.dp), contentAlignment = Alignment.Center) {
                when {
                    state.winner != null -> {
                        val txt = if (state.winner == Side.WHITE) R.string.status_white_won else R.string.status_black_won
                        StatusBadge(stringResource(txt), BrassGold)
                    }
                    state.mustPassMessage -> StatusBadge(stringResource(R.string.status_no_moves), BrassGold)
                    state.variant == BackgammonVariant.SHORT && state.dice.isNotEmpty() && state.barCount(state.turn) > 0 ->
                        StatusBadge(stringResource(R.string.status_bar_prompt), BrassGold)
                    showRoll -> StatusBadge(stringResource(R.string.status_roll_prompt), BrassGold)
                    state.variant == BackgammonVariant.LONG && state.dice.isNotEmpty() && state.headMovesUsed == 0 ->
                        StatusBadge(stringResource(R.string.status_head_limit), EmeraldAccent)
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Carved folding wooden Backgammon board
            val hintTargets = uiState.bgHints.map { it.to }.toSet()
            val movableSources = remember(state.points, state.dice, state.turn, state.whiteBar, state.blackBar, state.headMovesUsed, state.selectedPoint) {
                if (state.dice.isNotEmpty() && state.winner == null && state.selectedPoint == null) {
                    BackgammonEngine.legalMoves(state).map { it.from }.toSet()
                } else {
                    emptySet()
                }
            }
            val hintPulse = rememberInfiniteTransition(label = "bg_hint_pulse").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(820, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "pulse",
            ).value
            val badgePaint = remember {
                android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    textAlign = android.graphics.Paint.Align.CENTER
                    isFakeBoldText = true
                }
            }
            val isLightWood = theme.feltBg.red * 0.299f + theme.feltBg.green * 0.587f + theme.feltBg.blue * 0.114f > 0.55f
            val brandPaint = remember {
                android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = android.graphics.Paint.Align.CENTER
                    isFakeBoldText = true
                    letterSpacing = 0.14f
                }
            }
            brandPaint.color = if (isLightWood) {
                android.graphics.Color.parseColor("#3E230D")
            } else {
                android.graphics.Color.parseColor("#F5D782")
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.10f)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            if (w <= 0f || h <= 0f) return@detectTapGestures
                            val pad = w * 0.046f
                            val innerW = w - pad * 2f
                            val barW = innerW * 0.075f
                            val colW = (innerW - barW) / 12f
                            val isTop = offset.y < h * 0.5f

                            val barLeft = pad + colW * 6f
                            val barRight = barLeft + barW
                            if (offset.x in barLeft..barRight) {
                                onPointTap(-1)
                                return@detectTapGestures
                            }

                            val relX = if (offset.x < barLeft) offset.x - pad else offset.x - barRight
                            val colIdx = (relX / colW).toInt()
                            if (colIdx !in 0..5) return@detectTapGestures
                            val isRightHalf = offset.x > barRight
                            val pointIdx = when {
                                isTop && !isRightHalf -> 12 + colIdx
                                isTop && isRightHalf -> 18 + colIdx
                                !isTop && !isRightHalf -> 11 - colIdx
                                else -> 5 - colIdx
                            }
                            onPointTap(pointIdx)
                        }
                    }
                    .testTag("backgammon_board"),
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f || !w.isFinite() || !h.isFinite()) return@Canvas
                val pad = w * 0.046f
                val innerW = w - pad * 2f
                val innerH = h - pad * 2f
                val barW = innerW * 0.075f
                val colW = (innerW - barW) / 12f
                val pointH = innerH * 0.41f
                val barLeft = pad + colW * 6f
                val halfW = (innerW - barW) * 0.5f

                fun pointCenterX(pt: Int): Float {
                    val visualCol = when {
                        pt in 12..17 -> pt - 12
                        pt in 18..23 -> pt - 12
                        else -> 11 - pt
                    }
                    return pad + visualCol * colW + (if (visualCol >= 6) barW else 0f) + colW * 0.5f
                }

                // Rich carved wooden outer box with warm furniture gradient bevel
                val frameShadowTone = Color(
                    red = (theme.frameOuter.red * 0.55f).coerceAtLeast(0f),
                    green = (theme.frameOuter.green * 0.55f).coerceAtLeast(0f),
                    blue = (theme.frameOuter.blue * 0.55f).coerceAtLeast(0f),
                    alpha = 1f,
                )
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(theme.frameInner, theme.frameOuter, frameShadowTone),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    ),
                    topLeft = Offset.Zero,
                    size = Size(w, h),
                    cornerRadius = CornerRadius(w * 0.042f),
                )
                drawRoundRect(
                    color = theme.accent.copy(alpha = 0.72f),
                    topLeft = Offset(2.5f, 2.5f),
                    size = Size(w - 5f, h - 5f),
                    cornerRadius = CornerRadius(w * 0.040f),
                    style = Stroke(width = 2.2f),
                )

                // Light furniture oak / velvet playing field with warm spotlight vignette on each half
                drawRoundRect(
                    color = theme.feltBg,
                    topLeft = Offset(pad, pad),
                    size = Size(innerW, innerH),
                    cornerRadius = CornerRadius(w * 0.018f),
                )
                val velvetHighlight = Color(
                    red = (theme.feltBg.red * 1.16f).coerceAtMost(1f),
                    green = (theme.feltBg.green * 1.16f).coerceAtMost(1f),
                    blue = (theme.feltBg.blue * 1.16f).coerceAtMost(1f),
                    alpha = 0.85f,
                )
                val velvetDeep = Color(
                    red = (theme.feltBg.red * 0.82f).coerceAtLeast(0f),
                    green = (theme.feltBg.green * 0.82f).coerceAtLeast(0f),
                    blue = (theme.feltBg.blue * 0.82f).coerceAtLeast(0f),
                    alpha = 0.90f,
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(velvetHighlight, theme.feltBg, velvetDeep),
                        center = Offset(pad + halfW * 0.5f, pad + innerH * 0.5f),
                        radius = (innerH * 0.72f).coerceAtLeast(1f),
                    ),
                    topLeft = Offset(pad, pad),
                    size = Size(halfW, innerH),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(velvetHighlight, theme.feltBg, velvetDeep),
                        center = Offset(barLeft + barW + halfW * 0.5f, pad + innerH * 0.5f),
                        radius = (innerH * 0.72f).coerceAtLeast(1f),
                    ),
                    topLeft = Offset(barLeft + barW, pad),
                    size = Size(halfW, innerH),
                )
                // Subtle natural wood-grain streaks across the furniture surface
                val grainColor = if (isLightWood) Color(0xFF9C6F3D).copy(alpha = 0.11f) else Color.White.copy(alpha = 0.04f)
                for (gi in 1..11) {
                    val gy = pad + innerH * (gi / 12f)
                    drawLine(
                        color = grainColor,
                        start = Offset(pad + 4f, gy),
                        end = Offset(pad + innerW - 4f, gy + (if (gi % 2 == 0) 3f else -3f)),
                        strokeWidth = if (gi % 3 == 0) 2.2f else 1.2f,
                    )
                }
                // Crisp double-gold inner border
                drawRoundRect(
                    color = theme.accent.copy(alpha = 0.85f),
                    topLeft = Offset(pad, pad),
                    size = Size(innerW, innerH),
                    cornerRadius = CornerRadius(w * 0.018f),
                    style = Stroke(width = 2.8f),
                )

                // Corner brass decorative rosette pins on outer wooden frame
                val pinR = (pad * 0.14f).coerceAtLeast(2.4f)
                val corners = listOf(
                    Offset(pad * 0.45f, pad * 0.45f),
                    Offset(w - pad * 0.45f, pad * 0.45f),
                    Offset(pad * 0.45f, h - pad * 0.45f),
                    Offset(w - pad * 0.45f, h - pad * 0.45f),
                )
                for (pt in corners) {
                    drawCircle(color = BrassGold, radius = pinR, center = pt)
                    drawCircle(color = Color.White.copy(alpha = 0.65f), radius = pinR * 0.38f, center = Offset(pt.x - pinR * 0.25f, pt.y - pinR * 0.25f))
                }

                // Small refined gold/bronze engraved "Riyad Games" on the bottom wooden frame trim
                brandPaint.textSize = (pad * 0.62f).coerceIn(11f, 22f)
                val brandYOffset = (brandPaint.descent() + brandPaint.ascent()) * 0.5f
                drawContext.canvas.nativeCanvas.drawText(
                    "Riyad Games",
                    w * 0.5f,
                    h - pad * 0.48f - brandYOffset,
                    brandPaint,
                )

                // Center wooden bar divider with inlaid gold line & riveted brass hinges
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(theme.frameOuter, theme.frameInner, theme.frameOuter),
                        startX = barLeft,
                        endX = barLeft + barW,
                    ),
                    topLeft = Offset(barLeft, pad),
                    size = Size(barW, innerH),
                )
                drawLine(
                    color = theme.accent.copy(alpha = 0.55f),
                    start = Offset(barLeft + barW * 0.5f, pad + innerH * 0.15f),
                    end = Offset(barLeft + barW * 0.5f, pad + innerH * 0.85f),
                    strokeWidth = 1.6f,
                )
                for (hy in listOf(pad + innerH * 0.08f, pad + innerH * 0.87f)) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFFFF0A8), BrassGold, Color(0xFF9F6F1A)),
                            startY = hy,
                            endY = hy + innerH * 0.05f,
                        ),
                        topLeft = Offset(barLeft + barW * 0.14f, hy),
                        size = Size(barW * 0.72f, innerH * 0.05f),
                        cornerRadius = CornerRadius(4f),
                    )
                    drawCircle(Color(0xFF5A3706), radius = (barW * 0.07f).coerceAtLeast(1.4f), center = Offset(barLeft + barW * 0.5f, hy + innerH * 0.025f))
                }

                // Draw 24 alternating inlaid marquetry triangles with gradient sheen & brass hairline
                for (pt in 0..23) {
                    val isTop = pt >= 12
                    val visualCol = when {
                        pt in 12..17 -> pt - 12
                        pt in 18..23 -> pt - 12
                        else -> 11 - pt
                    }
                    val x = pad + visualCol * colW + if (visualCol >= 6) barW else 0f
                    val baseY = if (isTop) pad else pad + innerH
                    val tipY = if (isTop) pad + pointH else pad + innerH - pointH
                    val isLightTri = pt % 2 == 0
                    val triPath = Path().apply {
                        moveTo(x + 2.5f, baseY)
                        lineTo(x + colW - 2.5f, baseY)
                        lineTo(x + colW * 0.5f, tipY)
                        close()
                    }
                    val baseCol = if (isLightTri) theme.pointLight else theme.pointDark
                    val tipShade = Color(
                        red = (baseCol.red * 0.72f).coerceAtLeast(0f),
                        green = (baseCol.green * 0.72f).coerceAtLeast(0f),
                        blue = (baseCol.blue * 0.72f).coerceAtLeast(0f),
                        alpha = 1f,
                    )
                    drawPath(
                        path = triPath,
                        brush = Brush.verticalGradient(
                            colors = if (isTop) listOf(baseCol, tipShade) else listOf(tipShade, baseCol),
                            startY = minOf(baseY, tipY),
                            endY = maxOf(baseY, tipY),
                        ),
                    )
                    drawPath(
                        path = triPath,
                        color = theme.accent.copy(alpha = 0.42f),
                        style = Stroke(width = 1.2f),
                    )

                    // Highlight head positions subtly in Long Backgammon
                    if (state.variant == BackgammonVariant.LONG && (pt == 23 || pt == 11)) {
                        drawPath(triPath, color = BrassGold.copy(alpha = 0.24f))
                    }

                    // Bright animated glow lighting up valid destination cell when moving a checker!
                    if (pt in hintTargets) {
                        val glowColor = Color(0xFF2EF2A0)
                        val fillAlpha = 0.34f + hintPulse * 0.28f
                        drawPath(triPath, color = glowColor.copy(alpha = fillAlpha))
                        drawPath(
                            triPath,
                            color = glowColor.copy(alpha = 0.85f + hintPulse * 0.15f),
                            style = Stroke(width = 3.2f + hintPulse * 2.2f),
                        )
                    } else if (state.selectedPoint == pt) {
                        drawPath(triPath, color = Color.White.copy(alpha = 0.32f))
                        drawPath(triPath, color = BrassGold, style = Stroke(width = 3.2f))
                    } else if (pt in movableSources) {
                        // Gentle warm hint showing which checkers can move after rolling dice
                        drawPath(
                            triPath,
                            color = Color(0xFFFFE58F).copy(alpha = 0.28f + hintPulse * 0.24f),
                            style = Stroke(width = 2.0f),
                        )
                    }

                    // Stacked realistic 3D checkers on this point
                    val raw = state.points.getOrElse(pt) { 0 }
                    val count = abs(raw)
                    if (count > 0) {
                        val side = if (raw > 0) Side.WHITE else Side.BLACK
                        val checkerR = (colW * 0.43f).coerceAtLeast(6f)
                        val maxVisible = 5
                        val drawCount = minOf(count, maxVisible)
                        val step = if (count <= 4) checkerR * 1.88f else (pointH - checkerR * 1.6f) / (drawCount - 1).coerceAtLeast(1)
                        var topCenter = Offset(x + colW * 0.5f, pad + checkerR)
                        for (k in 0 until drawCount) {
                            val cy = if (isTop) {
                                pad + checkerR * 1.05f + k * step
                            } else {
                                pad + innerH - checkerR * 1.05f - k * step
                            }
                            topCenter = Offset(x + colW * 0.5f, cy)
                            drawCheckerPiece3D(
                                center = topCenter,
                                radius = checkerR,
                                side = side,
                                isKing = false,
                                selected = state.selectedPoint == pt && k == drawCount - 1,
                                isBackgammon = true,
                            )
                        }
                        // Crisp count badge when more than 5 checkers are stacked (especially useful in Long Backgammon!)
                        if (count > 5) {
                            val badgeR = (checkerR * 0.58f).coerceAtLeast(10f)
                            drawCircle(color = Color(0xCC18100A), radius = badgeR, center = topCenter)
                            drawCircle(color = BrassGold, radius = badgeR, center = topCenter, style = Stroke(width = 1.8f))
                            badgePaint.textSize = badgeR * 1.15f
                            val yOffset = (badgePaint.descent() + badgePaint.ascent()) * 0.5f
                            drawContext.canvas.nativeCanvas.drawText(
                                count.toString(),
                                topCenter.x,
                                topCenter.y - yOffset,
                                badgePaint,
                            )
                        }
                    }

                    // Glowing pulsing landing beacon on top so destination stays unmistakably visible on occupied points
                    if (pt in hintTargets) {
                        val glowColor = Color(0xFF2EF2A0)
                        val checkerR = (colW * 0.43f).coerceAtLeast(6f)
                        val slotIdx = minOf(count, 4)
                        val slotStep = if (count < 4) checkerR * 1.88f else (pointH - checkerR * 1.6f) / 4f
                        val beaconY = if (isTop) {
                            (pad + checkerR * 1.05f + slotIdx * slotStep).coerceAtMost(pad + pointH - checkerR * 0.4f)
                        } else {
                            (pad + innerH - checkerR * 1.05f - slotIdx * slotStep).coerceAtLeast(pad + innerH - pointH + checkerR * 0.4f)
                        }
                        val beaconCenter = Offset(x + colW * 0.5f, beaconY)
                        val beaconR = checkerR * (0.68f + hintPulse * 0.14f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    glowColor.copy(alpha = 0.62f + hintPulse * 0.25f),
                                    glowColor.copy(alpha = 0.0f),
                                ),
                                center = beaconCenter,
                                radius = beaconR * 1.55f,
                            ),
                            radius = beaconR * 1.55f,
                            center = beaconCenter,
                        )
                        drawCircle(
                            color = glowColor.copy(alpha = 0.30f + hintPulse * 0.25f),
                            radius = beaconR,
                            center = beaconCenter,
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.85f + hintPulse * 0.15f),
                            radius = beaconR,
                            center = beaconCenter,
                            style = Stroke(width = 2.6f),
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.90f),
                            radius = beaconR * 0.24f,
                            center = beaconCenter,
                        )
                    }
                }

                // Draw landing trail & burst sparkle effect on the last Backgammon move
                val lastMove = state.lastMove
                val p = burstProgress.value
                if (lastMove != null && p < 1f) {
                    val toPt = lastMove.to
                    val fromPt = lastMove.from
                    if (toPt in 0..23) {
                        val tx = pointCenterX(toPt)
                        val ty = if (toPt >= 12) pad + pointH * 0.50f else pad + innerH - pointH * 0.50f
                        if (fromPt in 0..23) {
                            val fx = pointCenterX(fromPt)
                            val fy = if (fromPt >= 12) pad + pointH * 0.50f else pad + innerH - pointH * 0.50f
                            drawLine(
                                color = BrassGold.copy(alpha = (1f - p) * 0.65f),
                                start = Offset(fx, fy),
                                end = Offset(tx, ty),
                                strokeWidth = 5f * (1f - p * 0.5f),
                                cap = StrokeCap.Round,
                            )
                        }
                        if (lastWasHit.value) {
                            drawCaptureExplosionEffect(
                                center = Offset(tx, ty),
                                baseRadius = colW * 0.72f,
                                progress = p,
                            )
                        } else {
                            drawMoveBurstEffect(
                                center = Offset(tx, ty),
                                baseRadius = colW * 0.65f,
                                progress = p,
                                primaryColor = theme.accent,
                                accentColor = Color.White,
                                isCapture = false,
                            )
                        }
                    }
                }

                // Draw checkers sitting on the center Bar (Short Backgammon)
                val barCenterX = barLeft + barW * 0.5f
                val barR = (barW * 0.40f).coerceAtLeast(5f)
                for (i in 0 until minOf(state.whiteBar, 3)) {
                    drawCheckerPiece3D(
                        center = Offset(barCenterX, pad + innerH * 0.62f + i * barR * 1.2f),
                        radius = barR,
                        side = Side.WHITE,
                        selected = state.selectedPoint == -1 && state.turn == Side.WHITE,
                        isBackgammon = true,
                    )
                }
                for (i in 0 until minOf(state.blackBar, 3)) {
                    drawCheckerPiece3D(
                        center = Offset(barCenterX, pad + innerH * 0.38f - i * barR * 1.2f),
                        radius = barR,
                        side = Side.BLACK,
                        selected = state.selectedPoint == -1 && state.turn == Side.BLACK,
                        isBackgammon = true,
                    )
                }

                // Draw 3D pearl-ivory dice with bounce jitter while rolling
                val diceToShow = if (state.lastDice.isNotEmpty()) state.lastDice else listOf(6, 5)
                val dieSz = (colW * 0.96f).coerceIn(22f, 48f)
                val diceStartX = if (state.turn == Side.WHITE) pad + colW * 7.8f else pad + colW * 2.0f
                val shakeX = if (uiState.bgRolling) sin(rollAnim.value * 24f) * colW * 0.16f else 0f
                val shakeY = if (uiState.bgRolling) -kotlin.math.abs(sin(rollAnim.value * 16f)) * colW * 0.22f else 0f
                val diceY = h * 0.5f - dieSz * 0.5f + shakeY
                val remaining = state.dice.toMutableList()
                diceToShow.forEachIndexed { idx, value ->
                    val isUnused = remaining.remove(value)
                    drawDice3D(
                        value = value,
                        topLeft = Offset(diceStartX + idx * (dieSz * 1.28f) + shakeX * (if (idx == 0) 1f else -1f), diceY),
                        dieSize = dieSz,
                        used = state.dice.isEmpty() || (!isUnused && state.lastDice.size == 2),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Primary action strip (Roll Dice / Bear Off / Pass)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    state.mustPassMessage && (uiState.mode == GameMode.VS_HUMAN || state.turn == Side.WHITE) -> {
                        Button(
                            onClick = onPassTurn,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = EspressoBg),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("pass_turn_button"),
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_skip_turn), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    showRoll -> {
                        Button(
                            onClick = onRollDice,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = EspressoBg),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("roll_dice_button"),
                        ) {
                            Icon(Icons.Rounded.Casino, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_roll_dice), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    canBearOffNow -> {
                        Button(
                            onClick = onBearOff,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = EspressoBg),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("bear_off_button"),
                        ) {
                            Icon(Icons.Rounded.Outbox, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_bear_off), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    else -> {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = WalnutSurface,
                            border = BorderStroke(1.dp, WalnutOutline),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (state.dice.isEmpty()) "…" else "Кости: ${state.dice.joinToString(" · ")}",
                                    style = MaterialTheme.typography.titleMedium.copy(color = BrassGold, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            BoardBottomActions(
                canUndo = uiState.bgCanUndo && !uiState.aiThinking,
                onUndo = onUndo,
                onRestart = onRestart,
            )
        }
    }
}

@Composable
private fun BackgammonVariantChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) EmeraldAccent.copy(alpha = 0.25f) else WalnutSurface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) EmeraldAccent else WalnutOutline.copy(alpha = 0.6f)),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (selected) IvoryText else ParchmentMuted,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                    fontSize = 13.sp,
                ),
                maxLines = 1,
            )
        }
    }
}
