package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.LinesStats
import com.example.ui.theme.CyanComet
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmberCoral
import com.example.ui.theme.MintShield
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SolarGold
import com.example.ui.theme.StarlightWhite
import com.example.ui.theme.VoidMidnight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinesStatsSheet(
    stats: LinesStats,
    onResetStats: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showConfirmReset by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DeepObsidian,
        contentColor = StarlightWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.action_stats),
                style = MaterialTheme.typography.headlineSmall.copy(color = StarlightWhite),
            )
            Spacer(modifier = Modifier.height(2.dp))

            LinesStatRow(stringResource(R.string.label_best), "${stats.bestScore}", SolarGold)
            LinesStatRow(stringResource(R.string.label_max_line), "${stats.maxLineEver}", CyanComet)
            LinesStatRow(stringResource(R.string.label_total_lines), "${stats.totalLines}", MintShield)
            LinesStatRow(stringResource(R.string.label_total_balls), "${stats.totalBalls}", StarlightWhite)
            LinesStatRow(stringResource(R.string.label_games_played), "${stats.gamesPlayed}", StarlightWhite)

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showConfirmReset = true },
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, EmberCoral.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("reset_stats_button"),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = EmberCoral, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.stats_reset), color = EmberCoral)
            }
        }
    }

    if (showConfirmReset) {
        AlertDialog(
            onDismissRequest = { showConfirmReset = false },
            containerColor = SlateSurface,
            title = { Text(stringResource(R.string.stats_reset_title), color = StarlightWhite) },
            text = { Text(stringResource(R.string.stats_reset_body), color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmReset = false
                        onResetStats()
                    },
                ) {
                    Text(stringResource(R.string.stats_reset_confirm), color = EmberCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmReset = false }) {
                    Text(stringResource(R.string.action_cancel), color = StarlightWhite)
                }
            },
        )
    }
}

@Composable
private fun LinesStatRow(label: String, value: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinesSettingsSheet(
    stats: LinesStats,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleSpawnDots: () -> Unit,
    onToggleSymbols: () -> Unit,
    onSelectColorCount: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DeepObsidian,
        contentColor = StarlightWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.action_settings),
                style = MaterialTheme.typography.headlineSmall.copy(color = StarlightWhite),
            )

            // Color count selector
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SlateSurface,
                border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_colors_count),
                        style = MaterialTheme.typography.titleMedium.copy(color = StarlightWhite),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val options = listOf(
                            6 to R.string.settings_colors_6,
                            7 to R.string.settings_colors_7,
                            8 to R.string.settings_colors_8,
                        )
                        for ((count, labelRes) in options) {
                            val selected = stats.colorCount == count
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) CyanComet.copy(alpha = 0.2f) else DeepObsidian,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) CyanComet else SlateOutline.copy(alpha = 0.6f),
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectColorCount(count) }
                                    .testTag("color_count_$count"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (selected) StarlightWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.settings_colors_note),
                        style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                    )
                }
            }

            LinesToggleRow(
                icon = Icons.Rounded.Grain,
                title = stringResource(R.string.settings_show_spawn_dots),
                subtitle = stringResource(R.string.settings_show_spawn_dots_desc),
                checked = stats.showSpawnDots,
                onToggle = onToggleSpawnDots,
                testTag = "toggle_spawn_dots",
            )
            LinesToggleRow(
                icon = Icons.Rounded.Category,
                title = stringResource(R.string.settings_symbols),
                subtitle = stringResource(R.string.settings_symbols_desc),
                checked = stats.showSymbols,
                onToggle = onToggleSymbols,
                testTag = "toggle_symbols",
            )
            LinesToggleRow(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                title = stringResource(R.string.settings_sound),
                subtitle = stringResource(R.string.settings_sound_desc),
                checked = stats.soundEnabled,
                onToggle = onToggleSound,
                testTag = "toggle_sound",
            )
            LinesToggleRow(
                icon = Icons.Rounded.Vibration,
                title = stringResource(R.string.settings_haptics),
                subtitle = stringResource(R.string.settings_haptics_desc),
                checked = stats.hapticsEnabled,
                onToggle = onToggleHaptics,
                testTag = "toggle_haptics",
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SlateSurface,
                border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.settings_rules_title),
                        style = MaterialTheme.typography.titleMedium.copy(color = SolarGold),
                    )
                    Text(
                        text = stringResource(R.string.settings_rules_body),
                        style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                    )
                }
            }
        }
    }
}

@Composable
private fun LinesToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) CyanComet else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall.copy(color = StarlightWhite, fontWeight = FontWeight.SemiBold))
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = VoidMidnight,
                    checkedTrackColor = CyanComet,
                ),
                modifier = Modifier.testTag(testTag),
            )
        }
    }
}
