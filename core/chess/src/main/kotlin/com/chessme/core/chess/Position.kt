package com.chessme.core.chess

/**
 * Immutable FIDE chess position.
 * Board array uses 0 for empty or Piece.code (1..12).
 */
class Position internal constructor(
    internal val board: IntArray,
    val sideToMove: Color,
    val castlingRights: Int,
    val enPassantSquare: Int, // -1 if none, else 0..63
    val halfMoveClock: Int,
    val fullMoveNumber: Int,
    val zobristHash: Long = Zobrist.compute(board, sideToMove, castlingRights, enPassantSquare)
) {
    fun pieceAt(square: Square): Piece? = Piece.fromCode(board[square.index])

    fun pieceAt(index: Int): Piece? = if (index in 0..63) Piece.fromCode(board[index]) else null

    fun pieceAt(file: Int, rank: Int): Piece? =
        if (file in 0..7 && rank in 0..7) Piece.fromCode(board[(rank shl 3) or file]) else null

    fun kingSquare(color: Color): Square {
        val kingCode = if (color == Color.WHITE) Piece.WHITE_KING.code else Piece.BLACK_KING.code
        for (sq in 0 until 64) {
            if (board[sq] == kingCode) return Square(sq)
        }
        return Square.NONE
    }

    fun isSquareAttacked(square: Square, byColor: Color): Boolean =
        MoveGenerator.isSquareAttacked(board, square.index, byColor)

    fun isInCheck(color: Color = sideToMove): Boolean {
        val kSq = kingSquare(color)
        if (kSq.index < 0) return false
        return MoveGenerator.isSquareAttacked(board, kSq.index, color.opposite)
    }

    fun legalMoves(): List<Move> = MoveGenerator.generateLegalMoves(this)

    fun legalMovesFrom(from: Square): List<Move> =
        MoveGenerator.generateLegalMoves(this).filter { it.from == from }

    fun findLegalMove(from: Square, to: Square, promotion: PieceType? = null): Move? {
        val matches = MoveGenerator.generateLegalMoves(this).filter { it.from == from && it.to == to }
        if (matches.isEmpty()) return null
        if (promotion != null) return matches.firstOrNull { it.promotion == promotion }
        return if (matches.size == 1) matches[0] else matches.firstOrNull { it.promotion == PieceType.QUEEN } ?: matches[0]
    }

    fun findLegalUciMove(uci: String): Move? {
        val (from, to, promo) = Move.parseUciEndpoints(uci) ?: return null
        return MoveGenerator.generateLegalMoves(this).firstOrNull {
            it.from == from && it.to == to && it.promotion == promo
        }
    }

    fun makeMove(move: Move): Position {
        val next = board.copyOf()
        val fromIdx = move.from.index
        val toIdx = move.to.index
        val movingCode = next[fromIdx]
        val movingPiece = Piece.fromCode(movingCode)
            ?: throw IllegalArgumentException("No piece on ${move.from} for move $move")

        val capturedCode = next[toIdx]
        var nextCastling = castlingRights
        var nextEp = -1
        var nextHalfMove = halfMoveClock + 1

        // Reset halfmove clock on pawn moves or captures
        if (movingPiece.type == PieceType.PAWN || capturedCode != 0 || move.flag == MoveFlag.EN_PASSANT) {
            nextHalfMove = 0
        }

        // Move piece
        next[fromIdx] = 0
        next[toIdx] = if (move.promotion != null) {
            Piece.of(movingPiece.color, move.promotion).code
        } else {
            movingCode
        }

        // Handle special moves
        when (move.flag) {
            MoveFlag.DOUBLE_PAWN_PUSH -> {
                nextEp = (fromIdx + toIdx) ushr 1
            }
            MoveFlag.EN_PASSANT -> {
                val capturedPawnSq = if (movingPiece.color == Color.WHITE) toIdx - 8 else toIdx + 8
                next[capturedPawnSq] = 0
            }
            MoveFlag.CASTLE_KINGSIDE -> {
                if (movingPiece.color == Color.WHITE) {
                    next[7] = 0
                    next[5] = Piece.WHITE_ROOK.code
                } else {
                    next[63] = 0
                    next[61] = Piece.BLACK_ROOK.code
                }
            }
            MoveFlag.CASTLE_QUEENSIDE -> {
                if (movingPiece.color == Color.WHITE) {
                    next[0] = 0
                    next[3] = Piece.WHITE_ROOK.code
                } else {
                    next[56] = 0
                    next[59] = Piece.BLACK_ROOK.code
                }
            }
            MoveFlag.NORMAL, MoveFlag.PROMOTION -> Unit
        }

        // Update castling rights when king or rook moves or rook is captured on home square
        if (nextCastling != 0) {
            nextCastling = nextCastling and CASTLING_MASK[fromIdx] and CASTLING_MASK[toIdx]
        }

        val nextSide = sideToMove.opposite
        val nextFullMove = if (sideToMove == Color.BLACK) fullMoveNumber + 1 else fullMoveNumber

        return Position(
            board = next,
            sideToMove = nextSide,
            castlingRights = nextCastling,
            enPassantSquare = nextEp,
            halfMoveClock = nextHalfMove,
            fullMoveNumber = nextFullMove
        )
    }

    fun isInsufficientMaterial(): Boolean {
        var whiteBishops = 0
        var blackBishops = 0
        var whiteKnights = 0
        var blackKnights = 0
        var bishopSquareColors = 0 // bit 0 = dark, bit 1 = light

        for (sq in 0 until 64) {
            val p = Piece.fromCode(board[sq]) ?: continue
            when (p.type) {
                PieceType.PAWN, PieceType.ROOK, PieceType.QUEEN -> return false
                PieceType.KING -> Unit
                PieceType.BISHOP -> {
                    if (p.color == Color.WHITE) whiteBishops++ else blackBishops++
                    val isLight = (((sq and 7) + (sq ushr 3)) and 1) == 1
                    bishopSquareColors = bishopSquareColors or (if (isLight) 2 else 1)
                }
                PieceType.KNIGHT -> {
                    if (p.color == Color.WHITE) whiteKnights++ else blackKnights++
                }
            }
        }
        val totalMinors = whiteBishops + blackBishops + whiteKnights + blackKnights
        if (totalMinors <= 1) return true // K vs K, K+B vs K, K+N vs K
        // K+B vs K+B (or multiple bishops) all on the same square color
        if (whiteKnights == 0 && blackKnights == 0 && bishopSquareColors != 3) return true
        return false
    }

    /**
     * Evaluates position status (excluding threefold repetition which requires game history).
     */
    fun status(repetitionCount: Int = 1): GameStatus {
        val moves = legalMoves()
        if (moves.isEmpty()) {
            return if (isInCheck()) {
                if (sideToMove == Color.WHITE) GameStatus.CHECKMATE_BLACK_WINS else GameStatus.CHECKMATE_WHITE_WINS
            } else {
                GameStatus.STALEMATE
            }
        }
        if (halfMoveClock >= 150) return GameStatus.DRAW_SEVENTY_FIVE
        if (repetitionCount >= 5) return GameStatus.DRAW_FIVEFOLD
        if (isInsufficientMaterial()) return GameStatus.DRAW_INSUFFICIENT_MATERIAL
        return GameStatus.IN_PROGRESS
    }

    /**
     * Normalized position key (piece placement + side + castling + EP) for opening/repetition matching.
     */
    fun positionKey(): String {
        val parts = toFen().split(' ')
        val ep = if (hasLegalEnPassant()) parts[3] else "-"
        return "${parts[0]} ${parts[1]} ${parts[2]} $ep"
    }

    private fun hasLegalEnPassant() = enPassantSquare >= 0 && legalMoves().any { it.flag == MoveFlag.EN_PASSANT }

    // FIDE 9.2.3. An unavailable capture does not distinguish repeated positions.
    internal val repetitionKey: Long by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (enPassantSquare < 0 || hasLegalEnPassant()) zobristHash
        else Zobrist.compute(board, sideToMove, castlingRights, -1)
    }

    fun hasMatingMaterial(side: Color): Boolean {
        val own = pieces(side).map { it.second.type }.filter { it != PieceType.KING }
        if (own.isEmpty() || isInsufficientMaterial()) return false
        if (own == listOf(PieceType.KNIGHT)) {
            return pieces(side.opposite).any { it.second.type !in setOf(PieceType.QUEEN, PieceType.KING) }
        }
        return true
    }

    fun toFen(): String = FenCodec.toFen(this)

    fun materialBalance(): Int {
        var score = 0
        for (sq in 0 until 64) {
            val p = Piece.fromCode(board[sq]) ?: continue
            val v = p.type.materialValue
            score += if (p.color == Color.WHITE) v else -v
        }
        return score
    }

    fun pieces(color: Color? = null): List<Pair<Square, Piece>> {
        val out = ArrayList<Pair<Square, Piece>>(32)
        for (sq in 0 until 64) {
            val p = Piece.fromCode(board[sq]) ?: continue
            if (color == null || p.color == color) {
                out.add(Square(sq) to p)
            }
        }
        return out
    }

    fun copyBoardArray(): IntArray = board.copyOf()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Position) return false
        return sideToMove == other.sideToMove &&
            castlingRights == other.castlingRights &&
            enPassantSquare == other.enPassantSquare &&
            halfMoveClock == other.halfMoveClock &&
            fullMoveNumber == other.fullMoveNumber &&
            board.contentEquals(other.board)
    }

    override fun hashCode(): Int {
        var result = zobristHash.hashCode()
        result = 31 * result + halfMoveClock
        result = 31 * result + fullMoveNumber
        return result
    }

    override fun toString(): String = toFen()

    companion object {
        const val INITIAL_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        val INITIAL: Position by lazy { FenCodec.fromFen(INITIAL_FEN).getOrThrow() }

        private val CASTLING_MASK = IntArray(64) { CastlingRights.ALL }.apply {
            this[0] = CastlingRights.ALL and CastlingRights.WHITE_QUEENSIDE.inv()
            this[4] = CastlingRights.ALL and (CastlingRights.WHITE_KINGSIDE or CastlingRights.WHITE_QUEENSIDE).inv()
            this[7] = CastlingRights.ALL and CastlingRights.WHITE_KINGSIDE.inv()
            this[56] = CastlingRights.ALL and CastlingRights.BLACK_QUEENSIDE.inv()
            this[60] = CastlingRights.ALL and (CastlingRights.BLACK_KINGSIDE or CastlingRights.BLACK_QUEENSIDE).inv()
            this[63] = CastlingRights.ALL and CastlingRights.BLACK_KINGSIDE.inv()
        }

        fun fromFen(fen: String): Result<Position> = FenCodec.fromFen(fen)

        fun fromBoard(
            pieces: Map<Square, Piece>,
            sideToMove: Color = Color.WHITE,
            castlingRights: Int = CastlingRights.NONE,
            enPassantSquare: Square = Square.NONE,
            halfMoveClock: Int = 0,
            fullMoveNumber: Int = 1
        ): Position {
            val arr = IntArray(64)
            for ((sq, piece) in pieces) {
                arr[sq.index] = piece.code
            }
            return Position(
                board = arr,
                sideToMove = sideToMove,
                castlingRights = castlingRights,
                enPassantSquare = enPassantSquare.index,
                halfMoveClock = halfMoveClock,
                fullMoveNumber = fullMoveNumber
            )
        }
    }
}
