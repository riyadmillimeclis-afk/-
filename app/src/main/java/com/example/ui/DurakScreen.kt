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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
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
import com.example.game.ClubUiState
import com.example.game.DurakEngine
import com.example.game.DurakOutcome
import com.example.game.PlayingCard
import com.example.ui.theme.BrassGold
import com.example.ui.theme.EspressoBg
import com.example.ui.theme.IvoryText
import com.example.ui.theme.RubyAccent
import com.example.ui.theme.WalnutDark
import com.example.ui.theme.WalnutOutline
import com.example.ui.theme.WalnutSurface

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DurakScreen(
    uiState: ClubUiState,
    onPlayCard: (PlayingCard) -> Unit,
    onTake: () -> Unit,
    onBito: () -> Unit,
    onRestart: () -> Unit,
    onToggleSound: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val state = uiState.durak
    val legalIds = remember(state) { DurakEngine.legalPlayerCards(state) }

    // Punchy pop scale when a card hits/beats on the table
    val popAnim = remember { Animatable(1f) }
    LaunchedEffect(state.actionSeq) {
        if (state.actionSeq > 0) {
            popAnim.snapTo(if (state.lastActionWasCapture) 1.07f else 1.03f)
            popAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1A5E46), Color(0xFF0E392A), Color(0xFF091D16)),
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
                title = stringResource(R.string.game_durak),
                soundEnabled = uiState.stats.soundEnabled,
                onBack = onBack,
                onToggleSound = onToggleSound,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Opponent hand (curved face-down fan) + count
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OpponentFannedHand(
                    cardCount = state.aiHand.size,
                    cardWidth = 38.dp,
                    cardHeight = 56.dp,
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xAA0C1E17),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.65f)),
                ) {
                    Text(
                        text = "Соперник: ${state.aiHand.size}",
                        style = MaterialTheme.typography.labelLarge.copy(color = IvoryText, fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Status badge
            val badgeColor = when (state.outcome) {
                DurakOutcome.PLAYER_WON -> BrassGold
                DurakOutcome.AI_WON -> RubyAccent
                DurakOutcome.DRAW -> BrassGold
                DurakOutcome.ONGOING -> if (state.isPlayerTurn) BrassGold else IvoryText.copy(alpha = 0.8f)
            }
            StatusBadge(state.lastMessage.ifEmpty { "Козырь: ${state.trumpSuit.symbol}" }, badgeColor)

            Spacer(modifier = Modifier.height(10.dp))

            // Deck + trump card on left + central emerald playing table
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0x3D041710),
                border = BorderStroke(1.5.dp, BrassGold.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .scale(popAnim.value),
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    // Subtle Riyad Games watermark on velvet
                    Text(
                        text = "Riyad Games",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = BrassGold.copy(alpha = 0.25f),
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )

                    // Deck & trump widget at top-left
                    DeckAndTrumpWidget(
                        deckCount = state.deck.size,
                        trumpCard = state.trumpCard,
                        trumpSuit = state.trumpSuit,
                        modifier = Modifier.align(Alignment.TopStart),
                    )

                    // Bouts (attack + covering defense card) in center
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 34.dp),
                    ) {
                        for (bout in state.table) {
                            Box(modifier = Modifier.width(68.dp).height(94.dp)) {
                                PlayingCardFace(
                                    card = bout.attack,
                                    isTrump = bout.attack.suit == state.trumpSuit,
                                    width = 56.dp,
                                    height = 80.dp,
                                )
                                if (bout.defense != null) {
                                    PlayingCardFace(
                                        card = bout.defense,
                                        isTrump = bout.defense.suit == state.trumpSuit,
                                        width = 56.dp,
                                        height = 80.dp,
                                        modifier = Modifier.offset(x = 12.dp, y = 14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary action strip (Бито / Взять / Новая партия)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    state.outcome != DurakOutcome.ONGOING -> {
                        Button(
                            onClick = onRestart,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = EspressoBg),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("durak_restart_button"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_play_again), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    state.isPlayerAttacking && state.table.isNotEmpty() && state.uncoveredCount == 0 && state.isPlayerTurn -> {
                        Button(
                            onClick = onBito,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = EspressoBg),
                            modifier = Modifier.weight(1f).height(50.dp).testTag("durak_bito_button"),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_bito), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    !state.isPlayerAttacking && state.uncoveredCount > 0 && state.isPlayerTurn -> {
                        Button(
                            onClick = onTake,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RubyAccent, contentColor = Color.White),
                            modifier = Modifier.weight(1f).height(50.dp).testTag("durak_take_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_take_cards), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                if (state.outcome == DurakOutcome.ONGOING) {
                    OutlinedButton(
                        onClick = onRestart,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, WalnutOutline),
                        modifier = Modifier.height(50.dp).testTag("durak_new_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_new_game), tint = BrassGold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Player's curved fanned hand (`веер в руке`)
            FannedCardHand(
                cards = state.playerHand,
                trumpSuit = state.trumpSuit,
                cardWidth = 68.dp,
                cardHeight = 98.dp,
                isCardSelected = { card -> card.id in legalIds && state.isPlayerTurn && state.table.isNotEmpty() && !state.isPlayerAttacking },
                isCardEnabled = { card -> card.id in legalIds },
                onCardClick = { card -> if (card.id in legalIds) onPlayCard(card) },
            )
        }
    }
}
