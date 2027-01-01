package com.chessme.app

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chessme.core.chess.Position
import com.chessme.core.database.*
import com.chessme.core.engine.EngineSearchConfig
import com.chessme.core.engine.EvalScore
import com.chessme.core.engine.StockfishProcessEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipFile

@RunWith(AndroidJUnit4::class)
class AcademyDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<ChessMeApplication>()
    private val content get() = app.container.contentRepo
    // Give each test journal its own directory. Do not alter a user's real training data.
    private fun isolated(): Context = object : ContextWrapper(app) {
        private val dir = File(cacheDir,"journal-test-"+System.nanoTime()).apply { mkdirs() }
        override fun getDatabasePath(name: String): File = File(dir,name)
        override fun getApplicationContext(): Context = this
    }

    @Test fun loadedContentAndActualSquareExercises() {
        assertEquals(60,content.getAllLessons().count { it.masterclass?.drills?.size == 3 })
        assertEquals(52,content.getCourses().sumOf { content.getOpeningChapters(it.id).size })
        assertEquals(3865,content.searchEcoOpenings(limit = 5000).size)
        assertEquals(16,content.getPlacementQuestions().size)
        assertEquals(48,(0..5).sumOf { content.getTierExam(it).size })
        val puzzles = content.getPuzzles(limit = 6000)
        assertEquals(5500,puzzles.size)
        assertEquals(11,puzzles.count { it.alternatives.isNotEmpty() })
        assertEquals(5,content.knightRoutes().size)
        for (set in content.getWoodpeckerSets()) {
            val cycle = content.getFreshRecallPuzzles(set.themes, (set.minRating+set.maxRating)/2,
                limit=set.count, minRating=set.minRating, maxRating=set.maxRating)
            assertEquals(set.count,cycle.size)
            assertTrue(cycle.all { p -> p.themes.any { it in set.themes } && p.rating in set.minRating..set.maxRating })
        }
        for (question in content.visionTasks(false) + content.visionTasks(true)) {
            var board = Position.fromFen(question.fen).getOrThrow()
            if (question.kind == "block") assertNull(board.findLegalUciMove("c8g4"))
            if (question.kind == "pin") assertNotNull(board.findLegalUciMove("c8g4"))
            for (u in question.movesUci) board = board.makeMove(requireNotNull(board.findLegalUciMove(u)))
            if (question.kind in listOf("mate","finish")) assertTrue(board.isInCheck() && board.legalMoves().isEmpty())
        }
    }

    @Test fun journalRoundTripAndSessionResume() {
        val ctx=isolated()
        val j=UserJournalRepository(ctx)
        val lessons=content.getAllLessons()
        val before=j.getUserStats(lessons)
        assertEquals(5,j.getDueDrillCount())
        j.savePlacementResult(4,1840)
        assertEquals(before.localPlayElo,j.getUserStats(lessons).localPlayElo)
        assertEquals(before.puzzleRating,j.getUserStats(lessons).puzzleRating)
        j.saveLessonProgress("t0_04",5,true)
        j.recordVisionDrill("threats",4)
        j.recordWoodpeckerCycle("wp_foundations",100,95)
        j.saveTierExamResult(2,7,8)
        j.saveOpeningChapterProgress("london_ch1","london_system",true,2)
        j.saveGame(SavedGameRecord(createdAtMillis=1234,whiteName="Test",blackName="Opponent",result="*",mode="BOT",openingName="",pgn="1. e4 *"))
        val q=StudyPlanner.plan(content,j,"Test",false).copy(help=1)
        j.saveSession("daily",q)
        val restored=UserJournalRepository(ctx).loadSession("daily")!!
        assertEquals(q,restored)
        var s=q
        while (!s.solved) s=s.play(s.board().findLegalUciMove(s.current!!.drill.solutionUci[s.ply])!!)
        j.saveSession("daily",s)
        j.saveSession("daily",s)
        assertEquals(1,j.practiceHistory().getValue(s.current!!.id).assisted)
        val prefs=AppPreferences(profileName="Test",soundEnabled=false,hatchedDarkSquares=true)
        val backup=j.exportBackupJson(prefs,lessons)
        val stream=java.io.ByteArrayOutputStream()
        j.writeBackup(stream, prefs, lessons)
        val fromFile=UserJournalRepository(isolated())
        assertEquals(prefs,fromFile.restoreBackup(fromFile.readBackup(stream.toByteArray().inputStream())))
        assertEquals(s,fromFile.loadSession("daily"))
        assertEquals(1,fromFile.getSavedGames().size)
        assertTrue(runCatching { fromFile.readBackup(byteArrayOf(1,2,3).inputStream()) }.isFailure)
        assertEquals(s,fromFile.loadSession("daily"))
        val k=UserJournalRepository(isolated())
        assertEquals(prefs,k.importBackupJson(backup).getOrThrow())
        assertEquals(j.getUserStats(lessons),k.getUserStats(lessons))
        assertEquals(j.getRepertoireMoves().map { it.moveSan }.sorted(), k.getRepertoireMoves().map { it.moveSan }.sorted())
        assertEquals(j.getLessonProgressMap(),k.getLessonProgressMap())
        assertEquals(j.getCompletedOpeningChapterIds(),k.getCompletedOpeningChapterIds())
        assertEquals(j.getTierExamResults(),k.getTierExamResults())
        assertEquals(j.getVisionStats(),k.getVisionStats())
        assertEquals(j.getWoodpeckerProgress(),k.getWoodpeckerProgress())
        assertEquals(j.practiceHistory(),k.practiceHistory())
        assertEquals(s,k.loadSession("daily"))
        assertEquals(1,k.getSavedGames().size)
        assertTrue(k.importBackupJson(backup.replace("\"study_sessions\"","\"unknown_table\"")).isFailure)
        assertEquals(s,k.loadSession("daily"))
    }

    @Test fun damagedCopyIsReplacedAndMissingEngineFallsBack() {
        val ctx=isolated()
        val path=ctx.getDatabasePath("chessme_content.db")
        path.writeBytes(byteArrayOf())
        File(path.path+".v5").writeText("5")
        assertEquals(60,ContentDatabaseRepository(ctx).getAllLessons().size)
        assertTrue(path.length()>1_000_000)
        runBlocking {
            val fallback=StockfishProcessEngine(binaryPath=null)
            val move=fallback.analyzeOnce(Position.INITIAL.toFen(),EngineSearchConfig(depth=2,moveTimeMs=100)).bestMoveUci
            assertNotNull(Position.INITIAL.findLegalUciMove(requireNotNull(move)))
            assertFalse(fallback.isNativeStockfish)
            fallback.close()
        }
    }

    @Test fun packagedStockfishFindsMateOnItsNativeAbi() {
        ZipFile(app.applicationInfo.sourceDir).use { apk ->
            for (abi in listOf("arm64-v8a", "armeabi-v7a")) {
                assertNotNull("Missing Stockfish for $abi", apk.getEntry("lib/$abi/libstockfish.so"))
            }
        }
        val binary = File(app.applicationInfo.nativeLibraryDir, "libstockfish.so")
        val args = InstrumentationRegistry.getArguments()
        val expectNative = args.getString("requireStockfish") == "true" ||
            Build.SUPPORTED_ABIS.firstOrNull() in setOf("arm64-v8a", "armeabi-v7a")
        if (!expectNative && !binary.exists()) return
        assertTrue("Stockfish was not extracted as an executable on this device", binary.canExecute())
        val engine = StockfishProcessEngine(binary.absolutePath, threads = 1, hashMb = 16)
        runBlocking {
            try {
                assertTrue("Stockfish did not complete its UCI handshake", engine.ensureStarted())
                assertTrue(engine.engineName.startsWith("Stockfish 19"))
                val position = Position.fromFen("7k/5K2/6Q1/8/8/8/8/8 w - - 0 24").getOrThrow()
                val result = engine.analyzeOnce(position.toFen(), EngineSearchConfig(depth = 5, moveTimeMs = 0))
                assertTrue("The native search fell back", engine.isNativeStockfish)
                assertEquals("The Kotlin fallback stops at depth four", 5, result.depth)
                assertEquals(EvalScore.Mate(1), result.primaryLine?.score)
                val move = position.findLegalUciMove(requireNotNull(result.bestMoveUci))
                val after = position.makeMove(requireNotNull(move))
                assertTrue(after.isInCheck() && after.legalMoves().isEmpty())
            } finally {
                engine.close()
            }
        }
    }

    @Test fun passAndPlaySurvivesRecreationAndConfirmsBeforeLeaving() {
        fun tap(label: String) = ui.onNodeWithText(label).performScrollTo().performClick()
        fun tapSquare(label: String) =
            ui.onNodeWithContentDescription(label, substring = true).performClick()
        ui.onNodeWithText("Play").performClick()
        tap("Pass & play")
        tap("Unlimited")
        tap("Start pass & play")
        tapSquare("e2, white pawn")
        tapSquare("e4, empty")
        tapSquare("e7, black pawn")
        tapSquare("e5, empty")

        ui.activityRule.scenario.recreate()
        ui.onNodeWithContentDescription("e4, white pawn", substring = true).assertExists()
        ui.onNodeWithContentDescription("e5, black pawn", substring = true).assertExists()
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("Leave match in progress?").assertExists()
        tap("Cancel")
        ui.onNodeWithContentDescription("e5, black pawn", substring = true).assertExists()
    }

    @Test fun threatsRejectBlockedBishopAndShowRealPin() {
        fun tap(label:String) = ui.onNodeWithText(label).performScrollTo().performClick()
        fun square(s:String) = ui.onNodeWithContentDescription("$s,",substring=true).performClick()
        tap("Vision gym")
        tap("Threats")
        square("f7")
        tap("Next")
        square("e4")
        tap("Next")
        square("g4")
        ui.onNodeWithText("Check g4 again",substring=true).assertExists()
        square("d7")
        ui.onNodeWithText("cannot jump over d7",substring=true).assertExists()
        tap("Next")
        square("g4")
        ui.onNodeWithText("relative pin",substring=true).assertExists()
        tap("Replay")
        tap("Step")
        ui.onNodeWithText("relative pin",substring=true).assertExists()
    }

    @Test fun promotionKeepsTheChosenPieceInOfflineAnalysis() {
        ui.onNodeWithText("Analyze").performClick()
        ui.onNodeWithText("Import").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("7k/P7/8/8/8/8/8/7K w - - 0 1")
        ui.onNode(hasText("Import") and hasAnyAncestor(isDialog())).performClick()
        ui.onNodeWithContentDescription("a7, white pawn", substring = true).performClick()
        ui.onNodeWithContentDescription("a8, empty", substring = true).performClick()
        ui.onNodeWithContentDescription("Promote to knight").performClick()
        ui.onNodeWithContentDescription("a8, white knight", substring = true).assertExists()
    }
}
