package com.chessme.core.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EdgeCaseParserTest {
    @Test
    fun reviewNumbersMatchBlackToMoveSetups() {
        val game = PgnCodec.parse("""
            [SetUp "1"]
            [FEN "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 24"]

            24... c5 25. Nf3 d6 *
        """.trimIndent()).getOrThrow()
        assertEquals(listOf("24... ", "25. ", "25... "), game.moves.indices.map { game.movePrefix(it) })
        assertEquals(listOf("24... ", "25. ", ""), game.moves.indices.map { game.movePrefix(it, compact = true) })
    }

    @Test
    fun pgnSemicolonCommentDoesNotDiscardFollowingMoves() {
        val pgn = """
            [Event "Offline Test"]
            1. e4 e5 ; King's Pawn opening
            2. Nf3 Nc6 3. Bb5 a6 1-0
        """.trimIndent()
        val parsed = PgnCodec.parse(pgn).getOrThrow()
        assertEquals(6, parsed.moves.size)
        assertEquals("Bb5", parsed.moves[4].san)
        assertEquals("a6", parsed.moves[5].san)
    }

    @Test
    fun sanCodecHandlesMalformedPromotionStringSafely() {
        assertNull(SanCodec.parseSan(Position.INITIAL, "=Q"))
        assertNull(SanCodec.parseSan(Position.INITIAL, "="))
        assertNull(SanCodec.parseSan(Position.INITIAL, ""))
    }
}
