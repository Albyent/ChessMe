package com.chessme.core.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate

/**
 * Local read-write SQLite journal storing all user progress, custom repertoires,
 * SM-2 review schedules, saved games, cached Coach Reviews, and puzzle history 100% offline.
 */
class UserJournalRepository(context: Context) {

    private val helper = JournalOpenHelper(context.applicationContext)
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    init {
        seedStarterJournalIfEmpty()
    }

    private fun notifyChanged() {
        _revision.value = _revision.value + 1L
    }

    private fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    private fun seedStarterJournalIfEmpty() {
        val db = helper.writableDatabase
        db.rawQuery("SELECT COUNT(*) FROM user_stats", null).use { c ->
            if (c.moveToFirst() && c.getInt(0) == 0) {
                val today = todayEpochDay()
                val starterMoves = listOf(
                    RepertoireMoveRecord(repertoireId = "vienna_gambit", side = "White", linePrefix = "e4 e5 Nc3 Nf6 f4 d5", moveSan = "fxe5", note = "Main Vienna Gambit capture hitting the f6 knight.", nextDueEpochDay = today),
                    RepertoireMoveRecord(repertoireId = "vienna_gambit", side = "White", linePrefix = "e4 e5", moveSan = "Nc3", note = "Enters the Vienna Game.", nextDueEpochDay = today),
                    RepertoireMoveRecord(repertoireId = "vienna_gambit", side = "White", linePrefix = "e4 e5 Nc3 Nf6", moveSan = "f4", note = "Launches the Vienna Gambit strike.", nextDueEpochDay = today),
                    RepertoireMoveRecord(repertoireId = "caro_kann", side = "Black", linePrefix = "e4", moveSan = "c6", note = "Prepares d5 while keeping the light-squared bishop free.", nextDueEpochDay = today),
                    RepertoireMoveRecord(repertoireId = "caro_kann", side = "Black", linePrefix = "e4 c6 d4", moveSan = "d5", note = "Challenges White's center immediately.", nextDueEpochDay = today),
                    RepertoireMoveRecord(repertoireId = "ruy_lopez", side = "White", linePrefix = "e4 e5 Nf3 Nc6", moveSan = "Bb5", note = "Applies classical Spanish pressure on c6.", nextDueEpochDay = today + 2)
                )
                starterMoves.forEach { upsertRepertoireMoveInternal(db, it) }
            }
        }
        db.rawQuery("SELECT COUNT(*) FROM user_stats", null).use { c ->
            if (c.moveToFirst() && c.getInt(0) == 0) {
                val cv = ContentValues().apply {
                    put("id", 1)
                    put("local_play_elo", 1200)
                    put("elo_delta_month", 0)
                    put("puzzle_rating", 1200)
                    put("puzzle_streak", 0)
                    put("best_puzzle_streak", 0)
                    put("daily_streak_days", 1)
                    put("last_active_day", todayEpochDay())
                    put("total_xp", 0)
                }
                db.insert("user_stats", null, cv)
            }
        }
    }

    private val trainingTables = listOf("opening_chapter_progress", "tier_exam_results",
        "woodpecker_cycles", "vision_stats", "practice", "study_sessions")

    fun practiceHistory(): Map<String, PracticeRecord> = buildMap {
        helper.readableDatabase.rawQuery("SELECT * FROM practice", null).use { c ->
            while (c.moveToNext()) put(c.getString(0), PracticeRecord(
                c.getString(0), c.getString(1), c.getInt(2), c.getInt(3), c.getLong(4)))
        }
    }

    fun recordPractice(id: String, topic: String, independent: Boolean) {
        val db = helper.writableDatabase
        db.execSQL("INSERT OR IGNORE INTO practice VALUES (?, ?, 0, 0, 0)", arrayOf(id, topic))
        db.execSQL("UPDATE practice SET clean=clean+?, assisted=assisted+?, last_day=? WHERE id=?",
            arrayOf<Any>(if (independent) 1 else 0, if (independent) 0 else 1, todayEpochDay(), id))
        notifyChanged()
    }

    fun loadSession(mode: String): StudySession? = helper.readableDatabase.rawQuery(
        "SELECT payload FROM study_sessions WHERE mode=?", arrayOf(mode)
    ).use { c ->
        if (c.moveToFirst()) runCatching {
            json.decodeFromString<StudySession>(c.getString(0)).also { it.validate() }
        }.getOrNull() else null
    }

    fun saveSession(mode: String, session: StudySession) {
        helper.writableDatabase.transaction {
            val card = session.current
            if (session.solved && card != null) {
                val previous = loadSession(mode)
                if (previous?.solved != true || previous.current?.id != card.id || previous.day != session.day) {
                    if (mode.startsWith("tactics/") && card.rating != null && session.help == 0) {
                        recordPuzzleResult(card.rating, solved = true)
                    }
                    recordPractice(card.id, card.topic, session.help == 0)
                    card.recallId?.let { recordConceptRecall(it, session.help == 0) }
                }
            }
            execSQL("INSERT OR REPLACE INTO study_sessions VALUES (?, ?)",
                arrayOf(mode, json.encodeToString(StudySession.serializer(), session)))
        }
        notifyChanged()
    }

    private fun trainingSnapshot() = trainingTables.associateWith { table ->
        helper.readableDatabase.rawQuery("SELECT * FROM $table", null).use { c ->
            buildList { while (c.moveToNext()) add(c.columnNames.associateWith { c.getString(c.getColumnIndexOrThrow(it)) }) }
        }
    }

    fun getLessonProgressMap(): Map<String, LessonProgressRecord> {
        val map = LinkedHashMap<String, LessonProgressRecord>()
        helper.readableDatabase.rawQuery(
            "SELECT lesson_id, current_step, mastered, next_review_day, ease_factor, interval_days, mastery_level, recall_count FROM lesson_progress",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val rec = LessonProgressRecord(
                    lessonId = c.getString(0),
                    currentStep = c.getInt(1),
                    mastered = c.getInt(2) == 1,
                    nextReviewEpochDay = c.getLong(3),
                    easeFactor = c.getDouble(4),
                    intervalDays = c.getInt(5),
                    masteryLevel = c.getInt(6),
                    recallCount = c.getInt(7)
                )
                map[rec.lessonId] = rec
            }
        }
        return map
    }

    fun saveLessonProgress(
        lessonId: String,
        step: Int,
        mastered: Boolean,
        xpAwarded: Int = 0,
        masteryLevelOverride: Int? = null
    ) {
        val db = helper.writableDatabase
        val existing = getLessonProgressMap()[lessonId]
        val computedLevel = masteryLevelOverride ?: when {
            mastered -> maxOf(2, existing?.masteryLevel ?: 0)
            step >= 3 -> maxOf(1, existing?.masteryLevel ?: 0)
            else -> existing?.masteryLevel ?: 0
        }
        val schedule = if (mastered) {
            Sm2Scheduler.review(
                currentEase = existing?.easeFactor ?: 2.5,
                currentInterval = existing?.intervalDays ?: 1,
                currentRepetitions = if (existing?.mastered == true) maxOf(1, existing.recallCount) else 0,
                quality = 4,
                todayEpochDay = todayEpochDay()
            )
        } else null

        val cv = ContentValues().apply {
            put("lesson_id", lessonId)
            put("current_step", maxOf(step, existing?.currentStep ?: 0))
            put("mastered", if (mastered || existing?.mastered == true) 1 else 0)
            put("next_review_day", schedule?.nextDueEpochDay ?: (existing?.nextReviewEpochDay ?: 0L))
            put("ease_factor", schedule?.easeFactor ?: (existing?.easeFactor ?: 2.5))
            put("interval_days", schedule?.intervalDays ?: (existing?.intervalDays ?: 1))
            put("mastery_level", maxOf(computedLevel, existing?.masteryLevel ?: 0))
            put("recall_count", existing?.recallCount ?: 0)
        }
        db.insertWithOnConflict("lesson_progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        if (xpAwarded > 0) {
            recordActivityAndXp(xpAwarded)
        }
        notifyChanged()
    }

    fun recordConceptRecall(lessonId: String, passed: Boolean) {
        val db = helper.writableDatabase
        val existing = getLessonProgressMap()[lessonId]
        val prevRecalls = existing?.recallCount ?: 0
        val nextRecalls = if (passed) prevRecalls + 1 else 0
        val nextLevel = when {
            !passed -> 1
            nextRecalls >= 3 -> 4 // Mastered
            else -> 3             // Retained
        }
        val schedule = Sm2Scheduler.review(
            currentEase = existing?.easeFactor ?: 2.5,
            currentInterval = existing?.intervalDays ?: 1,
            currentRepetitions = prevRecalls,
            quality = if (passed) 4 else 2,
            todayEpochDay = todayEpochDay()
        )
        val cv = ContentValues().apply {
            put("lesson_id", lessonId)
            put("current_step", maxOf(5, existing?.currentStep ?: 5))
            put("mastered", 1)
            put("next_review_day", schedule.nextDueEpochDay)
            put("ease_factor", schedule.easeFactor)
            put("interval_days", schedule.intervalDays)
            put("mastery_level", nextLevel)
            put("recall_count", nextRecalls)
        }
        db.insertWithOnConflict("lesson_progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        recordActivityAndXp(if (passed) 20 else 5)
        notifyChanged()
    }

    fun getDueConceptLessonIds(): List<String> {
        val today = todayEpochDay()
        val out = ArrayList<String>()
        helper.readableDatabase.rawQuery(
            "SELECT lesson_id FROM lesson_progress WHERE mastered = 1 AND next_review_day <= ? ORDER BY next_review_day ASC, mastery_level ASC",
            arrayOf(today.toString())
        ).use { c ->
            while (c.moveToNext()) out.add(c.getString(0))
        }
        return out
    }

    fun saveOpeningChapterProgress(chapterId: String, courseId: String, completed: Boolean, drillsPassed: Int) {
        val cv = ContentValues().apply {
            put("chapter_id", chapterId)
            put("course_id", courseId)
            put("completed", if (completed) 1 else 0)
            put("drills_passed", drillsPassed)
        }
        helper.writableDatabase.insertWithOnConflict("opening_chapter_progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        if (completed) recordActivityAndXp(30)
        notifyChanged()
    }

    fun getCompletedOpeningChapterIds(): Set<String> {
        val out = LinkedHashSet<String>()
        helper.readableDatabase.rawQuery(
            "SELECT chapter_id FROM opening_chapter_progress WHERE completed = 1",
            null
        ).use { c ->
            while (c.moveToNext()) out.add(c.getString(0))
        }
        return out
    }

    fun saveTierExamResult(tier: Int, score: Int, total: Int) {
        val existing = getTierExamResults()[tier]
        val bestScore = maxOf(score, existing?.bestScore ?: 0)
        val passed = bestScore * 100 >= total * 75 // 6/8 (75%) passes Blind Tier Exam
        val cv = ContentValues().apply {
            put("tier", tier)
            put("best_score", bestScore)
            put("total", total)
            put("passed", if (passed) 1 else 0)
            put("completed_at", System.currentTimeMillis())
        }
        helper.writableDatabase.insertWithOnConflict("tier_exam_results", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        recordActivityAndXp(if (passed) 60 else 15)
        notifyChanged()
    }

    fun getTierExamResults(): Map<Int, TierExamResult> {
        val out = LinkedHashMap<Int, TierExamResult>()
        helper.readableDatabase.rawQuery(
            "SELECT tier, best_score, total, passed, completed_at FROM tier_exam_results",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val r = TierExamResult(
                    tier = c.getInt(0),
                    bestScore = c.getInt(1),
                    total = c.getInt(2),
                    passed = c.getInt(3) == 1,
                    completedAtMillis = c.getLong(4)
                )
                out[r.tier] = r
            }
        }
        return out
    }

    fun savePlacementResult(recommendedTier: Int, estimatedElo: Int) {
        val cv = ContentValues().apply {
            put("recommended_tier", recommendedTier.coerceIn(0, 5))
            put("diagnostic_completed", 1)
            put("placement_estimate", estimatedElo.coerceIn(400, 2200))
        }
        helper.writableDatabase.update("user_stats", cv, "id = 1", null)
        recordActivityAndXp(35)
        notifyChanged()
    }

    fun recordWoodpeckerCycle(setId: String, elapsedSeconds: Int, accuracyPct: Int) {
        val existing = getWoodpeckerProgress()[setId]
        val nextCycle = (existing?.cycleNum ?: 0) + 1
        val bestSec = if (existing == null || existing.bestSeconds == 0) elapsedSeconds else minOf(existing.bestSeconds, elapsedSeconds)
        val bestAcc = maxOf(existing?.bestAccuracy ?: 0, accuracyPct)
        val cv = ContentValues().apply {
            put("set_id", setId)
            put("cycle_num", nextCycle)
            put("best_seconds", bestSec)
            put("best_accuracy", bestAcc)
            put("completed_count", (existing?.completedCount ?: 0) + 1)
        }
        helper.writableDatabase.insertWithOnConflict("woodpecker_cycles", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        recordActivityAndXp(40)
        notifyChanged()
    }

    fun getWoodpeckerProgress(): Map<String, WoodpeckerCycleRecord> {
        val out = LinkedHashMap<String, WoodpeckerCycleRecord>()
        helper.readableDatabase.rawQuery(
            "SELECT set_id, cycle_num, best_seconds, best_accuracy, completed_count FROM woodpecker_cycles",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val rec = WoodpeckerCycleRecord(
                    setId = c.getString(0),
                    cycleNum = c.getInt(1),
                    bestSeconds = c.getInt(2),
                    bestAccuracy = c.getInt(3),
                    completedCount = c.getInt(4)
                )
                out[rec.setId] = rec
            }
        }
        return out
    }

    fun recordVisionDrill(drillType: String, score: Int) {
        val existing = getVisionStats()[drillType]
        val cv = ContentValues().apply {
            put("drill_type", drillType)
            put("best_score", maxOf(score, existing?.bestScore ?: 0))
            put("total_attempts", (existing?.totalAttempts ?: 0) + 1)
        }
        helper.writableDatabase.insertWithOnConflict("vision_stats", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        recordActivityAndXp(15)
        notifyChanged()
    }

    fun getVisionStats(): Map<String, VisionGymStats> {
        val out = LinkedHashMap<String, VisionGymStats>()
        helper.readableDatabase.rawQuery(
            "SELECT drill_type, best_score, total_attempts FROM vision_stats",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val s = VisionGymStats(c.getString(0), c.getInt(1), c.getInt(2))
                out[s.drillType] = s
            }
        }
        return out
    }

    fun getDueDrillCount(): Int {
        val today = todayEpochDay()
        var total = 0
        helper.readableDatabase.rawQuery("SELECT COUNT(*) FROM repertoire_moves WHERE next_due_day <= ?", arrayOf(today.toString())).use { c ->
            if (c.moveToFirst()) total += c.getInt(0)
        }
        helper.readableDatabase.rawQuery("SELECT COUNT(*) FROM lesson_progress WHERE mastered = 1 AND next_review_day <= ?", arrayOf(today.toString())).use { c ->
            if (c.moveToFirst()) total += c.getInt(0)
        }
        return total
    }

    fun getRepertoireMoves(repertoireId: String? = null): List<RepertoireMoveRecord> {
        val list = ArrayList<RepertoireMoveRecord>()
        val sql = if (repertoireId == null) {
            "SELECT id, repertoire_id, side, line_prefix, move_san, note, ease_factor, interval_days, repetitions, next_due_day FROM repertoire_moves ORDER BY id ASC"
        } else {
            "SELECT id, repertoire_id, side, line_prefix, move_san, note, ease_factor, interval_days, repetitions, next_due_day FROM repertoire_moves WHERE repertoire_id = ? ORDER BY id ASC"
        }
        val args = if (repertoireId == null) null else arrayOf(repertoireId)
        helper.readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list.add(
                    RepertoireMoveRecord(
                        id = c.getLong(0),
                        repertoireId = c.getString(1),
                        side = c.getString(2),
                        linePrefix = c.getString(3),
                        moveSan = c.getString(4),
                        note = c.getString(5),
                        easeFactor = c.getDouble(6),
                        intervalDays = c.getInt(7),
                        repetitions = c.getInt(8),
                        nextDueEpochDay = c.getLong(9)
                    )
                )
            }
        }
        return list
    }

    fun addRepertoireMove(record: RepertoireMoveRecord) {
        upsertRepertoireMoveInternal(helper.writableDatabase, record.copy(nextDueEpochDay = todayEpochDay()))
        notifyChanged()
    }

    fun deleteRepertoireMove(id: Long) {
        helper.writableDatabase.delete("repertoire_moves", "id = ?", arrayOf(id.toString()))
        notifyChanged()
    }

    fun reviewRepertoireMove(id: Long, quality: Int) {
        val move = getRepertoireMoves().firstOrNull { it.id == id } ?: return
        val next = Sm2Scheduler.review(move.easeFactor, move.intervalDays, move.repetitions, quality, todayEpochDay())
        val cv = ContentValues().apply {
            put("ease_factor", next.easeFactor)
            put("interval_days", next.intervalDays)
            put("repetitions", next.repetitions)
            put("next_due_day", next.nextDueEpochDay)
        }
        helper.writableDatabase.update("repertoire_moves", cv, "id = ?", arrayOf(id.toString()))
        recordActivityAndXp(if (quality >= 3) 10 else 2)
        notifyChanged()
    }

    private fun upsertRepertoireMoveInternal(db: SQLiteDatabase, r: RepertoireMoveRecord) {
        val cv = ContentValues().apply {
            put("repertoire_id", r.repertoireId)
            put("side", r.side)
            put("line_prefix", r.linePrefix)
            put("move_san", r.moveSan)
            put("note", r.note)
            put("ease_factor", r.easeFactor)
            put("interval_days", r.intervalDays)
            put("repetitions", r.repetitions)
            put("next_due_day", r.nextDueEpochDay)
        }
        db.insertWithOnConflict("repertoire_moves", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun saveGame(record: SavedGameRecord): Long {
        val cv = ContentValues().apply {
            put("created_at", record.createdAtMillis)
            put("white_name", record.whiteName)
            put("black_name", record.blackName)
            put("result", record.result)
            put("mode", record.mode)
            put("opening_name", record.openingName)
            put("pgn", record.pgn)
            record.whiteAccuracy?.let { put("white_accuracy", it) }
            record.blackAccuracy?.let { put("black_accuracy", it) }
            record.reviewJson?.let { put("review_json", it) }
        }
        val id = if (record.id > 0) {
            helper.writableDatabase.update("saved_games", cv, "id = ?", arrayOf(record.id.toString()))
            record.id
        } else {
            helper.writableDatabase.insert("saved_games", null, cv)
        }
        notifyChanged()
        return id
    }

    fun getSavedGames(limit: Int = 50): List<SavedGameRecord> {
        val list = ArrayList<SavedGameRecord>()
        helper.readableDatabase.rawQuery(
            "SELECT id, created_at, white_name, black_name, result, mode, opening_name, pgn, white_accuracy, black_accuracy, review_json FROM saved_games ORDER BY created_at DESC LIMIT $limit",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    SavedGameRecord(
                        id = c.getLong(0),
                        createdAtMillis = c.getLong(1),
                        whiteName = c.getString(2),
                        blackName = c.getString(3),
                        result = c.getString(4),
                        mode = c.getString(5),
                        openingName = c.getString(6),
                        pgn = c.getString(7),
                        whiteAccuracy = if (c.isNull(8)) null else c.getDouble(8),
                        blackAccuracy = if (c.isNull(9)) null else c.getDouble(9),
                        reviewJson = if (c.isNull(10)) null else c.getString(10)
                    )
                )
            }
        }
        return list
    }

    fun getSavedGameById(id: Long): SavedGameRecord? {
        helper.readableDatabase.rawQuery(
            "SELECT id, created_at, white_name, black_name, result, mode, opening_name, pgn, white_accuracy, black_accuracy, review_json FROM saved_games WHERE id = ? LIMIT 1",
            arrayOf(id.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                return SavedGameRecord(
                    id = c.getLong(0),
                    createdAtMillis = c.getLong(1),
                    whiteName = c.getString(2),
                    blackName = c.getString(3),
                    result = c.getString(4),
                    mode = c.getString(5),
                    openingName = c.getString(6),
                    pgn = c.getString(7),
                    whiteAccuracy = if (c.isNull(8)) null else c.getDouble(8),
                    blackAccuracy = if (c.isNull(9)) null else c.getDouble(9),
                    reviewJson = if (c.isNull(10)) null else c.getString(10)
                )
            }
        }
        return null
    }

    fun deleteSavedGame(id: Long) {
        helper.writableDatabase.delete("saved_games", "id = ?", arrayOf(id.toString()))
        notifyChanged()
    }

    fun getFirstDueRepertoireId(): String? {
        val today = todayEpochDay()
        helper.readableDatabase.rawQuery(
            "SELECT repertoire_id FROM repertoire_moves WHERE next_due_day <= ? ORDER BY next_due_day ASC, id ASC LIMIT 1",
            arrayOf(today.toString())
        ).use { c ->
            if (c.moveToFirst()) return c.getString(0)
        }
        helper.readableDatabase.rawQuery(
            "SELECT repertoire_id FROM repertoire_moves ORDER BY id ASC LIMIT 1",
            null
        ).use { c ->
            if (c.moveToFirst()) return c.getString(0)
        }
        return null
    }

    fun recordPuzzleResult(puzzleRating: Int, solved: Boolean): Int {
        val db = helper.writableDatabase
        val cur = getUserStats(emptyList())
        val expected = 1.0 / (1.0 + Math.pow(10.0, (puzzleRating - cur.puzzleRating) / 400.0))
        val score = if (solved) 1.0 else 0.0
        val newRating = (cur.puzzleRating + (24.0 * (score - expected)).toInt()).coerceIn(400, 2800)
        val delta = newRating - cur.puzzleRating
        val newStreak = if (solved) cur.puzzleStreak + 1 else 0
        val bestStreak = maxOf(cur.bestPuzzleStreak, newStreak)

        val cv = ContentValues().apply {
            put("puzzle_rating", newRating)
            put("puzzle_streak", newStreak)
            put("best_puzzle_streak", bestStreak)
        }
        db.update("user_stats", cv, "id = 1", null)
        recordActivityAndXp(if (solved) 15 else 3)
        notifyChanged()
        return delta
    }

    fun recordBotMatchResult(botElo: Int, scoreForUser: Double) {
        val db = helper.writableDatabase
        val cur = getUserStats(emptyList())
        val expected = 1.0 / (1.0 + Math.pow(10.0, (botElo - cur.localPlayElo) / 400.0))
        val delta = (28.0 * (scoreForUser - expected)).toInt()
        val newElo = (cur.localPlayElo + delta).coerceIn(300, 2900)
        val cv = ContentValues().apply {
            put("local_play_elo", newElo)
            put("elo_delta_month", cur.eloDeltaMonth + delta)
        }
        db.update("user_stats", cv, "id = 1", null)
        recordActivityAndXp(25)
        notifyChanged()
    }

    private fun recordActivityAndXp(xp: Int) {
        val db = helper.writableDatabase
        val today = todayEpochDay()
        db.rawQuery("SELECT daily_streak_days, last_active_day, total_xp FROM user_stats WHERE id = 1", null).use { c ->
            if (c.moveToFirst()) {
                val streak = c.getInt(0)
                val lastDay = c.getLong(1)
                val totalXp = c.getInt(2)
                val nextStreak = when {
                    lastDay == today -> streak
                    lastDay == today - 1 -> streak + 1
                    else -> 1
                }
                val cv = ContentValues().apply {
                    put("daily_streak_days", nextStreak)
                    put("last_active_day", today)
                    put("total_xp", totalXp + xp)
                }
                db.update("user_stats", cv, "id = 1", null)
            }
        }
    }

    fun getUserStats(allLessons: List<LessonContent>): UserProfileStats {
        val progress = getLessonProgressMap()
        val completedChapters = getCompletedOpeningChapterIds().size
        fun tierPct(tiers: Set<Int>): Int {
            val total = allLessons.count { it.tier in tiers }
            if (total == 0) return 0
            val done = allLessons.count { it.tier in tiers && progress[it.id]?.mastered == true }
            return (done * 100) / total
        }

        var stats = UserProfileStats()
        helper.readableDatabase.rawQuery(
            "SELECT local_play_elo, elo_delta_month, puzzle_rating, puzzle_streak, best_puzzle_streak, daily_streak_days, total_xp, recommended_tier, diagnostic_completed, placement_estimate, last_active_day FROM user_stats WHERE id = 1",
            null
        ).use { c ->
            if (c.moveToFirst()) {
                stats = UserProfileStats(
                    localPlayElo = c.getInt(0),
                    eloDeltaMonth = c.getInt(1),
                    puzzleRating = c.getInt(2),
                    puzzleStreak = c.getInt(3),
                    bestPuzzleStreak = c.getInt(4),
                    dailyStreakDays = c.getInt(5),
                    totalXp = c.getInt(6),
                    openingsMasteryPct = ((completedChapters * 100) / 52).coerceIn(0, 100),
                    tacticsMasteryPct = tierPct(setOf(1, 2)),
                    middlegameMasteryPct = tierPct(setOf(3, 4)),
                    endgameMasteryPct = tierPct(setOf(5)),
                    recommendedTier = c.getInt(7),
                    diagnosticCompleted = c.getInt(8) == 1,
                    placementEstimate = if (c.isNull(9)) null else c.getInt(9),
                    lastActiveDay = c.getLong(10)
                )
            }
        }
        return stats
    }

    private fun backup(preferences: AppPreferences, allLessons: List<LessonContent>) =
        BackupPayload(
            exportedAtMillis = System.currentTimeMillis(),
            preferences = preferences,
            stats = getUserStats(allLessons),
            lessonProgress = getLessonProgressMap().values.toList(),
            repertoireMoves = getRepertoireMoves(),
            savedGames = getSavedGames(-1),
            version = 2,
            training = trainingSnapshot()
        )

    fun exportBackupJson(preferences: AppPreferences, allLessons: List<LessonContent>): String =
        json.encodeToString(BackupPayload.serializer(), backup(preferences, allLessons))

    @OptIn(ExperimentalSerializationApi::class)
    fun writeBackup(output: OutputStream, preferences: AppPreferences, allLessons: List<LessonContent>) =
        json.encodeToStream(BackupPayload.serializer(), backup(preferences, allLessons), output)

    @OptIn(ExperimentalSerializationApi::class)
    fun readBackup(input: InputStream): BackupPayload =
        json.decodeFromStream(BackupPayload.serializer(), input)

    fun parseBackup(rawJson: String): BackupPayload =
        json.decodeFromString(BackupPayload.serializer(), rawJson)

    fun importBackupJson(rawJson: String): Result<AppPreferences> =
        runCatching { restoreBackup(parseBackup(rawJson)) }

    fun restoreBackup(payload: BackupPayload): AppPreferences {
        require(payload.version in 1..2) { "This backup needs a newer version of ChessMe." }
        helper.writableDatabase.transaction {
            val cv = ContentValues().apply {
                put("local_play_elo", payload.stats.localPlayElo)
                put("elo_delta_month", payload.stats.eloDeltaMonth)
                put("puzzle_rating", payload.stats.puzzleRating)
                put("puzzle_streak", payload.stats.puzzleStreak)
                put("best_puzzle_streak", payload.stats.bestPuzzleStreak)
                put("daily_streak_days", payload.stats.dailyStreakDays)
                put("total_xp", payload.stats.totalXp)
                put("recommended_tier", payload.stats.recommendedTier)
                put("diagnostic_completed", if (payload.stats.diagnosticCompleted) 1 else 0)
                payload.stats.lastActiveDay?.let { put("last_active_day", it) }
                if (payload.version >= 2) put("placement_estimate", payload.stats.placementEstimate)
            }
            update("user_stats", cv, "id = 1", null)
            for ((table, rows) in payload.training) {
                require(table in trainingTables)
                val columns = rawQuery("SELECT * FROM $table LIMIT 0", null).use { it.columnNames.toSet() }
                for (row in rows) {
                    require(row.keys == columns)
                    if (table == "study_sessions") json.decodeFromString<StudySession>(row.getValue("payload")).validate()
                    val values = ContentValues().apply { row.forEach { (column, value) -> put(column, value) } }
                    check(insertWithOnConflict(table, null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
                }
            }
            payload.lessonProgress.forEach { lp ->
                val lcv = ContentValues().apply {
                    put("lesson_id", lp.lessonId)
                    put("current_step", lp.currentStep)
                    put("mastered", if (lp.mastered) 1 else 0)
                    put("next_review_day", lp.nextReviewEpochDay)
                    put("ease_factor", lp.easeFactor)
                    put("interval_days", lp.intervalDays)
                    put("mastery_level", lp.masteryLevel)
                    put("recall_count", lp.recallCount)
                }
                insertWithOnConflict("lesson_progress", null, lcv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            payload.repertoireMoves.forEach { rm -> upsertRepertoireMoveInternal(this, rm) }
            payload.savedGames.forEach { g ->
                val exists = rawQuery(
                    "SELECT 1 FROM saved_games WHERE created_at = ? AND pgn = ? LIMIT 1",
                    arrayOf(g.createdAtMillis.toString(), g.pgn)
                ).use { c -> c.moveToFirst() }
                if (!exists) {
                    val gcv = ContentValues().apply {
                        put("created_at", g.createdAtMillis)
                        put("white_name", g.whiteName)
                        put("black_name", g.blackName)
                        put("result", g.result)
                        put("mode", g.mode)
                        put("opening_name", g.openingName)
                        put("pgn", g.pgn)
                        g.whiteAccuracy?.let { put("white_accuracy", it) }
                        g.blackAccuracy?.let { put("black_accuracy", it) }
                        g.reviewJson?.let { put("review_json", it) }
                    }
                    insertWithOnConflict("saved_games", null, gcv, SQLiteDatabase.CONFLICT_IGNORE)
                }
            }
        }
        notifyChanged()
        return payload.preferences
    }

    private class JournalOpenHelper(context: Context) : SQLiteOpenHelper(context, "chessme_journal.db", null, 3) {
        override fun onConfigure(db: SQLiteDatabase) {
            super.onConfigure(db)
            db.enableWriteAheadLogging()
        }

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE user_stats (
                    id INTEGER PRIMARY KEY,
                    local_play_elo INTEGER NOT NULL,
                    elo_delta_month INTEGER NOT NULL,
                    puzzle_rating INTEGER NOT NULL,
                    puzzle_streak INTEGER NOT NULL,
                    best_puzzle_streak INTEGER NOT NULL,
                    daily_streak_days INTEGER NOT NULL,
                    last_active_day INTEGER NOT NULL,
                    total_xp INTEGER NOT NULL,
                    recommended_tier INTEGER NOT NULL DEFAULT 1,
                    diagnostic_completed INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE lesson_progress (
                    lesson_id TEXT PRIMARY KEY,
                    current_step INTEGER NOT NULL,
                    mastered INTEGER NOT NULL,
                    next_review_day INTEGER NOT NULL,
                    ease_factor REAL NOT NULL,
                    interval_days INTEGER NOT NULL,
                    mastery_level INTEGER NOT NULL DEFAULT 0,
                    recall_count INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE repertoire_moves (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    repertoire_id TEXT NOT NULL,
                    side TEXT NOT NULL,
                    line_prefix TEXT NOT NULL,
                    move_san TEXT NOT NULL,
                    note TEXT NOT NULL,
                    ease_factor REAL NOT NULL,
                    interval_days INTEGER NOT NULL,
                    repetitions INTEGER NOT NULL,
                    next_due_day INTEGER NOT NULL,
                    UNIQUE(repertoire_id, line_prefix, move_san)
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE saved_games (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    created_at INTEGER NOT NULL,
                    white_name TEXT NOT NULL,
                    black_name TEXT NOT NULL,
                    result TEXT NOT NULL,
                    mode TEXT NOT NULL,
                    opening_name TEXT NOT NULL,
                    pgn TEXT NOT NULL,
                    white_accuracy REAL,
                    black_accuracy REAL,
                    review_json TEXT
                )
            """.trimIndent())
            createV2AcademyTables(db)
            createStudyTables(db)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) {
                runCatching { db.execSQL("ALTER TABLE user_stats ADD COLUMN recommended_tier INTEGER NOT NULL DEFAULT 1") }
                runCatching { db.execSQL("ALTER TABLE user_stats ADD COLUMN diagnostic_completed INTEGER NOT NULL DEFAULT 0") }
                runCatching { db.execSQL("ALTER TABLE lesson_progress ADD COLUMN mastery_level INTEGER NOT NULL DEFAULT 0") }
                runCatching { db.execSQL("ALTER TABLE lesson_progress ADD COLUMN recall_count INTEGER NOT NULL DEFAULT 0") }
                createV2AcademyTables(db)
            }
            if (oldVersion < 3) createStudyTables(db)
        }

        private fun createStudyTables(db: SQLiteDatabase) {
            db.execSQL("ALTER TABLE user_stats ADD COLUMN placement_estimate INTEGER")
            db.execSQL("CREATE TABLE practice(id TEXT PRIMARY KEY, topic TEXT NOT NULL, clean INTEGER NOT NULL, assisted INTEGER NOT NULL, last_day INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE study_sessions(mode TEXT PRIMARY KEY, payload TEXT NOT NULL)")
        }

        private fun createV2AcademyTables(db: SQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS opening_chapter_progress (
                    chapter_id TEXT PRIMARY KEY,
                    course_id TEXT NOT NULL,
                    completed INTEGER NOT NULL,
                    drills_passed INTEGER NOT NULL
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS tier_exam_results (
                    tier INTEGER PRIMARY KEY,
                    best_score INTEGER NOT NULL,
                    total INTEGER NOT NULL,
                    passed INTEGER NOT NULL,
                    completed_at INTEGER NOT NULL
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS woodpecker_cycles (
                    set_id TEXT PRIMARY KEY,
                    cycle_num INTEGER NOT NULL,
                    best_seconds INTEGER NOT NULL,
                    best_accuracy INTEGER NOT NULL,
                    completed_count INTEGER NOT NULL
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS vision_stats (
                    drill_type TEXT PRIMARY KEY,
                    best_score INTEGER NOT NULL,
                    total_attempts INTEGER NOT NULL
                )
            """.trimIndent())
        }
    }
}
