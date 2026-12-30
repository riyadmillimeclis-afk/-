package com.example.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.game.ChessPieceType
import com.example.game.Side
import kotlin.math.cos
import kotlin.math.sin

/**
 * Realistic 3D turned-wood & lacquered checker piece renderer.
 * Features:
 * - soft ambient occlusion shadow & bottom green/crimson felt pad rim
 * - fluted cylindrical side wall height for true 3D thickness
 * - dished concave inner face with concentric lathe grooves & wood sheen
 * - colorful lacquered finishes (Pearl Ivory, Royal Ruby/Walnut, Emerald-Gold Kings)
 * - raised double-layer brass/ruby enameled crown for Kings (Дамки)
 */
fun DrawScope.drawCheckerPiece3D(
    center: Offset,
    radius: Float,
    side: Side,
    isKing: Boolean = false,
    selected: Boolean = false,
    isBackgammon: Boolean = false,
    scale: Float = 1f,
) {
    if (radius <= 1f || !radius.isFinite() || !scale.isFinite()) return
    val r = (radius * scale).coerceAtLeast(1f)
    if (r <= 1f) return

    val liftY = if (selected) r * 0.24f else 0f
    val cy = center.y - liftY
    val wallThickness = r * if (isKing && !isBackgammon) 0.30f else 0.22f
    val shadowOffsetY = if (selected) r * 0.38f else wallThickness + r * 0.08f

    // 1. Grounded soft ambient shadow
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = if (selected) 0.44f else 0.62f), Color.Transparent),
            center = Offset(center.x + r * 0.07f, cy + shadowOffsetY),
            radius = (r * 1.22f).coerceAtLeast(1f),
        ),
        topLeft = Offset(center.x - r * 1.08f + r * 0.07f, cy + shadowOffsetY - r * 0.88f),
        size = Size(r * 2.16f, r * 1.76f),
    )

    // Color palettes — crisp glossy 3D black & white for both Checkers and Backgammon
    val topLight: Color
    val topMid: Color
    val topEdge: Color
    val dishDark: Color
    val wallLeft: Color
    val wallMid: Color
    val wallRight: Color
    val grooveAccent: Color
    val rimSpec: Color
    val feltColor: Color

    if (side == Side.WHITE) {
        // Pure glossy 3D porcelain-white with cool silver-slate depth shading
        topLight = Color(0xFFFFFFFF)
        topMid = Color(0xFFEDF0F5)
        topEdge = Color(0xFFC2C9D6)
        dishDark = Color(0xFF9EA7B8)
        wallLeft = Color(0xFF7B8394)
        wallMid = Color(0xFFD8DEE8)
        wallRight = Color(0xFF565D6B)
        grooveAccent = Color(0xFF8C96A8)
        rimSpec = Color(0xFFFFFFFF)
        feltColor = Color(0xFF2B313C)
    } else {
        // High-gloss piano-lacquer jet-black obsidian with crisp silver-chrome specular reflection
        topLight = Color(0xFF59606E)
        topMid = Color(0xFF191C22)
        topEdge = Color(0xFF060709)
        dishDark = Color(0xFF020203)
        wallLeft = Color(0xFF060709)
        wallMid = Color(0xFF3E4552)
        wallRight = Color(0xFF030406)
        grooveAccent = Color(0xFF9BA4B5)
        rimSpec = Color(0xFFF2F5FA)
        feltColor = Color(0xFF14161A)
    }

    // 2. Subtle base felt pad visible right underneath the disc
    drawCircle(
        color = feltColor.copy(alpha = 0.90f),
        radius = r * 0.95f,
        center = Offset(center.x, cy + wallThickness + r * 0.025f),
    )

    // 3. Lower 3D cylindrical side wall with smooth studio wrap lighting
    drawCircle(
        brush = Brush.horizontalGradient(
            colors = listOf(wallLeft, wallMid, wallLeft, wallRight),
            startX = center.x - r * 0.95f,
            endX = center.x + r * 0.95f,
        ),
        radius = r * 0.95f,
        center = Offset(center.x, cy + wallThickness),
    )
    // Vertical wall fill connecting lower cylinder and top face
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(wallLeft, wallMid, wallLeft, wallRight),
            startX = center.x - r * 0.95f,
            endX = center.x + r * 0.95f,
        ),
        topLeft = Offset(center.x - r * 0.95f, cy),
        size = Size(r * 1.90f, wallThickness),
    )
    // Fluted horizontal turning ring along the side wall
    drawArc(
        color = grooveAccent.copy(alpha = if (side == Side.WHITE) 0.55f else 0.72f),
        startAngle = 8f,
        sweepAngle = 164f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.95f, cy + wallThickness * 0.55f - r * 0.95f),
        size = Size(r * 1.90f, r * 1.90f),
        style = Stroke(width = (r * 0.06f).coerceAtLeast(1.1f)),
    )
    // Crisp specular vertical glint on the left curved side wall
    drawLine(
        color = Color.White.copy(alpha = if (side == Side.WHITE) 0.65f else 0.34f),
        start = Offset(center.x - r * 0.44f, cy + r * 0.80f),
        end = Offset(center.x - r * 0.44f, cy + r * 0.80f + wallThickness * 0.78f),
        strokeWidth = (r * 0.14f).coerceAtLeast(2f),
        cap = StrokeCap.Round,
    )

    // Extra king double-tier band
    if (isKing && !isBackgammon) {
        drawArc(
            color = Color(0xFFF6D98E),
            startAngle = 8f,
            sweepAngle = 164f,
            useCenter = false,
            topLeft = Offset(center.x - r * 0.96f, cy + wallThickness * 0.30f - r * 0.96f),
            size = Size(r * 1.92f, r * 1.92f),
            style = Stroke(width = (r * 0.085f).coerceAtLeast(1.5f)),
        )
    }

    // 4. Outer raised top rim surface (3D domed bevel lighting)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(topLight, topMid, topEdge),
            center = Offset(center.x - r * 0.30f, cy - r * 0.34f),
            radius = (r * 1.42f).coerceAtLeast(1f),
        ),
        radius = r * 0.95f,
        center = Offset(center.x, cy),
    )

    // Crisp outer rim edge bevel highlight
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                rimSpec.copy(alpha = if (side == Side.WHITE) 0.98f else 0.72f),
                grooveAccent.copy(alpha = 0.65f),
                Color.Black.copy(alpha = 0.55f),
            ),
            start = Offset(center.x - r, cy - r),
            end = Offset(center.x + r, cy + r),
        ),
        radius = r * 0.93f,
        center = Offset(center.x, cy),
        style = Stroke(width = (r * 0.07f).coerceAtLeast(1.3f)),
    )

    // 5. Recessed concave inner bowl (creates realistic 3D finger-grip depression)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                topMid,
                dishDark.copy(alpha = if (side == Side.WHITE) 0.78f else 0.92f),
                topLight.copy(alpha = if (side == Side.WHITE) 0.88f else 0.60f),
            ),
            center = Offset(center.x + r * 0.18f, cy + r * 0.20f),
            radius = (r * 0.90f).coerceAtLeast(1f),
        ),
        radius = r * 0.70f,
        center = Offset(center.x, cy),
    )

    // Concentric lathe carved rings for tactile 3D relief
    drawCircle(
        color = Color.Black.copy(alpha = if (side == Side.WHITE) 0.22f else 0.48f),
        radius = r * 0.70f,
        center = Offset(center.x, cy),
        style = Stroke(width = (r * 0.06f).coerceAtLeast(1.1f)),
    )
    drawCircle(
        color = grooveAccent.copy(alpha = if (side == Side.WHITE) 0.45f else 0.58f),
        radius = r * 0.55f,
        center = Offset(center.x, cy),
        style = Stroke(width = (r * 0.048f).coerceAtLeast(1f)),
    )
    drawCircle(
        color = rimSpec.copy(alpha = if (side == Side.WHITE) 0.62f else 0.28f),
        radius = r * 0.39f,
        center = Offset(center.x, cy),
        style = Stroke(width = (r * 0.042f).coerceAtLeast(1f)),
    )

    // Center raised 3D button dome for non-king pieces (including Backgammon)
    if (!isKing) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(rimSpec.copy(alpha = if (side == Side.WHITE) 0.95f else 0.55f), topMid, dishDark),
                center = Offset(center.x - r * 0.07f, cy - r * 0.07f),
                radius = (r * 0.28f).coerceAtLeast(1f),
            ),
            radius = r * 0.22f,
            center = Offset(center.x, cy),
        )
        drawCircle(
            color = grooveAccent.copy(alpha = 0.68f),
            radius = r * 0.22f,
            center = Offset(center.x, cy),
            style = Stroke(width = (r * 0.04f).coerceAtLeast(0.9f)),
        )
    }

    // 6. Bold, glossy glass-lacquer specular sheen ("блик") across top curve + crescent reflection
    drawArc(
        color = Color.White.copy(alpha = if (side == Side.WHITE) 0.92f else 0.58f),
        startAngle = 192f,
        sweepAngle = 76f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.80f, cy - r * 0.80f),
        size = Size(r * 1.60f, r * 1.60f),
        style = Stroke(width = (r * 0.13f).coerceAtLeast(1.8f), cap = StrokeCap.Round),
    )
    // Soft diagonal lacquer sheen band across the recessed face
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = if (side == Side.WHITE) 0.52f else 0.26f),
                Color.Transparent,
            ),
            center = Offset(center.x - r * 0.26f, cy - r * 0.28f),
            radius = (r * 0.54f).coerceAtLeast(1f),
        ),
        topLeft = Offset(center.x - r * 0.72f, cy - r * 0.68f),
        size = Size(r * 0.92f, r * 0.66f),
    )
    // Crisp specular pinpoint glint dots
    drawCircle(
        color = Color.White.copy(alpha = if (side == Side.WHITE) 0.98f else 0.74f),
        radius = (r * 0.075f).coerceAtLeast(1.2f),
        center = Offset(center.x - r * 0.34f, cy - r * 0.72f),
    )
    drawCircle(
        color = Color.White.copy(alpha = if (side == Side.WHITE) 0.75f else 0.42f),
        radius = (r * 0.045f).coerceAtLeast(0.9f),
        center = Offset(center.x - r * 0.18f, cy - r * 0.78f),
    )

    // 7. Ornate enameled gold & ruby crown for Kings (Дамки)
    if (isKing) {
        // Golden starburst base halo inside bowl
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFEA9B).copy(alpha = 0.42f), Color.Transparent),
                center = Offset(center.x, cy),
                radius = (r * 0.66f).coerceAtLeast(1f),
            ),
            radius = r * 0.66f,
            center = Offset(center.x, cy),
        )
        val cw = r * 0.96f
        val ch = r * 0.68f
        val baseY = cy + ch * 0.38f
        val crownPath = Path().apply {
            moveTo(center.x - cw * 0.45f, baseY)
            lineTo(center.x - cw * 0.54f, baseY - ch * 0.74f)
            lineTo(center.x - cw * 0.20f, baseY - ch * 0.34f)
            lineTo(center.x, baseY - ch * 0.95f)
            lineTo(center.x + cw * 0.20f, baseY - ch * 0.34f)
            lineTo(center.x + cw * 0.54f, baseY - ch * 0.74f)
            lineTo(center.x + cw * 0.45f, baseY)
            close()
        }
        drawPath(
            path = crownPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFF4B8), Color(0xFFF0BE4E), Color(0xFFA96D13)),
                startY = baseY - ch,
                endY = baseY,
            ),
        )
        drawPath(
            path = crownPath,
            color = Color(0xFF4F2F04).copy(alpha = 0.85f),
            style = Stroke(width = (r * 0.055f).coerceAtLeast(1f), join = StrokeJoin.Round),
        )
        // Ruby center jewel & emerald side jewels
        drawCircle(Color(0xFFE02B3A), radius = (r * 0.085f).coerceAtLeast(1.4f), center = Offset(center.x, baseY - ch * 0.24f))
        drawCircle(Color(0xFF1F9D75), radius = (r * 0.06f).coerceAtLeast(1f), center = Offset(center.x - cw * 0.25f, baseY - ch * 0.16f))
        drawCircle(Color(0xFF1F9D75), radius = (r * 0.06f).coerceAtLeast(1f), center = Offset(center.x + cw * 0.25f, baseY - ch * 0.16f))
        // Pearl tips
        val tips = listOf(
            Offset(center.x - cw * 0.54f, baseY - ch * 0.76f),
            Offset(center.x, baseY - ch * 0.97f),
            Offset(center.x + cw * 0.54f, baseY - ch * 0.76f),
        )
        for (t in tips) {
            drawCircle(Color(0xFFFFF8DF), radius = (r * 0.075f).coerceAtLeast(1.2f), center = t)
            drawCircle(Color(0xFF6B4209), radius = (r * 0.075f).coerceAtLeast(1.2f), center = t, style = Stroke(width = (r * 0.025f).coerceAtLeast(0.7f)))
        }
    }

    // 8. Luminous golden selection ring
    if (selected) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFE58F).copy(alpha = 0.45f), Color.Transparent),
                center = Offset(center.x, cy),
                radius = (r * 1.24f).coerceAtLeast(1f),
            ),
            radius = r * 1.24f,
            center = Offset(center.x, cy),
        )
        drawCircle(
            color = Color(0xFFFFE58F),
            radius = r * 1.03f,
            center = Offset(center.x, cy),
            style = Stroke(width = (r * 0.11f).coerceAtLeast(2f)),
        )
    }
}

/**
 * High-gloss 3D Staunton chess pieces in classic pure porcelain-white and piano-lacquer black.
 * Features:
 * - true 3D cylindrical wrap lighting (left specular key light, deep core shadow, subtle rim bounce)
 * - beveled 3D elliptical pedestal plinths grounded on soft ambient shadows
 * - crisp glossy lacquer specular highlights ("блик") on heads, shafts, crowns, and collars
 */
fun DrawScope.drawChessPiece3D(
    type: ChessPieceType,
    side: Side,
    center: Offset,
    cellSize: Float,
    selected: Boolean = false,
    scale: Float = 1f,
) {
    if (cellSize <= 4f || !cellSize.isFinite() || !scale.isFinite()) return

    val cs = (cellSize * scale).coerceAtLeast(4f)
    val cy = if (selected) center.y - cs * 0.10f else center.y
    val s = cs / 100f

    // 1. Soft selection halo + grounded 3D contact shadow
    if (selected) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFE58F).copy(alpha = 0.55f), Color.Transparent),
                center = Offset(center.x, cy + 8f * s),
                radius = (49f * s).coerceAtLeast(1f),
            ),
            radius = (49f * s).coerceAtLeast(1f),
            center = Offset(center.x, cy + 8f * s),
        )
    }
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = if (selected) 0.42f else 0.62f), Color.Transparent),
            center = Offset(center.x + 3f * s, cy + (if (selected) 41f else 33f) * s),
            radius = (39f * s).coerceAtLeast(1f),
        ),
        topLeft = Offset(center.x - 36f * s + 3f * s, cy + (if (selected) 32f else 24f) * s),
        size = Size(72f * s, 21f * s),
    )

    val isWhite = side == Side.WHITE

    // Note: inside withTransform { translate(center.x, cy) }, local coordinates span ~[-35s..35s]
    val bodyBrush = if (isWhite) {
        // Pure porcelain-white with curved 3D cylindrical studio lighting
        Brush.horizontalGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFB7C0CE),
                0.28f to Color(0xFFFFFFFF),
                0.55f to Color(0xFFECEFF4),
                0.84f to Color(0xFF9EA8B8),
                1.00f to Color(0xFFCFD6E2),
            ),
            startX = -32f * s,
            endX = 32f * s,
        )
    } else {
        // Deep glossy piano-lacquer obsidian-black with sleek graphite-silver 3D wrap reflection
        Brush.horizontalGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF0A0C0F),
                0.26f to Color(0xFF5D6573),
                0.52f to Color(0xFF1D2026),
                0.82f to Color(0xFF050608),
                1.00f to Color(0xFF2D323B),
            ),
            startX = -32f * s,
            endX = 32f * s,
        )
    }

    val orbBrush: (Offset, Float) -> Brush = { orbCenter, orbR ->
        if (isWhite) {
            Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFFFFFF),
                    0.50f to Color(0xFFF0F3F7),
                    0.85f to Color(0xFFAEB7C6),
                    1.00f to Color(0xFF7B8494),
                ),
                center = Offset(orbCenter.x - orbR * 0.34f, orbCenter.y - orbR * 0.34f),
                radius = (orbR * 1.45f).coerceAtLeast(1f),
            )
        } else {
            Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF838C9C),
                    0.35f to Color(0xFF2B3038),
                    0.78f to Color(0xFF0B0D10),
                    1.00f to Color(0xFF22262E),
                ),
                center = Offset(orbCenter.x - orbR * 0.36f, orbCenter.y - orbR * 0.36f),
                radius = (orbR * 1.45f).coerceAtLeast(1f),
            )
        }
    }

    val strokeColor = if (isWhite) Color(0xFF3E4552) else Color(0xFFBFC8D6)
    val rimLight = Color.White.copy(alpha = if (isWhite) 0.96f else 0.72f)
    val glossAlpha = if (isWhite) 0.95f else 0.68f
    val collarDark = if (isWhite) Color(0xFF8D96A6) else Color(0xFF040507)
    val collarLight = if (isWhite) Color(0xFFFFFFFF) else Color(0xFF6E7787)

    withTransform({
        translate(left = center.x, top = cy)
    }) {
        val outline = Stroke(width = (3.0f * s).coerceAtLeast(1.2f), join = StrokeJoin.Round, cap = StrokeCap.Round)
        val detail = Stroke(width = (2.0f * s).coerceAtLeast(0.9f), cap = StrokeCap.Round)

        fun drawPedestal3D(halfW: Float) {
            // Lower thickness lip of 3D circular base
            drawOval(
                color = if (isWhite) Color(0xFF6D7686) else Color(0xFF030406),
                topLeft = Offset(-halfW * s, 28f * s),
                size = Size(halfW * 2f * s, 13f * s),
            )
            // Main beveled top disc of pedestal
            drawOval(
                brush = bodyBrush,
                topLeft = Offset(-halfW * s, 24f * s),
                size = Size(halfW * 2f * s, 12.5f * s),
            )
            drawOval(
                color = strokeColor,
                topLeft = Offset(-halfW * s, 24f * s),
                size = Size(halfW * 2f * s, 12.5f * s),
                style = Stroke(width = (2.2f * s).coerceAtLeast(1f)),
            )
            // Front specular rim gleam along pedestal bevel
            drawArc(
                color = rimLight.copy(alpha = if (isWhite) 0.92f else 0.56f),
                startAngle = 15f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(-halfW * 0.92f * s, 25f * s),
                size = Size(halfW * 1.84f * s, 10.5f * s),
                style = Stroke(width = (2.4f * s).coerceAtLeast(1f), cap = StrokeCap.Round),
            )
        }

        fun drawCollarRing(y: Float, halfW: Float, h: Float) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(collarDark, collarLight, collarDark),
                    startX = -halfW * s,
                    endX = halfW * s,
                ),
                topLeft = Offset(-halfW * s, y * s),
                size = Size(halfW * 2f * s, h * s),
                cornerRadius = CornerRadius((h * 0.55f) * s),
            )
            drawRoundRect(
                color = strokeColor,
                topLeft = Offset(-halfW * s, y * s),
                size = Size(halfW * 2f * s, h * s),
                cornerRadius = CornerRadius((h * 0.55f) * s),
                style = detail,
            )
        }

        when (type) {
            ChessPieceType.PAWN -> {
                drawPedestal3D(25.5f)
                val p = Path().apply {
                    moveTo(-23f * s, 28f * s)
                    lineTo(23f * s, 28f * s)
                    quadraticTo(11f * s, 12f * s, 10.5f * s, -4f * s)
                    lineTo(-10.5f * s, -4f * s)
                    quadraticTo(-11f * s, 12f * s, -23f * s, 28f * s)
                    close()
                }
                drawPath(p, brush = bodyBrush)
                drawPath(p, color = strokeColor, style = outline)
                // Glossy vertical sheen down the left flank of the shaft
                drawLine(
                    color = rimLight.copy(alpha = glossAlpha * 0.85f),
                    start = Offset(-6.5f * s, -1f * s),
                    end = Offset(-13f * s, 22f * s),
                    strokeWidth = (3.4f * s).coerceAtLeast(1.3f),
                    cap = StrokeCap.Round,
                )
                drawCollarRing(y = -8f, halfW = 15.5f, h = 6.5f)
                // Sculpted 3D sphere head
                val headCenter = Offset(0f, -20.5f * s)
                drawCircle(orbBrush(headCenter, 14.5f * s), radius = 14.5f * s, center = headCenter)
                drawCircle(strokeColor, radius = 14.5f * s, center = headCenter, style = outline)
                // Crisp dual specular highlight ("блик")
                drawOval(
                    color = Color.White.copy(alpha = glossAlpha),
                    topLeft = Offset(-9.5f * s, -30.5f * s),
                    size = Size(8.5f * s, 5.8f * s),
                )
                drawCircle(Color.White.copy(alpha = glossAlpha * 0.72f), radius = 2.0f * s, center = Offset(-2.2f * s, -28.8f * s))
            }

            ChessPieceType.ROOK -> {
                drawPedestal3D(28f)
                val p = Path().apply {
                    moveTo(-25f * s, 28f * s)
                    lineTo(25f * s, 28f * s)
                    lineTo(17f * s, 13f * s)
                    lineTo(16f * s, -12f * s)
                    lineTo(24.5f * s, -17.5f * s)
                    lineTo(24.5f * s, -33f * s)
                    lineTo(12f * s, -33f * s)
                    lineTo(12f * s, -24.5f * s)
                    lineTo(5f * s, -24.5f * s)
                    lineTo(5f * s, -33f * s)
                    lineTo(-5f * s, -33f * s)
                    lineTo(-5f * s, -24.5f * s)
                    lineTo(-12f * s, -24.5f * s)
                    lineTo(-12f * s, -33f * s)
                    lineTo(-24.5f * s, -33f * s)
                    lineTo(-24.5f * s, -17.5f * s)
                    lineTo(-16f * s, -12f * s)
                    lineTo(-17f * s, 13f * s)
                    close()
                }
                drawPath(p, brush = bodyBrush)
                drawPath(p, color = strokeColor, style = outline)
                // Recessed vertical tower window slot
                drawRoundRect(
                    color = if (isWhite) Color(0xFF4A5363) else Color(0xFF040507),
                    topLeft = Offset(-4.2f * s, -2f * s),
                    size = Size(8.4f * s, 13f * s),
                    cornerRadius = CornerRadius(4f * s),
                )
                drawCollarRing(y = -13f, halfW = 18.5f, h = 6f)
                // Glossy vertical turret specular gleam
                drawLine(
                    color = rimLight.copy(alpha = glossAlpha * 0.88f),
                    start = Offset(-9.5f * s, -29f * s),
                    end = Offset(-9.5f * s, 21f * s),
                    strokeWidth = (3.8f * s).coerceAtLeast(1.4f),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White.copy(alpha = glossAlpha),
                    start = Offset(-20f * s, -30f * s),
                    end = Offset(-20f * s, -20f * s),
                    strokeWidth = (2.8f * s).coerceAtLeast(1.2f),
                    cap = StrokeCap.Round,
                )
            }

            ChessPieceType.KNIGHT -> {
                drawPedestal3D(28f)
                val p = Path().apply {
                    moveTo(-25f * s, 28f * s)
                    lineTo(25f * s, 28f * s)
                    quadraticTo(30f * s, -11f * s, 13f * s, -28f * s)
                    lineTo(4.5f * s, -39f * s)
                    lineTo(-4f * s, -28f * s)
                    quadraticTo(-20f * s, -20f * s, -28.5f * s, -4f * s)
                    lineTo(-21f * s, 5.5f * s)
                    quadraticTo(-10f * s, 5.5f * s, -4.5f * s, -3f * s)
                    quadraticTo(-9f * s, 10f * s, -22f * s, 22f * s)
                    close()
                }
                drawPath(p, brush = bodyBrush)
                drawPath(p, color = strokeColor, style = outline)
                // Sculpted glossy mane ridge
                val mane = Path().apply {
                    moveTo(9f * s, -24f * s)
                    quadraticTo(22.5f * s, -8f * s, 17f * s, 16f * s)
                    lineTo(10.5f * s, 16f * s)
                    quadraticTo(14.5f * s, -6f * s, 4f * s, -20f * s)
                    close()
                }
                drawPath(mane, color = collarDark.copy(alpha = if (isWhite) 0.34f else 0.72f))
                // Curved snout/cheek specular gleam ("блик")
                val shine = Path().apply {
                    moveTo(2f * s, -25f * s)
                    quadraticTo(-14f * s, -18f * s, -21f * s, -6f * s)
                }
                drawPath(
                    shine,
                    color = rimLight.copy(alpha = glossAlpha * 0.85f),
                    style = Stroke(width = (3.4f * s).coerceAtLeast(1.3f), cap = StrokeCap.Round),
                )
                drawCircle(
                    color = if (isWhite) Color(0xFF2B313C) else Color(0xFFE6ECF5),
                    radius = 3.8f * s,
                    center = Offset(-10f * s, -15f * s),
                )
                drawCircle(Color.White, radius = 1.5f * s, center = Offset(-11.2f * s, -16.2f * s))
                drawLine(
                    color = strokeColor.copy(alpha = 0.75f),
                    start = Offset(-20f * s, -1f * s),
                    end = Offset(-1f * s, -6.5f * s),
                    strokeWidth = (2.1f * s).coerceAtLeast(1f),
                    cap = StrokeCap.Round,
                )
            }

            ChessPieceType.BISHOP -> {
                drawPedestal3D(26.5f)
                val p = Path().apply {
                    moveTo(-24f * s, 28f * s)
                    lineTo(24f * s, 28f * s)
                    lineTo(14f * s, 10f * s)
                    quadraticTo(23f * s, -12f * s, 0f, -31f * s)
                    quadraticTo(-23f * s, -12f * s, -14f * s, 10f * s)
                    close()
                }
                drawPath(p, brush = bodyBrush)
                drawPath(p, color = strokeColor, style = outline)
                // Classic diagonal mitre slot
                drawLine(
                    color = if (isWhite) Color(0xFF3E4552) else Color(0xFFD8E0EC),
                    start = Offset(6f * s, -20.5f * s),
                    end = Offset(-7.5f * s, -7f * s),
                    strokeWidth = (4.2f * s).coerceAtLeast(1.6f),
                    cap = StrokeCap.Round,
                )
                drawCollarRing(y = 8.5f, halfW = 16.5f, h = 6f)
                // Smooth curved highlight along left brow of mitre
                val gleam = Path().apply {
                    moveTo(-4f * s, -24f * s)
                    quadraticTo(-15f * s, -11f * s, -10f * s, 4f * s)
                }
                drawPath(
                    gleam,
                    color = rimLight.copy(alpha = glossAlpha * 0.9f),
                    style = Stroke(width = (3.4f * s).coerceAtLeast(1.3f), cap = StrokeCap.Round),
                )
                // Glossy top finial bead
                val finial = Offset(0f, -35f * s)
                drawCircle(orbBrush(finial, 6.2f * s), radius = 6.2f * s, center = finial)
                drawCircle(strokeColor, radius = 6.2f * s, center = finial, style = detail)
                drawCircle(Color.White.copy(alpha = glossAlpha), radius = 2.1f * s, center = Offset(-2.0f * s, -37.0f * s))
            }

            ChessPieceType.QUEEN -> {
                drawPedestal3D(28f)
                val p = Path().apply {
                    moveTo(-25f * s, 28f * s)
                    lineTo(25f * s, 28f * s)
                    lineTo(22.5f * s, 16f * s)
                    lineTo(31.5f * s, -19f * s)
                    lineTo(15f * s, -2f * s)
                    lineTo(12f * s, -29f * s)
                    lineTo(4f * s, -4f * s)
                    lineTo(0f, -33f * s)
                    lineTo(-4f * s, -4f * s)
                    lineTo(-12f * s, -29f * s)
                    lineTo(-15f * s, -2f * s)
                    lineTo(-31.5f * s, -19f * s)
                    lineTo(-22.5f * s, 16f * s)
                    close()
                }
                drawPath(p, brush = bodyBrush)
                drawPath(p, color = strokeColor, style = outline)
                drawCollarRing(y = 11f, halfW = 22f, h = 7.5f)
                // Gleaming vertical specular highlight on center spire & left rib
                drawLine(
                    color = rimLight.copy(alpha = glossAlpha * 0.9f),
                    start = Offset(-9.5f * s, -18f * s),
                    end = Offset(-13f * s, 10f * s),
                    strokeWidth = (3.4f * s).coerceAtLeast(1.3f),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = rimLight.copy(alpha = glossAlpha * 0.72f),
                    start = Offset(-1f * s, -27f * s),
                    end = Offset(-1.5f * s, 8f * s),
                    strokeWidth = (2.8f * s).coerceAtLeast(1.1f),
                    cap = StrokeCap.Round,
                )
                // 3D glossy crown pearl tips
                val tips = listOf(
                    Offset(-31.5f * s, -20f * s),
                    Offset(-12f * s, -30f * s),
                    Offset(0f, -34f * s),
                    Offset(12f * s, -30f * s),
                    Offset(31.5f * s, -20f * s),
                )
                for (pt in tips) {
                    drawCircle(orbBrush(pt, 4.7f * s), radius = 4.7f * s, center = pt)
                    drawCircle(strokeColor, radius = 4.7f * s, center = pt, style = Stroke(width = 1.6f * s))
                    drawCircle(Color.White.copy(alpha = glossAlpha), radius = 1.5f * s, center = Offset(pt.x - 1.5f * s, pt.y - 1.6f * s))
                }
            }

            ChessPieceType.KING -> {
                drawPedestal3D(28.5f)
                // Sculpted 3D cross finial
                drawLine(strokeColor, Offset(0f, -46f * s), Offset(0f, -22f * s), strokeWidth = (6.8f * s).coerceAtLeast(2.4f), cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(-10f * s, -35.5f * s), Offset(10f * s, -35.5f * s), strokeWidth = (6.8f * s).coerceAtLeast(2.4f), cap = StrokeCap.Round)
                drawLine(if (isWhite) Color.White else Color(0xFF474E5A), Offset(0f, -44.5f * s), Offset(0f, -23.5f * s), strokeWidth = (3.4f * s).coerceAtLeast(1.3f), cap = StrokeCap.Round)
                drawLine(if (isWhite) Color.White else Color(0xFF474E5A), Offset(-8.5f * s, -35.5f * s), Offset(8.5f * s, -35.5f * s), strokeWidth = (3.4f * s).coerceAtLeast(1.3f), cap = StrokeCap.Round)
                drawCircle(Color.White.copy(alpha = glossAlpha), radius = 1.8f * s, center = Offset(-1.2f * s, -37.2f * s))

                val p = Path().apply {
                    moveTo(-25.5f * s, 28f * s)
                    lineTo(25.5f * s, 28f * s)
                    lineTo(23f * s, 16f * s)
                    quadraticTo(35f * s, -15f * s, 12f * s, -22f * s)
                    quadraticTo(0f, -28f * s, -12f * s, -22f * s)
                    quadraticTo(-35f * s, -15f * s, -23f * s, 16f * s)
                    close()
                }
                drawPath(p, brush = bodyBrush)
                drawPath(p, color = strokeColor, style = outline)
                // Glossy curved left dome sheen ("блик")
                val domeGleam = Path().apply {
                    moveTo(-10f * s, -19f * s)
                    quadraticTo(-23f * s, -8f * s, -14f * s, 8f * s)
                }
                drawPath(
                    domeGleam,
                    color = rimLight.copy(alpha = glossAlpha * 0.92f),
                    style = Stroke(width = (3.8f * s).coerceAtLeast(1.4f), cap = StrokeCap.Round),
                )
                drawCircle(Color.White.copy(alpha = glossAlpha), radius = 2.4f * s, center = Offset(-6.5f * s, -16f * s))
                // Sculpted crown belt ring & center specular groove
                drawCollarRing(y = 10f, halfW = 22.5f, h = 8.5f)
                drawLine(
                    color = strokeColor.copy(alpha = 0.6f),
                    start = Offset(-17f * s, -6f * s),
                    end = Offset(17f * s, -6f * s),
                    strokeWidth = (2.4f * s).coerceAtLeast(1f),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/**
 * Tactile 3D rounded pearl-ivory die with beveled gold edges, ruby/sapphire recessed pips, and gloss.
 */
fun DrawScope.drawDice3D(
    value: Int,
    topLeft: Offset,
    dieSize: Float,
    used: Boolean = false,
) {
    if (dieSize <= 4f || !dieSize.isFinite()) return
    val alpha = if (used) 0.38f else 1f
    val cr = dieSize * 0.24f

    // Cast drop shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.48f * alpha),
        topLeft = Offset(topLeft.x + dieSize * 0.06f, topLeft.y + dieSize * 0.10f),
        size = Size(dieSize, dieSize),
        cornerRadius = CornerRadius(cr, cr),
    )
    // Lower bevel thickness
    drawRoundRect(
        color = Color(0xFFB38E56).copy(alpha = alpha),
        topLeft = Offset(topLeft.x, topLeft.y + dieSize * 0.06f),
        size = Size(dieSize, dieSize),
        cornerRadius = CornerRadius(cr, cr),
    )
    // Main pearl-ivory face
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFFFEF8).copy(alpha = alpha), Color(0xFFF2DFB9).copy(alpha = alpha)),
            start = topLeft,
            end = Offset(topLeft.x + dieSize, topLeft.y + dieSize),
        ),
        topLeft = topLeft,
        size = Size(dieSize, dieSize),
        cornerRadius = CornerRadius(cr, cr),
    )
    drawRoundRect(
        color = Color(0xFFD5A952).copy(alpha = 0.78f * alpha),
        topLeft = topLeft,
        size = Size(dieSize, dieSize),
        cornerRadius = CornerRadius(cr, cr),
        style = Stroke(width = (dieSize * 0.05f).coerceAtLeast(1.2f)),
    )

    val pipColor = (when (value) {
        1 -> Color(0xFFD62828)
        6 -> Color(0xFF1D4E89)
        else -> Color(0xFF281911)
    }).copy(alpha = alpha)
    val pipR = (dieSize * 0.098f).coerceAtLeast(2f)
    val l = topLeft.x + dieSize * 0.28f
    val c = topLeft.x + dieSize * 0.50f
    val r = topLeft.x + dieSize * 0.72f
    val t = topLeft.y + dieSize * 0.28f
    val m = topLeft.y + dieSize * 0.50f
    val b = topLeft.y + dieSize * 0.72f

    val pips = when (value) {
        1 -> listOf(Offset(c, m))
        2 -> listOf(Offset(l, t), Offset(r, b))
        3 -> listOf(Offset(l, t), Offset(c, m), Offset(r, b))
        4 -> listOf(Offset(l, t), Offset(r, t), Offset(l, b), Offset(r, b))
        5 -> listOf(Offset(l, t), Offset(r, t), Offset(c, m), Offset(l, b), Offset(r, b))
        else -> listOf(Offset(l, t), Offset(r, t), Offset(l, m), Offset(r, m), Offset(l, b), Offset(r, b))
    }
    for (pt in pips) {
        drawCircle(color = pipColor, radius = pipR, center = pt)
        drawCircle(color = Color.White.copy(alpha = 0.35f * alpha), radius = pipR * 0.32f, center = Offset(pt.x - pipR * 0.26f, pt.y - pipR * 0.26f))
    }
}

/**
 * Celebratory radial ripple + golden/ruby spark burst drawn at a player's landing square!
 * `progress` runs from 0f (just landed) to 1f (finished fading out).
 */
fun DrawScope.drawMoveBurstEffect(
    center: Offset,
    baseRadius: Float,
    progress: Float,
    primaryColor: Color = Color(0xFFFFDE7D),
    accentColor: Color = Color(0xFFFFFFFF),
    isCapture: Boolean = false,
) {
    if (progress <= 0f || progress >= 1f || baseRadius <= 2f || !baseRadius.isFinite()) return
    val ease = 1f - (1f - progress) * (1f - progress)
    val fade = (1f - progress).coerceIn(0f, 1f)

    // Warm soft impact glow
    val glowR = (baseRadius * (0.75f + ease * (if (isCapture) 1.55f else 1.15f))).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primaryColor.copy(alpha = fade * (if (isCapture) 0.58f else 0.42f)), Color.Transparent),
            center = center,
            radius = glowR,
        ),
        radius = glowR,
        center = center,
    )

    // Expanding shockwave ring #1
    val ring1R = (baseRadius * (0.45f + ease * (if (isCapture) 1.35f else 1.02f))).coerceAtLeast(1f)
    drawCircle(
        color = primaryColor.copy(alpha = fade * 0.90f),
        radius = ring1R,
        center = center,
        style = Stroke(width = (baseRadius * (if (isCapture) 0.14f else 0.10f) * fade).coerceAtLeast(1f)),
    )

    // Delayed ripple ring #2 on captures
    if (isCapture && progress > 0.12f) {
        val p2 = ((progress - 0.12f) / 0.88f).coerceIn(0f, 1f)
        val ring2R = (baseRadius * (0.40f + p2 * 1.10f)).coerceAtLeast(1f)
        drawCircle(
            color = accentColor.copy(alpha = (1f - p2) * 0.78f),
            radius = ring2R,
            center = center,
            style = Stroke(width = (baseRadius * 0.08f * (1f - p2)).coerceAtLeast(1f)),
        )
    }

    // Radiating sparkle stars
    val sparkCount = if (isCapture) 14 else 9
    val maxDist = baseRadius * (if (isCapture) 1.48f else 1.12f)
    for (i in 0 until sparkCount) {
        val angle = (i * (360f / sparkCount) + 18f) * (Math.PI / 180.0)
        val dist = baseRadius * 0.25f + ease * maxDist * (if (i % 2 == 0) 1f else 0.76f)
        val sx = center.x + (cos(angle) * dist).toFloat()
        val sy = center.y + (sin(angle) * dist).toFloat()
        val sparkR = (baseRadius * (if (isCapture) 0.11f else 0.085f) * fade * (if (i % 2 == 0) 1f else 0.72f)).coerceAtLeast(1f)
        val col = if (i % 2 == 0) primaryColor else accentColor
        drawCircle(color = col.copy(alpha = fade * 0.95f), radius = sparkR, center = Offset(sx, sy))
    }
}

/**
 * Dramatic, unmistakable capture impact effect:
 * - bright golden-white core flash
 * - double expanding ruby & gold shockwave rings
 * - spinning flying shards/chips ejected radially with gentle gravity
 */
fun DrawScope.drawCaptureExplosionEffect(
    center: Offset,
    baseRadius: Float,
    progress: Float,
    primaryColor: Color = Color(0xFFFF3B4E),
    secondaryColor: Color = Color(0xFFFFD86B),
) {
    if (progress <= 0f || progress >= 1f || baseRadius <= 2f || !baseRadius.isFinite()) return
    val easeOut = 1f - (1f - progress) * (1f - progress) * (1f - progress)
    val fade = (1f - progress).coerceIn(0f, 1f)

    // 1. Intense early core flash (brightest at start)
    val flashFade = (1f - progress * 2.2f).coerceIn(0f, 1f)
    if (flashFade > 0.01f) {
        val flashR = (baseRadius * (0.55f + progress * 1.35f)).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = flashFade * 0.95f), secondaryColor.copy(alpha = flashFade * 0.72f), Color.Transparent),
                center = center,
                radius = flashR,
            ),
            radius = flashR,
            center = center,
        )
    }

    // 2. Primary fiery shockwave ring
    val r1 = (baseRadius * (0.35f + easeOut * 1.65f)).coerceAtLeast(1f)
    drawCircle(
        color = primaryColor.copy(alpha = fade * 0.92f),
        radius = r1,
        center = center,
        style = Stroke(width = (baseRadius * 0.18f * fade).coerceAtLeast(1.2f)),
    )

    // 3. Secondary bright gold ripple ring
    if (progress > 0.08f) {
        val p2 = ((progress - 0.08f) / 0.92f).coerceIn(0f, 1f)
        val r2 = (baseRadius * (0.25f + (1f - (1f - p2) * (1f - p2)) * 1.30f)).coerceAtLeast(1f)
        drawCircle(
            color = secondaryColor.copy(alpha = (1f - p2) * 0.88f),
            radius = r2,
            center = center,
            style = Stroke(width = (baseRadius * 0.11f * (1f - p2)).coerceAtLeast(1f)),
        )
    }

    // 4. Radial flying diamond shards & glowing embers
    val shardCount = 16
    for (i in 0 until shardCount) {
        val angleDeg = i * (360f / shardCount) + (i % 3) * 7f
        val rad = angleDeg * (Math.PI / 180.0)
        val speedFactor = if (i % 2 == 0) 1.85f else 1.25f
        val dist = baseRadius * (0.22f + easeOut * speedFactor)
        val gravityDrop = progress * progress * baseRadius * 0.45f
        val px = center.x + (cos(rad) * dist).toFloat()
        val py = center.y + (sin(rad) * dist).toFloat() + gravityDrop

        val sz = (baseRadius * (if (i % 2 == 0) 0.19f else 0.13f) * fade).coerceAtLeast(1.5f)
        val col = when (i % 3) {
            0 -> secondaryColor
            1 -> primaryColor
            else -> Color.White
        }

        if (i % 2 == 0) {
            // Elongated diamond shard flying outward along its velocity angle
            val dx = cos(rad).toFloat()
            val dy = sin(rad).toFloat()
            val nx = -dy
            val ny = dx
            val shardPath = Path().apply {
                moveTo(px + dx * sz * 1.4f, py + dy * sz * 1.4f)
                lineTo(px + nx * sz * 0.55f, py + ny * sz * 0.55f)
                lineTo(px - dx * sz * 0.9f, py - dy * sz * 0.9f)
                lineTo(px - nx * sz * 0.55f, py - ny * sz * 0.55f)
                close()
            }
            drawPath(shardPath, color = col.copy(alpha = fade * 0.96f))
        } else {
            drawCircle(color = col.copy(alpha = fade * 0.92f), radius = sz * 0.65f, center = Offset(px, py))
        }
    }

    // 5. Crisp 4-point starburst cross at the impact point
    val starLen = baseRadius * (0.5f + easeOut * 0.65f) * fade
    if (starLen > 2f) {
        val sw = (baseRadius * 0.09f * fade).coerceAtLeast(1.2f)
        drawLine(Color.White.copy(alpha = fade * 0.9f), Offset(center.x - starLen, center.y), Offset(center.x + starLen, center.y), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = fade * 0.9f), Offset(center.x, center.y - starLen), Offset(center.x, center.y + starLen), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

/**
 * Enchanting curved magical energy line that sweeps from [from] to [to] as a piece moves.
 * Renders a layered glowing aura, vivid mid-core, bright white-hot filament, comet head,
 * and floating stardust sparkles along the Bezier path.
 */
fun DrawScope.drawMagicalMoveTrail(
    from: Offset,
    to: Offset,
    cellSize: Float,
    progress: Float,
    isCapture: Boolean = false,
) {
    if (progress <= 0f || progress >= 1f || cellSize <= 4f || !cellSize.isFinite()) return

    val dx = to.x - from.x
    val dy = to.y - from.y
    val dist = kotlin.math.hypot(dx, dy)
    if (dist < 2f) return

    // Perpendicular vector so the magical arc bows gracefully upward/outward
    val nx = -dy / dist
    val ny = dx / dist
    val bowDir = if (ny <= 0f) 1f else -1f
    val arcHeight = (dist * 0.22f).coerceIn(cellSize * 0.28f, cellSize * 0.95f) * bowDir
    val ctrl = Offset((from.x + to.x) * 0.5f + nx * arcHeight, (from.y + to.y) * 0.5f + ny * arcHeight)

    val fullPath = Path().apply {
        moveTo(from.x, from.y)
        quadraticTo(ctrl.x, ctrl.y, to.x, to.y)
    }

    val measure = PathMeasure().apply { setPath(fullPath, false) }
    val totalLen = measure.length
    if (totalLen <= 1f) return

    // Head shoots swiftly to the target during first 62%; tail dissolves smoothly afterward
    val headT = (progress / 0.62f).coerceIn(0f, 1f)
    val easeHead = 1f - (1f - headT) * (1f - headT) * (1f - headT)
    val tailT = ((progress - 0.18f) / 0.82f).coerceIn(0f, 1f)
    val easeTail = tailT * tailT

    val startDist = totalLen * easeTail
    val endDist = totalLen * easeHead
    if (endDist <= startDist + 0.5f) return

    val activeSeg = Path()
    measure.getSegment(startDist, endDist, activeSeg, true)

    val fade = (1f - ((progress - 0.25f) / 0.75f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
    val outerGlow = if (isCapture) Color(0xFFFF3D8A) else Color(0xFF00E5FF)
    val midCore = if (isCapture) Color(0xFFFFC145) else Color(0xFF7B61FF)
    val hotCore = Color(0xFFFFFFFF)

    // Layer 1: Wide soft neon magic halo
    drawPath(
        path = activeSeg,
        color = outerGlow.copy(alpha = fade * 0.36f),
        style = Stroke(width = (cellSize * 0.32f * (0.65f + fade * 0.35f)).coerceAtLeast(3f), cap = StrokeCap.Round),
    )
    // Layer 2: Vivid secondary energy beam
    drawPath(
        path = activeSeg,
        color = midCore.copy(alpha = fade * 0.78f),
        style = Stroke(width = (cellSize * 0.145f * (0.55f + fade * 0.45f)).coerceAtLeast(2f), cap = StrokeCap.Round),
    )
    // Layer 3: Crisp shimmering white-hot filament
    drawPath(
        path = activeSeg,
        color = hotCore.copy(alpha = fade * 0.96f),
        style = Stroke(width = (cellSize * 0.055f).coerceAtLeast(1.2f), cap = StrokeCap.Round),
    )

    // Floating magical stardust sparkles swirling gently around the drawn beam
    val sparkCount = if (isCapture) 16 else 12
    for (i in 0 until sparkCount) {
        val f = (i + 0.5f) / sparkCount
        val d = startDist + (endDist - startDist) * f
        val pt = measure.getPosition(d)
        val wave = sin((i * 1.9f + progress * 9f).toDouble()).toFloat()
        val drift = (cellSize * 0.22f * (1f - f * 0.35f)) * wave
        val sx = pt.x + nx * drift
        val sy = pt.y + ny * drift
        val sr = (cellSize * (if (i % 3 == 0) 0.068f else 0.045f) * fade * (0.6f + 0.4f * kotlin.math.abs(wave))).coerceAtLeast(1f)
        val sc = when (i % 3) {
            0 -> hotCore
            1 -> outerGlow
            else -> midCore
        }
        drawCircle(color = sc.copy(alpha = fade * 0.92f), radius = sr, center = Offset(sx, sy))
        // Cross twinkle on every 3rd spark
        if (i % 3 == 0 && sr > 1.8f) {
            val l = sr * 2.1f
            drawLine(hotCore.copy(alpha = fade * 0.85f), Offset(sx - l, sy), Offset(sx + l, sy), strokeWidth = 1.2f, cap = StrokeCap.Round)
            drawLine(hotCore.copy(alpha = fade * 0.85f), Offset(sx, sy - l), Offset(sx, sy + l), strokeWidth = 1.2f, cap = StrokeCap.Round)
        }
    }

    // Glowing comet orb at the leading tip while sweeping across the board
    if (progress < 0.82f) {
        val headPt = measure.getPosition(endDist)
        val orbFade = (1f - (progress / 0.82f) * (progress / 0.82f)).coerceIn(0f, 1f)
        val orbR = (cellSize * 0.24f * orbFade).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(hotCore.copy(alpha = orbFade * 0.95f), outerGlow.copy(alpha = orbFade * 0.55f), Color.Transparent),
                center = headPt,
                radius = orbR,
            ),
            radius = orbR,
            center = headPt,
        )
    }

    // Delicate expanding enchanted ring at the destination point
    if (progress > 0.35f) {
        val ringT = ((progress - 0.35f) / 0.65f).coerceIn(0f, 1f)
        val ringFade = (1f - ringT).coerceIn(0f, 1f)
        val ringR = (cellSize * (0.28f + ringT * 0.62f)).coerceAtLeast(1f)
        drawCircle(
            color = outerGlow.copy(alpha = ringFade * 0.88f),
            radius = ringR,
            center = to,
            style = Stroke(width = (cellSize * 0.08f * ringFade).coerceAtLeast(1.1f)),
        )
        drawCircle(
            color = hotCore.copy(alpha = ringFade * 0.72f),
            radius = (ringR * 0.72f).coerceAtLeast(1f),
            center = to,
            style = Stroke(width = (cellSize * 0.035f * ringFade).coerceAtLeast(0.9f)),
        )
    }
}


