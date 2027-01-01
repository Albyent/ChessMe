package com.chessme.core.coach

import com.chessme.core.chess.ChessGame
import com.chessme.core.chess.Color
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachEngineTest {

    @Test
    fun openingOnlyAndEmptyReviewsDoNotInventScoresEvenFromLegacyJson() = runTest {
        val game = ChessGame().playSan("e4").playSan("c5")
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        for (moves in listOf(emptyList(), game.moves)) {
            val report = GameReviewEngine().reviewGame(Position.INITIAL, moves,
                openingLookup = { "Opening" }, evaluatePosition = { listOf(CoachPvCandidate(emptyList(), 0)) })
            assertEquals(moves.size, report.moves.size)
            assertTrue(report.moves.all { it.classification == MoveClassification.BOOK })
            val saved = json.encodeToString(GameReviewReport.serializer(), report)
            assertTrue(!saved.contains("estimatedWhiteElo"))
            val legacy = saved.replaceFirst("{", """{"whiteAccuracy":100.0,"estimatedWhiteElo":2640,"blackAccuracy":100.0,"estimatedBlackElo":2640,""")
            for (review in listOf(report, json.decodeFromString(GameReviewReport.serializer(), legacy))) {
                assertEquals(null, review.whiteAccuracy)
                assertEquals(null, review.blackAccuracy)
            }
        }
    }

    @Test
    fun onlyScoreTheSideThatPlayedOutsideTheBook() = runTest {
        val game = ChessGame().playSan("e4").playSan("c5").playSan("a3")
        val report = GameReviewEngine().reviewGame(Position.INITIAL, game.moves,
            openingLookup = { if (it == game.currentPosition.positionKey()) null else "Opening" },
            evaluatePosition = { listOf(CoachPvCandidate(emptyList(), if (it == game.currentPosition.toFen()) -100 else 0)) })
        assertTrue(report.moves.last().accuracy < 100.0)
        assertEquals(report.moves.last().accuracy, report.whiteAccuracy)
        assertEquals(null, report.blackAccuracy)
    }

    @Test
    fun missingAnalysisCannotBeScoredAsAnEqualPosition() = runTest {
        val game = ChessGame().playSan("e4")
        val error = runCatching {
            GameReviewEngine().reviewGame(Position.INITIAL, game.moves,
                evaluatePosition = { if (it == Position.INITIAL.toFen()) listOf(CoachPvCandidate(emptyList(), 0)) else emptyList() })
        }.exceptionOrNull()
        assertTrue(error is GameReviewEngine.EvaluationUnavailable)
    }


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

    @Test
    fun checkmateNeverTriggersMissedMateAndIsPraisedCleanly() {
        // Scholar's mate: Qxf7#
        val fen = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
        val posBefore = Position.fromFen(fen).getOrThrow()
        val move = SanCodec.parseSan(posBefore, "Qxf7#")!!
        val posAfter = posBefore.makeMove(move)
        assertTrue(posAfter.isInCheck(posAfter.sideToMove) && posAfter.legalMoves().isEmpty())

        val tactics = TacticalMotifDetector.analyzeMove(
            posBefore = posBefore,
            playedMove = move,
            posAfter = posAfter,
            classification = MoveClassification.BEST,
            bestMoveUci = move.toUci(),
            mateBeforeMover = 1,
            mateAfterMover = 0
        )
        assertTrue("Checkmate must NEVER trigger MISSED_MATE!", TacticalMotif.MISSED_MATE !in tactics.motifs)
    }

    @Test
    fun blunderWhileCastlingNeverPraisesKingSafety() {
        // White castles while leaving a piece hanging — classification is BLUNDER
        val fen = "r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4"
        val posBefore = Position.fromFen(fen).getOrThrow()
        val move = SanCodec.parseSan(posBefore, "O-O")!!
        val posAfter = posBefore.makeMove(move)

        val tactics = TacticalMotifDetector.analyzeMove(
            posBefore = posBefore,
            playedMove = move,
            posAfter = posAfter,
            classification = MoveClassification.BLUNDER,
            bestMoveUci = "d2d3",
            mateBeforeMover = null,
            mateAfterMover = null
        )
        val (text, _) = CoachExplanationGenerator.generate(
            posBefore, move, "O-O", MoveClassification.BLUNDER, "d3", tactics
        )
        assertTrue("Blunder must NOT praise castling! Got: $text", !text.contains("tucks your king safely", ignoreCase = true))
        assertTrue("Blunder should recommend better move d3! Got: $text", text.contains("d3"))
    }

    @Test
    fun distinguishesRelativePinFromAbsolutePin() {
        // Bg5 pins Black f6 knight to d8 queen (RELATIVE pin, not king!)
        val fen = "r1bq1rk1/ppp2ppp/2np1n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQ1RK1 w - - 0 7"
        val posBefore = Position.fromFen(fen).getOrThrow()
        val move = SanCodec.parseSan(posBefore, "Bg5")!!
        val posAfter = posBefore.makeMove(move)

        val tactics = TacticalMotifDetector.analyzeMove(
            posBefore = posBefore,
            playedMove = move,
            posAfter = posAfter,
            classification = MoveClassification.BEST,
            bestMoveUci = move.toUci(),
            mateBeforeMover = null,
            mateAfterMover = null
        )
        assertTrue("Expected RELATIVE_PIN, got ${tactics.motifs}", TacticalMotif.RELATIVE_PIN in tactics.motifs)
        assertTrue("Should NOT emit ABSOLUTE_PIN for a Queen pin!", TacticalMotif.ABSOLUTE_PIN !in tactics.motifs)
    }
}
