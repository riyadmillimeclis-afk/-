package com.example.online

import android.content.Context
import com.example.R
import com.example.game.BackgammonEngine
import com.example.game.BackgammonVariant
import com.example.game.BoardGameType
import com.example.game.BurkozelEngine
import com.example.game.CheckersEngine
import com.example.game.ChessEngine
import com.example.game.DurakEngine
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class OnlineGameRepository(context: Context) {

    private val appContext = context.applicationContext

    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }

    private val rooms by lazy { db.collection(COLLECTION_ROOMS) }

    fun observeOpenRooms(gameType: BoardGameType): Flow<List<OnlineRoom>> = callbackFlow {
        val query = rooms
            .whereEqualTo("status", OnlineRoom.STATUS_WAITING)
            .whereEqualTo("gameType", gameType.name)
            .limit(25)

        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, COLLECTION_ROOMS)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snapshot?.documents
                ?.mapNotNull { doc -> doc.toOnlineRoom() }
                ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                ?: emptyList()
            trySend(list)
        }
        awaitClose { registration.remove() }
    }

    fun observeRoom(roomId: String): Flow<OnlineRoom?> = callbackFlow {
        val normalized = roomId.trim().uppercase()
        val path = "$COLLECTION_ROOMS/$normalized"
        val registration = rooms.document(normalized).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, path)
                trySend(null)
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                trySend(null)
            } else {
                trySend(snapshot.toOnlineRoom())
            }
        }
        awaitClose { registration.remove() }
    }

    suspend fun createRoom(
        gameType: BoardGameType,
        variant: BackgammonVariant,
        hostUid: String,
        hostName: String,
    ): Result<OnlineRoom> {
        val roomCode = generateRoomCode()
        val path = "$COLLECTION_ROOMS/$roomCode"
        val safeName = hostName.trim().ifBlank { "Игрок 1" }.take(40)
        val initialStateData = buildInitialState(gameType, variant)
        val payload = mapOf(
            "gameType" to gameType.name,
            "variant" to variant.name,
            "hostUid" to hostUid,
            "hostName" to safeName,
            "guestUid" to "",
            "guestName" to "",
            "memberUids" to listOf(hostUid),
            "status" to OnlineRoom.STATUS_WAITING,
            "turnUid" to hostUid,
            "winnerUid" to "",
            "moveSeq" to 0,
            "lastMoveSummary" to "Ожидание соперника",
            "stateData" to initialStateData,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        return try {
            rooms.document(roomCode).set(payload).await()
            Result.success(
                OnlineRoom(
                    id = roomCode,
                    gameType = gameType.name,
                    variant = variant.name,
                    hostUid = hostUid,
                    hostName = safeName,
                    guestUid = "",
                    guestName = "",
                    memberUids = listOf(hostUid),
                    status = OnlineRoom.STATUS_WAITING,
                    turnUid = hostUid,
                    winnerUid = "",
                    moveSeq = 0,
                    lastMoveSummary = "Ожидание соперника",
                    stateData = initialStateData,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(
        rawCode: String,
        guestUid: String,
        guestName: String,
    ): Result<OnlineRoom> {
        val roomCode = rawCode.trim().uppercase()
        if (!ROOM_CODE_REGEX.matches(roomCode)) {
            return Result.failure(IllegalArgumentException("Код комнаты: от 4 до 16 латинских букв и цифр"))
        }
        val path = "$COLLECTION_ROOMS/$roomCode"
        return try {
            val snap = rooms.document(roomCode).get().await()
            val room = snap.toOnlineRoom()
                ?: return Result.failure(IllegalStateException("Комната $roomCode не найдена"))
            if (room.status != OnlineRoom.STATUS_WAITING) {
                return Result.failure(IllegalStateException("Комната уже занята или завершена"))
            }
            if (room.hostUid == guestUid) {
                return Result.failure(IllegalStateException("Нельзя присоединиться к собственной комнате"))
            }
            val safeName = guestName.trim().ifBlank { "Игрок 2" }.take(40)
            val patch = mapOf(
                "guestUid" to guestUid,
                "guestName" to safeName,
                "memberUids" to listOf(room.hostUid, guestUid),
                "status" to OnlineRoom.STATUS_PLAYING,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            rooms.document(roomCode).update(patch).await()
            Result.success(
                room.copy(
                    guestUid = guestUid,
                    guestName = safeName,
                    memberUids = listOf(room.hostUid, guestUid),
                    status = OnlineRoom.STATUS_PLAYING,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitMove(
        roomId: String,
        nextTurnUid: String,
        nextMoveSeq: Int,
        stateData: Map<String, Any>,
        summary: String,
        winnerUid: String = "",
        finished: Boolean = false,
    ): Result<Unit> {
        val path = "$COLLECTION_ROOMS/$roomId"
        val patch = mapOf(
            "turnUid" to nextTurnUid,
            "winnerUid" to winnerUid,
            "status" to if (finished) OnlineRoom.STATUS_FINISHED else OnlineRoom.STATUS_PLAYING,
            "moveSeq" to nextMoveSeq,
            "lastMoveSummary" to summary.take(80),
            "stateData" to stateData,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        return try {
            rooms.document(roomId).update(patch).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resignRoom(
        roomId: String,
        winnerUid: String,
        summary: String = "Соперник сдался",
    ): Result<Unit> {
        val path = "$COLLECTION_ROOMS/$roomId"
        val patch = mapOf(
            "status" to OnlineRoom.STATUS_FINISHED,
            "winnerUid" to winnerUid,
            "lastMoveSummary" to summary.take(80),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        return try {
            rooms.document(roomId).update(patch).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelWaitingRoom(roomId: String): Result<Unit> {
        val path = "$COLLECTION_ROOMS/$roomId"
        return try {
            rooms.document(roomId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun buildInitialState(
        gameType: BoardGameType,
        variant: BackgammonVariant,
    ): Map<String, Any> = when (gameType) {
        BoardGameType.CHECKERS -> GameStateCodec.encodeCheckers(CheckersEngine.initialState())
        BoardGameType.CHESS -> GameStateCodec.encodeChess(ChessEngine.initialState())
        BoardGameType.BACKGAMMON -> GameStateCodec.encodeBackgammon(BackgammonEngine.initialState(variant))
        BoardGameType.DURAK -> {
            // Host starts online Durak so turn order strictly matches turnUid == hostUid
            val fresh = DurakEngine.newGame().copy(
                isPlayerAttacking = true,
                isPlayerTurn = true,
                lastMessage = "Ход создателя комнаты",
            )
            GameStateCodec.encodeDurak(fresh)
        }
        BoardGameType.BURKOZEL -> {
            val fresh = BurkozelEngine.newMatch().copy(
                isPlayerLeading = true,
                isPlayerTurn = true,
                lastMessage = "Ход создателя комнаты",
            )
            GameStateCodec.encodeBurkozel(fresh)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.toOnlineRoom(): OnlineRoom? {
        val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val stateRaw = data["stateData"] as? Map<String, Any?> ?: emptyMap()
        val membersRaw = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return OnlineRoom(
            id = id,
            gameType = data["gameType"] as? String ?: BoardGameType.CHESS.name,
            variant = data["variant"] as? String ?: BackgammonVariant.SHORT.name,
            hostUid = data["hostUid"] as? String ?: "",
            hostName = data["hostName"] as? String ?: "",
            guestUid = data["guestUid"] as? String ?: "",
            guestName = data["guestName"] as? String ?: "",
            memberUids = membersRaw,
            status = data["status"] as? String ?: OnlineRoom.STATUS_WAITING,
            turnUid = data["turnUid"] as? String ?: "",
            winnerUid = data["winnerUid"] as? String ?: "",
            moveSeq = (data["moveSeq"] as? Number)?.toInt() ?: 0,
            lastMoveSummary = data["lastMoveSummary"] as? String ?: "",
            stateData = stateRaw,
            createdAt = data["createdAt"] as? com.google.firebase.Timestamp,
            updatedAt = data["updatedAt"] as? com.google.firebase.Timestamp,
        )
    }

    companion object {
        const val COLLECTION_ROOMS = "online_rooms"
        private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val ROOM_CODE_REGEX = Regex("^[A-Z0-9]{4,16}$")

        fun generateRoomCode(length: Int = 6): String =
            buildString(length) {
                repeat(length) {
                    append(CODE_CHARS[Random.nextInt(CODE_CHARS.length)])
                }
            }
    }
}
