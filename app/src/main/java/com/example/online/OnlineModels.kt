package com.example.online

import androidx.annotation.Keep
import com.example.game.BackgammonVariant
import com.example.game.BoardGameType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class OnlineRoom(
    @DocumentId
    val id: String = "",
    val gameType: String = BoardGameType.CHESS.name,
    val variant: String = BackgammonVariant.SHORT.name,
    val hostUid: String = "",
    val hostName: String = "",
    val guestUid: String = "",
    val guestName: String = "",
    val memberUids: List<String> = emptyList(),
    val status: String = STATUS_WAITING,
    val turnUid: String = "",
    val winnerUid: String = "",
    val moveSeq: Int = 0,
    val lastMoveSummary: String = "",
    val stateData: Map<String, Any?> = emptyMap(),
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null,
) {
    val parsedGameType: BoardGameType
        get() = BoardGameType.entries.firstOrNull { it.name == gameType } ?: BoardGameType.CHESS

    val parsedVariant: BackgammonVariant
        get() = BackgammonVariant.entries.firstOrNull { it.name == variant } ?: BackgammonVariant.SHORT

    fun opponentName(myUid: String): String = when {
        myUid == hostUid -> guestName.ifBlank { "Соперник" }
        else -> hostName.ifBlank { "Соперник" }
    }

    fun isHost(myUid: String): Boolean = myUid == hostUid

    companion object {
        const val STATUS_WAITING = "WAITING"
        const val STATUS_PLAYING = "PLAYING"
        const val STATUS_FINISHED = "FINISHED"
        const val WINNER_DRAW = "DRAW"
    }
}

data class OnlineLobbyState(
    val visibleForGame: BoardGameType? = null,
    val signedInUid: String? = null,
    val signedInName: String = "",
    val authLoading: Boolean = false,
    val busy: Boolean = false,
    val errorMessage: String? = null,
    val openRooms: List<OnlineRoom> = emptyList(),
    val waitingRoom: OnlineRoom? = null,
    val activeRoom: OnlineRoom? = null,
    val selectedBgVariant: BackgammonVariant = BackgammonVariant.SHORT,
)
