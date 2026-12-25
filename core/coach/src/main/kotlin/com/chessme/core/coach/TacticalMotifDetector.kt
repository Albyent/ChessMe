package com.chessme.core.coach

import com.chessme.core.chess.Color
import com.chessme.core.chess.Move
import com.chessme.core.chess.MoveFlag
import com.chessme.core.chess.MoveGenerator
import com.chessme.core.chess.Piece
import com.chessme.core.chess.PieceType
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec
import com.chessme.core.chess.Square
import kotlin.math.abs

data class DetectedTactics(
    val motifs: List<TacticalMotif>,
    val arrows: List<BoardArrow>,
    val primaryTarget: Pair<Square, Piece>? = null,
    val secondaryTarget: Pair<Square, Piece>? = null,
    val hangingSquare: Pair<Square, Piece>? = null
)

/**
 * Pure-Kotlin deterministic chess motif detector (zero LLM hallucinations).
 * Inspects exact board geometry before/after a move and compares with Stockfish's best line.
 */
object TacticalMotifDetector {

    fun analyzeMove(
        posBefore: Position,
        playedMove: Move,
        posAfter: Position,
        classification: MoveClassification,
        bestMoveUci: String?,
        mateBeforeMover: Int?,
        mateAfterMover: Int?
    ): DetectedTactics {
        val mover = posBefore.sideToMove
        val enemy = mover.opposite
        val motifs = LinkedHashSet<TacticalMotif>()
        val arrows = ArrayList<BoardArrow>()

        val movedPiece = posAfter.pieceAt(playedMove.to)
        val boardAfter = posAfter.copyBoardArray()

        // 1. Checkmate missed / allowed (mateAfterMover == 0 means mover just delivered checkmate!)
        if (mateBeforeMover != null && mateBeforeMover > 0 && mateAfterMover != 0 && (mateAfterMover == null || mateAfterMover <= 0)) {
            motifs.add(TacticalMotif.MISSED_MATE)
        }
        if (mateAfterMover != null && mateAfterMover < 0 && (mateBeforeMover == null || mateBeforeMover >= 0)) {
            motifs.add(TacticalMotif.ALLOWED_MATE)
        }

        // 2. Fork detection: moved piece attacks >= 2 valuable enemy targets (King or piece >= value or undefended)
        var primaryTarget: Pair<Square, Piece>? = null
        var secondaryTarget: Pair<Square, Piece>? = null
        if (movedPiece != null && !classification.isMistakeOrWorse) {
            val attackedTargets = findPiecesAttackedBySquare(posAfter, playedMove.to, enemy)
                .filter { (sq, target) ->
                    target.type == PieceType.KING ||
                        target.type.materialValue > movedPiece.type.materialValue ||
                        (target.type.materialValue >= 3 && MoveGenerator.attackersOf(boardAfter, sq.index, enemy).isEmpty())
                }
                .sortedByDescending { if (it.second.type == PieceType.KING) 100 else it.second.type.materialValue }

            if (attackedTargets.size >= 2) {
                motifs.add(TacticalMotif.FORK)
                primaryTarget = attackedTargets[0]
                secondaryTarget = attackedTargets[1]
                arrows.add(BoardArrow(playedMove.to.index, primaryTarget.first.index, ArrowKind.FORK_TARGET))
                arrows.add(BoardArrow(playedMove.to.index, secondaryTarget.first.index, ArrowKind.FORK_TARGET))
            }
        }

        // 3. Pin / Skewer detection on sliding piece moves (only when not a mistake/blunder!)
        if (movedPiece != null && !classification.isMistakeOrWorse &&
            movedPiece.type in setOf(PieceType.BISHOP, PieceType.ROOK, PieceType.QUEEN)
        ) {
            val rayHit = detectPinOrSkewer(posAfter, playedMove.to, movedPiece.type, enemy)
            if (rayHit != null) {
                val (motif, front, back) = rayHit
                motifs.add(motif)
                if (primaryTarget == null) {
                    primaryTarget = front
                    secondaryTarget = back
                }
                arrows.add(BoardArrow(playedMove.to.index, back.first.index, ArrowKind.PIN_RAY))
            }
        }

        // 4. Hanging / undefended friendly piece left behind (for inaccuracies / mistakes / blunders)
        var hangingPiece: Pair<Square, Piece>? = null
        if (classification.isMistakeOrWorse || classification == MoveClassification.INACCURACY) {
            hangingPiece = findWorstHangingPiece(posAfter, mover)
            if (hangingPiece != null) {
                motifs.add(TacticalMotif.HANGING_PIECE)
                val attackerSq = MoveGenerator.attackersOf(boardAfter, hangingPiece.first.index, enemy).firstOrNull()
                if (attackerSq != null) {
                    arrows.add(BoardArrow(attackerSq.index, hangingPiece.first.index, ArrowKind.THREAT))
                }
            }
        }

        // 5. Castling / King safety & Opening development
        if (playedMove.flag == MoveFlag.CASTLE_KINGSIDE || playedMove.flag == MoveFlag.CASTLE_QUEENSIDE) {
            motifs.add(TacticalMotif.KING_SAFETY)
        } else if (posBefore.fullMoveNumber <= 10 && movedPiece != null &&
            movedPiece.type in setOf(PieceType.KNIGHT, PieceType.BISHOP) &&
            (playedMove.from.rank == 0 || playedMove.from.rank == 7)
        ) {
            motifs.add(TacticalMotif.DEVELOPMENT)
        }

        // 6. Central control
        val centerSquares = setOf(27, 28, 35, 36) // d4, e4, d5, e5
        if (playedMove.to.index in centerSquares && !classification.isMistakeOrWorse) {
            motifs.add(TacticalMotif.CENTER_CONTROL)
        }

        // 7. Rook on open file
        if (movedPiece?.type == PieceType.ROOK && isOpenFile(posAfter, playedMove.to.file)) {
            motifs.add(TacticalMotif.ROOK_OPEN_FILE)
        }

        // 8. Passed pawn advance
        if (movedPiece?.type == PieceType.PAWN && isPassedPawn(posAfter, playedMove.to, mover)) {
            motifs.add(TacticalMotif.PASSED_PAWN)
        }

        // 9. Endgame opposition
        if (isKingPawnEndgame(posAfter) && movedPiece?.type == PieceType.KING) {
            val wk = posAfter.kingSquare(Color.WHITE)
            val bk = posAfter.kingSquare(Color.BLACK)
            val df = abs(wk.file - bk.file)
            val dr = abs(wk.rank - bk.rank)
            if ((df == 0 && dr == 2) || (dr == 0 && df == 2)) {
                motifs.add(TacticalMotif.ENDGAME_OPPOSITION)
            }
        }

        // 10. Best-move suggestion arrow when a significantly better move existed
        if (bestMoveUci != null && bestMoveUci != playedMove.toUci() &&
            (classification.isMistakeOrWorse || classification == MoveClassification.INACCURACY)
        ) {
            val bestMove = posBefore.findLegalUciMove(bestMoveUci)
            if (bestMove != null) {
                arrows.add(0, BoardArrow(bestMove.from.index, bestMove.to.index, ArrowKind.BEST_MOVE))
            }
        }

        return DetectedTactics(
            motifs = motifs.toList(),
            arrows = arrows,
            primaryTarget = primaryTarget,
            secondaryTarget = secondaryTarget,
            hangingSquare = hangingPiece
        )
    }

    private fun findPiecesAttackedBySquare(pos: Position, sq: Square, targetColor: Color): List<Pair<Square, Piece>> {
        val board = pos.copyBoardArray()
        val attacker = pos.pieceAt(sq) ?: return emptyList()
        val out = ArrayList<Pair<Square, Piece>>()
        for (idx in 0 until 64) {
            val target = pos.pieceAt(idx) ?: continue
            if (target.color != targetColor) continue
            if (sq in MoveGenerator.attackersOf(board, idx, attacker.color)) {
                out.add(Square(idx) to target)
            }
        }
        return out
    }

    private fun detectPinOrSkewer(
        pos: Position,
        sliderSq: Square,
        sliderType: PieceType,
        enemy: Color
    ): Triple<TacticalMotif, Pair<Square, Piece>, Pair<Square, Piece>>? {
        val dirs = when (sliderType) {
            PieceType.BISHOP -> listOf(-1 to 1, 1 to 1, -1 to -1, 1 to -1)
            PieceType.ROOK -> listOf(0 to 1, 0 to -1, -1 to 0, 1 to 0)
            PieceType.QUEEN -> listOf(-1 to 1, 1 to 1, -1 to -1, 1 to -1, 0 to 1, 0 to -1, -1 to 0, 1 to 0)
            else -> return null
        }

        for ((df, dr) in dirs) {
            var f = sliderSq.file + df
            var r = sliderSq.rank + dr
            var first: Pair<Square, Piece>? = null
            while (f in 0..7 && r in 0..7) {
                val p = pos.pieceAt(f, r)
                if (p != null) {
                    if (p.color != enemy) break
                    if (first == null) {
                        first = Square.of(f, r) to p
                    } else {
                        val second = Square.of(f, r) to p
                        val v1 = if (first.second.type == PieceType.KING) 100 else first.second.type.materialValue
                        val v2 = if (second.second.type == PieceType.KING) 100 else second.second.type.materialValue
                        if (v2 == 100 && v1 < 100) {
                            return Triple(TacticalMotif.ABSOLUTE_PIN, first, second)
                        }
                        if (v2 > v1 && v2 >= 5) {
                            return Triple(TacticalMotif.RELATIVE_PIN, first, second)
                        }
                        if (v1 > v2 && v1 >= 5 && v2 >= 3) {
                            return Triple(TacticalMotif.SKEWER, first, second)
                        }
                        break
                    }
                }
                f += df
                r += dr
            }
        }
        return null
    }

    private fun findWorstHangingPiece(pos: Position, friendly: Color): Pair<Square, Piece>? {
        val board = pos.copyBoardArray()
        val enemy = friendly.opposite
        var worst: Pair<Square, Piece>? = null
        var worstVal = 0

        for (sq in 0 until 64) {
            val piece = pos.pieceAt(sq) ?: continue
            if (piece.color != friendly || piece.type == PieceType.KING) continue
            val attackers = MoveGenerator.attackersOf(board, sq, enemy)
            if (attackers.isEmpty()) continue
            val defenders = MoveGenerator.attackersOf(board, sq, friendly)
            val cheapestAttacker = attackers.minOf { pos.pieceAt(it)?.type?.materialValue ?: 9 }

            val isHanging = (defenders.isEmpty()) ||
                (cheapestAttacker < piece.type.materialValue) ||
                (attackers.size > defenders.size && piece.type.materialValue >= 3)

            if (isHanging && piece.type.materialValue > worstVal) {
                worstVal = piece.type.materialValue
                worst = Square(sq) to piece
            }
        }
        return worst
    }

    private fun isOpenFile(pos: Position, file: Int): Boolean {
        for (rank in 0..7) {
            if (pos.pieceAt(file, rank)?.type == PieceType.PAWN) return false
        }
        return true
    }

    private fun isPassedPawn(pos: Position, sq: Square, color: Color): Boolean {
        val enemyPawn = Piece.of(color.opposite, PieceType.PAWN)
        val ranksAhead = if (color == Color.WHITE) (sq.rank + 1)..7 else 0 until sq.rank
        for (r in ranksAhead) {
            for (f in (sq.file - 1).coerceAtLeast(0)..(sq.file + 1).coerceAtMost(7)) {
                if (pos.pieceAt(f, r) == enemyPawn) return false
            }
        }
        return true
    }

    private fun isKingPawnEndgame(pos: Position): Boolean {
        for (sq in 0 until 64) {
            val p = pos.pieceAt(sq) ?: continue
            if (p.type != PieceType.KING && p.type != PieceType.PAWN) return false
        }
        return true
    }
}

object CoachExplanationGenerator {

    fun generate(
        posBefore: Position,
        playedMove: Move,
        san: String,
        classification: MoveClassification,
        bestMoveSan: String?,
        tactics: DetectedTactics,
        openingName: String? = null
    ): Pair<String, String> {
        val pieceName = pieceDisplayName(posBefore.pieceAt(playedMove.from)?.type)
        val toSq = playedMove.to.toAlgebraic()

        val text = when {
            classification == MoveClassification.BOOK -> {
                if (!openingName.isNullOrBlank()) {
                    "Standard book move in the $openingName."
                } else {
                    "Standard opening theory keeping your pieces coordinated."
                }
            }

            TacticalMotif.MISSED_MATE in tactics.motifs && bestMoveSan != null ->
                "Misses a forced checkmate. Playing $bestMoveSan starts a winning mating sequence."

            TacticalMotif.ALLOWED_MATE in tactics.motifs ->
                "Opens a mating attack against your king." +
                    (bestMoveSan?.let { " Defending with $it kept the position alive." } ?: "")

            TacticalMotif.FORK in tactics.motifs && tactics.primaryTarget != null && tactics.secondaryTarget != null -> {
                val t1 = "${pieceDisplayName(tactics.primaryTarget.second.type)} on ${tactics.primaryTarget.first.toAlgebraic()}"
                val t2 = "${pieceDisplayName(tactics.secondaryTarget.second.type)} on ${tactics.secondaryTarget.first.toAlgebraic()}"
                "Forks the $t1 and the $t2 at once. Your opponent can only save one."
            }

            TacticalMotif.ABSOLUTE_PIN in tactics.motifs && tactics.primaryTarget != null && tactics.secondaryTarget != null -> {
                val front = pieceDisplayName(tactics.primaryTarget.second.type)
                val back = pieceDisplayName(tactics.secondaryTarget.second.type)
                "Creates an absolute pin on the $front on ${tactics.primaryTarget.first.toAlgebraic()} against the $back behind it — it legally cannot move."
            }

            TacticalMotif.RELATIVE_PIN in tactics.motifs && tactics.primaryTarget != null && tactics.secondaryTarget != null -> {
                val front = pieceDisplayName(tactics.primaryTarget.second.type)
                val back = pieceDisplayName(tactics.secondaryTarget.second.type)
                "Pins the $front on ${tactics.primaryTarget.first.toAlgebraic()} to the more valuable $back behind it."
            }

            TacticalMotif.SKEWER in tactics.motifs && tactics.primaryTarget != null && tactics.secondaryTarget != null -> {
                val front = pieceDisplayName(tactics.primaryTarget.second.type)
                val back = pieceDisplayName(tactics.secondaryTarget.second.type)
                "Skewers the $front on ${tactics.primaryTarget.first.toAlgebraic()}, exposing the $back behind it."
            }

            TacticalMotif.HANGING_PIECE in tactics.motifs && tactics.hangingSquare != null -> {
                val hung = pieceDisplayName(tactics.hangingSquare.second.type)
                val sq = tactics.hangingSquare.first.toAlgebraic()
                val bestHint = bestMoveSan?.let { " Playing $it protected your material." } ?: ""
                "Leaves your $hung on $sq undefended and vulnerable to capture.$bestHint"
            }

            // Always explain mistakes/blunders BEFORE positive strategic motifs so blunders are NEVER praised!
            classification == MoveClassification.BLUNDER -> {
                val bestHint = bestMoveSan?.let { " $it was much stronger here." } ?: ""
                "Gives away decisive material or position control.$bestHint"
            }

            classification == MoveClassification.MISTAKE -> {
                val bestHint = bestMoveSan?.let { " Prefer $it to keep control of the position." } ?: ""
                "Weakens your position and hands over initiative.$bestHint"
            }

            classification == MoveClassification.MISSED_WIN -> {
                val bestHint = bestMoveSan?.let { " $it led to a decisive advantage." } ?: ""
                "Lets a winning opportunity slip away.$bestHint"
            }

            classification == MoveClassification.INACCURACY -> {
                val bestHint = bestMoveSan?.let { " $it was slightly more accurate." } ?: ""
                "Playable move, though a stronger continuation was available.$bestHint"
            }

            classification == MoveClassification.BRILLIANT ->
                "A sharp tactical sacrifice on $toSq that seizes the initiative and improves your position."

            classification == MoveClassification.GREAT ->
                "The only strong move in the position, keeping your advantage intact."

            TacticalMotif.KING_SAFETY in tactics.motifs ->
                "Tucks the king to safety and brings the rook toward the center."

            TacticalMotif.ENDGAME_OPPOSITION in tactics.motifs ->
                "Takes direct king opposition to restrict the enemy king and control key squares."

            TacticalMotif.PASSED_PAWN in tactics.motifs ->
                "Pushes a passed pawn forward, tying down enemy pieces to stop promotion."

            TacticalMotif.ROOK_OPEN_FILE in tactics.motifs ->
                "Places the rook on an open file to control key entry squares."

            TacticalMotif.DEVELOPMENT in tactics.motifs ->
                "Develops the $pieceName into an active square toward the center."

            classification == MoveClassification.BEST ->
                "The strongest continuation in this position, keeping every piece working together."

            else ->
                "Solid move that maintains balance and piece coordination."
        }

        val spoken = toSpokenTts(san, text)
        return text to spoken
    }

    fun toSpokenTts(san: String, explanation: String): String {
        val base = san
            .replace("O-O-O", "castles queenside")
            .replace("O-O", "castles kingside")
        val withPiece = when (base.firstOrNull()) {
            'N' -> "Knight ${base.drop(1)}"
            'B' -> "Bishop ${base.drop(1)}"
            'R' -> "Rook ${base.drop(1)}"
            'Q' -> "Queen ${base.drop(1)}"
            'K' -> "King ${base.drop(1)}"
            else -> base
        }
        val spokenSan = withPiece
            .replace("+", " check")
            .replace("#", " checkmate")
            .replace("x", " takes ")
        return "$spokenSan. $explanation"
    }

    private fun pieceDisplayName(type: PieceType?): String = when (type) {
        PieceType.PAWN -> "pawn"
        PieceType.KNIGHT -> "knight"
        PieceType.BISHOP -> "bishop"
        PieceType.ROOK -> "rook"
        PieceType.QUEEN -> "queen"
        PieceType.KING -> "king"
        null -> "piece"
    }
}
