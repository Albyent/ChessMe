package com.chessme.core.database

import com.chessme.core.chess.*
import com.chessme.core.coach.GameReviewReport
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class PracticeRecord(val id: String, val topic: String, val clean: Int = 0, val assisted: Int = 0, val lastDay: Long = 0)

@Serializable
data class SessionCard(val id: String, val label: String, val drill: MultiMoveDrill, val recallId: String? = null, val topic: String = id,
    val rating: Int? = null, val gameUrl: String? = null, val setup: String? = null,
    val alternatives: Map<Int, List<String>> = emptyMap())

@Serializable
data class StudySession(
    val day: Long, val cards: List<SessionCard>, val index: Int = 0, val ply: Int = 0,
    val help: Int = 0, val clean: Int = 0, val solved: Boolean = false, val error: String = ""
) {
    val current get() = cards.getOrNull(index)
    fun validate() {
        require(index in 0..cards.size && help in 0..2 && clean in 0..cards.size)
        for (card in cards) {
            val d = card.drill
            require(d.solutionUci.size % 2 == 1)
            d.solutionUci.fold(Position.fromFen(d.fen).getOrThrow()) { b, u ->
                b.makeMove(requireNotNull(b.findLegalUciMove(u)))
            }
        }
        current?.let {
            require(if (solved) ply == it.drill.solutionUci.size else ply in it.drill.solutionUci.indices && ply % 2 == 0)
        }
    }
    fun board(): Position {
        val d = requireNotNull(current).drill
        return d.solutionUci.take(ply).fold(Position.fromFen(d.fen).getOrThrow()) { b,u ->
            b.makeMove(requireNotNull(b.findLegalUciMove(u)))
        }
    }
    fun play(move: Move): StudySession {
        val d = current?.drill ?: return this
        if (solved || ply !in d.solutionUci.indices) return this
        val pos = board()
        val legal = pos.findLegalUciMove(move.toUci()) ?: return this
        val after = pos.makeMove(legal)
        val mate = after.isInCheck() && after.legalMoves().isEmpty()
        val alternative = legal.toUci() in current?.alternatives?.get(ply).orEmpty() ||
            (ply == 0 && d.solutionUci.size == 1 && legal.toUci() in d.acceptableUci)
        if (!mate && !alternative && legal.toUci() != d.solutionUci[ply]) {
            val reason = (if (ply == 0) d.refutations[legal.toUci()] else null)
                ?: "Try a different continuation. ${d.explanation.ifBlank { "Check the opponent’s forcing replies." }}"
            return copy(help = maxOf(1, help), error = "${SanCodec.toSan(pos, legal)} · $reason")
        }
        val done = mate || alternative || ply + 1 == d.solutionUci.size
        val actualCards = if (mate || alternative) cards.toMutableList().apply {
            this[index] = this[index].copy(drill = d.copy(solutionUci = d.solutionUci.take(ply) + legal.toUci(),
                successBody = if (legal.toUci() == d.solutionUci[ply]) d.successBody
                    else if (mate) "Checkmate." else "Accepted alternative · ${SanCodec.toSan(pos, legal)}"))
        } else cards
        return copy(cards = actualCards, ply = ply + if (done) 1 else 2, solved = done, help = help.coerceAtMost(1),
            clean = clean + if (done && help == 0) 1 else 0, error = "")
    }
}

fun sparringMet(spec: SparringSpec, game: ChessGame, side: Color, moves: Int, score: Int?): Boolean {
    val status = game.status
    if (status.isOver) {
        val mate = if (side == Color.WHITE) GameStatus.CHECKMATE_WHITE_WINS else GameStatus.CHECKMATE_BLACK_WINS
        return status == mate || (spec.objectiveType == "HOLD_DRAW" && status.resultString == "1/2-1/2")
    }
    if (game.currentPosition.sideToMove != side || moves < spec.minUserMoves || score == null) return false
    return when (spec.objectiveType) {
        "WIN_ADVANTAGE", "HOLD_DRAW", "SOLID_PLAY" -> score >= spec.targetCp
        else -> false
    }
}

/** Snapshot a queue. Completing a card must not reorder the cards still on screen. */
object StudyPlanner {
    private val json = Json { ignoreUnknownKeys = true }
    fun nextLesson(lessons: List<LessonContent>, progress: Map<String,LessonProgressRecord>, tier: Int): LessonContent? {
        val open = lessons.filter { progress[it.id]?.mastered != true }
        return open.firstOrNull { (progress[it.id]?.currentStep ?: 0) > 1 }
            ?: open.firstOrNull { it.tier >= tier } ?: open.firstOrNull()
    }
    fun puzzleCard(p: PuzzleContent): SessionCard {
        val before = Position.fromFen(p.fen).getOrThrow()
        val setup = p.movesUci.first()
        val after = before.makeMove(requireNotNull(before.findLegalUciMove(setup)))
        return SessionCard("puzzle/${p.id}", "Mixed practice",
            MultiMoveDrill("Calculate", after.toFen(), "Find the best continuation.", p.movesUci.drop(1),
                successBody = "Theme · ${p.primaryMotif}", objective = "SOLVE",
                explanation = "Check forcing moves first. What changed after ${SanCodec.toSan(before, before.findLegalUciMove(setup)!!)}?"),
            topic = "motif/${p.primaryMotif}", rating = p.rating, gameUrl = p.gameUrl, setup = setup, alternatives = p.alternatives)
    }

    fun plan(content: ContentDatabaseRepository, journal: UserJournalRepository, profile: String, recallOnly: Boolean): StudySession {
        val lessons = content.getAllLessons()
        val history = journal.practiceHistory()
        val stats = journal.getUserStats(lessons)
        val cards = mutableListOf<SessionCard>()
        fun lessonCard(id: String, label: String, due: Boolean) {
            val l = lessons.find { it.id == id } ?: return
            if (cards.any { it.topic == id }) return
            val drills = l.masterclass?.drills ?: return
            val n = drills.indices.minWithOrNull(compareBy<Int> { history["$id/$it"]?.lastDay ?: -1L }
                .thenBy { history["$id/$it"]?.clean ?: 0 }.thenByDescending { it }) ?: return
            cards.add(SessionCard("$id/$n", "$label · ${l.title}", drills[n], if (due) id else null, id))
        }
        journal.getDueConceptLessonIds().take(if (recallOnly) 20 else 2).forEach { lessonCard(it, "Due review", true) }
        if (!recallOnly) {
            val weak = history.values.groupBy { it.topic }.mapValues { (_,v) -> v.sumOf { it.assisted * 2 - it.clean } }
            weak.entries.sortedByDescending { it.value }.filter { it.value > 0 && it.key.startsWith("t") }
                .take(1).forEach { lessonCard(it.key, "Extra practice", false) }
            for (g in journal.getSavedGames(30)) {
                val raw = g.reviewJson ?: continue
                val side = when {
                    g.whiteName.equals(profile,true) && !g.blackName.equals(profile,true) -> Color.WHITE
                    g.blackName.equals(profile,true) && !g.whiteName.equals(profile,true) -> Color.BLACK
                    else -> continue
                }
                val report = runCatching { json.decodeFromString<GameReviewReport>(raw) }.getOrNull() ?: continue
                val m = report.moves.firstOrNull { m ->
                    m.mover == side && m.classification.isMistakeOrWorse && m.bestMoveUci != null &&
                        (history["game/${g.createdAtMillis}/${m.ply}"]?.clean ?: 0) == 0 &&
                        Position.fromFen(m.fenBefore).getOrNull()?.findLegalUciMove(m.bestMoveUci!!) != null
                } ?: continue
                cards.add(SessionCard("game/${g.createdAtMillis}/${m.ply}", "From your game · ${g.openingName}",
                    MultiMoveDrill("Try again",m.fenBefore,"Find the continuation suggested in your review.",listOf(m.bestMoveUci!!),
                        successBody="You played ${m.san}. ${m.explanation}", explanation="Consider what your opponent can take after each candidate.")))
                break
            }
            val puzzleTopic = weak.entries.filter { it.value > 0 && it.key.startsWith("motif/") }.maxByOrNull { it.value }?.key?.removePrefix("motif/")
            val seen = history.keys.filter { it.startsWith("puzzle/") }.map { it.removePrefix("puzzle/") }.toSet()
            val puzzle = content.getPuzzles(puzzleTopic ?: "All", 0, 3500, stats.puzzleRating, seen, 1).firstOrNull()
                ?: content.getPuzzles("All",0,3500,stats.puzzleRating,seen,1).firstOrNull()
            puzzle?.let { cards.add(puzzleCard(it)) }
            nextLesson(lessons,journal.getLessonProgressMap(),if (stats.diagnosticCompleted) stats.recommendedTier else 0)?.let { l ->
                val d = l.masterclass?.drills?.firstOrNull()
                if (d != null && cards.none { it.topic == l.id }) cards.add(SessionCard("${l.id}/0","Next lesson · ${l.title}",d,topic=l.id))
            }
        }
        return StudySession(LocalDate.now().toEpochDay(),cards)
    }
}
