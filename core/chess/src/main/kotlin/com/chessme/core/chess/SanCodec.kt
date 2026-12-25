package com.chessme.core.chess

object SanCodec {

    fun toSan(position: Position, move: Move, includeCheckSuffix: Boolean = true): String {
        val piece = position.pieceAt(move.from)
            ?: throw IllegalArgumentException("No piece at ${move.from}")

        val base = when (move.flag) {
            MoveFlag.CASTLE_KINGSIDE -> "O-O"
            MoveFlag.CASTLE_QUEENSIDE -> "O-O-O"
            else -> buildString {
                if (piece.type == PieceType.PAWN) {
                    if (move.isCapture) {
                        append('a' + move.from.file)
                        append('x')
                    }
                    append(move.to.toAlgebraic())
                    if (move.promotion != null) {
                        append('=').append(move.promotion.symbol)
                    }
                } else {
                    append(piece.type.symbol)
                    val ambiguous = position.legalMoves().filter {
                        it.from != move.from &&
                            it.to == move.to &&
                            position.pieceAt(it.from) == piece
                    }
                    if (ambiguous.isNotEmpty()) {
                        val sameFile = ambiguous.any { it.from.file == move.from.file }
                        val sameRank = ambiguous.any { it.from.rank == move.from.rank }
                        if (!sameFile) {
                            append('a' + move.from.file)
                        } else if (!sameRank) {
                            append('1' + move.from.rank)
                        } else {
                            append(move.from.toAlgebraic())
                        }
                    }
                    if (move.isCapture) append('x')
                    append(move.to.toAlgebraic())
                }
            }
        }

        if (!includeCheckSuffix) return base

        val nextPos = position.makeMove(move)
        val suffix = if (nextPos.isInCheck()) {
            if (nextPos.legalMoves().isEmpty()) "#" else "+"
        } else {
            ""
        }
        return base + suffix
    }

    fun parseSan(position: Position, rawSan: String): Move? {
        val cleaned = rawSan.trim()
            .trimEnd('+', '#', '!', '?')
            .replace('0', 'O')
            .replace("e.p.", "")
            .trim()
        if (cleaned.isEmpty()) return null

        val legalMoves = position.legalMoves()
        if (cleaned == "O-O") {
            return legalMoves.firstOrNull { it.flag == MoveFlag.CASTLE_KINGSIDE }
        }
        if (cleaned == "O-O-O") {
            return legalMoves.firstOrNull { it.flag == MoveFlag.CASTLE_QUEENSIDE }
        }

        // First try fast direct match against canonical SAN without check suffix
        for (m in legalMoves) {
            if (toSan(position, m, includeCheckSuffix = false) == cleaned) return m
        }

        // Fallback flexible parse (handles extra disambiguation like Nbd2 or e8Q)
        var s = cleaned
        var promotion: PieceType? = null
        val eqIdx = s.indexOf('=')
        if (eqIdx >= 0 && eqIdx + 1 < s.length) {
            promotion = PieceType.fromChar(s[eqIdx + 1])
            s = s.substring(0, eqIdx)
        } else if (s.length >= 3 && s.last() in listOf('Q', 'R', 'B', 'N') && s[s.length - 2] in listOf('1', '8')) {
            promotion = PieceType.fromChar(s.last())
            s = s.dropLast(1)
        }

        if (s.isEmpty()) return null

        val pieceType = if (s[0] in listOf('K', 'Q', 'R', 'B', 'N')) {
            val pt = PieceType.fromChar(s[0])!!
            s = s.substring(1)
            pt
        } else {
            PieceType.PAWN
        }

        val sNoX = s.replace("x", "")
        if (sNoX.length < 2) return null
        val targetSq = Square.fromAlgebraic(sNoX.takeLast(2)) ?: return null
        val disambig = sNoX.dropLast(2)

        val candidates = legalMoves.filter { m ->
            val p = position.pieceAt(m.from) ?: return@filter false
            if (p.type != pieceType || m.to != targetSq) return@filter false
            if (promotion != null && m.promotion != promotion) return@filter false
            if (promotion == null && m.promotion != null) return@filter false
            when (disambig.length) {
                0 -> true
                1 -> {
                    val ch = disambig[0]
                    if (ch in 'a'..'h') m.from.file == (ch - 'a')
                    else if (ch in '1'..'8') m.from.rank == (ch - '1')
                    else false
                }
                2 -> Square.fromAlgebraic(disambig) == m.from
                else -> false
            }
        }
        return candidates.singleOrNull()
    }
}
