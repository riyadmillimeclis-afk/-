package com.example.online

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BackgammonVariant
import com.example.game.BoardGameType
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
fun OnlineLobbyScreen(
    gameType: BoardGameType,
    lobbyState: OnlineLobbyState,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onSelectBgVariant: (BackgammonVariant) -> Unit,
    onCreateRoom: () -> Unit,
    onJoinByCode: (String) -> Unit,
    onCancelWaitingRoom: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler {
        if (lobbyState.waitingRoom != null) {
            onCancelWaitingRoom()
        } else {
            onBack()
        }
    }

    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }

    val gameTitle = when (gameType) {
        BoardGameType.CHESS -> stringResource(R.string.game_chess)
        BoardGameType.CHECKERS -> stringResource(R.string.game_checkers)
        BoardGameType.BACKGAMMON -> stringResource(R.string.game_backgammon)
        BoardGameType.DURAK -> stringResource(R.string.game_durak)
        BoardGameType.BURKOZEL -> stringResource(R.string.game_burkozel)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(WalnutDark, EspressoBg, Color(0xFF0E0905)))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = WalnutSurface,
                        border = BorderStroke(1.dp, WalnutOutline),
                    ) {
                        IconButton(
                            onClick = {
                                if (lobbyState.waitingRoom != null) onCancelWaitingRoom() else onBack()
                            },
                            modifier = Modifier.testTag("online_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = IvoryText)
                        }
                    }
                    Column {
                        Text(
                            text = "Онлайн · $gameTitle",
                            style = MaterialTheme.typography.titleLarge.copy(color = BrassGold, fontWeight = FontWeight.ExtraBold),
                        )
                        Text(
                            text = "Игра по сети с друзьями",
                            style = MaterialTheme.typography.labelSmall.copy(color = ParchmentMuted),
                        )
                    }
                }

                if (lobbyState.signedInUid != null) {
                    Surface(
                        shape = CircleShape,
                        color = WalnutSurface,
                        border = BorderStroke(1.dp, WalnutOutline),
                    ) {
                        IconButton(
                            onClick = onSignOutClick,
                            modifier = Modifier.testTag("online_sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Выйти", tint = ParchmentMuted)
                        }
                    }
                }
            }

            // Error Banner
            if (!lobbyState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RubyAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, RubyAccent.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = lobbyState.errorMessage,
                        color = IvoryText,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            when {
                // 1) Not signed in -> Google Sign-In gate
                lobbyState.signedInUid == null -> {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = WalnutSurface,
                        border = BorderStroke(1.2.dp, BrassGold.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(WalnutElevated, WalnutSurface)))
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = BrassGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, BrassGold),
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Public, contentDescription = null, tint = BrassGold, modifier = Modifier.size(34.dp))
                                }
                            }
                            Text(
                                text = "Войдите, чтобы играть онлайн",
                                style = MaterialTheme.typography.titleLarge.copy(color = IvoryText, fontWeight = FontWeight.ExtraBold),
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Создавайте приватные комнаты по коду или подключайтесь к открытым играм в реальном времени.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = ParchmentMuted),
                                textAlign = TextAlign.Center,
                            )
                            GoogleSignInButton(
                                isLoading = lobbyState.authLoading,
                                onClick = onSignInClick,
                            )
                        }
                    }
                }

                // 2) Host created a room and waits for opponent
                lobbyState.waitingRoom != null -> {
                    val room = lobbyState.waitingRoom
                    val pulse by rememberInfiniteTransition(label = "wait_pulse").animateFloat(
                        initialValue = 0.45f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                        label = "pulse_alpha",
                    )
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = WalnutSurface,
                        border = BorderStroke(1.2.dp, BrassGold.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = BrassGold,
                                modifier = Modifier.size(48.dp).alpha(pulse),
                            )
                            Text(
                                text = "Ожидание соперника…",
                                style = MaterialTheme.typography.titleLarge.copy(color = IvoryText, fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Отправьте этот код другу:",
                                style = MaterialTheme.typography.bodySmall.copy(color = ParchmentMuted),
                            )
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = EspressoBg,
                                border = BorderStroke(1.5.dp, BrassGold),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        copyToClipboard(context, room.id)
                                    }
                                    .testTag("online_waiting_code_box"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = room.id,
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 4.sp,
                                        color = BrassGold,
                                    )
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Копировать код", tint = BrassGold)
                                }
                            }
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                color = EmeraldAccent,
                                modifier = Modifier.size(28.dp),
                            )
                            OutlinedButton(
                                onClick = onCancelWaitingRoom,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, RubyAccent.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("online_cancel_room_button"),
                            ) {
                                Text("Отменить комнату", color = RubyAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 3) Signed in lobby: Create / Join by code / Live open rooms
                else -> {
                    // Player badge
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WalnutSurface,
                        border = BorderStroke(1.dp, WalnutOutline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Вы вошли как: ${lobbyState.signedInName}",
                                style = MaterialTheme.typography.bodyMedium.copy(color = IvoryText, fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "● В сети",
                                color = EmeraldAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    // Optional Backgammon variant toggle
                    if (gameType == BoardGameType.BACKGAMMON) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BackgammonVariant.entries.forEach { variant ->
                                val selected = lobbyState.selectedBgVariant == variant
                                val label = if (variant == BackgammonVariant.SHORT) "Короткие нарды" else "Длинные нарды"
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) BrassGold.copy(alpha = 0.22f) else WalnutSurface,
                                    border = BorderStroke(1.dp, if (selected) BrassGold else WalnutOutline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectBgVariant(variant) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            color = if (selected) BrassGold else ParchmentMuted,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Create Room CTA
                    Button(
                        onClick = onCreateRoom,
                        enabled = !lobbyState.busy,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = EspressoBg),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("online_create_room_button"),
                    ) {
                        if (lobbyState.busy) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = EspressoBg, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Создать новую комнату", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }

                    // Join by Code row
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = WalnutSurface,
                        border = BorderStroke(1.dp, WalnutOutline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = codeInput,
                                onValueChange = { raw ->
                                    codeInput = raw.uppercase().filter { it.isLetterOrDigit() }.take(8)
                                },
                                label = { Text("Код комнаты", color = ParchmentMuted) },
                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = BrassGold) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BrassGold,
                                    unfocusedBorderColor = WalnutOutline,
                                    focusedTextColor = IvoryText,
                                    unfocusedTextColor = IvoryText,
                                    cursorColor = BrassGold,
                                ),
                                modifier = Modifier.weight(1f).testTag("online_code_input"),
                            )
                            Button(
                                onClick = { onJoinByCode(codeInput) },
                                enabled = !lobbyState.busy && codeInput.length >= 4,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = EspressoBg),
                                modifier = Modifier.height(52.dp).testTag("online_join_code_button"),
                            ) {
                                Text("Войти", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }

                    // Open Rooms list
                    Text(
                        text = "Открытые комнаты (${lobbyState.openRooms.size})",
                        style = MaterialTheme.typography.titleMedium.copy(color = BrassGold, fontWeight = FontWeight.Bold),
                    )

                    if (lobbyState.openRooms.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = WalnutSurface.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, WalnutOutline.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Пока нет открытых комнат.\nСоздайте свою и пригласите друга по коду!",
                                color = ParchmentMuted,
                                textAlign = TextAlign.Center,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(22.dp),
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(lobbyState.openRooms, key = { it.id }) { room ->
                                val isMine = room.hostUid == lobbyState.signedInUid
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = WalnutSurface,
                                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = room.hostName.ifBlank { "Игрок" },
                                                color = IvoryText,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val variantLabel = if (gameType == BoardGameType.BACKGAMMON) {
                                                if (room.parsedVariant == BackgammonVariant.LONG) " · Длинные" else " · Короткие"
                                            } else {
                                                ""
                                            }
                                            Text(
                                                text = "Код: ${room.id}$variantLabel",
                                                color = ParchmentMuted,
                                                fontSize = 12.sp,
                                            )
                                        }
                                        if (!isMine) {
                                            Button(
                                                onClick = { onJoinByCode(room.id) },
                                                enabled = !lobbyState.busy,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = EspressoBg),
                                                modifier = Modifier.height(48.dp),
                                            ) {
                                                Text("Играть", fontWeight = FontWeight.ExtraBold)
                                            }
                                        } else {
                                            Text("Ваша", color = BrassGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OnlineMatchBanner(
    room: OnlineRoom,
    myUid: String,
    onResign: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isMyTurn = room.turnUid == myUid && room.status == OnlineRoom.STATUS_PLAYING
    val opponent = room.opponentName(myUid)
    val statusText = when {
        room.status == OnlineRoom.STATUS_FINISHED -> when (room.winnerUid) {
            myUid -> "Онлайн · Вы победили!"
            OnlineRoom.WINNER_DRAW -> "Онлайн · Ничья"
            else -> "Онлайн · Победа $opponent"
        }
        isMyTurn -> "Ваш ход"
        else -> "Ход $opponent…"
    }
    val statusColor = when {
        room.status == OnlineRoom.STATUS_FINISHED -> BrassGold
        isMyTurn -> EmeraldAccent
        else -> ParchmentMuted
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WalnutDark.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { copyToClipboard(context, room.id) },
            ) {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = BrassGold, modifier = Modifier.size(16.dp))
                Text(
                    text = room.id,
                    color = BrassGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                )
            }

            Text(
                text = statusText,
                color = statusColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp),
            )

            if (room.status == OnlineRoom.STATUS_PLAYING) {
                IconButton(
                    onClick = onResign,
                    modifier = Modifier.size(48.dp).testTag("online_resign_button"),
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = "Сдаться", tint = RubyAccent, modifier = Modifier.size(18.dp))
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("Код комнаты", text))
    Toast.makeText(context, "Код $text скопирован", Toast.LENGTH_SHORT).show()
}
