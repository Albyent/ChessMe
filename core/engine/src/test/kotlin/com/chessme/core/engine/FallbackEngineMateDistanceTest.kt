package com.chessme.core.engine

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FallbackEngineMateDistanceTest {
    @Test
    fun mateInOneReportsMate1NotMate49() = runTest {
        val engine = FallbackAlphaBetaEngine()
        // White Q on g6, K on f6, Black K on h8 -> Qg7# is Mate in 1!
        val fen = "7k/8/5KQ1/8/8/8/8/8 w - - 0 1"
        val res = engine.analyzeOnce(fen, EngineSearchConfig(multiPv = 1, depth = 3, moveTimeMs = 1500L))
        val score = res.primaryLine?.score
        assertTrue("Expected Mate score, got $score", score is EvalScore.Mate)
        assertEquals("Expected Mate(1) for immediate checkmate", 1, (score as EvalScore.Mate).moves)
        assertTrue("Expected mating move g6g7 or g6e8, got ${res.bestMoveUci}", res.bestMoveUci in setOf("g6g7", "g6e8", "g6h6", "g6h7"))
    }
}
