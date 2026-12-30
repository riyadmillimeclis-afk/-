package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.game.ClubUiState
import com.example.ui.BackgammonScreen
import com.example.ui.CheckersScreen
import com.example.ui.ChessScreen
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
    fun `main activity launches hub without crashing`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(!activity.isFinishing)
            }
        }
    }

    @Test
    fun `all three game screens render safely`() {
        val uiState = ClubUiState()
        composeTestRule.setContent {
            OrbitaTheme {
                CheckersScreen(uiState, {}, {}, {}, {}, {})
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `chess screen renders safely`() {
        val uiState = ClubUiState()
        composeTestRule.setContent {
            OrbitaTheme {
                ChessScreen(uiState, {}, {}, {}, {}, {}, {}, {})
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `backgammon screen renders safely`() {
        val uiState = ClubUiState()
        composeTestRule.setContent {
            OrbitaTheme {
                BackgammonScreen(uiState, {}, {}, {}, {}, {}, {}, {}, {}, {})
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `long backgammon screen renders safely`() {
        val uiState = ClubUiState(
            bgVariant = com.example.game.BackgammonVariant.LONG,
            backgammon = com.example.game.BackgammonEngine.initialState(com.example.game.BackgammonVariant.LONG),
        )
        composeTestRule.setContent {
            OrbitaTheme {
                BackgammonScreen(uiState, {}, {}, {}, {}, {}, {}, {}, {}, {})
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `durak screen renders safely`() {
        val uiState = ClubUiState()
        composeTestRule.setContent {
            OrbitaTheme {
                com.example.ui.DurakScreen(uiState, {}, {}, {}, {}, {}, {})
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `burkozel screen renders safely`() {
        val uiState = ClubUiState()
        composeTestRule.setContent {
            OrbitaTheme {
                com.example.ui.BurkozelScreen(uiState, {}, {}, {}, {}, {}, {})
            }
        }
        composeTestRule.waitForIdle()
    }
}
