package com.chessme.core.database

import com.chessme.core.chess.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class StudyTest {
    private fun task(fen: String, vararg moves: String) = StudySession(1, listOf(SessionCard("t", "Example",
        MultiMoveDrill("Try it", fen, "Find the move", moves.toList(), successBody = "Done"))))
    private fun StudySession.move(uci: String) = play(board().findLegalUciMove(uci)!!)

    @Test fun checkmateExerciseRequiresRealMate() {
        val start = Position.fromFen("3r2k1/5ppp/8/8/8/8/5PPP/3QR1K1 w - - 0 1").getOrThrow()
        val spec = SparringSpec(start.toFen(), "Mate", "", 800, "CHECKMATE")
        assertFalse(sparringMet(spec, ChessGame(start), Color.WHITE, 20, 9999))
        val mate = ChessGame(start).playUci("d1d8")
        assertTrue(sparringMet(spec, mate, Color.WHITE, 1, null))
        assertFalse(sparringMet(spec, mate, Color.BLACK, 10, 8000))
        val stale = ChessGame(Position.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1").getOrThrow())
        assertFalse(sparringMet(spec, stale, Color.WHITE, 4, 900))
        assertTrue(sparringMet(spec.copy(objectiveType="HOLD_DRAW"), stale, Color.WHITE, 4, null))
    }

    @Test fun noScoreOrWrongTurnCannotPass() {
        val spec = SparringSpec(Position.INITIAL.toFen(), "Hold", "", 800, "SOLID_PLAY", targetCp=-100)
        assertFalse(sparringMet(spec, ChessGame(), Color.WHITE, 8, null))
        assertFalse(sparringMet(spec, ChessGame(), Color.BLACK, 8, 200))
        assertTrue(sparringMet(spec, ChessGame(), Color.WHITE, 4, 0))
    }

    @Test fun retryAndRestorationKeepAssistanceAndTheActualLine() {
        val s = task(Position.INITIAL.toFen(),"e2e4","e7e5","g1f3")
        val first = s.move("d2d4")
        assertTrue(first.help > 0 && first.ply == 0 && first.error.contains("d4"))
        val partial = first.move("e2e4")
        assertEquals(2, partial.ply)
        val resumed = Json.decodeFromString<StudySession>(Json.encodeToString(StudySession.serializer(), partial))
        resumed.validate()
        val done = resumed.move("g1f3")
        assertTrue(done.solved)
        assertEquals(0, done.clean)
        assertEquals(1, s.move("e2e4").move("g1f3").clean)
        val variant = s.copy(cards = listOf(s.cards.single().copy(alternatives = mapOf(2 to listOf("b1c3")))))
        val other = variant.move("e2e4").move("b1c3")
        assertTrue(other.solved)
        assertEquals("b1c3", other.current!!.drill.solutionUci.last())
        assertEquals(other.board().toFen(), Json.decodeFromString<StudySession>(Json.encodeToString(StudySession.serializer(), other)).board().toFen())
    }

    @Test fun screenshotBlockerAndRelativePin() {
        var game = ChessGame()
        for (san in "e4 e5 Nf3 Nc6 Bc4 Bc5 d3 Nf6 O-O".split(" ")) game = game.playSan(san)
        assertNull(game.currentPosition.findLegalUciMove("c8g4"))
        game = game.playSan("d6").playSan("c3").playSan("Bg4")
        assertNotNull(game.currentPosition.findLegalUciMove("f3e5"))
        assertNotNull(game.playSan("Nxe5").currentPosition.findLegalUciMove("g4d1"))
    }
}
