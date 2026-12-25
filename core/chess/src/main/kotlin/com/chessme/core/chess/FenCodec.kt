package com.chessme.core.chess

object FenCodec {

    fun toFen(position: Position): String = buildString(72) {
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0 until 8) {
                val code = position.board[(rank shl 3) or file]
                if (code == 0) {
                    empty++
                } else {
                    if (empty > 0) {
                        append(empty)
                        empty = 0
                    }
                    append(Piece.fromCode(code)!!.fenChar)
                }
            }
            if (empty > 0) append(empty)
            if (rank > 0) append('/')
        }
        append(' ').append(position.sideToMove.fenChar)
        append(' ').append(CastlingRights.toFen(position.castlingRights))
        append(' ').append(if (position.enPassantSquare in 0..63) Square(position.enPassantSquare).toAlgebraic() else "-")
        append(' ').append(position.halfMoveClock)
        append(' ').append(position.fullMoveNumber)
    }

    fun fromFen(rawFen: String): Result<Position> = runCatching {
        val parts = rawFen.trim().split(Regex("\\s+"))
        require(parts.size in 4..6) { "FEN must have 4 to 6 space-separated fields" }

        val ranks = parts[0].split('/')
        require(ranks.size == 8) { "FEN board must have 8 ranks" }

        val board = IntArray(64)
        var whiteKings = 0
        var blackKings = 0

        for (r in 0 until 8) {
            val rankStr = ranks[r]
            val boardRank = 7 - r
            var file = 0
            for (ch in rankStr) {
                if (ch in '1'..'8') {
                    file += (ch - '0')
                } else {
                    val piece = Piece.fromFen(ch) ?: throw IllegalArgumentException("Unknown FEN piece '$ch'")
                    require(file < 8) { "Rank ${boardRank + 1} has more than 8 files" }
                    if (piece == Piece.WHITE_KING) whiteKings++
                    if (piece == Piece.BLACK_KING) blackKings++
                    if (piece.type == PieceType.PAWN && (boardRank == 0 || boardRank == 7)) {
                        throw IllegalArgumentException("Pawn cannot stand on rank ${boardRank + 1}")
                    }
                    board[(boardRank shl 3) or file] = piece.code
                    file++
                }
            }
            require(file == 8) { "Rank ${boardRank + 1} has $file files instead of 8" }
        }
        require(whiteKings == 1 && blackKings == 1) {
            "Position must have exactly 1 White king and 1 Black king (found W=$whiteKings, B=$blackKings)"
        }

        val side = Color.fromFen(parts[1].singleOrNull() ?: ' ')
            ?: throw IllegalArgumentException("Invalid side to move '${parts[1]}'")

        val castling = CastlingRights.fromFen(parts[2])
            ?: throw IllegalArgumentException("Invalid castling rights '${parts[2]}'")

        val epSq = if (parts[3] == "-") {
            -1
        } else {
            val sq = Square.fromAlgebraic(parts[3])
                ?: throw IllegalArgumentException("Invalid en passant square '${parts[3]}'")
            require(sq.rank == 2 || sq.rank == 5) { "En passant square must be on rank 3 or 6" }
            sq.index
        }

        val halfMove = parts.getOrNull(4)?.toIntOrNull()?.also {
            require(it >= 0) { "Halfmove clock cannot be negative" }
        } ?: 0

        val fullMove = parts.getOrNull(5)?.toIntOrNull()?.also {
            require(it >= 1) { "Fullmove number must be >= 1" }
        } ?: 1

        val pos = Position(board, side, castling, epSq, halfMove, fullMove)
        // Side NOT to move cannot already be in check
        require(!pos.isInCheck(side.opposite)) { "Opponent king is already in check" }
        pos
    }
}
