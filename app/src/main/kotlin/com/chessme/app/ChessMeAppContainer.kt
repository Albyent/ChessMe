package com.chessme.app

import android.content.Context
import com.chessme.core.database.ContentDatabaseRepository
import com.chessme.core.database.UserJournalRepository
import com.chessme.core.database.UserPreferencesRepository
import com.chessme.core.designsystem.media.BoardFeedbackController
import com.chessme.core.designsystem.media.OfflineCoachTts
import com.chessme.core.engine.StockfishProcessEngine
import com.chessme.core.engine.UciEngine
import java.io.File

/**
 * Lightweight, zero-reflection DI container wiring all offline ChessMe repositories,
 * Stockfish 19 native process engine, tactile SFX/haptics, and offline TTS.
 */
class ChessMeAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val contentRepo: ContentDatabaseRepository = ContentDatabaseRepository(appContext)
    val journalRepo: UserJournalRepository = UserJournalRepository(appContext)
    val prefsRepo: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val feedback: BoardFeedbackController = BoardFeedbackController(appContext)
    val tts: OfflineCoachTts = OfflineCoachTts(appContext)

    val engine: UciEngine = run {
        val nativeLib = File(appContext.applicationInfo.nativeLibraryDir, "libstockfish.so")
        StockfishProcessEngine(binaryPath = if (nativeLib.exists()) nativeLib.absolutePath else null)
    }
}
