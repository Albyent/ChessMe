package com.chessme.core.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerftAndRulesTest {

    private fun perft(pos: Position, depth: Int): Long {
        if (depth == 0) return 1L
        val moves = pos.legalMoves()
        if (depth == 1) return moves.size.toLong()
        var nodes = 0L
        for (m in moves) {
            nodes += perft(pos.makeMove(m), depth - 1)
        }
        return nodes
    }

    @Test
    fun perft_initialPosition_depths1to4() {
        val pos = Position.INITIAL
        assertEquals(20L, perft(pos, 1))
        assertEquals(400L, perft(pos, 2))
        assertEquals(8_902L, perft(pos, 3))
        assertEquals(197_281L, perft(pos, 4))
    }

    @Test
    fun perft_kiwipete_depths1to3() {
        val pos = Position.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1").getOrThrow()
        assertEquals(48L, perft(pos, 1))
        assertEquals(2_039L, perft(pos, 2))
        assertEquals(97_862L, perft(pos, 3))
    }

    @Test
    fun perft_position3_enPassantHorizontalPinTrap() {
        val pos = Position.fromFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1").getOrThrow()
        assertEquals(14L, perft(pos, 1))
        assertEquals(191L, perft(pos, 2))
        assertEquals(2_812L, perft(pos, 3))
        assertEquals(43_238L, perft(pos, 4))
    }

    @Test
    fun perft_position4_promotionsAndCastling() {
        val pos = Position.fromFen("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1").getOrThrow()
        assertEquals(6L, perft(pos, 1))
        assertEquals(264L, perft(pos, 2))
        assertEquals(9_467L, perft(pos, 3))
    }

    @Test
    fun perft_position5_edwardsTricky() {
        val pos = Position.fromFen("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8").getOrThrow()
        assertEquals(44L, perft(pos, 1))
        assertEquals(1_486L, perft(pos, 2))
        assertEquals(62_379L, perft(pos, 3))
    }

    @Test
    fun fenRoundTripAndValidation() {
        val fen = "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQ1RK1 b kq - 5 4"
        val pos = Position.fromFen(fen).getOrThrow()
        assertEquals(fen, pos.toFen())

        // Invalid: pawn on rank 8
        assertTrue(Position.fromFen("rnbqkbnP/pppppppp/8/8/8/8/PPPPPPP1/RNBQKBNR w KQkq - 0 1").isFailure)
        // Invalid: missing black king
        assertTrue(Position.fromFen("8/8/8/8/8/8/8/4K3 w - - 0 1").isFailure)
        // Invalid: opponent already in check
        assertTrue(Position.fromFen("4k3/4Q3/8/8/8/8/8/4K3 w - - 0 1").isFailure)
    }

    @Test
    fun pgnOperaGame_roundTripAndCheckmate() {
        val operaPgn = """
            [Event "Paris Opera"]
            [White "Paul Morphy"]
            [Black "Duke Karl / Count Isouard"]
            [Result "1-0"]

            1. e4 e5 2. Nf3 d6 3. d4 Bg4 {Pinning the knight} 4. dxe5 Bxf3 5. Qxf3 dxe5
            6. Bc4 Nf6 7. Qb3 Qe7 8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7
            12. O-O-O Rd8 13. Rxd7 Rxd7 14. Rd1 Qe6 15. Bxd7+ Nxd7 16. Qb8+!! Nxb8
            17. Rd8# 1-0
        """.trimIndent()

        val parsed = PgnCodec.parse(operaPgn).getOrThrow()
        assertEquals(33, parsed.moves.size)
        assertEquals("Rd8#", parsed.moves.last().san)
        assertEquals("!!", parsed.moves[30].nag)
        assertEquals("Pinning the knight", parsed.moves[5].comment)

        var game = ChessGame()
        for (m in parsed.moves) {
            game = game.playMove(m.move, m.comment, m.nag)
        }
        assertEquals(GameStatus.CHECKMATE_WHITE_WINS, game.status)

        val exported = game.toPgn(parsed.headers)
        val reparsed = PgnCodec.parse(exported).getOrThrow()
        assertEquals(parsed.moves.map { it.san }, reparsed.moves.map { it.san })
    }

    @Test
    fun threefoldRepetitionAndInsufficientMaterial() {
        var game = ChessGame()
        val seq = listOf("Nf3", "Nf6", "Ng1", "Ng8", "Nf3", "Nf6", "Ng1", "Ng8")
        for (san in seq) {
            game = game.playSan(san)
        }
        assertEquals(3, game.repetitionCount())
        assertEquals(GameStatus.IN_PROGRESS, game.status)
        assertEquals(GameStatus.DRAW_THREEFOLD, game.drawClaim())
        for (san in seq) game = game.playSan(san)
        assertEquals(GameStatus.DRAW_FIVEFOLD, game.status)

        val kbVsKbSame = Position.fromFen("4k3/8/8/2b5/8/8/5B2/4K3 w - - 0 1").getOrThrow()
        assertTrue(kbVsKbSame.isInsufficientMaterial())
        val kbVsKbOpp = Position.fromFen("4k3/8/8/2b5/8/8/4B3/4K3 w - - 0 1").getOrThrow()
        assertFalse(kbVsKbOpp.isInsufficientMaterial())
    }

    @Test
    fun sanDisambiguationAndUnderpromotion() {
        // Two white knights can jump to d2: from b1 and f3
        val pos = Position.fromFen("4k3/8/8/8/8/5N2/8/1N2K3 w - - 0 1").getOrThrow()
        val move = SanCodec.parseSan(pos, "Nbd2")
        assertNotNull(move)
        assertEquals("Nbd2", SanCodec.toSan(pos, move!!))

        // Underpromotion to Knight giving check
        val promoPos = Position.fromFen("3k4/1P6/8/8/8/8/8/4K3 w - - 0 1").getOrThrow()
        val knightPromo = SanCodec.parseSan(promoPos, "b8=N")
        assertNotNull(knightPromo)
        assertEquals(PieceType.KNIGHT, knightPromo!!.promotion)
        assertEquals("b8=N", SanCodec.toSan(promoPos, knightPromo))
    }

    @Test fun drawBoundariesAndSpecialMoves() {
        fun load(f: String) = Position.fromFen(f).getOrThrow()
        val fen = "4k3/8/8/8/8/8/8/R3K3 w - - "
        val game = ChessGame(load(fen+"99 51"))
        assertEquals(GameStatus.DRAW_FIFTY_MOVE, game.drawClaim(game.currentPosition.findLegalUciMove("a1a2")!!))
        assertEquals(GameStatus.IN_PROGRESS, load(fen+"100 51").status())
        assertEquals(GameStatus.DRAW_SEVENTY_FIVE, load(fen+"150 76").status())
        assertEquals(GameStatus.CHECKMATE_WHITE_WINS, load("7k/6Q1/5K2/8/8/8/8/8 b - - 150 76").status())
        val pinned = "4r1k1/8/8/3pP3/8/8/8/4K3 w - "
        assertEquals(load(pinned+"d6 0 12").positionKey(), load(pinned+"- 0 12").positionKey())
        val free = pinned.replace("4r1k1","6k1")
        assertFalse(load(free+"d6 0 12").positionKey() == load(free+"- 0 12").positionKey())
        assertTrue(Position.fromFen("4k3/8/8/8/8/8/8/R3K3 w K - 0 1").isFailure)
        assertTrue(Position.fromFen("4k3/8/8/8/8/8/8/R3K3 w - d6 0 1").isFailure)
    }
}
