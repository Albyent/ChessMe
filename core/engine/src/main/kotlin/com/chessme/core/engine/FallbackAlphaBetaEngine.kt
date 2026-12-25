package com.chessme.core.engine

import com.chessme.core.chess.Color
import com.chessme.core.chess.Move
import com.chessme.core.chess.PieceType
import com.chessme.core.chess.Position
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext
import kotlin.math.max

/**
 * Pure-Kotlin alpha-beta + quiescence fallback engine.
 * Used when a native Stockfish binary is absent for an ABI (such as x86_64 emulators) or inside lightweight previews.
 */
class FallbackAlphaBetaEngine : UciEngine {
    override val engineName: String = "ChessMe Local Engine"
    override val isNativeStockfish: Boolean = false

    override suspend fun ensureStarted(): Boolean = true
    override suspend fun stop() = Unit
    override suspend fun close() = Unit

    override fun analyzeStream(fen: String, config: EngineSearchConfig): Flow<EngineAnalysis> = flow {
        val maxDepth = config.depth.coerceIn(1, 4)
        val deadlineMs = if (config.moveTimeMs > 0) System.currentTimeMillis() + config.moveTimeMs else Long.MAX_VALUE
        val ctx = currentCoroutineContext()
        for (d in 1..maxDepth) {
            ctx.ensureActive()
            val res = searchSync(fen, d, config.multiPv.coerceIn(1, 3), deadlineMs, ctx)
            emit(res)
            if (System.currentTimeMillis() >= deadlineMs) break
        }
    }.flowOn(Dispatchers.Default)

    override suspend fun analyzeOnce(fen: String, config: EngineSearchConfig): EngineAnalysis =
        withContext(Dispatchers.Default) {
            val d = config.depth.coerceIn(1, 4)
            val deadlineMs = if (config.moveTimeMs > 0) System.currentTimeMillis() + config.moveTimeMs else Long.MAX_VALUE
            searchSync(fen, d, config.multiPv.coerceIn(1, 8), deadlineMs, coroutineContext)
        }

    private fun searchSync(
        fen: String,
        depth: Int,
        multiPv: Int,
        deadlineMs: Long,
        ctx: CoroutineContext
    ): EngineAnalysis {
        val pos = Position.fromFen(fen).getOrNull() ?: return EngineAnalysis(fen)
        val legal = pos.legalMoves()
        if (legal.isEmpty()) {
            val score = if (pos.isInCheck()) EvalScore.Mate(-1) else EvalScore.Centipawns(0)
            return EngineAnalysis(fen, depth, listOf(PvLine(1, depth, score, emptyList())), null)
        }

        val orderedRoot = legal.sortedByDescending { moveScoreHint(pos, it) }
        val scored = ArrayList<Pair<Move, Int>>(orderedRoot.size)
        for (move in orderedRoot) {
            ctx.ensureActive()
            val next = pos.makeMove(move)
            val s = -negamax(next, depth - 1, ply = 1, alphaInit = -30_000, beta = 30_000, deadlineMs = deadlineMs, ctx = ctx)
            scored.add(move to s)
            if (scored.size >= multiPv && System.currentTimeMillis() >= deadlineMs) break
        }
        scored.sortByDescending { it.second }

        val topLines = scored.take(multiPv).mapIndexed { idx, (move, scoreCp) ->
            // Checkmate at ply p from root scores (30_000 - p); mate-in-1 (p=1) -> +29_999 -> Mate(1)
            val eval = when {
                scoreCp > 25_000 -> EvalScore.Mate(max(1, (30_000 - scoreCp + 1) / 2))
                scoreCp < -25_000 -> EvalScore.Mate(-max(1, (30_000 + scoreCp + 1) / 2))
                else -> EvalScore.Centipawns(scoreCp)
            }
            PvLine(
                multiPvIndex = idx + 1,
                depth = depth,
                score = eval,
                pvUci = listOf(move.toUci()),
                nodes = legal.size.toLong() * (1L shl depth)
            )
        }
        return EngineAnalysis(
            fen = fen,
            depth = depth,
            lines = topLines,
            bestMoveUci = scored.firstOrNull()?.first?.toUci()
        )
    }

    private fun negamax(
        pos: Position,
        depth: Int,
        ply: Int,
        alphaInit: Int,
        beta: Int,
        deadlineMs: Long,
        ctx: CoroutineContext
    ): Int {
        ctx.ensureActive()
        val moves = pos.legalMoves()
        if (moves.isEmpty()) {
            return if (pos.isInCheck()) -30_000 + ply else 0
        }
        if (depth <= 0 || System.currentTimeMillis() >= deadlineMs) {
            return quiescence(pos, alphaInit, beta, qDepth = 3)
        }

        var alpha = alphaInit
        val ordered = moves.sortedByDescending { moveScoreHint(pos, it) }
        var best = -30_000
        for (m in ordered) {
            val score = -negamax(pos.makeMove(m), depth - 1, ply + 1, -beta, -alpha, deadlineMs, ctx)
            if (score > best) best = score
            if (score > alpha) alpha = score
            if (alpha >= beta) break
        }
        return best
    }

    private fun quiescence(pos: Position, alphaInit: Int, beta: Int, qDepth: Int): Int {
        val standPat = evaluate(pos)
        if (standPat >= beta) return beta
        var alpha = max(alphaInit, standPat)
        if (qDepth <= 0) return alpha

        val captures = pos.legalMoves().filter { it.isCapture || it.promotion != null }
            .sortedByDescending { moveScoreHint(pos, it) }
        for (m in captures) {
            val score = -quiescence(pos.makeMove(m), -beta, -alpha, qDepth - 1)
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun moveScoreHint(pos: Position, m: Move): Int {
        var score = 0
        if (m.isCapture) {
            val victim = pos.pieceAt(m.to)?.type?.materialValue ?: 1
            val attacker = pos.pieceAt(m.from)?.type?.materialValue ?: 1
            score += victim * 100 - attacker * 10
        }
        m.promotion?.let { score += it.materialValue * 90 }
        return score
    }

    private fun evaluate(pos: Position): Int {
        var whiteScore = 0
        for (sq in 0 until 64) {
            val p = pos.pieceAt(sq) ?: continue
            val r = if (p.color == Color.WHITE) sq ushr 3 else 7 - (sq ushr 3)
            val f = sq and 7
            val centerBonus = (3 - kotlin.math.abs(3 - f) - kotlin.math.abs(3 - r)).coerceAtLeast(0) * 6
            val base = when (p.type) {
                PieceType.PAWN -> 100 + r * 8 + centerBonus
                PieceType.KNIGHT -> 320 + centerBonus * 3
                PieceType.BISHOP -> 330 + centerBonus * 2
                PieceType.ROOK -> 500 + (if (r == 6) 20 else 0)
                PieceType.QUEEN -> 900 + centerBonus
                PieceType.KING -> if (r == 0 && (f <= 2 || f >= 6)) 20 else 0
            }
            whiteScore += if (p.color == Color.WHITE) base else -base
        }
        return if (pos.sideToMove == Color.WHITE) whiteScore else -whiteScore
    }
}
