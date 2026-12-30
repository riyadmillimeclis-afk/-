package com.example

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.game.CELL_COUNT
import com.example.game.GridPos
import com.example.game.LinesUiState
import com.example.ui.LinesBoardCanvas
import com.example.ui.NextBallPreviewSphere
import com.example.ui.theme.OrbitaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `main activity launches without crashing`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(!activity.isFinishing)
            }
        }
    }

    @Test
    fun `board canvas renders spawn progress zero without radial gradient crash`() {
        val board = MutableList(CELL_COUNT) { 0 }.apply {
            this[GridPos(0, 0).index] = 1
            this[GridPos(1, 2).index] = 2
            this[GridPos(4, 4).index] = 3
            this[GridPos(7, 8).index] = 4
        }
        val state = LinesUiState(
            board = board,
            nextColors = listOf(1, 2, 3),
            nextSpots = listOf(GridPos(2, 2), GridPos(3, 3), GridPos(5, 5)),
            selectedCell = GridPos(4, 4),
            spawningCells = setOf(GridPos(0, 0), GridPos(1, 2)),
            spawnProgress = 0f,
            poppingCells = mapOf(GridPos(7, 8) to 4),
            popProgress = 1f,
            movingColorId = 5,
            movingPath = listOf(GridPos(0, 1), GridPos(0, 2), GridPos(1, 2)),
            movingProgress = 0.5f,
        )

        composeTestRule.setContent {
            OrbitaTheme {
                LinesBoardCanvas(
                    uiState = state,
                    onCellTapped = {},
                    modifier = Modifier.size(360.dp),
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `next ball preview renders safely`() {
        composeTestRule.setContent {
            OrbitaTheme {
                NextBallPreviewSphere(
                    colorId = 1,
                    showSymbol = true,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        composeTestRule.waitForIdle()
    }
}
