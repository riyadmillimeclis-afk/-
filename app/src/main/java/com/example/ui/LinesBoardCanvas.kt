package com.example.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.game.BOARD_SIZE
import com.example.game.BallColor
import com.example.game.GridPos
import com.example.game.LinesUiState
import com.example.ui.theme.EmberCoral
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private val BoardFrameBg = Color(0xFF141E2D)
private val BoardBorderOuter = Color(0xFF2B3A52)
private val CellWellBg = Color(0xFF1B273A)
private val CellWellAlt = Color(0xFF182334)
private val CellBevelTop = Color(0xFF283850)
private val CellShadowBottom = Color(0xFF0C121C)

@Composable
fun LinesBoardCanvas(
    uiState: LinesUiState,
    onCellTapped: (GridPos) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val exoTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.exo_2) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    }
    val popupPaint = remember(exoTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = runCatching { Typeface.create(exoTypeface, Typeface.BOLD) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        }
    }

    val infinite = rememberInfiniteTransition(label = "ball_bounce")
    val bouncePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width <= 0) return@detectTapGestures
                    val pad = size.width * 0.025f
                    val gridSpan = size.width - pad * 2f
                    if (gridSpan <= 0f) return@detectTapGestures
                    val cell = gridSpan / BOARD_SIZE
                    val col = floor((offset.x - pad) / cell).toInt()
                    val row = floor((offset.y - pad) / cell).toInt()
                    if (row in 0 until BOARD_SIZE && col in 0 until BOARD_SIZE) {
                        onCellTapped(GridPos(row, col))
                    }
                }
            },
    ) {
        val boardW = size.width
        if (boardW <= 0f || !boardW.isFinite()) return@Canvas
        val outerPad = boardW * 0.025f
        val innerSpan = boardW - outerPad * 2f
        val cellSize = innerSpan / BOARD_SIZE
        val gap = cellSize * 0.10f
        val tileSize = cellSize - gap
        if (tileSize <= 0f) return@Canvas
        val cornerR = tileSize * 0.22f

        // Explosive recoil shake offset on line clear
        val shakeMag = uiState.boardShake * cellSize * 0.18f
        val shakeX = if (shakeMag > 0.3f) sin(uiState.boardShake * 48f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0.3f) cos(uiState.boardShake * 37f) * shakeMag else 0f

        drawContext.canvas.save()
        try {
        drawContext.canvas.translate(shakeX, shakeY)

        // Outer beveled tabletop board frame
        drawRoundRect(
            color = BoardFrameBg,
            topLeft = Offset.Zero,
            size = Size(boardW, boardW),
            cornerRadius = CornerRadius(boardW * 0.048f, boardW * 0.048f),
        )
        drawRoundRect(
            color = BoardBorderOuter.copy(alpha = 0.7f),
            topLeft = Offset(1.5f, 1.5f),
            size = Size(boardW - 3f, boardW - 3f),
            cornerRadius = CornerRadius(boardW * 0.046f, boardW * 0.046f),
            style = Stroke(width = 3f),
        )

        // Brief bright celebratory flash washing across the board on line explosion
        if (uiState.flashAlpha > 0.01f) {
            drawRoundRect(
                color = uiState.flashColor.copy(alpha = uiState.flashAlpha * 0.32f),
                topLeft = Offset.Zero,
                size = Size(boardW, boardW),
                cornerRadius = CornerRadius(boardW * 0.048f, boardW * 0.048f),
            )
        }

        // Build lookup map of upcoming spawn preview spots
        val previewSpotColors = if (uiState.stats.showSpawnDots && !uiState.isGameOver) {
            buildMap {
                uiState.nextSpots.forEachIndexed { idx, spot ->
                    val c = uiState.nextColors.getOrNull(idx) ?: return@forEachIndexed
                    put(spot, c)
                }
            }
        } else {
            emptyMap()
        }

        // Draw 9x9 recessed tiles
        for (row in 0 until BOARD_SIZE) {
            for (col in 0 until BOARD_SIZE) {
                val pos = GridPos(row, col)
                val left = outerPad + col * cellSize + gap / 2f
                val top = outerPad + row * cellSize + gap / 2f
                val isSelected = uiState.selectedCell == pos
                val isBlocked = uiState.blockedCell == pos
                val tileBg = if ((row + col) % 2 == 0) CellWellBg else CellWellAlt

                // Subtle bottom inner shadow lip
                drawRoundRect(
                    color = CellShadowBottom.copy(alpha = 0.65f),
                    topLeft = Offset(left, top + 1.5f),
                    size = Size(tileSize, tileSize),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                )
                // Main tile surface
                drawRoundRect(
                    color = tileBg,
                    topLeft = Offset(left, top),
                    size = Size(tileSize, tileSize),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                )
                // Subtle top specular bevel
                drawRoundRect(
                    color = CellBevelTop.copy(alpha = 0.42f),
                    topLeft = Offset(left + 1f, top + 1f),
                    size = Size(tileSize - 2f, tileSize - 2f),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                    style = Stroke(width = 1.2f),
                )

                // Luminous tile wake glow trailing behind a moving ball
                val wakePair = uiState.tileWakeGlows[pos]
                if (wakePair != null && wakePair.second > 0.02f) {
                    val wakeColor = BallColor.fromId(wakePair.first)?.glow ?: com.example.ui.theme.CyanComet
                    val wakeAlpha = wakePair.second
                    drawRoundRect(
                        color = wakeColor.copy(alpha = wakeAlpha * 0.28f),
                        topLeft = Offset(left, top),
                        size = Size(tileSize, tileSize),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                    )
                    drawRoundRect(
                        color = wakeColor.copy(alpha = wakeAlpha * 0.55f),
                        topLeft = Offset(left + 1f, top + 1f),
                        size = Size(tileSize - 2f, tileSize - 2f),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                        style = Stroke(width = 2.0f),
                    )
                }

                // Blocked destination flash
                if (isBlocked && uiState.blockedAlpha > 0f) {
                    drawRoundRect(
                        color = EmberCoral.copy(alpha = 0.35f * uiState.blockedAlpha),
                        topLeft = Offset(left, top),
                        size = Size(tileSize, tileSize),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                    )
                    drawRoundRect(
                        color = EmberCoral.copy(alpha = 0.85f * uiState.blockedAlpha),
                        topLeft = Offset(left + 1f, top + 1f),
                        size = Size(tileSize - 2f, tileSize - 2f),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                        style = Stroke(width = 3f),
                    )
                }

                // Selection highlight glow inside tile
                if (isSelected) {
                    val selColor = BallColor.fromId(uiState.board.getOrElse(pos.index) { 0 })?.glow ?: Color.White
                    drawRoundRect(
                        color = selColor.copy(alpha = 0.16f),
                        topLeft = Offset(left, top),
                        size = Size(tileSize, tileSize),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                    )
                    drawRoundRect(
                        color = selColor.copy(alpha = 0.72f),
                        topLeft = Offset(left + 1f, top + 1f),
                        size = Size(tileSize - 2f, tileSize - 2f),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                        style = Stroke(width = 2.6f),
                    )
                }

                // Preview spawn dot for empty cell
                val previewId = previewSpotColors[pos]
                if (previewId != null && uiState.board.getOrElse(pos.index) { 0 } == 0) {
                    val pColor = BallColor.fromId(previewId)
                    if (pColor != null) {
                        val center = Offset(left + tileSize / 2f, top + tileSize / 2f)
                        val dotGlowRadius = (tileSize * 0.28f).coerceAtLeast(1f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(pColor.glow.copy(alpha = 0.45f), Color.Transparent),
                                center = center,
                                radius = dotGlowRadius,
                            ),
                            radius = dotGlowRadius,
                            center = center,
                        )
                        drawGlossyBall(
                            center = center,
                            radius = tileSize * 0.16f,
                            ballColor = pColor,
                            showSymbol = false,
                            alpha = 0.96f,
                        )
                    }
                }
            }
        }

        // Multi-layered tapered comet ribbon curving along the exact sub-cell path
        if (uiState.movingColorId != 0 && uiState.movingPath.size > 1) {
            val ballColor = BallColor.fromId(uiState.movingColorId)
            if (ballColor != null) {
                val maxIdx = uiState.movingPath.size - 1
                val prog = uiState.movingProgress.coerceIn(0f, maxIdx.toFloat())
                val samples = 18
                val tailStart = (prog - 3.6f).coerceAtLeast(0f)
                var prevPt: Offset? = null
                for (i in 0..samples) {
                    val t = i.toFloat() / samples
                    val sProg = tailStart + (prog - tailStart) * t
                    val sSeg = sProg.toInt().coerceAtMost(maxIdx - 1)
                    val sFrac = sProg - sSeg
                    val pa = uiState.movingPath[sSeg]
                    val pb = uiState.movingPath[sSeg + 1]
                    val pt = Offset(
                        outerPad + (pa.col + (pb.col - pa.col) * sFrac + 0.5f) * cellSize,
                        outerPad + (pa.row + (pb.row - pa.row) * sFrac + 0.5f) * cellSize,
                    )
                    if (prevPt != null) {
                        // Outer colored neon ribbon
                        drawLine(
                            color = ballColor.glow.copy(alpha = 0.48f * t * t),
                            start = prevPt,
                            end = pt,
                            strokeWidth = (cellSize * 0.62f * t).coerceAtLeast(2f),
                            cap = StrokeCap.Round,
                        )
                        // Inner bright white-hot comet core
                        drawLine(
                            color = Color.White.copy(alpha = 0.85f * t * t * t),
                            start = prevPt,
                            end = pt,
                            strokeWidth = (cellSize * 0.22f * t).coerceAtLeast(1f),
                            cap = StrokeCap.Round,
                        )
                    }
                    prevPt = pt
                }
            }
        }

        // Draw static balls on the board
        val baseRadius = tileSize * 0.39f
        for (row in 0 until BOARD_SIZE) {
            for (col in 0 until BOARD_SIZE) {
                val pos = GridPos(row, col)
                val colorId = uiState.board.getOrElse(pos.index) { 0 }
                if (colorId == 0) continue
                val ballColor = BallColor.fromId(colorId) ?: continue

                val cx = outerPad + (col + 0.5f) * cellSize
                val cy = outerPad + (row + 0.5f) * cellSize
                val isSelected = uiState.selectedCell == pos
                val isSpawning = pos in uiState.spawningCells
                val isLanding = uiState.landingCell == pos

                val landingScale = if (isLanding) {
                    val lt = uiState.landingProgress.coerceIn(0f, 1f)
                    1f + sin(lt * PI.toFloat() * 2f) * 0.16f * (1f - lt)
                } else {
                    1f
                }
                val scale = (if (isSpawning) elasticOut(uiState.spawnProgress.coerceIn(0f, 1f)) else 1f) * landingScale
                if (scale <= 0.02f || !scale.isFinite()) continue

                if (isSelected) {
                    // Realistic 3D parabolic jump with dramatic squash-and-stretch on impact!
                    val t = bouncePhase // [0..1]
                    val liftNorm: Float
                    val scaleX: Float
                    val scaleY: Float
                    val impactRipple: Float

                    if (t < 0.22f) {
                        // Ground contact squash phase
                        val st = t / 0.22f
                        val sq = sin(st * PI.toFloat())
                        liftNorm = 0f
                        scaleX = 1f + sq * 0.20f
                        scaleY = 1f - sq * 0.22f
                        impactRipple = sq
                    } else {
                        // Airborne parabolic jump arc
                        val air = (t - 0.22f) / 0.78f // [0..1]
                        val u = air * 2f - 1f // [-1..1]
                        liftNorm = (1f - u * u).coerceIn(0f, 1f)
                        // Subtle stretch near takeoff/landing, crisp round at apex
                        val speedFactor = kotlin.math.abs(u)
                        scaleX = 1f - speedFactor * 0.08f
                        scaleY = 1f + speedFactor * 0.11f
                        impactRipple = 0f
                    }

                    val liftPx = liftNorm * tileSize * 0.24f
                    val shadowScale = ((1f - liftNorm * 0.42f) * (1f + (scaleX - 1f) * 0.6f)).coerceAtLeast(0.1f)
                    val shadowAlpha = (0.58f - liftNorm * 0.30f).coerceIn(0.18f, 0.65f)

                    // Subtle ground impact glow ring on every bounce touch
                    if (impactRipple > 0.05f) {
                        drawCircle(
                            color = ballColor.glow.copy(alpha = impactRipple * 0.45f),
                            radius = baseRadius * (1.02f + (1f - impactRipple) * 0.32f),
                            center = Offset(cx, cy + baseRadius * 0.16f),
                            style = Stroke(width = 3.2f),
                        )
                    }

                    // Dynamic elliptical 3D contact shadow anchored to the tile
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Black.copy(alpha = shadowAlpha), Color.Transparent),
                            center = Offset(cx + baseRadius * 0.05f, cy + baseRadius * 0.34f),
                            radius = (baseRadius * shadowScale).coerceAtLeast(1f),
                        ),
                        topLeft = Offset(cx - baseRadius * 0.92f * shadowScale, cy + baseRadius * 0.10f),
                        size = Size(baseRadius * 1.84f * shadowScale, baseRadius * 0.54f * shadowScale),
                    )

                    val ballCenterY = cy - liftPx + (1f - scaleY) * baseRadius * 0.45f
                    drawGlossyBall(
                        center = Offset(cx, ballCenterY),
                        radius = baseRadius.coerceAtLeast(1f),
                        ballColor = ballColor,
                        showSymbol = uiState.stats.showSymbols,
                        alpha = 1f,
                        scaleX = scaleX,
                        scaleY = scaleY,
                    )
                } else {
                    // Grounded elliptical ambient occlusion shadow giving clear 3D depth
                    val shadowRadius = (baseRadius * 0.98f * scale).coerceAtLeast(1f)
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent),
                            center = Offset(cx + baseRadius * 0.10f, cy + baseRadius * 0.32f),
                            radius = shadowRadius,
                        ),
                        topLeft = Offset(cx - baseRadius * 0.88f * scale, cy + baseRadius * 0.08f * scale),
                        size = Size(baseRadius * 1.90f * scale, baseRadius * 0.56f * scale),
                    )
                    drawGlossyBall(
                        center = Offset(cx, cy - baseRadius * 0.04f),
                        radius = (baseRadius * scale).coerceAtLeast(1f),
                        ballColor = ballColor,
                        showSymbol = uiState.stats.showSymbols,
                        alpha = 1f,
                    )
                }
            }
        }

        // Draw exploding balls swelling white-hot before shattering
        if (uiState.poppingCells.isNotEmpty()) {
            val t = uiState.popProgress.coerceIn(0f, 1f)
            val swell = (if (t < 0.4f) 1f + (t / 0.4f) * 0.48f else 1.48f * (1f - (t - 0.4f) / 0.6f)).coerceAtLeast(0.05f)
            val popAlpha = (1f - t * 0.85f).coerceIn(0f, 1f)
            for ((pos, colorId) in uiState.poppingCells) {
                val ballColor = BallColor.fromId(colorId) ?: continue
                val cx = outerPad + (pos.col + 0.5f) * cellSize
                val cy = outerPad + (pos.row + 0.5f) * cellSize
                val popGlowR = (baseRadius * (1.8f + t * 0.8f)).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = popAlpha * 0.9f), ballColor.glow.copy(alpha = popAlpha * 0.5f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = popGlowR,
                    ),
                    radius = popGlowR,
                    center = Offset(cx, cy),
                )
                drawGlossyBall(
                    center = Offset(cx, cy),
                    radius = (baseRadius * swell).coerceAtLeast(1f),
                    ballColor = ballColor,
                    showSymbol = false,
                    alpha = popAlpha,
                )
            }
        }

        // Draw actively gliding moving ball with translucent afterimage ghosts & radiant aura
        if (uiState.movingColorId != 0 && uiState.movingPath.size > 1) {
            val ballColor = BallColor.fromId(uiState.movingColorId)
            if (ballColor != null) {
                val maxIdx = uiState.movingPath.size - 1
                val prog = uiState.movingProgress.coerceIn(0f, maxIdx.toFloat())

                // Two kinetic ghost afterimages trailing behind the sphere
                for (ghostIdx in 2 downTo 1) {
                    val gProg = (prog - ghostIdx * 0.48f).coerceAtLeast(0f)
                    if (prog > 0.2f) {
                        val gSeg = gProg.toInt().coerceAtMost(maxIdx - 1)
                        val gFrac = gProg - gSeg
                        val ga = uiState.movingPath[gSeg]
                        val gb = uiState.movingPath[gSeg + 1]
                        val gcx = outerPad + (ga.col + (gb.col - ga.col) * gFrac + 0.5f) * cellSize
                        val gcy = outerPad + (ga.row + (gb.row - ga.row) * gFrac + 0.5f) * cellSize
                        val gAlpha = if (ghostIdx == 1) 0.42f else 0.20f
                        val gScale = if (ghostIdx == 1) 0.88f else 0.74f
                        drawGlossyBall(
                            center = Offset(gcx, gcy - baseRadius * 0.06f),
                            radius = baseRadius * gScale,
                            ballColor = ballColor,
                            showSymbol = false,
                            alpha = gAlpha,
                        )
                    }
                }

                val seg = prog.toInt().coerceAtMost(maxIdx - 1)
                val frac = prog - seg
                val a = uiState.movingPath[seg]
                val b = uiState.movingPath[seg + 1]
                val gx = a.col + (b.col - a.col) * frac
                val gy = a.row + (b.row - a.row) * frac
                val cx = outerPad + (gx + 0.5f) * cellSize
                val cy = outerPad + (gy + 0.5f) * cellSize

                drawCircle(
                    color = Color.Black.copy(alpha = 0.40f),
                    radius = baseRadius * 0.94f,
                    center = Offset(cx, cy + baseRadius * 0.16f),
                )
                drawGlossyBall(
                    center = Offset(cx, cy - baseRadius * 0.08f),
                    radius = baseRadius * 1.12f,
                    ballColor = ballColor,
                    showSymbol = uiState.stats.showSymbols,
                    alpha = 1f,
                )
            }
        }

        // Expanding explosion shockwave rings
        for (sw in uiState.shockwaves) {
            val alpha = (sw.life / sw.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = sw.color.copy(alpha = alpha * 0.85f),
                radius = sw.radius * cellSize,
                center = Offset(outerPad + sw.x * cellSize, outerPad + sw.y * cellSize),
                style = Stroke(width = (cellSize * 0.14f * alpha).coerceAtLeast(1.5f)),
            )
        }

        // Explosive firework particles & directional spark streaks
        for (p in uiState.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val px = outerPad + p.x * cellSize
            val py = outerPad + p.y * cellSize
            if (p.isSpark) {
                drawLine(
                    color = p.color.copy(alpha = alpha),
                    start = Offset(px, py),
                    end = Offset(px - p.vx * cellSize * 0.045f, py - p.vy * cellSize * 0.045f),
                    strokeWidth = (p.radius * cellSize * 0.72f).coerceAtLeast(2f),
                    cap = StrokeCap.Round,
                )
            } else {
                drawCircle(
                    color = p.color.copy(alpha = alpha),
                    radius = (p.radius * cellSize * (0.35f + 0.65f * alpha)).coerceAtLeast(1.5f),
                    center = Offset(px, py),
                )
            }
        }

        // Floating bold score popups
        for (pop in uiState.popups) {
            val lifeFrac = (pop.life / pop.maxLife).coerceIn(0f, 1f)
            val scaleBoost = if (lifeFrac > 0.75f) 1.25f else 1f
            val px = outerPad + pop.x * cellSize
            val py = outerPad + pop.y * cellSize
            popupPaint.textSize = (cellSize * 0.68f * scaleBoost).coerceIn(32f, 64f)
            popupPaint.color = Color.Black.copy(alpha = lifeFrac * 0.65f).toArgb()
            drawContext.canvas.nativeCanvas.drawText(pop.text, px + 3f, py + 3f, popupPaint)
            popupPaint.color = pop.color.copy(alpha = lifeFrac).toArgb()
            drawContext.canvas.nativeCanvas.drawText(pop.text, px, py, popupPaint)
        }

        } finally {
            drawContext.canvas.restore()
        }
    }
}

@Composable
fun NextBallPreviewSphere(
    colorId: Int,
    showSymbol: Boolean,
    modifier: Modifier = Modifier,
) {
    val ballColor = BallColor.fromId(colorId) ?: return
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.44f
        if (r <= 0f || !r.isFinite()) return@Canvas
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = ballColor.glow.copy(alpha = 0.22f),
            radius = r * 1.15f,
            center = c,
        )
        drawGlossyBall(
            center = c,
            radius = r,
            ballColor = ballColor,
            showSymbol = showSymbol,
            alpha = 1f,
        )
    }
}

private fun DrawScope.drawGlossyBall(
    center: Offset,
    radius: Float,
    ballColor: BallColor,
    showSymbol: Boolean,
    alpha: Float,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
) {
    if (radius <= 0f || !radius.isFinite()) return
    withTransform(
        transformBlock = {
            if (scaleX != 1f || scaleY != 1f) {
                scale(scaleX = scaleX, scaleY = scaleY, pivot = center)
            }
        },
    ) {
        // Vibrant ambient jewel glow spilling softly around each 3D sphere
        if (radius >= 10f) {
            val ambientR = (radius * 1.38f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ballColor.glow.copy(alpha = 0.36f * alpha),
                        ballColor.base.copy(alpha = 0.12f * alpha),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = ambientR,
                ),
                radius = ambientR,
                center = center,
            )
        }

        // Layer 1: Deep core sphere shading with upper-left key light and dramatic lower-right terminator
        val lightOffset = Offset(center.x - radius * 0.36f, center.y - radius * 0.38f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to ballColor.highlight.copy(alpha = alpha),
                    0.22f to ballColor.glow.copy(alpha = alpha),
                    0.56f to ballColor.base.copy(alpha = alpha),
                    0.86f to ballColor.deep.copy(alpha = alpha),
                    1.0f to Color(0xFF0A0D16).copy(alpha = 0.85f * alpha),
                ),
                center = lightOffset,
                radius = (radius * 1.62f).coerceAtLeast(1f),
            ),
            radius = radius,
            center = center,
        )

        // Layer 2: Internal caustic refraction dome near lower-right (authentic glass marble effect!)
        if (radius >= 8f) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ballColor.highlight.copy(alpha = 0.56f * alpha),
                        ballColor.glow.copy(alpha = 0.25f * alpha),
                        Color.Transparent,
                    ),
                    center = Offset(center.x + radius * 0.22f, center.y + radius * 0.50f),
                    radius = (radius * 0.65f).coerceAtLeast(1f),
                ),
                topLeft = Offset(center.x - radius * 0.38f, center.y + radius * 0.18f),
                size = Size(radius * 1.08f, radius * 0.62f),
            )
        }

        // Layer 3: Subtle bottom-right Fresnel rim bounce + crisp dark perimeter bevel for solid 3D weight
        drawCircle(
            color = Color.Black.copy(alpha = 0.26f * alpha),
            radius = radius,
            center = center,
            style = Stroke(width = (radius * 0.06f).coerceAtLeast(1f)),
        )
        drawArc(
            color = ballColor.highlight.copy(alpha = 0.42f * alpha),
            startAngle = 25f,
            sweepAngle = 115f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.88f, center.y - radius * 0.88f),
            size = Size(radius * 1.76f, radius * 1.76f),
            style = Stroke(width = (radius * 0.08f).coerceAtLeast(1f), cap = StrokeCap.Round),
        )

        // Layer 4: Multi-layered curved glossy glass specular reflection (upper-left window sheen)
        if (radius >= 6f) {
            drawArc(
                color = Color.White.copy(alpha = 0.32f * alpha),
                startAngle = 195f,
                sweepAngle = 68f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 0.82f, center.y - radius * 0.82f),
                size = Size(radius * 1.64f, radius * 1.64f),
                style = Stroke(width = (radius * 0.13f).coerceAtLeast(1.2f), cap = StrokeCap.Round),
            )
        }
        drawOval(
            color = Color.White.copy(alpha = 0.94f * alpha),
            topLeft = Offset(center.x - radius * 0.56f, center.y - radius * 0.58f),
            size = Size(radius * 0.44f, radius * 0.28f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.72f * alpha),
            radius = radius * 0.10f,
            center = Offset(center.x - radius * 0.16f, center.y - radius * 0.62f),
        )

        // Optional crisp colorblind geometric marker
        if (showSymbol && radius >= 10f) {
            val m = radius * 0.34f
            val markColor = Color.White.copy(alpha = 0.88f * alpha)
            when (ballColor.id) {
                1 -> drawCircle(markColor, radius = m * 0.7f, center = Offset(center.x, center.y + radius * 0.08f))
                2 -> {
                    val p = Path().apply {
                        moveTo(center.x, center.y - m)
                        lineTo(center.x + m, center.y + m * 0.8f)
                        lineTo(center.x - m, center.y + m * 0.8f)
                        close()
                    }
                    drawPath(p, color = markColor)
                }
                3 -> drawRect(
                    color = markColor,
                    topLeft = Offset(center.x - m * 0.75f, center.y - m * 0.75f),
                    size = Size(m * 1.5f, m * 1.5f),
                )
                4 -> {
                    val p = Path().apply {
                        moveTo(center.x, center.y - m)
                        lineTo(center.x + m, center.y)
                        lineTo(center.x, center.y + m)
                        lineTo(center.x - m, center.y)
                        close()
                    }
                    drawPath(p, color = markColor)
                }
                5 -> {
                    drawLine(markColor, Offset(center.x - m, center.y), Offset(center.x + m, center.y), strokeWidth = (radius * 0.16f).coerceAtLeast(2f), cap = StrokeCap.Round)
                    drawLine(markColor, Offset(center.x, center.y - m), Offset(center.x, center.y + m), strokeWidth = (radius * 0.16f).coerceAtLeast(2f), cap = StrokeCap.Round)
                }
                6 -> drawCircle(markColor, radius = m * 0.85f, center = center, style = Stroke(width = (radius * 0.16f).coerceAtLeast(2f)))
                7 -> drawLine(markColor, Offset(center.x - m, center.y), Offset(center.x + m, center.y), strokeWidth = (radius * 0.18f).coerceAtLeast(2f), cap = StrokeCap.Round)
                8 -> {
                    val p = Path().apply {
                        for (i in 0 until 5) {
                            val a = -PI.toFloat() / 2f + i * (2f * PI.toFloat() / 5f)
                            val sx = center.x + cos(a) * m
                            val sy = center.y + sin(a) * m
                            if (i == 0) moveTo(sx, sy) else lineTo(sx, sy)
                        }
                        close()
                    }
                    drawPath(p, color = markColor, style = Stroke(width = (radius * 0.14f).coerceAtLeast(2f)))
                }
            }
        }
    }
}

private fun elasticOut(t: Float): Float {
    if (!t.isFinite() || t <= 0f) return 0f
    if (t >= 1f) return 1f
    val c4 = (2.0 * PI / 3.0).toFloat()
    return (Math.pow(2.0, -10.0 * t) * sin((t * 10f - 0.75f) * c4) + 1.0).toFloat().coerceAtLeast(0f)
}
