package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.BoardGameType
import com.example.game.BoardTheme
import com.example.game.ChessPieceType
import com.example.game.ClubStats
import com.example.game.ClubUiState
import com.example.game.Difficulty
import com.example.game.GameMode
import com.example.game.Side
import com.example.ui.theme.BrassGold
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EspressoBg
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.RubyAccent
import com.example.ui.theme.WalnutDark
import com.example.ui.theme.WalnutElevated
import com.example.ui.theme.WalnutOutline
import com.example.ui.theme.WalnutSurface

@Composable
fun BoardHubScreen(
    uiState: ClubUiState,
    onSelectGame: (BoardGameType) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(WalnutDark, EspressoBg, Color(0xFF100A06))),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Luxury Club Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            color = BrassGold,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.8.sp,
                        ),
                    )
                    Text(
                        text = stringResource(R.string.club_subtitle),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = ParchmentMuted,
                            letterSpacing = 1.6.sp,
                        ),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = WalnutSurface,
                        border = BorderStroke(1.dp, WalnutOutline),
                    ) {
                        IconButton(onClick = onOpenStats, modifier = Modifier.testTag("hub_stats_button")) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = stringResource(R.string.cd_stats), tint = BrassGold)
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = WalnutSurface,
                        border = BorderStroke(1.dp, WalnutOutline),
                    ) {
                        IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("hub_settings_button")) {
                            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.cd_settings), tint = IvoryText)
                        }
                    }
                }
            }

            // Hero tabletop banner image (Coil AsyncImage with LocalInspectionMode placeholder)
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_club_hero_1798626276989)
            } else {
                null
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 8.5f)
                    .clip(RoundedCornerShape(24.dp)),
            ) {
                AsyncImage(
                    model = R.drawable.img_club_hero_1798626276989,
                    contentDescription = stringResource(R.string.club_subtitle),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xD8150D08), Color(0x66150D08), Color.Transparent),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 20.dp),
                ) {
                    Text(
                        text = "5 классик\nв одном клубе",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = IvoryText,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 26.sp,
                        ),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Шахматы · Шашки · Нарды · Дурак · Буркозёл",
                        style = MaterialTheme.typography.labelMedium.copy(color = BrassGold),
                    )
                }
            }

            // Mode switcher (VS AI / 2 Players / Online)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectorChip(
                    label = stringResource(R.string.mode_ai),
                    selected = uiState.mode == GameMode.VS_AI,
                    onClick = { onSelectMode(GameMode.VS_AI) },
                    modifier = Modifier.weight(1f).testTag("mode_ai_chip"),
                )
                SelectorChip(
                    label = stringResource(R.string.mode_pvp),
                    selected = uiState.mode == GameMode.VS_HUMAN,
                    onClick = { onSelectMode(GameMode.VS_HUMAN) },
                    modifier = Modifier.weight(1f).testTag("mode_pvp_chip"),
                )
                SelectorChip(
                    label = stringResource(R.string.mode_online),
                    selected = uiState.mode == GameMode.ONLINE,
                    onClick = { onSelectMode(GameMode.ONLINE) },
                    modifier = Modifier.weight(1f).testTag("mode_online_chip"),
                )
            }

            // Difficulty row when playing against AI
            if (uiState.mode == GameMode.VS_AI) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Difficulty.entries.forEach { diff ->
                        val label = when (diff) {
                            Difficulty.EASY -> R.string.diff_easy
                            Difficulty.MEDIUM -> R.string.diff_medium
                            Difficulty.HARD -> R.string.diff_hard
                        }
                        SelectorChip(
                            label = stringResource(label),
                            selected = uiState.difficulty == diff,
                            onClick = { onSelectDifficulty(diff) },
                            modifier = Modifier.weight(1f).testTag("diff_${diff.name.lowercase()}"),
                        )
                    }
                }
            }

            // Three glossy game cards
            GameClubCard(
                type = BoardGameType.CHESS,
                title = stringResource(R.string.game_chess),
                subtitle = stringResource(R.string.game_chess_desc),
                wins = uiState.stats.winsFor(BoardGameType.CHESS),
                games = uiState.stats.gamesFor(BoardGameType.CHESS),
                accent = BrassGold,
                onClick = { onSelectGame(BoardGameType.CHESS) },
                testTag = "card_chess",
            )
            GameClubCard(
                type = BoardGameType.CHECKERS,
                title = stringResource(R.string.game_checkers),
                subtitle = stringResource(R.string.game_checkers_desc),
                wins = uiState.stats.winsFor(BoardGameType.CHECKERS),
                games = uiState.stats.gamesFor(BoardGameType.CHECKERS),
                accent = RubyAccent,
                onClick = { onSelectGame(BoardGameType.CHECKERS) },
                testTag = "card_checkers",
            )
            GameClubCard(
                type = BoardGameType.BACKGAMMON,
                title = stringResource(R.string.game_backgammon),
                subtitle = stringResource(R.string.game_backgammon_desc),
                wins = uiState.stats.winsFor(BoardGameType.BACKGAMMON),
                games = uiState.stats.gamesFor(BoardGameType.BACKGAMMON),
                accent = EmeraldAccent,
                onClick = { onSelectGame(BoardGameType.BACKGAMMON) },
                testTag = "card_backgammon",
            )
            GameClubCard(
                type = BoardGameType.DURAK,
                title = stringResource(R.string.game_durak),
                subtitle = stringResource(R.string.game_durak_desc),
                wins = uiState.stats.winsFor(BoardGameType.DURAK),
                games = uiState.stats.gamesFor(BoardGameType.DURAK),
                accent = Color(0xFF4ADE80),
                onClick = { onSelectGame(BoardGameType.DURAK) },
                testTag = "card_durak",
            )
            GameClubCard(
                type = BoardGameType.BURKOZEL,
                title = stringResource(R.string.game_burkozel),
                subtitle = stringResource(R.string.game_burkozel_desc),
                wins = uiState.stats.winsFor(BoardGameType.BURKOZEL),
                games = uiState.stats.gamesFor(BoardGameType.BURKOZEL),
                accent = Color(0xFF60A5FA),
                onClick = { onSelectGame(BoardGameType.BURKOZEL) },
                testTag = "card_burkozel",
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SelectorChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) BrassGold.copy(alpha = 0.22f) else WalnutSurface,
        border = BorderStroke(1.dp, if (selected) BrassGold else WalnutOutline.copy(alpha = 0.65f)),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (selected) BrassGold else ParchmentMuted,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                    fontSize = 13.sp,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GameClubCard(
    type: BoardGameType,
    title: String,
    subtitle: String,
    wins: Int,
    games: Int,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = WalnutSurface,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.50f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(WalnutElevated, WalnutSurface)))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Custom mini 3D Canvas preview badge
            Box(
                modifier = Modifier
                    .size(70.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(WalnutDark),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                    val w = size.width
                    val h = size.height
                    when (type) {
                        BoardGameType.CHESS -> {
                            drawRect(Color(0xFFE8CE9F), Offset.Zero, Size(w * 0.5f, h * 0.5f))
                            drawRect(Color(0xFF7B4A2B), Offset(w * 0.5f, 0f), Size(w * 0.5f, h * 0.5f))
                            drawRect(Color(0xFF7B4A2B), Offset(0f, h * 0.5f), Size(w * 0.5f, h * 0.5f))
                            drawRect(Color(0xFFE8CE9F), Offset(w * 0.5f, h * 0.5f), Size(w * 0.5f, h * 0.5f))
                            drawChessPiece3D(
                                type = ChessPieceType.KNIGHT,
                                side = Side.WHITE,
                                center = Offset(w * 0.5f, h * 0.54f),
                                cellSize = w * 0.92f,
                            )
                        }
                        BoardGameType.CHECKERS -> {
                            drawCheckerPiece3D(Offset(w * 0.36f, h * 0.62f), w * 0.28f, Side.BLACK, isKing = false)
                            drawCheckerPiece3D(Offset(w * 0.60f, h * 0.38f), w * 0.30f, Side.WHITE, isKing = true)
                        }
                        BoardGameType.BACKGAMMON -> {
                            val p1 = Path().apply { moveTo(0f, h); lineTo(w * 0.45f, h); lineTo(w * 0.22f, h * 0.15f); close() }
                            val p2 = Path().apply { moveTo(w * 0.5f, h); lineTo(w, h); lineTo(w * 0.75f, h * 0.15f); close() }
                            drawPath(p1, Color(0xFF7A3B1E))
                            drawPath(p2, Color(0xFFF6E7CE))
                            drawDice3D(5, Offset(w * 0.12f, h * 0.18f), w * 0.40f)
                            drawDice3D(6, Offset(w * 0.48f, h * 0.42f), w * 0.40f)
                        }
                        BoardGameType.DURAK -> {
                            // Mini fanned crimson/ivory playing cards
                            drawRoundRect(
                                color = Color(0xFF8C2031),
                                topLeft = Offset(w * 0.10f, h * 0.16f),
                                size = Size(w * 0.46f, h * 0.68f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f),
                            )
                            drawRoundRect(
                                color = Color(0xFFFFFCF3),
                                topLeft = Offset(w * 0.40f, h * 0.12f),
                                size = Size(w * 0.48f, h * 0.72f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f),
                            )
                            drawCircle(Color(0xFFC81E2B), radius = w * 0.10f, center = Offset(w * 0.64f, h * 0.48f))
                        }
                        BoardGameType.BURKOZEL -> {
                            // Mini sapphire & gold card pair
                            drawRoundRect(
                                color = Color(0xFF1D4E89),
                                topLeft = Offset(w * 0.10f, h * 0.18f),
                                size = Size(w * 0.46f, h * 0.66f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f),
                            )
                            drawRoundRect(
                                color = Color(0xFFFFFCF3),
                                topLeft = Offset(w * 0.38f, h * 0.12f),
                                size = Size(w * 0.50f, h * 0.72f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f),
                            )
                            drawCircle(Color(0xFF1A1D24), radius = w * 0.10f, center = Offset(w * 0.63f, h * 0.48f))
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(color = IvoryText, fontWeight = FontWeight.ExtraBold),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = ParchmentMuted),
                )
                if (games > 0) {
                    Text(
                        text = "${stringResource(R.string.label_wins)}: $wins / $games",
                        style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold),
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, accent),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardSettingsSheet(
    stats: ClubStats,
    onSelectTheme: (BoardTheme) -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleHints: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WalnutDark,
        contentColor = IvoryText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.action_settings), style = MaterialTheme.typography.headlineSmall.copy(color = BrassGold))

            Text(stringResource(R.string.label_board_theme), style = MaterialTheme.typography.titleSmall.copy(color = IvoryText))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BoardTheme.entries.forEach { t ->
                    val label = when (t) {
                        BoardTheme.WALNUT -> R.string.theme_walnut
                        BoardTheme.EMERALD -> R.string.theme_emerald
                        BoardTheme.MARBLE -> R.string.theme_marble
                    }
                    SelectorChip(
                        label = stringResource(label),
                        selected = stats.theme == t,
                        onClick = { onSelectTheme(t) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            ClubToggleRow(stringResource(R.string.settings_sound), stats.soundEnabled, onToggleSound)
            ClubToggleRow(stringResource(R.string.settings_haptics), stats.hapticsEnabled, onToggleHaptics)
            ClubToggleRow(stringResource(R.string.settings_hints), stats.showHints, onToggleHints)
        }
    }
}

@Composable
private fun ClubToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(color = IvoryText))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedThumbColor = EspressoBg, checkedTrackColor = BrassGold),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardStatsSheet(
    stats: ClubStats,
    onResetStats: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WalnutDark,
        contentColor = IvoryText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.action_stats), style = MaterialTheme.typography.headlineSmall.copy(color = BrassGold))
            StatsCardRow(stringResource(R.string.game_chess), stats.chessWins, stats.chessGames, BrassGold)
            StatsCardRow(stringResource(R.string.game_checkers), stats.checkersWins, stats.checkersGames, RubyAccent)
            StatsCardRow(stringResource(R.string.game_backgammon), stats.backgammonWins, stats.backgammonGames, EmeraldAccent)
            StatsCardRow(stringResource(R.string.game_durak), stats.durakWins, stats.durakGames, Color(0xFF4ADE80))
            StatsCardRow(stringResource(R.string.game_burkozel), stats.burkozelWins, stats.burkozelGames, Color(0xFF60A5FA))
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onResetStats,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, RubyAccent.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = RubyAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.stats_reset), color = RubyAccent)
            }
        }
    }
}

@Composable
private fun StatsCardRow(title: String, wins: Int, games: Int, accent: Color) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = WalnutSurface,
        border = BorderStroke(1.dp, WalnutOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(color = IvoryText))
            Text(
                text = "${stringResource(R.string.label_wins)}: $wins / $games",
                style = MaterialTheme.typography.titleSmall.copy(color = accent, fontWeight = FontWeight.Bold),
            )
        }
    }
}
