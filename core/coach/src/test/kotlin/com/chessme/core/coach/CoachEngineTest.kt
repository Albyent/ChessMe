package com.chessme.core.coach

import com.chessme.core.chess.Color
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachEngineTest {

    @Test
    fun detectsKnightForkOnKingAndQueen() {
        // White knight on f4 jumps to e6 forking Black queen on d8 and Black king on g7
        val fen = "r2q4/5pk1/1p5p/8/5N2/3P4/PP3PP1/4R1K1 w - - 0 1"
        val posBefore = Position.fromFen(fen).getOrThrow()
        val move = SanCodec.parseSan(posBefore, "Ne6+")!!
        val posAfter = posBefore.makeMove(move)

        val tactics = TacticalMotifDetector.analyzeMove(
            posBefore = posBefore,
            playedMove = move,
            posAfter = posAfter,
            classification = MoveClassification.BRILLIANT,
            bestMoveUci = move.toUci(),
            mateBeforeMover = null,
            mateAfterMover = null
        )

        assertTrue("Expected FORK motif, got ${tactics.motifs}", TacticalMotif.FORK in tactics.motifs)
        assertEquals(2, tactics.arrows.count { it.kind == ArrowKind.FORK_TARGET })

        val (text, spoken) = CoachExplanationGenerator.generate(
            posBefore, move, "Ne6+", MoveClassification.BRILLIANT, "Ne6+", tactics
        )
        assertTrue(text.contains("Forks", ignoreCase = true))
        assertTrue(spoken.contains("Knight"))
    }

    @Test
    fun detectsBlunderLeavingPieceUndefended() {
        // White bishop on e3 moves to g5, leaving d4 knight undefended against Black c6 knight
        val fen = "r2q2k1/p4pp1/2n2n2/8/3N4/4B3/P4PP1/3R2K1 w - - 0 14"
        val posBefore = Position.fromFen(fen).getOrThrow()
        val move = SanCodec.parseSan(posBefore, "Bg5")!!
        val posAfter = posBefore.makeMove(move)

        val tactics = TacticalMotifDetector.analyzeMove(
            posBefore = posBefore,
            playedMove = move,
            posAfter = posAfter,
            classification = MoveClassification.BLUNDER,
            bestMoveUci = "d4c6",
            mateBeforeMover = null,
            mateAfterMover = null
        )

        assertTrue("Expected HANGING_PIECE motif, got ${tactics.motifs}", TacticalMotif.HANGING_PIECE in tactics.motifs)
        assertEquals("d4", tactics.hangingSquare?.first?.toAlgebraic())
    }

    @Test
    fun winProbabilityAndAccuracyMath() = runTest {
        assertEquals(50.0, WinProbabilityModel.winPercentFromWhiteCp(0), 0.1)
        assertTrue(WinProbabilityModel.winPercentFromWhiteCp(300) > 70.0)
        assertEquals(100.0, WinProbabilityModel.moveAccuracy(60.0, 60.0), 0.01)
        assertTrue(WinProbabilityModel.moveAccuracy(70.0, 30.0) < 20.0)
    }
}
