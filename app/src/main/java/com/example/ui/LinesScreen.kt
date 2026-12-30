package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GridPos
import com.example.game.LinesUiState
import com.example.ui.theme.CyanComet
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmberCoral
import com.example.ui.theme.MintShield
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SolarGold
import com.example.ui.theme.StarlightWhite

private val TabletopTop = Color(0xFF0E1624)
private val TabletopCenter = Color(0xFF152236)
private val TabletopBottom = Color(0xFF0B111B)

@Composable
fun LinesGameScreen(
    uiState: LinesUiState,
    onCellTapped: (GridPos) -> Unit,
    onUndoClicked: () -> Unit,
    onNewGameClicked: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showConfirmNewGame by remember { mutableStateOf(false) }
    val boardDesc = stringResource(R.string.cd_board)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(TabletopCenter, TabletopTop, TabletopBottom),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .widthIn(max = 540.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header bar with branding and quick icon buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 23.sp,
                            letterSpacing = 1.6.sp,
                            color = StarlightWhite,
                        ),
                        maxLines = 1,
                    )
                    Text(
                        text = stringResource(R.string.subtitle_classic),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TopIconAction(
                        icon = if (uiState.stats.soundEnabled) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        tint = if (uiState.stats.soundEnabled) CyanComet else MaterialTheme.colorScheme.onSurfaceVariant,
                        contentDescription = stringResource(R.string.cd_sound),
                        onClick = onToggleSound,
                        testTag = "top_sound_button",
                    )
                    TopIconAction(
                        icon = Icons.Rounded.EmojiEvents,
                        tint = SolarGold,
                        contentDescription = stringResource(R.string.cd_stats),
                        onClick = onOpenStats,
                        testTag = "top_stats_button",
                    )
                    TopIconAction(
                        icon = Icons.Rounded.Settings,
                        tint = StarlightWhite,
                        contentDescription = stringResource(R.string.cd_settings),
                        onClick = onOpenSettings,
                        testTag = "top_settings_button",
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Score / Next Balls / Best Score strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScoreBadgeCard(
                    label = stringResource(R.string.label_score),
                    value = "${uiState.score}",
                    accent = CyanComet,
                    modifier = Modifier.weight(1f),
                )

                // Center upcoming 3 glossy preview spheres
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SlateSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.7f)),
                    modifier = Modifier.weight(1.22f),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.label_next).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 0.8.sp,
                            ),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (uiState.nextColors.isEmpty()) {
                                Spacer(modifier = Modifier.height(26.dp))
                            } else {
                                for (colorId in uiState.nextColors) {
                                    NextBallPreviewSphere(
                                        colorId = colorId,
                                        showSymbol = uiState.stats.showSymbols,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                ScoreBadgeCard(
                    label = stringResource(R.string.label_best),
                    value = "${maxOf(uiState.stats.bestScore, uiState.score)}",
                    accent = SolarGold,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Center interactive 9x9 glossy board
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = boardDesc }
                    .testTag("lines_board"),
                contentAlignment = Alignment.Center,
            ) {
                LinesBoardCanvas(
                    uiState = uiState,
                    onCellTapped = onCellTapped,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Dynamic status / feedback bar
            Box(
                modifier = Modifier.height(34.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (uiState.blockedToastVisible) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = EmberCoral.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, EmberCoral.copy(alpha = 0.7f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, tint = EmberCoral, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.label_no_path),
                                style = MaterialTheme.typography.labelMedium.copy(color = EmberCoral, fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${stringResource(R.string.label_empty)}: ${uiState.emptyCount}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelMedium.copy(color = SlateOutline),
                        )
                        Text(
                            text = "${stringResource(R.string.label_lines)}: ${uiState.linesCleared}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MintShield.copy(alpha = 0.9f),
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Bottom action buttons: Undo & New Game
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onUndoClicked,
                    enabled = uiState.canUndo && !uiState.isBusy && !uiState.isGameOver,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.canUndo && !uiState.isGameOver) CyanComet.copy(alpha = 0.55f) else SlateOutline.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("undo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = stringResource(R.string.cd_undo),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_undo),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = {
                        if (uiState.score > 0 && !uiState.isGameOver) {
                            showConfirmNewGame = true
                        } else {
                            onNewGameClicked()
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SlateSurface,
                        contentColor = StarlightWhite,
                    ),
                    border = BorderStroke(1.dp, SlateOutline),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("new_game_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_new_game),
                        tint = SolarGold,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_new_game),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // Game Over overlay
        AnimatedVisibility(
            visible = uiState.isGameOver,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut(),
        ) {
            GameOverModal(
                uiState = uiState,
                onRetry = onNewGameClicked,
            )
        }
    }

    if (showConfirmNewGame) {
        AlertDialog(
            onDismissRequest = { showConfirmNewGame = false },
            containerColor = SlateSurface,
            title = { Text(stringResource(R.string.confirm_new_game_title), color = StarlightWhite) },
            text = { Text(stringResource(R.string.confirm_new_game_body), color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmNewGame = false
                        onNewGameClicked()
                    },
                ) {
                    Text(stringResource(R.string.action_confirm), color = SolarGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmNewGame = false }) {
                    Text(stringResource(R.string.action_cancel), color = StarlightWhite)
                }
            },
        )
    }
}

@Composable
private fun TopIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = CircleShape,
        color = SlateSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.6f)),
    ) {
        IconButton(onClick = onClick, modifier = Modifier.testTag(testTag)) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun ScoreBadgeCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.7f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.8.sp,
                ),
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = accent,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GameOverModal(
    uiState: LinesUiState,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0F18).copy(alpha = 0.80f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = SlateSurface,
            border = BorderStroke(
                width = 1.5.dp,
                color = if (uiState.isNewRecord) SolarGold else SlateOutline,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 390.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (uiState.isNewRecord) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SolarGold.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, SolarGold),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = SolarGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.label_new_record),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = SolarGold,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                } else {
                    Text(
                        text = stringResource(R.string.label_game_over),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = EmberCoral,
                            letterSpacing = 1.5.sp,
                        ),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                Text(
                    text = "${uiState.score}",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 56.sp,
                        color = StarlightWhite,
                        fontFeatureSettings = "tnum",
                    ),
                )
                Text(
                    text = "${stringResource(R.string.label_best)}: ${maxOf(uiState.stats.bestScore, uiState.score)}",
                    style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                )
                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = DeepObsidian,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("${uiState.linesCleared}", style = MaterialTheme.typography.titleLarge.copy(color = MintShield))
                            Text(stringResource(R.string.label_lines), style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = DeepObsidian,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("${uiState.maxLineInGame}", style = MaterialTheme.typography.titleLarge.copy(color = CyanComet))
                            Text(stringResource(R.string.label_max_line), style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanComet,
                        contentColor = Color(0xFF0B111B),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("retry_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.action_retry),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}
