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

        for ((king, rook, flag) in listOf(Triple(4,7,1), Triple(4,0,2), Triple(60,63,4), Triple(60,56,8))) {
            if (castling and flag == 0) continue
            val color = if (king == 4) Color.WHITE else Color.BLACK
            require(board[king] == Piece.of(color, PieceType.KING).code &&
                board[rook] == Piece.of(color, PieceType.ROOK).code) { "Missing king or rook for castling rights" }
        }
        val epSq = if (parts[3] == "-") {
            -1
        } else {
            val sq = Square.fromAlgebraic(parts[3])
                ?: throw IllegalArgumentException("Invalid en passant square '${parts[3]}'")
            val step = if (side == Color.WHITE) 8 else -8
            require(sq.rank == (if (side == Color.WHITE) 5 else 2) &&
                board[sq.index] == 0 && board[sq.index + step] == 0 &&
                board[sq.index - step] == Piece.of(side.opposite, PieceType.PAWN).code) { "Impossible en passant target" }
            sq.index
        }

        val halfMove = parts.getOrNull(4)?.toInt()?.also {
            require(it >= 0) { "Halfmove clock cannot be negative" }
        } ?: 0

        val fullMove = parts.getOrNull(5)?.toInt()?.also {
            require(it >= 1) { "Fullmove number must be >= 1" }
        } ?: 1

        val pos = Position(board, side, castling, epSq, halfMove, fullMove)
        // Side NOT to move cannot already be in check
        require(!pos.isInCheck(side.opposite)) { "Opponent king is already in check" }
        pos
    }
}
