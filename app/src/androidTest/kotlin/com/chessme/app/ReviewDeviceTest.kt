package com.chessme.app

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chessme.core.database.AppPreferences
import com.chessme.core.database.SavedGameRecord
import com.chessme.core.database.UserJournalRepository
import com.chessme.core.designsystem.theme.ChessMeTheme
import com.chessme.core.engine.*
import com.chessme.feature.analyze.GameReviewScreen
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ReviewDeviceTest {
    @get:Rule val ui = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<ChessMeApplication>()

    private fun open(pgn: String, evaluate: (String) -> EngineAnalysis): Pair<UserJournalRepository, Long> {
        val context = object : ContextWrapper(app) {
            private val dir = File(cacheDir, "review-test-" + System.nanoTime()).apply { mkdirs() }
            override fun getDatabasePath(name: String) = File(dir, name)
            override fun getApplicationContext(): Context = this
        }
        val journal = UserJournalRepository(context)
        val gameId = journal.saveGame(SavedGameRecord(
            createdAtMillis = 1234, whiteName = "White", blackName = "Black", result = "*",
            mode = "IMPORTED", openingName = "", pgn = pgn
        ))
        val engine = object : UciEngine by FallbackAlphaBetaEngine() {
            override suspend fun analyzeOnce(fen: String, config: EngineSearchConfig) = evaluate(fen)
        }
        val container = app.container
        val prefs = AppPreferences(soundEnabled = false, hapticsEnabled = false)
        ui.setContent {
            ChessMeTheme(prefs) {
                GameReviewScreen(gameId, engine, container.contentRepo, journal, container.feedback,
                    container.tts, prefs, onBack = {})
            }
        }
        ui.waitForIdle()
        return journal to gameId
    }

    @Test fun openingOnlyReviewShowsMovesWithoutAnInventedScore() {
        val (journal, id) = open("1. e4 c5 *") { EngineAnalysis(it, lines = listOf(PvLine())) }
        ui.onNodeWithText("Opening moves only").assertExists()
        ui.onNodeWithText("Est. ", substring = true).assertDoesNotExist()
        ui.onNodeWithText("100.0%", substring = true).assertDoesNotExist()
        ui.onNodeWithContentDescription("Game evaluation graph", substring = true).assertDoesNotExist()
        ui.onNodeWithText("Show review summary").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Game evaluation graph", substring = true).assertExists()
        ui.onNodeWithText("Hide review summary").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Game evaluation graph", substring = true).assertDoesNotExist()
        val game = requireNotNull(journal.getSavedGameById(id))
        assertNull(game.whiteAccuracy)
        assertNull(game.blackAccuracy)
    }

    @Test fun interruptedReviewAndAlternativeMateUseThePositionOnScreen() {
        // Black stalemated instead of mating. Both Qg2# and Qh3# win immediately.
        val fen = "8/8/8/8/8/6q1/5k2/7K b - - 0 24"
        var unavailable = true
        val (journal, id) = open("[SetUp \"1\"]\n[FEN \"$fen\"]\n\n24... Qf4 1/2-1/2") {
            if (unavailable || it != fen) EngineAnalysis(it)
            else EngineAnalysis(it, lines = listOf(PvLine(score = EvalScore.Mate(1), pvUci = listOf("g3g2"))))
        }
        ui.onNodeWithText("Retry analysis").assertExists()
        assertNull(journal.getSavedGameById(id)?.reviewJson)
        ui.onNodeWithContentDescription("Next").performScrollTo().performClick()
        ui.onNodeWithContentDescription("f4, black queen", substring = true).assertExists()
        ui.onNodeWithText("24... Qf4").assertExists()
        ui.runOnIdle { unavailable = false }
        ui.onNodeWithText("Retry analysis").performScrollTo().performClick()
        ui.onNodeWithText("Retry 1").performScrollTo().performClick()
        ui.onNodeWithContentDescription("g3, black queen", substring = true).performClick()
        ui.onNodeWithContentDescription("h3, empty", substring = true).performClick()
        ui.onNodeWithText("You found Qh3#", substring = true).assertExists()
        ui.onNodeWithContentDescription("h3, black queen", substring = true).assertExists()
        ui.onNodeWithText("Back to game").performScrollTo().performClick()
        ui.onNodeWithContentDescription("f4, black queen", substring = true).assertExists()
    }
}
