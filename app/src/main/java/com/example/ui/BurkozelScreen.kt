package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BurkozelEngine
import com.example.game.BurkozelOutcome
import com.example.game.ClubUiState
import com.example.game.PlayingCard
import com.example.ui.theme.BrassGold
import com.example.ui.theme.EspressoBg
import com.example.ui.theme.IvoryText
import com.example.ui.theme.RubyAccent
import com.example.ui.theme.WalnutOutline

@Composable
fun BurkozelScreen(
    uiState: ClubUiState,
    onToggleCard: (PlayingCard) -> Unit,
    onSubmit: () -> Unit,
    onNextDeal: () -> Unit,
    onRestartMatch: () -> Unit,
    onToggleSound: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val state = uiState.burkozel
    val canSubmit = BurkozelEngine.canPlayerSubmit(state)

    val popAnim = remember { Animatable(1f) }
    LaunchedEffect(state.actionSeq) {
        if (state.actionSeq > 0) {
            popAnim.snapTo(if (state.lastActionWasTrickWin) 1.08f else 1.03f)
            popAnim.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1F476E), Color(0xFF122C47), Color(0xFF0A192B)),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .widthIn(max = 580.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GameTopBar(
                title = stringResource(R.string.game_burkozel),
                soundEnabled = uiState.stats.soundEnabled,
                onBack = onBack,
                onToggleSound = onToggleSound,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Authentic deal points (0..120) & penalty score (Козёл: 0..12)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ScorePill(
                    title = "Соперник",
                    pts = state.aiDealPts,
                    penalty = state.aiPenalty,
                    accent = RubyAccent,
                    modifier = Modifier.weight(1f),
                )
                ScorePill(
                    title = "Вы",
                    pts = state.playerDealPts,
                    penalty = state.playerPenalty,
                    accent = BrassGold,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Opponent hand (curved face-down fan)
            OpponentFannedHand(
                cardCount = state.aiHand.size,
                cardWidth = 40.dp,
                cardHeight = 58.dp,
            )

            Spacer(modifier = Modifier.height(8.dp))

            StatusBadge(
                text = state.lastMessage.ifEmpty { "Козырь: ${state.trumpSuit.symbol}" },
                color = if (state.dealBanner != null) BrassGold else if (state.isPlayerTurn) BrassGold else IvoryText.copy(alpha = 0.8f),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Royal sapphire velvet playing table
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0x40051120),
                border = BorderStroke(1.5.dp, BrassGold.copy(alpha = 0.50f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .scale(popAnim.value),
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    Text(
                        text = "Riyad Games",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = BrassGold.copy(alpha = 0.25f),
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )

                    DeckAndTrumpWidget(
                        deckCount = state.deck.size,
                        trumpCard = state.trumpCard,
                        trumpSuit = state.trumpSuit,
                        modifier = Modifier.align(Alignment.TopStart),
                    )

                    // Active trick attack cards
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        for (card in state.tableAttack) {
                            PlayingCardFace(
                                card = card,
                                isTrump = card.suit == state.trumpSuit,
                                width = 62.dp,
                                height = 88.dp,
                            )
                        }
                    }

                    // Deal summary overlay banner
                    if (state.dealBanner != null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xEE101C2C),
                            border = BorderStroke(1.5.dp, BrassGold),
                            modifier = Modifier.align(Alignment.Center),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            ) {
                                Text(
                                    text = if (state.outcome == BurkozelOutcome.PLAYER_WON_MATCH) "ПОБЕДА!" else if (state.outcome == BurkozelOutcome.AI_WON_MATCH) "КОНЕЦ МАТЧА" else "ИТОГ СДАЧИ",
                                    style = MaterialTheme.typography.titleMedium.copy(color = BrassGold, fontWeight = FontWeight.ExtraBold),
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = state.dealBanner,
                                    style = MaterialTheme.typography.bodyMedium.copy(color = IvoryText),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary action bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    state.dealBanner != null && state.outcome == BurkozelOutcome.ONGOING -> {
                        Button(
                            onClick = onNextDeal,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = EspressoBg),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("burkozel_next_deal"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_next_deal), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    state.outcome != BurkozelOutcome.ONGOING -> {
                        Button(
                            onClick = onRestartMatch,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = EspressoBg),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("burkozel_restart"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_play_again), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    else -> {
                        val btnText = if (state.isPlayerLeading) {
                            if (state.selectedIds.isEmpty()) stringResource(R.string.action_pick_cards) else "Сходить (${state.selectedIds.size})"
                        } else {
                            "Ответить (${state.selectedIds.size}/${state.tableAttack.size})"
                        }
                        Button(
                            onClick = onSubmit,
                            enabled = canSubmit,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = EspressoBg),
                            modifier = Modifier.weight(1f).height(50.dp).testTag("burkozel_submit_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(btnText, fontWeight = FontWeight.ExtraBold)
                        }
                        OutlinedButton(
                            onClick = onRestartMatch,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, WalnutOutline),
                            modifier = Modifier.height(50.dp).testTag("burkozel_new_button"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_new_game), tint = BrassGold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Player's 4-card curved fanned hand (`веер в руке`)
            FannedCardHand(
                cards = state.playerHand,
                trumpSuit = state.trumpSuit,
                cardWidth = 74.dp,
                cardHeight = 108.dp,
                isCardSelected = { card -> card.id in state.selectedIds },
                isCardEnabled = { _ -> state.isPlayerTurn && state.dealBanner == null },
                onCardClick = onToggleCard,
            )
        }
    }
}

@Composable
private fun ScorePill(
    title: String,
    pts: Int,
    penalty: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xAA0C1929),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.labelSmall.copy(color = IvoryText.copy(alpha = 0.7f)))
                Text("Штраф: $penalty / 12", style = MaterialTheme.typography.labelMedium.copy(color = accent, fontWeight = FontWeight.Bold))
            }
            Text("$pts", style = MaterialTheme.typography.titleLarge.copy(color = BrassGold, fontWeight = FontWeight.ExtraBold))
        }
    }
}
