package com.chessme.core.chess

/**
 * Complete FIDE-compliant legal move generator and attack detector.
 */
object MoveGenerator {
    private val KNIGHT_DF = intArrayOf(-2, -1, 1, 2, 2, 1, -1, -2)
    private val KNIGHT_DR = intArrayOf(1, 2, 2, 1, -1, -2, -2, -1)

    private val KING_DF = intArrayOf(-1, 0, 1, -1, 1, -1, 0, 1)
    private val KING_DR = intArrayOf(1, 1, 1, 0, 0, -1, -1, -1)

    private val BISHOP_DF = intArrayOf(-1, 1, -1, 1)
    private val BISHOP_DR = intArrayOf(1, 1, -1, -1)

    private val ROOK_DF = intArrayOf(0, 0, -1, 1)
    private val ROOK_DR = intArrayOf(1, -1, 0, 0)

    fun isSquareAttacked(board: IntArray, sqIndex: Int, byColor: Color): Boolean {
        val file = sqIndex and 7
        val rank = sqIndex ushr 3

        val pawnCode = if (byColor == Color.WHITE) Piece.WHITE_PAWN.code else Piece.BLACK_PAWN.code
        val knightCode = if (byColor == Color.WHITE) Piece.WHITE_KNIGHT.code else Piece.BLACK_KNIGHT.code
        val bishopCode = if (byColor == Color.WHITE) Piece.WHITE_BISHOP.code else Piece.BLACK_BISHOP.code
        val rookCode = if (byColor == Color.WHITE) Piece.WHITE_ROOK.code else Piece.BLACK_ROOK.code
        val queenCode = if (byColor == Color.WHITE) Piece.WHITE_QUEEN.code else Piece.BLACK_QUEEN.code
        val kingCode = if (byColor == Color.WHITE) Piece.WHITE_KING.code else Piece.BLACK_KING.code

        // 1. Pawn attacks (a white pawn on rank-1 attacks rank; black pawn on rank+1 attacks rank)
        val pawnRank = if (byColor == Color.WHITE) rank - 1 else rank + 1
        if (pawnRank in 0..7) {
            if (file > 0 && board[(pawnRank shl 3) or (file - 1)] == pawnCode) return true
            if (file < 7 && board[(pawnRank shl 3) or (file + 1)] == pawnCode) return true
        }

        // 2. Knight attacks
        for (i in 0 until 8) {
            val nf = file + KNIGHT_DF[i]
            val nr = rank + KNIGHT_DR[i]
            if (nf in 0..7 && nr in 0..7 && board[(nr shl 3) or nf] == knightCode) return true
        }

        // 3. King attacks
        for (i in 0 until 8) {
            val kf = file + KING_DF[i]
            val kr = rank + KING_DR[i]
            if (kf in 0..7 && kr in 0..7 && board[(kr shl 3) or kf] == kingCode) return true
        }

        // 4. Diagonal sliders (Bishop / Queen)
        for (d in 0 until 4) {
            var f = file + BISHOP_DF[d]
            var r = rank + BISHOP_DR[d]
            while (f in 0..7 && r in 0..7) {
                val c = board[(r shl 3) or f]
                if (c != 0) {
                    if (c == bishopCode || c == queenCode) return true
                    break
                }
                f += BISHOP_DF[d]
                r += BISHOP_DR[d]
            }
        }

        // 5. Orthogonal sliders (Rook / Queen)
        for (d in 0 until 4) {
            var f = file + ROOK_DF[d]
            var r = rank + ROOK_DR[d]
            while (f in 0..7 && r in 0..7) {
                val c = board[(r shl 3) or f]
                if (c != 0) {
                    if (c == rookCode || c == queenCode) return true
                    break
                }
                f += ROOK_DF[d]
                r += ROOK_DR[d]
            }
        }

        return false
    }

    /**
     * Returns all squares containing pieces of [byColor] that currently attack [sqIndex].
     */
    fun attackersOf(board: IntArray, sqIndex: Int, byColor: Color): List<Square> {
        val result = ArrayList<Square>(6)
        val file = sqIndex and 7
        val rank = sqIndex ushr 3

        val pawnCode = if (byColor == Color.WHITE) Piece.WHITE_PAWN.code else Piece.BLACK_PAWN.code
        val knightCode = if (byColor == Color.WHITE) Piece.WHITE_KNIGHT.code else Piece.BLACK_KNIGHT.code
        val bishopCode = if (byColor == Color.WHITE) Piece.WHITE_BISHOP.code else Piece.BLACK_BISHOP.code
        val rookCode = if (byColor == Color.WHITE) Piece.WHITE_ROOK.code else Piece.BLACK_ROOK.code
        val queenCode = if (byColor == Color.WHITE) Piece.WHITE_QUEEN.code else Piece.BLACK_QUEEN.code
        val kingCode = if (byColor == Color.WHITE) Piece.WHITE_KING.code else Piece.BLACK_KING.code

        val pawnRank = if (byColor == Color.WHITE) rank - 1 else rank + 1
        if (pawnRank in 0..7) {
            if (file > 0) {
                val s = (pawnRank shl 3) or (file - 1)
                if (board[s] == pawnCode) result.add(Square(s))
            }
            if (file < 7) {
                val s = (pawnRank shl 3) or (file + 1)
                if (board[s] == pawnCode) result.add(Square(s))
            }
        }
        for (i in 0 until 8) {
            val nf = file + KNIGHT_DF[i]
            val nr = rank + KNIGHT_DR[i]
            if (nf in 0..7 && nr in 0..7) {
                val s = (nr shl 3) or nf
                if (board[s] == knightCode) result.add(Square(s))
            }
        }
        for (i in 0 until 8) {
            val kf = file + KING_DF[i]
            val kr = rank + KING_DR[i]
            if (kf in 0..7 && kr in 0..7) {
                val s = (kr shl 3) or kf
                if (board[s] == kingCode) result.add(Square(s))
            }
        }
        for (d in 0 until 4) {
            var f = file + BISHOP_DF[d]
            var r = rank + BISHOP_DR[d]
            while (f in 0..7 && r in 0..7) {
                val s = (r shl 3) or f
                val c = board[s]
                if (c != 0) {
                    if (c == bishopCode || c == queenCode) result.add(Square(s))
                    break
                }
                f += BISHOP_DF[d]
                r += BISHOP_DR[d]
            }
        }
        for (d in 0 until 4) {
            var f = file + ROOK_DF[d]
            var r = rank + ROOK_DR[d]
            while (f in 0..7 && r in 0..7) {
                val s = (r shl 3) or f
                val c = board[s]
                if (c != 0) {
                    if (c == rookCode || c == queenCode) result.add(Square(s))
                    break
                }
                f += ROOK_DF[d]
                r += ROOK_DR[d]
            }
        }
        return result
    }

    fun generateLegalMoves(position: Position): List<Move> {
        val board = position.board
        val side = position.sideToMove
        val enemy = side.opposite
        val kingCode = if (side == Color.WHITE) Piece.WHITE_KING.code else Piece.BLACK_KING.code
        var kingSq = -1
        for (sq in 0 until 64) {
            if (board[sq] == kingCode) {
                kingSq = sq
                break
            }
        }
        if (kingSq < 0) return emptyList()

        val moves = ArrayList<Move>(48)
        val scratch = board.copyOf()

        fun addIfLegal(move: Move) {
            val fromIdx = move.from.index
            val toIdx = move.to.index
            val savedFrom = scratch[fromIdx]
            val savedTo = scratch[toIdx]
            var savedEpSq = -1
            var savedEpCode = 0

            scratch[fromIdx] = 0
            scratch[toIdx] = if (move.promotion != null) {
                Piece.of(side, move.promotion).code
            } else {
                savedFrom
            }

            if (move.flag == MoveFlag.EN_PASSANT) {
                savedEpSq = if (side == Color.WHITE) toIdx - 8 else toIdx + 8
                savedEpCode = scratch[savedEpSq]
                scratch[savedEpSq] = 0
            }

            val newKingSq = if (savedFrom == kingCode) toIdx else kingSq
            val legal = !isSquareAttacked(scratch, newKingSq, enemy)

            // Restore scratch board
            scratch[fromIdx] = savedFrom
            scratch[toIdx] = savedTo
            if (savedEpSq >= 0) {
                scratch[savedEpSq] = savedEpCode
            }

            if (legal) moves.add(move)
        }

        fun isFriendly(code: Int): Boolean =
            if (side == Color.WHITE) code in 1..6 else code in 7..12

        fun isEnemy(code: Int): Boolean =
            if (side == Color.WHITE) code in 7..12 else code in 1..6

        for (sq in 0 until 64) {
            val code = board[sq]
            if (!isFriendly(code)) continue
            val piece = Piece.fromCode(code)!!
            val f = sq and 7
            val r = sq ushr 3
            val fromSquare = Square(sq)

            when (piece.type) {
                PieceType.PAWN -> {
                    val dir = if (side == Color.WHITE) 1 else -1
                    val startRank = if (side == Color.WHITE) 1 else 6
                    val promoRank = if (side == Color.WHITE) 7 else 0
                    val nextRank = r + dir

                    if (nextRank in 0..7) {
                        // Single push
                        val pushSq = (nextRank shl 3) or f
                        if (board[pushSq] == 0) {
                            if (nextRank == promoRank) {
                                for (pt in PieceType.PROMOTION_TYPES) {
                                    addIfLegal(Move(fromSquare, Square(pushSq), pt, MoveFlag.PROMOTION, false))
                                }
                            } else {
                                addIfLegal(Move(fromSquare, Square(pushSq), null, MoveFlag.NORMAL, false))
                                // Double push
                                if (r == startRank) {
                                    val dblSq = ((r + 2 * dir) shl 3) or f
                                    if (board[dblSq] == 0) {
                                        addIfLegal(Move(fromSquare, Square(dblSq), null, MoveFlag.DOUBLE_PAWN_PUSH, false))
                                    }
                                }
                            }
                        }

                        // Diagonal captures & en passant
                        for (df in intArrayOf(-1, 1)) {
                            val cf = f + df
                            if (cf !in 0..7) continue
                            val capSq = (nextRank shl 3) or cf
                            if (isEnemy(board[capSq])) {
                                if (nextRank == promoRank) {
                                    for (pt in PieceType.PROMOTION_TYPES) {
                                        addIfLegal(Move(fromSquare, Square(capSq), pt, MoveFlag.PROMOTION, true))
                                    }
                                } else {
                                    addIfLegal(Move(fromSquare, Square(capSq), null, MoveFlag.NORMAL, true))
                                }
                            } else if (capSq == position.enPassantSquare && board[capSq] == 0 &&
                                board[(fromSquare.index and 56) + cf] == Piece.of(position.sideToMove.opposite, PieceType.PAWN).code) {
                                addIfLegal(Move(fromSquare, Square(capSq), null, MoveFlag.EN_PASSANT, true))
                            }
                        }
                    }
                }

                PieceType.KNIGHT -> {
                    for (i in 0 until 8) {
                        val nf = f + KNIGHT_DF[i]
                        val nr = r + KNIGHT_DR[i]
                        if (nf !in 0..7 || nr !in 0..7) continue
                        val target = (nr shl 3) or nf
                        val tc = board[target]
                        if (!isFriendly(tc)) {
                            addIfLegal(Move(fromSquare, Square(target), null, MoveFlag.NORMAL, tc != 0))
                        }
                    }
                }

                PieceType.BISHOP -> generateSliders(board, fromSquare, f, r, BISHOP_DF, BISHOP_DR, ::isFriendly, ::addIfLegal)

                PieceType.ROOK -> generateSliders(board, fromSquare, f, r, ROOK_DF, ROOK_DR, ::isFriendly, ::addIfLegal)

                PieceType.QUEEN -> {
                    generateSliders(board, fromSquare, f, r, BISHOP_DF, BISHOP_DR, ::isFriendly, ::addIfLegal)
                    generateSliders(board, fromSquare, f, r, ROOK_DF, ROOK_DR, ::isFriendly, ::addIfLegal)
                }

                PieceType.KING -> {
                    for (i in 0 until 8) {
                        val kf = f + KING_DF[i]
                        val kr = r + KING_DR[i]
                        if (kf !in 0..7 || kr !in 0..7) continue
                        val target = (kr shl 3) or kf
                        val tc = board[target]
                        if (!isFriendly(tc)) {
                            addIfLegal(Move(fromSquare, Square(target), null, MoveFlag.NORMAL, tc != 0))
                        }
                    }

                    // Castling (checked directly for empty squares and non-attacked path)
                    if (side == Color.WHITE && sq == 4 && !isSquareAttacked(board, 4, Color.BLACK)) {
                        if ((position.castlingRights and CastlingRights.WHITE_KINGSIDE) != 0 &&
                            board[5] == 0 && board[6] == 0 && board[7] == Piece.WHITE_ROOK.code &&
                            !isSquareAttacked(board, 5, Color.BLACK) &&
                            !isSquareAttacked(board, 6, Color.BLACK)
                        ) {
                            moves.add(Move(Square(4), Square(6), null, MoveFlag.CASTLE_KINGSIDE, false))
                        }
                        if ((position.castlingRights and CastlingRights.WHITE_QUEENSIDE) != 0 &&
                            board[1] == 0 && board[2] == 0 && board[3] == 0 && board[0] == Piece.WHITE_ROOK.code &&
                            !isSquareAttacked(board, 3, Color.BLACK) &&
                            !isSquareAttacked(board, 2, Color.BLACK)
                        ) {
                            moves.add(Move(Square(4), Square(2), null, MoveFlag.CASTLE_QUEENSIDE, false))
                        }
                    } else if (side == Color.BLACK && sq == 60 && !isSquareAttacked(board, 60, Color.WHITE)) {
                        if ((position.castlingRights and CastlingRights.BLACK_KINGSIDE) != 0 &&
                            board[61] == 0 && board[62] == 0 && board[63] == Piece.BLACK_ROOK.code &&
                            !isSquareAttacked(board, 61, Color.WHITE) &&
                            !isSquareAttacked(board, 62, Color.WHITE)
                        ) {
                            moves.add(Move(Square(60), Square(62), null, MoveFlag.CASTLE_KINGSIDE, false))
                        }
                        if ((position.castlingRights and CastlingRights.BLACK_QUEENSIDE) != 0 &&
                            board[57] == 0 && board[58] == 0 && board[59] == 0 && board[56] == Piece.BLACK_ROOK.code &&
                            !isSquareAttacked(board, 59, Color.WHITE) &&
                            !isSquareAttacked(board, 58, Color.WHITE)
                        ) {
                            moves.add(Move(Square(60), Square(58), null, MoveFlag.CASTLE_QUEENSIDE, false))
                        }
                    }
                }
            }
        }
        return moves
    }

    private inline fun generateSliders(
        board: IntArray,
        from: Square,
        startFile: Int,
        startRank: Int,
        dfs: IntArray,
        drs: IntArray,
        isFriendly: (Int) -> Boolean,
        addIfLegal: (Move) -> Unit
    ) {
        for (d in dfs.indices) {
            var f = startFile + dfs[d]
            var r = startRank + drs[d]
            while (f in 0..7 && r in 0..7) {
                val target = (r shl 3) or f
                val tc = board[target]
                if (tc == 0) {
                    addIfLegal(Move(from, Square(target), null, MoveFlag.NORMAL, false))
                } else {
                    if (!isFriendly(tc)) {
                        addIfLegal(Move(from, Square(target), null, MoveFlag.NORMAL, true))
                    }
                    break
                }
                f += dfs[d]
                r += drs[d]
            }
        }
    }
}
