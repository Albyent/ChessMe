package com.chessme.core.engine

import com.chessme.core.chess.Color
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlin.math.exp

@Serializable
sealed interface EvalScore {
    @Serializable
    data class Centipawns(val cp: Int) : EvalScore

    @Serializable
    data class Mate(val moves: Int) : EvalScore // positive = side to move mates, negative = gets mated

    fun toWhitePov(sideToMove: Color): EvalScore =
        if (sideToMove == Color.WHITE) this else when (this) {
            is Centipawns -> Centipawns(-cp)
            is Mate -> Mate(-moves)
        }

    fun toWhiteCp(sideToMove: Color): Int = when (val w = toWhitePov(sideToMove)) {
        is Centipawns -> w.cp.coerceIn(-10_000, 10_000)
        is Mate -> when {
            w.moves > 0 -> 10_000 - w.moves * 10
            w.moves < 0 -> -10_000 - w.moves * 10
            else -> if (sideToMove == Color.WHITE) -10_000 else 10_000 // Mate(0): sideToMove is checkmated
        }
    }

    fun formatWhitePov(sideToMove: Color): String = when (val w = toWhitePov(sideToMove)) {
        is Centipawns -> {
            val pawns = w.cp / 100.0
            if (w.cp >= 0) "+%.1f".format(pawns) else "%.1f".format(pawns)
        }
        is Mate -> when {
            w.moves > 0 -> "M${w.moves}"
            w.moves < 0 -> "-M${-w.moves}"
            else -> if (sideToMove == Color.WHITE) "-M0" else "M0"
        }
    }

    fun whiteWinProbability(sideToMove: Color): Double {
        val cp = toWhiteCp(sideToMove).coerceIn(-2000, 2000)
        return 1.0 / (1.0 + exp(-0.00368208 * cp))
    }
}

@Serializable
data class PvLine(
    val multiPvIndex: Int = 1,
    val depth: Int = 0,
    val score: EvalScore = EvalScore.Centipawns(0),
    val pvUci: List<String> = emptyList(),
    val nodes: Long = 0L
)

@Serializable
data class EngineAnalysis(
    val fen: String,
    val depth: Int = 0,
    val lines: List<PvLine> = emptyList(),
    val bestMoveUci: String? = null
) {
    val primaryLine: PvLine? get() = lines.firstOrNull { it.multiPvIndex == 1 } ?: lines.firstOrNull()
}

data class EngineSearchConfig(
    val multiPv: Int = 1,
    val depth: Int = 14,
    val moveTimeMs: Long = 600L,
    val limitStrengthElo: Int? = null,
    val skillLevel: Int? = null
)

interface UciEngine {
    val engineName: String
    val isNativeStockfish: Boolean

    suspend fun ensureStarted(): Boolean
    fun analyzeStream(fen: String, config: EngineSearchConfig = EngineSearchConfig(multiPv = 3, depth = 18, moveTimeMs = 1800L)): Flow<EngineAnalysis>
    suspend fun analyzeOnce(fen: String, config: EngineSearchConfig = EngineSearchConfig()): EngineAnalysis
    suspend fun stop()
    suspend fun close()
}
