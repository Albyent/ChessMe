package com.chessme.core.coach

import com.chessme.core.chess.Color
import com.chessme.core.chess.PgnMoveNode
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec

/**
 * Classifies moves and generates full offline Post-Game Coach Review reports.
 */
class GameReviewEngine {

    /**
     * Evaluates a complete game using the supplied [evaluatePosition] callback (typically Stockfish 19 MultiPV=2).
     * Calls [onProgress] with (currentPly, totalPlies) for smooth UI progress reporting.
     */
    suspend fun reviewGame(
        initialPosition: Position,
        moves: List<PgnMoveNode>,
        openingLookup: (positionKey: String) -> String? = { null },
        evaluatePosition: suspend (fen: String) -> List<CoachPvCandidate>,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): GameReviewReport {
        if (moves.isEmpty()) {
            return GameReviewReport(
                whiteAccuracy = 100.0,
                blackAccuracy = 100.0,
                estimatedWhiteElo = 1200,
                estimatedBlackElo = 1200,
                moves = emptyList(),
                evalGraphWhiteCp = listOf(20),
                mistakePlies = emptyList(),
                whiteSummary = emptyMap(),
                blackSummary = emptyMap()
            )
        }

        val positions = ArrayList<Position>(moves.size + 1)
        positions.add(initialPosition)
        var cur = initialPosition
        for (m in moves) {
            cur = cur.makeMove(m.move)
            positions.add(cur)
        }

        // Evaluate every position (0..moves.size)
        val evals = ArrayList<List<CoachPvCandidate>>(positions.size)
        for (i in positions.indices) {
            onProgress(i, moves.size)
            evals.add(evaluatePosition(positions[i].toFen()))
        }

        val reports = ArrayList<MoveAnalysisReport>(moves.size)
        val graph = ArrayList<Int>(positions.size)
        graph.add(evals[0].firstOrNull()?.whiteCp ?: 20)

        val whiteAccuracies = ArrayList<Double>()
        val blackAccuracies = ArrayList<Double>()
        val whiteCounts = LinkedHashMap<MoveClassification, Int>()
        val blackCounts = LinkedHashMap<MoveClassification, Int>()
        val mistakePlies = ArrayList<Int>()

        for (i in moves.indices) {
            val posBefore = positions[i]
            val posAfter = positions[i + 1]
            val node = moves[i]
            val mover = posBefore.sideToMove

            val beforeCandidates = evals[i]
            val afterCandidates = evals[i + 1]

            val bestBefore = beforeCandidates.firstOrNull()
            val secondBestBefore = beforeCandidates.getOrNull(1)
            val bestAfter = afterCandidates.firstOrNull()

            val posAfterLegalEmpty = posAfter.legalMoves().isEmpty()
            val posAfterCheckmate = posAfterLegalEmpty && posAfter.isInCheck(posAfter.sideToMove)
            val posAfterStalemate = posAfterLegalEmpty && !posAfter.isInCheck(posAfter.sideToMove)

            val whiteCpBefore = bestBefore?.whiteCp ?: 0
            val whiteCpAfter = when {
                posAfterCheckmate -> if (mover == Color.WHITE) 10_000 else -10_000
                posAfterStalemate -> 0
                else -> bestAfter?.whiteCp ?: 0
            }
            val mateBeforeWhite = bestBefore?.mateInWhitePov
            val mateAfterWhite = when {
                posAfterCheckmate -> if (mover == Color.WHITE) 0 else 0
                posAfterStalemate -> null
                else -> bestAfter?.mateInWhitePov
            }

            val mateBeforeMover = mateBeforeWhite?.let { if (mover == Color.WHITE) it else -it }
            val mateAfterMover = when {
                posAfterCheckmate -> 0 // Mover just delivered checkmate!
                posAfterStalemate -> null
                else -> mateAfterWhite?.let { if (mover == Color.WHITE) it else -it }
            }

            val wpBefore = WinProbabilityModel.moverWinPercent(whiteCpBefore, mover)
            val wpAfter = when {
                posAfterCheckmate -> 100.0
                posAfterStalemate -> 50.0
                else -> WinProbabilityModel.moverWinPercent(whiteCpAfter, mover)
            }
            val wpLoss = (wpBefore - wpAfter).coerceAtLeast(0.0)
            val accuracy = WinProbabilityModel.moveAccuracy(wpBefore, wpAfter)

            val bestMoveUci = bestBefore?.pvUci?.firstOrNull()
            val bestMoveSan = bestMoveUci?.let { uci ->
                posBefore.findLegalUciMove(uci)?.let { SanCodec.toSan(posBefore, it) }
            }
            val bestLineSan = formatPvToSan(posBefore, bestBefore?.pvUci.orEmpty().take(6))

            val openingName = if (i < 16) openingLookup(posAfter.positionKey()) else null

            val classification = classifyMove(
                posBefore = posBefore,
                posAfter = posAfter,
                playedUci = node.move.toUci(),
                bestMoveUci = bestMoveUci,
                wpBefore = wpBefore,
                wpAfter = wpAfter,
                wpLoss = wpLoss,
                secondBestWhiteCp = secondBestBefore?.whiteCp,
                mover = mover,
                isBook = openingName != null && wpLoss < 4.0 && !posAfterCheckmate && !posAfterStalemate,
                deliveredCheckmate = posAfterCheckmate,
                missedForcedMate = mateBeforeMover != null && mateBeforeMover > 0 && !posAfterCheckmate && (mateAfterMover == null || mateAfterMover <= 0)
            )

            val tactics = TacticalMotifDetector.analyzeMove(
                posBefore = posBefore,
                playedMove = node.move,
                posAfter = posAfter,
                classification = classification,
                bestMoveUci = bestMoveUci,
                mateBeforeMover = mateBeforeMover,
                mateAfterMover = mateAfterMover
            )

            val (explanation, spoken) = CoachExplanationGenerator.generate(
                posBefore = posBefore,
                playedMove = node.move,
                san = node.san,
                classification = classification,
                bestMoveSan = bestMoveSan,
                tactics = tactics,
                openingName = openingName
            )

            reports.add(
                MoveAnalysisReport(
                    ply = i + 1,
                    mover = mover,
                    san = node.san,
                    uci = node.move.toUci(),
                    fenBefore = posBefore.toFen(),
                    fenAfter = posAfter.toFen(),
                    evalBeforeWhiteCp = whiteCpBefore,
                    evalAfterWhiteCp = whiteCpAfter,
                    mateBeforeWhitePov = mateBeforeWhite,
                    mateAfterWhitePov = mateAfterWhite,
                    classification = classification,
                    bestMoveUci = bestMoveUci,
                    bestMoveSan = bestMoveSan,
                    bestLineSan = bestLineSan,
                    motifs = tactics.motifs,
                    explanation = explanation,
                    spokenExplanation = spoken,
                    arrows = tactics.arrows,
                    accuracy = accuracy
                )
            )
            graph.add(whiteCpAfter)

            if (mover == Color.WHITE) {
                whiteAccuracies.add(accuracy)
                whiteCounts[classification] = (whiteCounts[classification] ?: 0) + 1
            } else {
                blackAccuracies.add(accuracy)
                blackCounts[classification] = (blackCounts[classification] ?: 0) + 1
            }
            if (classification.isMistakeOrWorse) {
                mistakePlies.add(i + 1)
            }
        }

        val whiteAvg = if (whiteAccuracies.isEmpty()) 100.0 else whiteAccuracies.average()
        val blackAvg = if (blackAccuracies.isEmpty()) 100.0 else blackAccuracies.average()

        return GameReviewReport(
            whiteAccuracy = whiteAvg,
            blackAccuracy = blackAvg,
            estimatedWhiteElo = WinProbabilityModel.estimatePerformanceElo(whiteAvg),
            estimatedBlackElo = WinProbabilityModel.estimatePerformanceElo(blackAvg),
            moves = reports,
            evalGraphWhiteCp = graph,
            mistakePlies = mistakePlies,
            whiteSummary = whiteCounts,
            blackSummary = blackCounts
        )
    }

    private fun classifyMove(
        posBefore: Position,
        posAfter: Position,
        playedUci: String,
        bestMoveUci: String?,
        wpBefore: Double,
        wpAfter: Double,
        wpLoss: Double,
        secondBestWhiteCp: Int?,
        mover: Color,
        isBook: Boolean,
        deliveredCheckmate: Boolean = false,
        missedForcedMate: Boolean = false
    ): MoveClassification {
        if (deliveredCheckmate) return MoveClassification.BEST
        if (isBook) return MoveClassification.BOOK

        val isTopMove = bestMoveUci != null && playedUci == bestMoveUci
        val playedMoveObj = posBefore.findLegalUciMove(playedUci)
        val materialBefore = posBefore.materialBalance() * (if (mover == Color.WHITE) 1 else -1)
        val materialAfter = posAfter.materialBalance() * (if (mover == Color.WHITE) 1 else -1)
        val isSacrifice = (materialAfter <= materialBefore - 2) ||
            (playedMoveObj != null &&
                posAfter.isSquareAttacked(playedMoveObj.to, mover.opposite) &&
                (posAfter.pieceAt(playedMoveObj.to)?.type?.materialValue ?: 0) >= 3)

        if (isTopMove) {
            val secondWp = secondBestWhiteCp?.let { WinProbabilityModel.moverWinPercent(it, mover) }
            val uniquenessGap = if (secondWp != null) wpBefore - secondWp else 0.0
            if (isSacrifice && wpAfter >= 60.0 && uniquenessGap >= 12.0) return MoveClassification.BRILLIANT
            if (uniquenessGap >= 15.0 && wpAfter >= 45.0) return MoveClassification.GREAT
            return MoveClassification.BEST
        }

        if (missedForcedMate) {
            return if (wpAfter <= 65.0) MoveClassification.BLUNDER else MoveClassification.MISSED_WIN
        }

        if (wpBefore >= 82.0 && wpAfter <= 60.0) return MoveClassification.MISSED_WIN

        return when {
            wpLoss <= 2.0 -> MoveClassification.BEST
            wpLoss <= 5.5 -> MoveClassification.GOOD
            wpLoss <= 11.0 -> MoveClassification.INACCURACY
            wpLoss <= 21.0 -> MoveClassification.MISTAKE
            else -> MoveClassification.BLUNDER
        }
    }

    private fun formatPvToSan(startPos: Position, pvUci: List<String>): List<String> {
        val out = ArrayList<String>(pvUci.size)
        var pos = startPos
        for (uci in pvUci) {
            val m = pos.findLegalUciMove(uci) ?: break
            out.add(SanCodec.toSan(pos, m))
            pos = pos.makeMove(m)
        }
        return out
    }
}
