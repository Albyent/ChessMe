package com.chessme.core.coach

import com.chessme.core.chess.Color
import com.chessme.core.chess.Square
import kotlinx.serialization.Serializable

@Serializable
enum class MoveClassification(val symbol: String, val label: String) {
    BOOK("Book", "Book"),
    BRILLIANT("!!", "Brilliant"),
    GREAT("!", "Great"),
    BEST("★", "Best"),
    GOOD("", "Good"),
    INACCURACY("?!", "Inaccuracy"),
    MISTAKE("?", "Mistake"),
    BLUNDER("??", "Blunder"),
    MISSED_WIN("×", "Missed win");

    val isMistakeOrWorse: Boolean
        get() = this == MISTAKE || this == BLUNDER || this == MISSED_WIN
}

@Serializable
enum class ArrowKind {
    BEST_MOVE,
    THREAT,
    FORK_TARGET,
    PIN_RAY,
    CANDIDATE
}

@Serializable
data class BoardArrow(
    val fromIndex: Int,
    val toIndex: Int,
    val kind: ArrowKind
) {
    val from: Square get() = Square(fromIndex)
    val to: Square get() = Square(toIndex)
}

@Serializable
enum class TacticalMotif(val displayName: String) {
    FORK("Fork"),
    ABSOLUTE_PIN("Absolute pin"),
    RELATIVE_PIN("Relative pin"),
    SKEWER("Skewer"),
    HANGING_PIECE("Undefended piece"),
    BACK_RANK_THREAT("Back-rank weakness"),
    MISSED_MATE("Missed checkmate"),
    ALLOWED_MATE("Allowed checkmate"),
    SACRIFICE("Tactical sacrifice"),
    PASSED_PAWN("Passed pawn"),
    KING_SAFETY("King safety"),
    DEVELOPMENT("Development"),
    CENTER_CONTROL("Center control"),
    ROOK_OPEN_FILE("Open file control"),
    ENDGAME_OPPOSITION("King opposition")
}

@Serializable
data class CoachPvCandidate(
    val pvUci: List<String>,
    val whiteCp: Int,
    val mateInWhitePov: Int? = null
)

@Serializable
data class MoveAnalysisReport(
    val ply: Int, // 1-based ply
    val mover: Color,
    val san: String,
    val uci: String,
    val fenBefore: String,
    val fenAfter: String,
    val evalBeforeWhiteCp: Int,
    val evalAfterWhiteCp: Int,
    val mateBeforeWhitePov: Int? = null,
    val mateAfterWhitePov: Int? = null,
    val classification: MoveClassification,
    val bestMoveUci: String?,
    val bestMoveSan: String?,
    val bestLineSan: List<String>,
    val motifs: List<TacticalMotif>,
    val explanation: String,
    val spokenExplanation: String,
    val arrows: List<BoardArrow>,
    val accuracy: Double
)

@Serializable
data class GameReviewReport(
    val moves: List<MoveAnalysisReport>,
    val evalGraphWhiteCp: List<Int>,
    val mistakePlies: List<Int>,
    val whiteSummary: Map<MoveClassification, Int>,
    val blackSummary: Map<MoveClassification, Int>
) {
    // Recompute from the moves so that reviews saved by older versions follow the same rule.
    val whiteAccuracy: Double? get() = accuracyFor(Color.WHITE)
    val blackAccuracy: Double? get() = accuracyFor(Color.BLACK)

    private fun accuracyFor(side: Color): Double? =
        moves.filter { it.mover == side && it.classification != MoveClassification.BOOK }
            .takeIf { it.isNotEmpty() }?.map { it.accuracy }?.average()
}
