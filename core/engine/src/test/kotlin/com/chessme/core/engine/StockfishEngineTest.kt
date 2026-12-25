package com.chessme.core.engine

import com.chessme.core.chess.Position
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StockfishEngineTest {

    @Test
    fun stockfish19_findsMateInOneAndMultiPv() = runTest {
        val hostBin = File("/home/albyent/Projects/ChessMe/.assets-cache/stockfish/stockfish-linux-x64")
        val engine = StockfishProcessEngine(binaryPath = hostBin.absolutePath, threads = 2, hashMb = 16)
        val started = engine.ensureStarted()
        assertTrue("Expected Stockfish 19 binary at ${hostBin.absolutePath}", started)
        assertTrue(engine.engineName.contains("Stockfish", ignoreCase = true))

        // White to move, Mate in 1: Qh7# (or Qxf7#)
        val mateIn1Fen = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
        val res = engine.analyzeOnce(
            mateIn1Fen,
            EngineSearchConfig(multiPv = 2, depth = 8, moveTimeMs = 500L)
        )
        assertEquals("h5f7", res.bestMoveUci)
        assertTrue(res.lines.isNotEmpty())
        assertTrue(res.lines[0].score is EvalScore.Mate)

        // Humanized beginner bot chooses a legal move
        val selector = HumanizedBotMoveSelector(engine)
        val botMove = selector.chooseMove(Position.INITIAL, BotCatalog.byId("clara"), plyCount = 1)
        assertNotNull(botMove)

        // Terminal checkmate position must return exact Mate(0) and +10_000 White POV (never empty lines -> 0cp!)
        val checkmatedBlackFen = "r1bqkb1r/pppp1Qpp/2n2n2/4p3/2B1P3/8/PPPP1PPP/RNB1K1NR b KQkq - 0 4"
        val cmRes = engine.analyzeOnce(checkmatedBlackFen, EngineSearchConfig(multiPv = 1, depth = 8, moveTimeMs = 200L))
        assertTrue("Expected non-empty terminal line on checkmate", cmRes.lines.isNotEmpty())
        assertEquals(EvalScore.Mate(0), cmRes.lines[0].score)
        assertEquals(10_000, cmRes.lines[0].score.toWhiteCp(com.chessme.core.chess.Color.BLACK))
        assertEquals("M0", cmRes.lines[0].score.formatWhitePov(com.chessme.core.chess.Color.BLACK))

        // Terminal stalemate position must return exact Centipawns(0)
        val stalemateFen = "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1"
        val smRes = engine.analyzeOnce(stalemateFen, EngineSearchConfig(multiPv = 1, depth = 8, moveTimeMs = 200L))
        assertTrue("Expected non-empty terminal line on stalemate", smRes.lines.isNotEmpty())
        assertEquals(EvalScore.Centipawns(0), smRes.lines[0].score)
        assertEquals(0, smRes.lines[0].score.toWhiteCp(com.chessme.core.chess.Color.BLACK))

        engine.close()
    }
}
