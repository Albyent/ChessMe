package com.chessme.core.chess

enum class Color {
    WHITE, BLACK;

    val opposite: Color
        get() = if (this == WHITE) BLACK else WHITE

    val index: Int
        get() = if (this == WHITE) 0 else 1

    val fenChar: Char
        get() = if (this == WHITE) 'w' else 'b'

    companion object {
        fun fromFen(c: Char): Color? = when (c) {
            'w' -> WHITE
            'b' -> BLACK
            else -> null
        }
    }
}

enum class PieceType(val symbol: Char, val materialValue: Int, val pieceIndex: Int) {
    PAWN('P', 1, 0),
    KNIGHT('N', 3, 1),
    BISHOP('B', 3, 2),
    ROOK('R', 5, 3),
    QUEEN('Q', 9, 4),
    KING('K', 0, 5);

    companion object {
        val PROMOTION_TYPES = listOf(QUEEN, ROOK, BISHOP, KNIGHT)

        fun fromChar(c: Char): PieceType? = when (c.uppercaseChar()) {
            'P' -> PAWN
            'N' -> KNIGHT
            'B' -> BISHOP
            'R' -> ROOK
            'Q' -> QUEEN
            'K' -> KING
            else -> null
        }
    }
}

/**
 * Compact encoded chess piece (1..12). 0 represents an empty square.
 */
enum class Piece(val color: Color, val type: PieceType, val code: Int, val fenChar: Char) {
    WHITE_PAWN(Color.WHITE, PieceType.PAWN, 1, 'P'),
    WHITE_KNIGHT(Color.WHITE, PieceType.KNIGHT, 2, 'N'),
    WHITE_BISHOP(Color.WHITE, PieceType.BISHOP, 3, 'B'),
    WHITE_ROOK(Color.WHITE, PieceType.ROOK, 4, 'R'),
    WHITE_QUEEN(Color.WHITE, PieceType.QUEEN, 5, 'Q'),
    WHITE_KING(Color.WHITE, PieceType.KING, 6, 'K'),
    BLACK_PAWN(Color.BLACK, PieceType.PAWN, 7, 'p'),
    BLACK_KNIGHT(Color.BLACK, PieceType.KNIGHT, 8, 'n'),
    BLACK_BISHOP(Color.BLACK, PieceType.BISHOP, 9, 'b'),
    BLACK_ROOK(Color.BLACK, PieceType.ROOK, 10, 'r'),
    BLACK_QUEEN(Color.BLACK, PieceType.QUEEN, 11, 'q'),
    BLACK_KING(Color.BLACK, PieceType.KING, 12, 'k');

    val zobristIndex: Int get() = code - 1

    companion object {
        private val BY_CODE: Array<Piece?> = arrayOfNulls<Piece>(13).apply {
            entries.forEach { this[it.code] = it }
        }

        fun fromCode(code: Int): Piece? = if (code in 1..12) BY_CODE[code] else null

        fun of(color: Color, type: PieceType): Piece {
            val base = if (color == Color.WHITE) 1 else 7
            return BY_CODE[base + type.pieceIndex]!!
        }

        fun fromFen(c: Char): Piece? = when (c) {
            'P' -> WHITE_PAWN
            'N' -> WHITE_KNIGHT
            'B' -> WHITE_BISHOP
            'R' -> WHITE_ROOK
            'Q' -> WHITE_QUEEN
            'K' -> WHITE_KING
            'p' -> BLACK_PAWN
            'n' -> BLACK_KNIGHT
            'b' -> BLACK_BISHOP
            'r' -> BLACK_ROOK
            'q' -> BLACK_QUEEN
            'k' -> BLACK_KING
            else -> null
        }
    }
}

/**
 * Square index 0..63 where a1=0, h1=7, a8=56, h8=63.
 */
@JvmInline
value class Square(val index: Int) {
    val file: Int get() = index and 7
    val rank: Int get() = index ushr 3
    val isLight: Boolean get() = ((file + rank) and 1) == 1

    fun toAlgebraic(): String = "${('a' + file)}${('1' + rank)}"

    override fun toString(): String = toAlgebraic()

    companion object {
        val NONE = Square(-1)

        fun of(file: Int, rank: Int): Square {
            require(file in 0..7 && rank in 0..7) { "Invalid square ($file, $rank)" }
            return Square((rank shl 3) or file)
        }

        fun fromAlgebraic(s: String): Square? {
            if (s.length != 2) return null
            val f = s[0].lowercaseChar() - 'a'
            val r = s[1] - '1'
            if (f !in 0..7 || r !in 0..7) return null
            return Square((r shl 3) or f)
        }
    }
}

object CastlingRights {
    const val NONE = 0
    const val WHITE_KINGSIDE = 1
    const val WHITE_QUEENSIDE = 2
    const val BLACK_KINGSIDE = 4
    const val BLACK_QUEENSIDE = 8
    const val ALL = WHITE_KINGSIDE or WHITE_QUEENSIDE or BLACK_KINGSIDE or BLACK_QUEENSIDE

    fun toFen(mask: Int): String {
        if (mask == 0) return "-"
        return buildString(4) {
            if ((mask and WHITE_KINGSIDE) != 0) append('K')
            if ((mask and WHITE_QUEENSIDE) != 0) append('Q')
            if ((mask and BLACK_KINGSIDE) != 0) append('k')
            if ((mask and BLACK_QUEENSIDE) != 0) append('q')
        }
    }

    fun fromFen(s: String): Int? {
        if (s == "-") return NONE
        if (s.isEmpty() || s.length > 4) return null
        var mask = 0
        for (ch in s) {
            val bit = when (ch) {
                'K' -> WHITE_KINGSIDE
                'Q' -> WHITE_QUEENSIDE
                'k' -> BLACK_KINGSIDE
                'q' -> BLACK_QUEENSIDE
                else -> return null
            }
            if ((mask and bit) != 0) return null
            mask = mask or bit
        }
        return mask
    }
}

enum class MoveFlag {
    NORMAL,
    DOUBLE_PAWN_PUSH,
    EN_PASSANT,
    CASTLE_KINGSIDE,
    CASTLE_QUEENSIDE,
    PROMOTION
}

data class Move(
    val from: Square,
    val to: Square,
    val promotion: PieceType? = null,
    val flag: MoveFlag = if (promotion != null) MoveFlag.PROMOTION else MoveFlag.NORMAL,
    val isCapture: Boolean = false
) {
    fun toUci(): String = buildString(5) {
        append(from.toAlgebraic())
        append(to.toAlgebraic())
        if (promotion != null) {
            append(promotion.symbol.lowercaseChar())
        }
    }

    override fun toString(): String = toUci()

    companion object {
        fun parseUciEndpoints(uci: String): Triple<Square, Square, PieceType?>? {
            if (uci.length !in 4..5) return null
            val from = Square.fromAlgebraic(uci.substring(0, 2)) ?: return null
            val to = Square.fromAlgebraic(uci.substring(2, 4)) ?: return null
            val promo = if (uci.length == 5) {
                PieceType.fromChar(uci[4])?.takeIf { it in PieceType.PROMOTION_TYPES } ?: return null
            } else {
                null
            }
            return Triple(from, to, promo)
        }
    }
}

enum class GameStatus {
    IN_PROGRESS,
    CHECKMATE_WHITE_WINS,
    CHECKMATE_BLACK_WINS,
    STALEMATE,
    DRAW_FIFTY_MOVE,
    DRAW_THREEFOLD,
    DRAW_INSUFFICIENT_MATERIAL,
    DRAW_FIVEFOLD,
    DRAW_SEVENTY_FIVE,
    DRAW_AGREEMENT,
    RESIGNED_WHITE,
    RESIGNED_BLACK,
    TIMEOUT_WHITE_WINS,
    TIMEOUT_BLACK_WINS;

    val isOver: Boolean get() = this != IN_PROGRESS

    val resultString: String
        get() = when (this) {
            IN_PROGRESS -> "*"
            CHECKMATE_WHITE_WINS, RESIGNED_BLACK, TIMEOUT_WHITE_WINS -> "1-0"
            CHECKMATE_BLACK_WINS, RESIGNED_WHITE, TIMEOUT_BLACK_WINS -> "0-1"
            STALEMATE, DRAW_FIFTY_MOVE, DRAW_THREEFOLD, DRAW_FIVEFOLD, DRAW_SEVENTY_FIVE,
            DRAW_INSUFFICIENT_MATERIAL, DRAW_AGREEMENT -> "1/2-1/2"
        }
}
