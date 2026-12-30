package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.LinesHaptic
import com.example.game.LinesViewModel
import com.example.ui.LinesGameScreen
import com.example.ui.LinesSettingsSheet
import com.example.ui.LinesStatsSheet
import com.example.ui.theme.OrbitaTheme
import kotlinx.coroutines.isActive

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            OrbitaTheme {
                RiyadiumApp()
            }
        }
    }
}

private enum class LinesSheet {
    NONE,
    STATS,
    SETTINGS,
}

@Composable
private fun RiyadiumApp(viewModel: LinesViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    var activeSheet by remember { mutableStateOf(LinesSheet.NONE) }

    // Frame clock for smooth pop burst particles & floating score popups
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = (nanos - lastNanos) / 1_000_000_000f
                    viewModel.tickEffects(dt)
                }
                lastNanos = nanos
            }
        }
    }

    // Crisp tactile haptics without requiring VIBRATE permission
    LaunchedEffect(viewModel) {
        viewModel.haptics.collect { kind ->
            val feedback = when (kind) {
                LinesHaptic.LIGHT -> HapticFeedbackType.TextHandleMove
                LinesHaptic.MEDIUM -> HapticFeedbackType.LongPress
                LinesHaptic.HEAVY -> HapticFeedbackType.LongPress
            }
            haptics.performHapticFeedback(feedback)
        }
    }

    LinesGameScreen(
        uiState = uiState,
        onCellTapped = viewModel::onCellTapped,
        onUndoClicked = viewModel::undoLastMove,
        onNewGameClicked = viewModel::startNewGame,
        onToggleSound = viewModel::toggleSound,
        onOpenStats = { activeSheet = LinesSheet.STATS },
        onOpenSettings = { activeSheet = LinesSheet.SETTINGS },
    )

    when (activeSheet) {
        LinesSheet.STATS -> LinesStatsSheet(
            stats = uiState.stats,
            onResetStats = viewModel::resetStats,
            onDismiss = { activeSheet = LinesSheet.NONE },
        )
        LinesSheet.SETTINGS -> LinesSettingsSheet(
            stats = uiState.stats,
            onToggleSound = viewModel::toggleSound,
            onToggleHaptics = viewModel::toggleHaptics,
            onToggleSpawnDots = viewModel::toggleShowSpawnDots,
            onToggleSymbols = viewModel::toggleShowSymbols,
            onSelectColorCount = viewModel::setColorCount,
            onDismiss = { activeSheet = LinesSheet.NONE },
        )
        LinesSheet.NONE -> Unit
    }
}
