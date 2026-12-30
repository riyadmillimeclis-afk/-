package com.example.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.game.CardRank
import com.example.game.CardSuit
import com.example.game.PlayingCard
import com.example.ui.theme.BrassGold
import kotlin.math.abs

/**
 * Luxury atelier playing card featuring:
 * - Warm pearl-ivory card stock with double gilded inner frame
 * - Rotated corner indices on both top-left and bottom-right
 * - Authentic symmetrical pip layouts for 6..10
 * - Ornate royal court emblems & golden medallions for В, Д, К, Т
 * - Subtle gold trump star seal & elevated aura
 */
@Composable
fun PlayingCardFace(
    card: PlayingCard,
    isTrump: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
    width: Dp = 64.dp,
    height: Dp = 94.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val suitColor = if (card.suit.isRed) Color(0xFFC4182B) else Color(0xFF171C28)
    val frameAccent = if (card.suit.isRed) Color(0xFFD14B59) else Color(0xFF3E4C6B)
    val borderColor = when {
        selected -> Color(0xFFFFDF73)
        isTrump -> Color(0xFFE6B64E)
        enabled -> Color(0xFFD4C19B)
        else -> Color(0xFF9F917B)
    }
    val borderWidth = if (selected) 2.2.dp else if (isTrump) 1.8.dp else 1.dp
    val clickMod = if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier

    Surface(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(borderWidth, borderColor),
        color = Color.Transparent,
        modifier = modifier
            .width(width)
            .height(height)
            .shadow(
                elevation = if (selected) 14.dp else 6.dp,
                shape = RoundedCornerShape(10.dp),
                ambientColor = if (selected) BrassGold else Color.Black,
                spotColor = if (selected) BrassGold else Color.Black,
            )
            .then(clickMod)
            .testTag("card_${card.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = if (enabled) {
                            listOf(Color(0xFFFFFEFA), Color(0xFFFBF3E4), Color(0xFFF0E1C6))
                        } else {
                            listOf(Color(0xFFDCD3C2), Color(0xFFCEBFAB), Color(0xFFBFAE96))
                        },
                    ),
                ),
        ) {
            // Ornate inner card filigree frame & royal artwork canvas
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                val cw = size.width
                val ch = size.height
                if (cw <= 4f || ch <= 4f) return@Canvas

                // Fine double ornamental border
                drawRoundRect(
                    color = (if (isTrump) Color(0xFFDAA53A) else frameAccent).copy(alpha = 0.42f),
                    topLeft = Offset(1.5f, 1.5f),
                    size = Size(cw - 3f, ch - 3f),
                    cornerRadius = CornerRadius(7f),
                    style = Stroke(width = 1.2f),
                )

                // Center artistic plate for court cards & Ace
                val isCourtOrAce = card.rank in listOf(CardRank.JACK, CardRank.QUEEN, CardRank.KING, CardRank.ACE)
                if (isCourtOrAce) {
                    val padX = cw * 0.20f
                    val padY = ch * 0.17f
                    val rectW = cw - padX * 2f
                    val rectH = ch - padY * 2f
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = if (card.suit.isRed) {
                                listOf(Color(0xFFFFF0EE), Color(0xFFF8D6D9))
                            } else {
                                listOf(Color(0xFFEEF2FB), Color(0xFFD5DEF0))
                            },
                            startY = padY,
                            endY = padY + rectH,
                        ),
                        topLeft = Offset(padX, padY),
                        size = Size(rectW, rectH),
                        cornerRadius = CornerRadius(6f),
                    )
                    drawRoundRect(
                        color = if (isTrump) Color(0xFFDAA53A) else frameAccent.copy(alpha = 0.65f),
                        topLeft = Offset(padX, padY),
                        size = Size(rectW, rectH),
                        cornerRadius = CornerRadius(6f),
                        style = Stroke(width = 1.3f),
                    )

                    if (card.rank == CardRank.ACE) {
                        // Golden royal Ace medallion ring
                        val cx = cw * 0.5f
                        val cy = ch * 0.5f
                        val mr = minOf(rectW, rectH) * 0.44f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFFF3BE).copy(alpha = 0.85f), Color(0xFFE5B34B).copy(alpha = 0.35f), Color.Transparent),
                                center = Offset(cx, cy),
                                radius = (mr * 1.15f).coerceAtLeast(1f),
                            ),
                            radius = mr * 1.15f,
                            center = Offset(cx, cy),
                        )
                        drawCircle(
                            color = Color(0xFFD8A438),
                            radius = mr,
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.0f),
                        )
                    } else {
                        // Stylized crown crest for King / Queen / Jack
                        drawRoyalCrownEmblem(
                            center = Offset(cw * 0.5f, padY + rectH * 0.28f),
                            width = rectW * 0.56f,
                            rank = card.rank,
                            suitColor = suitColor,
                        )
                    }
                }
            }

            // Top-left index (compact, crisp, well separated from inner pips)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 4.dp, top = 3.dp),
            ) {
                Text(
                    text = card.rank.label,
                    fontSize = if (width < 56.dp) 8.5.sp else 10.sp,
                    lineHeight = if (width < 56.dp) 9.sp else 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = suitColor,
                )
                Text(
                    text = card.suit.symbol,
                    fontSize = if (width < 56.dp) 7.sp else 8.sp,
                    lineHeight = if (width < 56.dp) 7.5.sp else 8.5.sp,
                    color = suitColor,
                )
            }

            // Bottom-right upside-down index (authentic playing card symmetry!)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp, bottom = 3.dp)
                    .graphicsLayer { rotationZ = 180f },
            ) {
                Text(
                    text = card.rank.label,
                    fontSize = if (width < 56.dp) 8.5.sp else 10.sp,
                    lineHeight = if (width < 56.dp) 9.sp else 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = suitColor,
                )
                Text(
                    text = card.suit.symbol,
                    fontSize = if (width < 56.dp) 7.sp else 8.sp,
                    lineHeight = if (width < 56.dp) 7.5.sp else 8.5.sp,
                    color = suitColor,
                )
            }

            // Center artwork: symmetrical pip patterns for 6..10, royal emblem for В/Д/К/Т
            CardCenterArt(
                card = card,
                suitColor = suitColor,
                compact = width < 56.dp,
                modifier = Modifier.align(Alignment.Center),
            )

            // Shimmering gold trump dot seal
            if (isTrump) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 5.dp, end = 5.dp)
                        .size(8.dp)
                        .background(
                            Brush.radialGradient(listOf(Color(0xFFFFF4B8), Color(0xFFD99A26))),
                            CircleShape,
                        ),
                )
            }
        }
    }
}

private fun DrawScope.drawRoyalCrownEmblem(
    center: Offset,
    width: Float,
    rank: CardRank,
    suitColor: Color,
) {
    val h = width * 0.56f
    val baseY = center.y + h * 0.42f
    val path = Path().apply {
        when (rank) {
            CardRank.KING -> {
                moveTo(center.x - width * 0.46f, baseY)
                lineTo(center.x - width * 0.50f, baseY - h * 0.78f)
                lineTo(center.x - width * 0.22f, baseY - h * 0.34f)
                lineTo(center.x, baseY - h * 1.02f)
                lineTo(center.x + width * 0.22f, baseY - h * 0.34f)
                lineTo(center.x + width * 0.50f, baseY - h * 0.78f)
                lineTo(center.x + width * 0.46f, baseY)
                close()
            }
            CardRank.QUEEN -> {
                moveTo(center.x - width * 0.42f, baseY)
                lineTo(center.x - width * 0.46f, baseY - h * 0.65f)
                lineTo(center.x - width * 0.16f, baseY - h * 0.28f)
                lineTo(center.x, baseY - h * 0.88f)
                lineTo(center.x + width * 0.16f, baseY - h * 0.28f)
                lineTo(center.x + width * 0.46f, baseY - h * 0.65f)
                lineTo(center.x + width * 0.42f, baseY)
                close()
            }
            else -> {
                // Stylized Jack heraldic beret/plume diamond
                moveTo(center.x - width * 0.38f, baseY)
                lineTo(center.x - width * 0.26f, baseY - h * 0.62f)
                lineTo(center.x, baseY - h * 0.80f)
                lineTo(center.x + width * 0.26f, baseY - h * 0.62f)
                lineTo(center.x + width * 0.38f, baseY)
                close()
            }
        }
    }
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFF2B2), Color(0xFFE9B444), Color(0xFFB57C18)),
            startY = baseY - h,
            endY = baseY,
        ),
    )
    drawPath(path = path, color = Color(0xFF5D3A08), style = Stroke(width = 1.2f, join = StrokeJoin.Round, cap = StrokeCap.Round))
    drawCircle(suitColor, radius = (width * 0.08f).coerceAtLeast(1.4f), center = Offset(center.x, baseY - h * 0.24f))
}

@Composable
private fun CardCenterArt(
    card: PlayingCard,
    suitColor: Color,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val sym = card.suit.symbol
    when (card.rank) {
        CardRank.ACE -> {
            Text(
                text = sym,
                fontSize = if (compact) 17.sp else 22.sp,
                lineHeight = if (compact) 18.sp else 23.sp,
                color = suitColor,
                modifier = modifier,
            )
        }
        CardRank.KING, CardRank.QUEEN, CardRank.JACK -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = modifier.padding(top = if (compact) 13.dp else 17.dp),
            ) {
                Text(
                    text = sym,
                    fontSize = if (compact) 12.sp else 15.sp,
                    lineHeight = if (compact) 13.sp else 16.sp,
                    color = suitColor,
                )
            }
        }
        CardRank.SIX -> PipGrid(sym, suitColor, compact, listOf(2, 2, 2))
        CardRank.SEVEN -> PipGrid(sym, suitColor, compact, listOf(2, 1, 2, 2))
        CardRank.EIGHT -> PipGrid(sym, suitColor, compact, listOf(2, 2, 2, 2))
        CardRank.NINE -> PipGrid(sym, suitColor, compact, listOf(2, 2, 1, 2, 2))
        CardRank.TEN -> PipGrid(sym, suitColor, compact, listOf(2, 1, 2, 2, 1, 2))
    }
}

@Composable
private fun PipGrid(symbol: String, color: Color, compact: Boolean, rows: List<Int>) {
    val fontSize = when {
        compact && rows.size >= 6 -> 5.sp
        compact && rows.size >= 5 -> 5.5.sp
        compact -> 6.5.sp
        rows.size >= 6 -> 6.5.sp
        rows.size >= 5 -> 7.sp
        else -> 8.sp
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                vertical = if (compact) 16.dp else 20.dp,
                horizontal = if (compact) 14.dp else 17.dp,
            ),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        for (count in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (count == 1) Arrangement.Center else Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(count) {
                    Text(
                        text = symbol,
                        fontSize = fontSize,
                        lineHeight = fontSize,
                        color = color,
                    )
                }
            }
        }
    }
}

/**
 * Realistic curved wrist-fanned hand (`веер в руке`)!
 * Cards overlap smoothly along a curved arc, tilt slightly outward like a real hand,
 * and lift + straighten effortlessly when selected or playable.
 */
@Composable
fun FannedCardHand(
    cards: List<PlayingCard>,
    trumpSuit: CardSuit,
    cardWidth: Dp = 70.dp,
    cardHeight: Dp = 102.dp,
    isCardSelected: (PlayingCard) -> Boolean,
    isCardEnabled: (PlayingCard) -> Boolean,
    onCardClick: (PlayingCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (cards.isEmpty()) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(cardHeight + 36.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val availW = maxWidth - 20.dp
        val count = cards.size
        val centerIdx = (count - 1) / 2f

        // Compute horizontal overlap so ALL cards fit naturally like a real hand fan
        val idealStep = cardWidth * 0.72f
        val maxStep = if (count > 1) ((availW - cardWidth) / (count - 1)).coerceAtLeast(22.dp) else 0.dp
        val step = if (count > 1) minOf(idealStep, maxStep) else 0.dp
        val maxAngle = when {
            count <= 2 -> 5f
            count <= 4 -> 10f
            count <= 6 -> 15f
            else -> 20f
        }

        cards.forEachIndexed { idx, card ->
            val rel = if (count > 1) (idx - centerIdx) / centerIdx.coerceAtLeast(1f) else 0f // -1f .. +1f
            val selected = isCardSelected(card)
            val enabled = isCardEnabled(card)

            val targetLift by animateDpAsState(
                targetValue = if (selected) (-24).dp else if (enabled) (-4).dp else 2.dp,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "fan_lift_${card.id}",
            )
            val targetAngle by animateFloatAsState(
                targetValue = if (selected) rel * maxAngle * 0.25f else rel * maxAngle,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "fan_angle_${card.id}",
            )
            val arcDropDp = (abs(rel) * abs(rel) * (if (count <= 3) 8f else 18f)).dp
            val offsetX = step * (idx - centerIdx)

            PlayingCardFace(
                card = card,
                isTrump = card.suit == trumpSuit,
                selected = selected,
                enabled = enabled,
                width = cardWidth,
                height = cardHeight,
                onClick = { onCardClick(card) },
                modifier = Modifier
                    .zIndex(if (selected) 100f + idx else idx.toFloat())
                    .offset(x = offsetX, y = arcDropDp + targetLift - 8.dp)
                    .graphicsLayer {
                        rotationZ = targetAngle
                    },
            )
        }
    }
}

/**
 * Compact curved face-down opponent hand fanned downward toward the table!
 */
@Composable
fun OpponentFannedHand(
    cardCount: Int,
    cardWidth: Dp = 40.dp,
    cardHeight: Dp = 58.dp,
    modifier: Modifier = Modifier,
) {
    val drawCount = minOf(cardCount, 9)
    if (drawCount <= 0) return

    Box(
        modifier = modifier.height(cardHeight + 14.dp).width(190.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        val centerIdx = (drawCount - 1) / 2f
        val step = (if (drawCount <= 4) 24.dp else (140.dp / (drawCount - 1))).coerceAtLeast(14.dp)
        val maxAngle = minOf(16f, drawCount * 2.6f)

        for (idx in 0 until drawCount) {
            val rel = if (drawCount > 1) (idx - centerIdx) / centerIdx.coerceAtLeast(1f) else 0f
            val arcDrop = ((1f - rel * rel) * 7f).dp
            PlayingCardBack(
                width = cardWidth,
                height = cardHeight,
                modifier = Modifier
                    .offset(x = step * (idx - centerIdx), y = arcDrop)
                    .graphicsLayer { rotationZ = -rel * maxAngle },
            )
        }
    }
}

/**
 * Ornate royal burgundy & gold filigree card back.
 */
@Composable
fun PlayingCardBack(
    width: Dp = 46.dp,
    height: Dp = 68.dp,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.6.dp, Color(0xFFEAC879)),
        color = Color(0xFF6B1424),
        modifier = modifier
            .width(width)
            .height(height)
            .shadow(4.dp, RoundedCornerShape(9.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.5.dp)) {
            val cw = size.width
            val ch = size.height
            if (cw <= 4f || ch <= 4f) return@Canvas

            drawRoundRect(
                brush = Brush.linearGradient(listOf(Color(0xFF911F33), Color(0xFF4C0C18))),
                topLeft = Offset.Zero,
                size = Size(cw, ch),
                cornerRadius = CornerRadius(6f),
            )
            // Golden lattice diamond pattern
            val step = (cw * 0.28f).coerceAtLeast(8f)
            val latticeColor = Color(0xFFF0CB72).copy(alpha = 0.25f)
            var d = -ch
            while (d < cw + ch) {
                drawLine(latticeColor, Offset(d, 0f), Offset(d + ch, ch), strokeWidth = 1f)
                drawLine(latticeColor, Offset(d + ch, 0f), Offset(d, ch), strokeWidth = 1f)
                d += step
            }
            // Inner gold border
            drawRoundRect(
                color = Color(0xFFF1CD75).copy(alpha = 0.78f),
                topLeft = Offset(1.5f, 1.5f),
                size = Size(cw - 3f, ch - 3f),
                cornerRadius = CornerRadius(5f),
                style = Stroke(width = 1.4f),
            )
            // Center royal star medallion
            val cx = cw * 0.5f
            val cy = ch * 0.5f
            val mr = minOf(cw, ch) * 0.26f
            drawCircle(Color(0xFF5A0E1B), radius = mr, center = Offset(cx, cy))
            drawCircle(Color(0xFFF3D078), radius = mr, center = Offset(cx, cy), style = Stroke(width = 1.4f))
            val star = Path().apply {
                moveTo(cx, cy - mr * 0.72f)
                lineTo(cx + mr * 0.52f, cy)
                lineTo(cx, cy + mr * 0.72f)
                lineTo(cx - mr * 0.52f, cy)
                close()
            }
            drawPath(star, color = Color(0xFFF7DA88))
        }
    }
}

/**
 * Compact deck + exposed trump card widget displayed on the card table.
 */
@Composable
fun DeckAndTrumpWidget(
    deckCount: Int,
    trumpCard: PlayingCard?,
    trumpSuit: CardSuit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (trumpCard != null && deckCount > 0) {
                PlayingCardFace(
                    card = trumpCard,
                    isTrump = true,
                    width = 48.dp,
                    height = 70.dp,
                    modifier = Modifier
                        .offset(x = 22.dp)
                        .graphicsLayer { rotationZ = 14f },
                )
            }
            if (deckCount > 0) {
                PlayingCardBack(width = 46.dp, height = 68.dp)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC120D09),
                    border = BorderStroke(1.dp, BrassGold),
                ) {
                    Text(
                        text = deckCount.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(color = BrassGold, fontWeight = FontWeight.ExtraBold),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0x44120D09),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.65f)),
                    modifier = Modifier.width(50.dp).height(66.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = trumpSuit.symbol,
                            fontSize = 26.sp,
                            color = if (trumpSuit.isRed) Color(0xFFFF6B76) else Color(0xFFEAECEF),
                        )
                    }
                }
            }
        }
    }
}
