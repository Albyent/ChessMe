package com.chessme.core.chess

data class PgnMoveNode(
    val move: Move,
    val san: String,
    val comment: String? = null,
    val nag: String? = null,
    val fenAfter: String
)

data class ParsedPgnGame(
    val headers: Map<String, String>,
    val initialPosition: Position,
    val moves: List<PgnMoveNode>,
    val result: String
) {
    /** A setup game may begin on Black's turn at any full-move number. */
    fun movePrefix(index: Int, compact: Boolean = false): String {
        require(index >= 0)
        val halfMove = index + if (initialPosition.sideToMove == Color.BLACK) 1 else 0
        val number = initialPosition.fullMoveNumber + halfMove / 2
        return when {
            halfMove % 2 == 0 -> "$number. "
            compact && index > 0 -> ""
            else -> "$number... "
        }
    }
}

object PgnCodec {

    private val HEADER_REGEX = Regex("""\[(\w+)\s+"([^"]*)"]""")
    private val RESULTS = setOf("1-0", "0-1", "1/2-1/2", "*")

    fun parse(pgn: String): Result<ParsedPgnGame> = runCatching {
        val headers = LinkedHashMap<String, String>()
        val bodyLines = ArrayList<String>()

        for (line in pgn.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("%")) continue
            val m = HEADER_REGEX.matchEntire(trimmed)
            if (m != null) {
                headers[m.groupValues[1]] = m.groupValues[2]
            } else {
                bodyLines.add(trimmed)
            }
        }

        val startFen = headers["FEN"] ?: Position.INITIAL_FEN
        var pos = Position.fromFen(startFen).getOrThrow()
        val initialPos = pos

        val rawBody = bodyLines.joinToString("\n")
        val tokens = tokenizeMovetext(rawBody)

        val moves = ArrayList<PgnMoveNode>()
        var result = headers["Result"] ?: "*"

        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]
            when {
                tok.startsWith("{") -> {
                    val commentText = tok.removePrefix("{").removeSuffix("}").trim()
                    if (moves.isNotEmpty() && commentText.isNotEmpty()) {
                        val last = moves.removeAt(moves.lastIndex)
                        val merged = listOfNotNull(last.comment, commentText).joinToString(" ")
                        moves.add(last.copy(comment = merged))
                    }
                }
                tok.startsWith("$") -> {
                    val nag = nagCodeToGlyph(tok)
                    if (moves.isNotEmpty() && nag != null) {
                        val last = moves.removeAt(moves.lastIndex)
                        moves.add(last.copy(nag = nag))
                    }
                }
                tok in RESULTS -> {
                    result = tok
                }
                tok.matches(Regex("""\d+\.+""")) -> {
                    // Move number token like "1." or "12..."
                }
                else -> {
                    // Strip inline move number prefix like "1.e4"
                    val moveStr = tok.replace(Regex("""^\d+\.+"""), "")
                    if (moveStr.isNotEmpty() && moveStr !in RESULTS) {
                        val move = SanCodec.parseSan(pos, moveStr)
                            ?: throw IllegalArgumentException("Illegal or unparseable SAN move '$moveStr' at ply ${moves.size + 1}")
                        val canonicalSan = SanCodec.toSan(pos, move)
                        val inlineNag = extractInlineNag(moveStr)
                        pos = pos.makeMove(move)
                        moves.add(
                            PgnMoveNode(
                                move = move,
                                san = canonicalSan,
                                nag = inlineNag,
                                fenAfter = pos.toFen()
                            )
                        )
                    }
                }
            }
            i++
        }

        ParsedPgnGame(
            headers = headers,
            initialPosition = initialPos,
            moves = moves,
            result = result
        )
    }

    fun export(
        moves: List<PgnMoveNode>,
        headers: Map<String, String> = emptyMap(),
        initialFen: String = Position.INITIAL_FEN,
        result: String = "*"
    ): String = buildString {
        val mergedHeaders = LinkedHashMap<String, String>()
        mergedHeaders["Event"] = headers["Event"] ?: "ChessMe Offline Game"
        mergedHeaders["Site"] = headers["Site"] ?: "ChessMe Android"
        mergedHeaders["Date"] = headers["Date"] ?: "????.??.??"
        mergedHeaders["Round"] = headers["Round"] ?: "-"
        mergedHeaders["White"] = headers["White"] ?: "White"
        mergedHeaders["Black"] = headers["Black"] ?: "Black"
        mergedHeaders["Result"] = headers["Result"] ?: result
        if (initialFen != Position.INITIAL_FEN) {
            mergedHeaders["SetUp"] = "1"
            mergedHeaders["FEN"] = initialFen
        }
        headers.forEach { (k, v) -> if (k !in mergedHeaders) mergedHeaders[k] = v }

        for ((k, v) in mergedHeaders) {
            append("[").append(k).append(" \"").append(v.replace("\"", "'")).append("\"]\n")
        }
        append('\n')

        val startPos = Position.fromFen(initialFen).getOrDefault(Position.INITIAL)
        var moveNum = startPos.fullMoveNumber
        var isWhiteTurn = startPos.sideToMove == Color.WHITE
        var needBlackEllipsis = !isWhiteTurn

        for ((idx, node) in moves.withIndex()) {
            if (idx > 0) append(' ')
            if (isWhiteTurn) {
                append(moveNum).append(". ")
            } else if (needBlackEllipsis) {
                append(moveNum).append("... ")
                needBlackEllipsis = false
            }
            append(node.san)
            if (!node.nag.isNullOrEmpty()) append(node.nag)
            if (!node.comment.isNullOrBlank()) {
                append(" {").append(node.comment.trim()).append('}')
                if (!isWhiteTurn) needBlackEllipsis = false else needBlackEllipsis = true
            }
            if (!isWhiteTurn) moveNum++
            isWhiteTurn = !isWhiteTurn
        }
        if (moves.isNotEmpty()) append(' ')
        append(result)
    }

    private fun tokenizeMovetext(text: String): List<String> {
        val out = ArrayList<String>()
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            when {
                c.isWhitespace() -> i++
                c == '{' -> {
                    val end = text.indexOf('}', i + 1).let { if (it < 0) n - 1 else it }
                    out.add(text.substring(i, end + 1))
                    i = end + 1
                }
                c == '(' -> {
                    // Skip nested RAV variation blocks cleanly while parsing mainline
                    var depth = 1
                    i++
                    while (i < n && depth > 0) {
                        when (text[i]) {
                            '(' -> depth++
                            ')' -> depth--
                            '{' -> {
                                val end = text.indexOf('}', i + 1)
                                i = if (end < 0) n - 1 else end
                            }
                        }
                        i++
                    }
                }
                c == ';' -> {
                    val nl = text.indexOf('\n', i + 1)
                    i = if (nl < 0) n else nl + 1
                }
                else -> {
                    val start = i
                    while (i < n && !text[i].isWhitespace() && text[i] != '{' && text[i] != '(' && text[i] != ')') {
                        i++
                    }
                    if (i > start) out.add(text.substring(start, i))
                }
            }
        }
        return out
    }

    private fun nagCodeToGlyph(code: String): String? = when (code) {
        "$1" -> "!"
        "$2" -> "?"
        "$3" -> "!!"
        "$4" -> "??"
        "$5" -> "!?"
        "$6" -> "?!"
        else -> null
    }

    private fun extractInlineNag(token: String): String? = when {
        token.endsWith("!!") -> "!!"
        token.endsWith("??") -> "??"
        token.endsWith("!?") -> "!?"
        token.endsWith("?!") -> "?!"
        token.endsWith("!") -> "!"
        token.endsWith("?") -> "?"
        else -> null
    }
}

/**
 * Immutable game history container tracking positions, SANs, repetition counts, and captured pieces.
 */
data class ChessGame(
    val initialPosition: Position = Position.INITIAL,
    val moves: List<PgnMoveNode> = emptyList(),
    val positions: List<Position> = listOf(initialPosition),
    val forcedStatus: GameStatus? = null
) {
    val currentPosition: Position get() = positions.last()

    fun repetitionCount(position: Position = currentPosition): Int {
        val target = position.repetitionKey
        return positions.count { it.repetitionKey == target }
    }

    val status: GameStatus
        get() = forcedStatus ?: currentPosition.status(repetitionCount())

    /** A claim may be made at the current position or by declaring the intended legal move. */
    fun drawClaim(intended: Move? = null): GameStatus? {
        if (status.isOver) return null
        val next = if (intended == null) currentPosition else currentPosition.makeMove(
            currentPosition.findLegalUciMove(intended.toUci()) ?: return null)
        val occurrences = repetitionCount(next) + if (intended != null) 1 else 0
        return when {
            occurrences >= 3 -> GameStatus.DRAW_THREEFOLD
            next.halfMoveClock >= 100 -> GameStatus.DRAW_FIFTY_MOVE
            else -> null
        }
    }

    fun playMove(move: Move, comment: String? = null, nag: String? = null): ChessGame {
        val pos = currentPosition
        val legal = pos.legalMoves().firstOrNull {
            it.from == move.from && it.to == move.to && it.promotion == move.promotion
        } ?: throw IllegalArgumentException("Illegal move $move in ${pos.toFen()}")
        val san = SanCodec.toSan(pos, legal)
        val nextPos = pos.makeMove(legal)
        val node = PgnMoveNode(
            move = legal,
            san = san,
            comment = comment,
            nag = nag,
            fenAfter = nextPos.toFen()
        )
        return copy(
            moves = moves + node,
            positions = positions + nextPos,
            forcedStatus = null
        )
    }

    fun playUci(uci: String): ChessGame {
        val move = currentPosition.findLegalUciMove(uci)
            ?: throw IllegalArgumentException("Illegal UCI move '$uci' in ${currentPosition.toFen()}")
        return playMove(move)
    }

    fun playSan(san: String): ChessGame {
        val move = SanCodec.parseSan(currentPosition, san)
            ?: throw IllegalArgumentException("Illegal SAN move '$san' in ${currentPosition.toFen()}")
        return playMove(move)
    }

    fun undo(plies: Int = 1): ChessGame {
        val drop = plies.coerceAtMost(moves.size)
        if (drop <= 0) return this
        return copy(
            moves = moves.dropLast(drop),
            positions = positions.dropLast(drop),
            forcedStatus = null
        )
    }

    fun capturedPieces(): Pair<List<PieceType>, List<PieceType>> {
        // Returns (pieces captured BY White [i.e. Black's missing], pieces captured BY Black [i.e. White's missing])
        val startCounts = IntArray(13)
        val curCounts = IntArray(13)
        for (sq in 0 until 64) {
            val s = initialPosition.board[sq]
            if (s != 0) startCounts[s]++
            val c = currentPosition.board[sq]
            if (c != 0) curCounts[c]++
        }
        val capturedByWhite = ArrayList<PieceType>()
        val capturedByBlack = ArrayList<PieceType>()
        val order = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN)
        for (pt in order) {
            val blackMissing = (startCounts[Piece.of(Color.BLACK, pt).code] - curCounts[Piece.of(Color.BLACK, pt).code]).coerceAtLeast(0)
            repeat(blackMissing) { capturedByWhite.add(pt) }
            val whiteMissing = (startCounts[Piece.of(Color.WHITE, pt).code] - curCounts[Piece.of(Color.WHITE, pt).code]).coerceAtLeast(0)
            repeat(whiteMissing) { capturedByBlack.add(pt) }
        }
        return capturedByWhite to capturedByBlack
    }

    fun toPgn(headers: Map<String, String> = emptyMap()): String =
        PgnCodec.export(moves, headers, initialPosition.toFen(), status.resultString)
}
