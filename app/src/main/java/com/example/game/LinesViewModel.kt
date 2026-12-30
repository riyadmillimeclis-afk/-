package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class LinesHaptic {
    LIGHT,
    MEDIUM,
    HEAVY,
}

class LinesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LinesPreferencesRepository(application)
    val soundEngine = SoundEngine()

    private val _uiState = MutableStateFlow(LinesUiState())
    val uiState: StateFlow<LinesUiState> = _uiState.asStateFlow()

    private val _haptics = MutableSharedFlow<LinesHaptic>(extraBufferCapacity = 8)
    val haptics: SharedFlow<LinesHaptic> = _haptics.asSharedFlow()

    private var board = IntArray(CELL_COUNT)
    private var nextColors: List<Int> = emptyList()
    private var nextSpots: List<GridPos> = emptyList()
    private var activeColorCount = 7
    private var undoSnapshot: UndoSnapshot? = null
    private var initialized = false
    private val random = Random.Default

    private val particles = mutableListOf<BoardParticle>()
    private val shockwaves = mutableListOf<ShockwaveRing>()
    private val popups = mutableListOf<ScorePopup>()
    private val tileWakeGlows = mutableMapOf<GridPos, Pair<Int, Float>>() // pos -> (colorId, alpha)
    private var boardShake = 0f
    private var flashAlpha = 0f
    private var flashColor = androidx.compose.ui.graphics.Color.White
    private var landingCell: GridPos? = null
    private var landingProgress = 1f

    init {
        viewModelScope.launch {
            runCatching {
                repository.statsFlow.collect { stats ->
                    soundEngine.enabled = stats.soundEnabled
                    _uiState.update { it.copy(stats = stats) }
                    if (!initialized) {
                        initialized = true
                        restoreOrStartGame(stats.colorCount)
                    }
                }
            }.onFailure {
                if (!initialized) {
                    initialized = true
                    startNewGameInternal(7, incrementPlayed = false)
                }
            }
        }
    }

    private suspend fun restoreOrStartGame(defaultColors: Int) {
        val saved = repository.loadSavedGame()
        if (saved != null && !saved.isGameOver && saved.board.any { it != 0 }) {
            board = saved.board.copyOf()
            activeColorCount = saved.colorCount
            nextColors = saved.nextColors.ifEmpty {
                LinesEngine.pickRandomColors(SPAWN_COUNT, activeColorCount, random)
            }
            nextSpots = LinesEngine.pickSpawnSpots(board, nextColors.size, saved.nextSpots, random)
            undoSnapshot = null
            _uiState.update {
                it.copy(
                    board = board.toList(),
                    nextColors = nextColors,
                    nextSpots = nextSpots,
                    selectedCell = null,
                    score = saved.score,
                    linesCleared = saved.linesCleared,
                    maxLineInGame = saved.maxLineInGame,
                    activeColorCount = activeColorCount,
                    canUndo = false,
                    isGameOver = false,
                    isNewRecord = false,
                    emptyCount = LinesEngine.emptyCells(board).size,
                )
            }
        } else {
            startNewGameInternal(defaultColors, incrementPlayed = saved == null)
        }
    }

    fun startNewGame() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            startNewGameInternal(_uiState.value.stats.colorCount, incrementPlayed = true)
        }
    }

    private suspend fun startNewGameInternal(colorCount: Int, incrementPlayed: Boolean) {
        val fresh = LinesEngine.createNewGame(colorCount, random)
        board = fresh.board.copyOf()
        nextColors = fresh.nextColors
        nextSpots = fresh.nextSpots
        activeColorCount = fresh.colorCount
        undoSnapshot = null
        particles.clear()
        shockwaves.clear()
        popups.clear()
        tileWakeGlows.clear()
        boardShake = 0f
        flashAlpha = 0f
        landingCell = null
        landingProgress = 1f

        _uiState.update {
            it.copy(
                board = board.toList(),
                nextColors = nextColors,
                nextSpots = nextSpots,
                selectedCell = null,
                score = 0,
                linesCleared = 0,
                maxLineInGame = 0,
                activeColorCount = activeColorCount,
                canUndo = false,
                isGameOver = false,
                isNewRecord = false,
                isBusy = false,
                blockedToastVisible = false,
                emptyCount = LinesEngine.emptyCells(board).size,
                spawningCells = board.indices.filter { idx -> board[idx] != 0 }.map { GridPos.fromIndex(it) }.toSet(),
                spawnProgress = 0f,
                boardShake = 0f,
                flashAlpha = 0f,
                tileWakeGlows = emptyMap(),
                landingCell = null,
                landingProgress = 1f,
                shockwaves = emptyList(),
                particles = emptyList(),
                popups = emptyList(),
            )
        }
        if (incrementPlayed) {
            runCatching { repository.incrementGamesPlayed() }
        }
        persistCurrentState()
        animateSpawn(durationMs = 110L)
    }

    fun onCellTapped(pos: GridPos) {
        val state = _uiState.value
        if (state.isBusy || state.isGameOver) return
        if (!LinesEngine.inBounds(pos.row, pos.col)) return

        val tappedColor = board[pos.index]
        val currentSelection = state.selectedCell

        if (tappedColor != 0) {
            if (currentSelection == pos) {
                // Deselect
                _uiState.update { it.copy(selectedCell = null) }
            } else {
                // Select ball
                soundEngine.playSelect()
                emitHaptic(LinesHaptic.LIGHT)
                _uiState.update { it.copy(selectedCell = pos, blockedToastVisible = false) }
            }
            return
        }

        // Empty cell tapped with a ball selected -> attempt BFS path move
        if (currentSelection == null) return
        val path = LinesEngine.findPath(board, currentSelection, pos)
        if (path.isEmpty()) {
            soundEngine.playBlocked()
            emitHaptic(LinesHaptic.MEDIUM)
            viewModelScope.launch { flashBlocked(pos) }
            return
        }

        viewModelScope.launch { executeMove(currentSelection, pos, path) }
    }

    private suspend fun executeMove(from: GridPos, to: GridPos, path: List<GridPos>) {
        // Snapshot for single-step undo
        undoSnapshot = UndoSnapshot(
            board = board.copyOf(),
            nextColors = nextColors.toList(),
            nextSpots = nextSpots.toList(),
            score = _uiState.value.score,
            linesCleared = _uiState.value.linesCleared,
            maxLineInGame = _uiState.value.maxLineInGame,
        )

        val movingColor = board[from.index]
        board[from.index] = 0

        _uiState.update {
            it.copy(
                isBusy = true,
                selectedCell = null,
                blockedToastVisible = false,
                board = board.toList(),
                movingColorId = movingColor,
                movingPath = path,
                movingProgress = 0f,
            )
        }

        // Silky high-speed comet glide with launch ripple, tile wake lights, and stardust trail!
        soundEngine.playStep()
        val ballColor = BallColor.fromId(movingColor)
        if (ballColor != null) {
            shockwaves.add(
                ShockwaveRing(
                    x = from.col + 0.5f,
                    y = from.row + 0.5f,
                    radius = 0.14f,
                    life = 0.24f,
                    maxLife = 0.24f,
                    color = ballColor.glow,
                ),
            )
            // Launch micro sparks
            repeat(5) {
                val angle = random.nextFloat() * (2f * PI.toFloat())
                val spd = 1.2f + random.nextFloat() * 1.6f
                particles.add(
                    BoardParticle(
                        x = from.col + 0.5f,
                        y = from.row + 0.5f,
                        vx = cos(angle) * spd,
                        vy = sin(angle) * spd,
                        life = 0.28f,
                        maxLife = 0.28f,
                        radius = 0.055f,
                        color = if (it % 2 == 0) androidx.compose.ui.graphics.Color.White else ballColor.highlight,
                        isSpark = true,
                    ),
                )
            }
        }
        tileWakeGlows[from] = movingColor to 0.9f

        val maxSeg = (path.size - 1).coerceAtLeast(1)
        val totalMs = (maxSeg * 18L).coerceIn(85L, 165L)
        val startNanos = System.nanoTime()
        var lastTrailSeg = -1f
        while (true) {
            val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000f
            val rawFrac = (elapsedMs / totalMs).coerceIn(0f, 1f)
            // Smooth fast ease-out quint/cubic blend so launch feels explosive and landing feels silky
            val eased = 1f - (1f - rawFrac) * (1f - rawFrac) * (1f - rawFrac * 0.45f)
            val progress = eased * maxSeg
            val seg = progress.toInt().coerceAtMost(maxSeg - 1)
            val frac = progress - seg
            val curPos = path[seg]
            val nextPos = path[(seg + 1).coerceAtMost(maxSeg)]
            val gx = curPos.col + (nextPos.col - curPos.col) * frac + 0.5f
            val gy = curPos.row + (nextPos.row - curPos.row) * frac + 0.5f

            tileWakeGlows[curPos] = movingColor to 0.85f
            if (progress - lastTrailSeg >= 0.28f && ballColor != null) {
                lastTrailSeg = progress
                repeat(2) {
                    val jitter = (random.nextFloat() - 0.5f) * 0.26f
                    particles.add(
                        BoardParticle(
                            x = gx + jitter,
                            y = gy + (random.nextFloat() - 0.5f) * 0.26f,
                            vx = (random.nextFloat() - 0.5f) * 0.9f,
                            vy = (random.nextFloat() - 0.5f) * 0.9f,
                            life = 0.26f + random.nextFloat() * 0.14f,
                            maxLife = 0.40f,
                            radius = 0.04f + random.nextFloat() * 0.045f,
                            color = if (it == 0) androidx.compose.ui.graphics.Color.White else ballColor.highlight,
                            isSpark = true,
                        ),
                    )
                }
            }

            _uiState.update {
                it.copy(
                    movingProgress = progress,
                    tileWakeGlows = tileWakeGlows.toMap(),
                    particles = particles.toList(),
                    shockwaves = shockwaves.toList(),
                )
            }
            if (rawFrac >= 1f) break
            delay(8L)
        }

        // Crisp landing ripple & soft elastic squish settle
        board[to.index] = movingColor
        tileWakeGlows[to] = movingColor to 1f
        landingCell = to
        landingProgress = 0f
        if (ballColor != null) {
            shockwaves.add(
                ShockwaveRing(
                    x = to.col + 0.5f,
                    y = to.row + 0.5f,
                    radius = 0.20f,
                    life = 0.26f,
                    maxLife = 0.26f,
                    color = ballColor.highlight,
                ),
            )
            repeat(6) {
                val angle = random.nextFloat() * (2f * PI.toFloat())
                val spd = 1.4f + random.nextFloat() * 1.4f
                particles.add(
                    BoardParticle(
                        x = to.col + 0.5f,
                        y = to.row + 0.5f,
                        vx = cos(angle) * spd,
                        vy = sin(angle) * spd,
                        life = 0.24f,
                        maxLife = 0.24f,
                        radius = 0.045f,
                        color = if (it % 2 == 0) ballColor.highlight else ballColor.glow,
                        isSpark = true,
                    ),
                )
            }
        }
        _uiState.update {
            it.copy(
                board = board.toList(),
                movingColorId = 0,
                movingPath = emptyList(),
                movingProgress = 0f,
                landingCell = to,
                landingProgress = 0f,
                tileWakeGlows = tileWakeGlows.toMap(),
                shockwaves = shockwaves.toList(),
                particles = particles.toList(),
                emptyCount = LinesEngine.emptyCells(board).size,
            )
        }

        // Check if player's move created a 5+ line
        val match = LinesEngine.findMatches(board)
        if (match.hasMatches) {
            handleMatchesAndFinishTurn(match)
            // Classic rule: clearing a line skips spawning new balls!
            nextSpots = LinesEngine.pickSpawnSpots(board, nextColors.size, nextSpots, random)
            _uiState.update {
                it.copy(
                    nextSpots = nextSpots,
                    canUndo = undoSnapshot != null,
                    isBusy = false,
                )
            }
            persistCurrentState()
            return
        }

        // No match -> spawn previewed next balls onto empty cells
        val spawnPositions = LinesEngine.pickSpawnSpots(board, nextColors.size, nextSpots, random)
        val spawnedSet = mutableSetOf<GridPos>()
        for (i in spawnPositions.indices) {
            val cell = spawnPositions[i]
            val colorId = nextColors.getOrElse(i) { 1 + random.nextInt(activeColorCount) }
            board[cell.index] = colorId
            spawnedSet.add(cell)
        }

        soundEngine.playSpawn()
        _uiState.update {
            it.copy(
                board = board.toList(),
                spawningCells = spawnedSet,
                spawnProgress = 0f,
                emptyCount = LinesEngine.emptyCells(board).size,
            )
        }
        animateSpawn(durationMs = 90L)

        // Check if spawned balls accidentally formed a 5+ line
        val spawnMatch = LinesEngine.findMatches(board)
        if (spawnMatch.hasMatches) {
            handleMatchesAndFinishTurn(spawnMatch)
        }

        // Prepare next turn's preview colors & spots
        val remainingEmpty = LinesEngine.emptyCells(board)
        if (remainingEmpty.isEmpty()) {
            val finalScore = _uiState.value.score
            val wasNewRecord = finalScore > _uiState.value.stats.bestScore && finalScore > 0
            soundEngine.playGameOver()
            emitHaptic(LinesHaptic.HEAVY)
            _uiState.update {
                it.copy(
                    isGameOver = true,
                    isNewRecord = wasNewRecord,
                    canUndo = false,
                    isBusy = false,
                    nextColors = emptyList(),
                    nextSpots = emptyList(),
                )
            }
            persistCurrentState()
            return
        }

        nextColors = LinesEngine.pickRandomColors(SPAWN_COUNT, activeColorCount, random)
        nextSpots = LinesEngine.pickSpawnSpots(board, nextColors.size.coerceAtMost(remainingEmpty.size), random = random)

        _uiState.update {
            it.copy(
                nextColors = nextColors,
                nextSpots = nextSpots,
                canUndo = undoSnapshot != null,
                isBusy = false,
                emptyCount = remainingEmpty.size,
            )
        }
        persistCurrentState()
    }

    private suspend fun handleMatchesAndFinishTurn(match: MatchResult) {
        val popMap = match.clearedCells.associateWith { board[it.index] }
        soundEngine.playPop(match.maxLineLength)
        emitHaptic(LinesHaptic.HEAVY)

        // Compute center of cleared cells for floating score popup
        val avgCol = match.clearedCells.map { it.col + 0.5f }.average().toFloat()
        val avgRow = match.clearedCells.map { it.row + 0.5f }.average().toFloat()
        val firstColor = popMap.values.firstOrNull()?.let { BallColor.fromId(it)?.glow } ?: androidx.compose.ui.graphics.Color.White
        val firstHighlight = popMap.values.firstOrNull()?.let { BallColor.fromId(it)?.highlight } ?: androidx.compose.ui.graphics.Color.White

        // Trigger dramatic explosion shockwaves, screen recoil, and bright flash!
        spawnExplosionEffects(popMap, avgCol, avgRow, firstColor)
        boardShake = if (match.lineCount > 1 || match.maxLineLength >= 6) 1.3f else 0.95f
        flashAlpha = 0.42f
        flashColor = firstHighlight

        popups.add(
            ScorePopup(
                x = avgCol.coerceIn(1.2f, 7.8f),
                y = avgRow.coerceIn(1.2f, 7.8f),
                life = 0.90f,
                maxLife = 0.90f,
                text = if (match.lineCount > 1) "БУМ! +${match.points}" else "+${match.points}",
                color = firstHighlight,
            ),
        )

        // Clear immediately from board array for logic, animate explosive shatter smoothly
        for (pos in match.clearedCells) {
            board[pos.index] = 0
        }

        val newScore = _uiState.value.score + match.points
        val newLines = _uiState.value.linesCleared + match.lineCount
        val newMaxLine = maxOf(_uiState.value.maxLineInGame, match.maxLineLength)
        val isNewBest = newScore > _uiState.value.stats.bestScore

        _uiState.update {
            it.copy(
                board = board.toList(),
                score = newScore,
                linesCleared = newLines,
                maxLineInGame = newMaxLine,
                isNewRecord = isNewBest || it.isNewRecord,
                poppingCells = popMap,
                popProgress = 0f,
                boardShake = boardShake,
                flashAlpha = flashAlpha,
                flashColor = flashColor,
                shockwaves = shockwaves.toList(),
                emptyCount = LinesEngine.emptyCells(board).size,
                particles = particles.toList(),
                popups = popups.toList(),
            )
        }

        viewModelScope.launch {
            runCatching {
                repository.recordLineClear(
                    linesAdded = match.lineCount,
                    ballsAdded = match.clearedCells.size,
                    maxLine = match.maxLineLength,
                )
            }
        }

        // Fast snappy shatter burst (165ms wall-clock) — particles & shockwaves keep radiating freely!
        val totalMs = 165L
        val startNanos = System.nanoTime()
        while (true) {
            val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000f
            val t = (elapsedMs / totalMs).coerceIn(0f, 1f)
            _uiState.update { it.copy(popProgress = t) }
            if (t >= 1f) break
            delay(8L)
        }

        _uiState.update {
            it.copy(
                poppingCells = emptyMap(),
                popProgress = 0f,
            )
        }
    }

    private fun spawnExplosionEffects(
        popMap: Map<GridPos, Int>,
        centerCol: Float,
        centerRow: Float,
        centerColor: androidx.compose.ui.graphics.Color,
    ) {
        // Big expanding shockwave from the line centroid
        shockwaves.add(
            ShockwaveRing(
                x = centerCol,
                y = centerRow,
                radius = 0.25f,
                life = 0.45f,
                maxLife = 0.45f,
                color = centerColor,
            ),
        )

        for ((pos, colorId) in popMap) {
            val ballColor = BallColor.fromId(colorId) ?: continue
            val cx = pos.col + 0.5f
            val cy = pos.row + 0.5f

            // Local mini shockwave ring on every exploding ball
            shockwaves.add(
                ShockwaveRing(
                    x = cx,
                    y = cy,
                    radius = 0.12f,
                    life = 0.34f,
                    maxLife = 0.34f,
                    color = ballColor.highlight,
                ),
            )

            // Dense firework explosion of 18 spheres & glowing sparks per ball
            repeat(18) { i ->
                val angle = random.nextFloat() * (2f * PI.toFloat())
                val isSpark = i % 3 == 0
                val speed = if (isSpark) 4.2f + random.nextFloat() * 4.5f else 2.2f + random.nextFloat() * 3.8f
                val maxLife = if (isSpark) 0.48f + random.nextFloat() * 0.24f else 0.52f + random.nextFloat() * 0.26f
                particles.add(
                    BoardParticle(
                        x = cx,
                        y = cy,
                        vx = cos(angle) * speed,
                        vy = sin(angle) * speed,
                        life = maxLife,
                        maxLife = maxLife,
                        radius = if (isSpark) 0.055f + random.nextFloat() * 0.045f else 0.08f + random.nextFloat() * 0.09f,
                        color = when {
                            i % 4 == 0 -> androidx.compose.ui.graphics.Color.White
                            i % 4 == 1 -> ballColor.highlight
                            i % 4 == 2 -> ballColor.glow
                            else -> ballColor.base
                        },
                        isSpark = isSpark,
                    ),
                )
            }
        }
    }

    private suspend fun animateSpawn(durationMs: Long) {
        val startNanos = System.nanoTime()
        while (true) {
            val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000f
            val frac = (elapsedMs / durationMs).coerceIn(0f, 1f)
            _uiState.update { it.copy(spawnProgress = frac) }
            if (frac >= 1f) break
            delay(8L)
        }
        _uiState.update {
            it.copy(
                spawningCells = emptySet(),
                spawnProgress = 1f,
            )
        }
    }

    private suspend fun flashBlocked(pos: GridPos) {
        _uiState.update { it.copy(blockedCell = pos, blockedAlpha = 1f, blockedToastVisible = true) }
        delay(150L)
        _uiState.update { it.copy(blockedAlpha = 0.5f) }
        delay(180L)
        _uiState.update { it.copy(blockedCell = null, blockedAlpha = 0f) }
        delay(500L)
        _uiState.update { it.copy(blockedToastVisible = false) }
    }

    fun tickEffects(dt: Float) {
        if (
            particles.isEmpty() &&
            shockwaves.isEmpty() &&
            popups.isEmpty() &&
            tileWakeGlows.isEmpty() &&
            landingCell == null &&
            boardShake <= 0.001f &&
            flashAlpha <= 0.001f
        ) {
            return
        }
        val safeDt = dt.coerceIn(0f, 0.05f)

        boardShake = (boardShake - safeDt * 4.8f).coerceAtLeast(0f)
        flashAlpha = (flashAlpha - safeDt * 2.6f).coerceAtLeast(0f)

        if (landingCell != null) {
            landingProgress += safeDt * 5.8f
            if (landingProgress >= 1f) {
                landingCell = null
                landingProgress = 1f
            }
        }

        val wIt = tileWakeGlows.iterator()
        while (wIt.hasNext()) {
            val entry = wIt.next()
            val nextAlpha = entry.value.second - safeDt * 2.9f
            if (nextAlpha <= 0.01f) {
                wIt.remove()
            } else {
                entry.setValue(entry.value.first to nextAlpha)
            }
        }

        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.life -= safeDt
            if (p.life <= 0f) {
                pIt.remove()
            } else {
                p.x += p.vx * safeDt
                p.y += p.vy * safeDt
                p.vx *= 0.90f
                p.vy *= 0.90f
                if (!p.isSpark) p.vy += safeDt * 3.8f
            }
        }

        val sIt = shockwaves.iterator()
        while (sIt.hasNext()) {
            val s = sIt.next()
            s.life -= safeDt
            if (s.life <= 0f) {
                sIt.remove()
            } else {
                s.radius += safeDt * 4.2f
            }
        }

        val fIt = popups.iterator()
        while (fIt.hasNext()) {
            val f = fIt.next()
            f.life -= safeDt
            f.y -= safeDt * 1.45f
            if (f.life <= 0f) {
                fIt.remove()
            }
        }

        _uiState.update {
            it.copy(
                boardShake = boardShake,
                flashAlpha = flashAlpha,
                tileWakeGlows = tileWakeGlows.toMap(),
                landingCell = landingCell,
                landingProgress = landingProgress,
                shockwaves = shockwaves.toList(),
                particles = particles.toList(),
                popups = popups.toList(),
            )
        }
    }

    fun undoLastMove() {
        val state = _uiState.value
        val snap = undoSnapshot ?: return
        if (state.isBusy || state.isGameOver) return

        board = snap.board.copyOf()
        nextColors = snap.nextColors.toList()
        nextSpots = snap.nextSpots.toList()
        undoSnapshot = null

        soundEngine.playUndo()
        emitHaptic(LinesHaptic.LIGHT)

        _uiState.update {
            it.copy(
                board = board.toList(),
                nextColors = nextColors,
                nextSpots = nextSpots,
                score = snap.score,
                linesCleared = snap.linesCleared,
                maxLineInGame = snap.maxLineInGame,
                selectedCell = null,
                canUndo = false,
                blockedToastVisible = false,
                emptyCount = LinesEngine.emptyCells(board).size,
            )
        }
        persistCurrentState()
    }

    fun toggleSound() {
        val next = !_uiState.value.stats.soundEnabled
        soundEngine.enabled = next
        viewModelScope.launch { repository.setSoundEnabled(next) }
    }

    fun toggleHaptics() {
        val next = !_uiState.value.stats.hapticsEnabled
        viewModelScope.launch { repository.setHapticsEnabled(next) }
    }

    fun toggleShowSpawnDots() {
        val next = !_uiState.value.stats.showSpawnDots
        viewModelScope.launch { repository.setShowSpawnDots(next) }
    }

    fun toggleShowSymbols() {
        val next = !_uiState.value.stats.showSymbols
        viewModelScope.launch { repository.setShowSymbols(next) }
    }

    fun setColorCount(count: Int) {
        viewModelScope.launch { repository.setColorCount(count) }
    }

    fun resetStats() {
        viewModelScope.launch { repository.resetStats() }
    }

    private fun persistCurrentState() {
        val state = _uiState.value
        val snapshot = SavedGameState(
            board = board.copyOf(),
            nextColors = nextColors.toList(),
            nextSpots = nextSpots.toList(),
            score = state.score,
            linesCleared = state.linesCleared,
            maxLineInGame = state.maxLineInGame,
            colorCount = activeColorCount,
            isGameOver = state.isGameOver,
        )
        viewModelScope.launch { runCatching { repository.saveGame(snapshot) } }
    }

    private fun emitHaptic(kind: LinesHaptic) {
        if (_uiState.value.stats.hapticsEnabled) {
            _haptics.tryEmit(kind)
        }
    }
}
