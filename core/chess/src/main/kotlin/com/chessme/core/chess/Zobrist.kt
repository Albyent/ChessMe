package com.chessme.core.chess

/**
 * Deterministic 64-bit Zobrist hash keys (SplitMix64 PRNG with fixed seed).
 * Guaranteed identical across runs and platforms so pre-computed opening DB hashes match at runtime.
 */
object Zobrist {
    val PIECE_KEYS: Array<LongArray> = Array(12) { LongArray(64) }
    val CASTLING_KEYS: LongArray = LongArray(16)
    val EP_FILE_KEYS: LongArray = LongArray(8)
    val SIDE_TO_MOVE_KEY: Long

    init {
        var state = 0x5A17C4E55EED2026L
        fun nextLong(): Long {
            state += -7046029254386353131L // 0x9E3779B97F4A7C15
            var z = state
            z = (z xor (z ushr 30)) * -4658895280553007687L // 0xBF58476D1CE4E5B9
            z = (z xor (z ushr 27)) * -7723592293110705685L // 0x94D049BB133111EB
            return z xor (z ushr 31)
        }

        for (p in 0 until 12) {
            for (sq in 0 until 64) {
                PIECE_KEYS[p][sq] = nextLong()
            }
        }
        for (c in 0 until 16) {
            CASTLING_KEYS[c] = nextLong()
        }
        for (f in 0 until 8) {
            EP_FILE_KEYS[f] = nextLong()
        }
        SIDE_TO_MOVE_KEY = nextLong()
    }

    fun compute(
        board: IntArray,
        sideToMove: Color,
        castlingRights: Int,
        enPassantSquare: Int
    ): Long {
        var h = 0L
        for (sq in 0 until 64) {
            val code = board[sq]
            if (code != 0) {
                h = h xor PIECE_KEYS[code - 1][sq]
            }
        }
        h = h xor CASTLING_KEYS[castlingRights and 0xF]
        if (enPassantSquare in 0..63) {
            h = h xor EP_FILE_KEYS[enPassantSquare and 7]
        }
        if (sideToMove == Color.BLACK) {
            h = h xor SIDE_TO_MOVE_KEY
        }
        return h
    }
}
