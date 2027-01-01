package com.chessme.core.coach

import com.chessme.core.chess.Color
import kotlin.math.exp

/**
 * Win-probability and CAPS-style accuracy math (deterministic, 100% offline).
 */
object WinProbabilityModel {

    /**
     * Converts White-POV centipawns to White win probability in [0.0, 100.0].
     */
    fun winPercentFromWhiteCp(whiteCp: Int): Double {
        val clamped = whiteCp.coerceIn(-1500, 1500)
        return 50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * clamped)) - 1.0)
    }

    fun moverWinPercent(whiteCp: Int, mover: Color): Double {
        val whiteWp = winPercentFromWhiteCp(whiteCp)
        return if (mover == Color.WHITE) whiteWp else 100.0 - whiteWp
    }

    /**
     * Move accuracy in [0.0, 100.0] based on win-percentage drop caused by the move.
     */
    fun moveAccuracy(winPercentBefore: Double, winPercentAfter: Double): Double {
        val loss = (winPercentBefore - winPercentAfter).coerceAtLeast(0.0)
        if (loss <= 0.1) return 100.0
        val raw = 103.1668 * exp(-0.04354 * loss) - 3.1669
        return raw.coerceIn(0.0, 100.0)
    }
}
