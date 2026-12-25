package com.chessme.core.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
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
        db.rawQuery("SELECT COUNT(*) FROM repertoire_moves", null).use { c ->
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
        db.rawQuery("SELECT COUNT(*) FROM saved_games", null).use { c ->
            if (c.moveToFirst() && c.getInt(0) == 0) {
                // Seed one real annotated sample game (Opera Game) so Analyze has rich immediate history
                val cv = ContentValues().apply {
                    put("created_at", System.currentTimeMillis())
                    put("white_name", "Alex (White)")
                    put("black_name", "Mateo (1100)")
                    put("result", "1-0")
                    put("mode", "BOT")
                    put("opening_name", "Philidor Defense")
                    put("pgn", "1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6 7. Qb3 Qe7 8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7 12. O-O-O Rd8 13. Rxd7 Rxd7 14. Rd1 Qe6 15. Bxd7+ Nxd7 16. Qb8+ Nxb8 17. Rd8# 1-0")
                    put("white_accuracy", 91.4)
                    put("black_accuracy", 68.2)
                }
                db.insert("saved_games", null, cv)
            }
        }
    }

    fun getLessonProgressMap(): Map<String, LessonProgressRecord> {
        val map = LinkedHashMap<String, LessonProgressRecord>()
        helper.readableDatabase.rawQuery("SELECT lesson_id, current_step, mastered, next_review_day, ease_factor, interval_days FROM lesson_progress", null).use { c ->
            while (c.moveToNext()) {
                val rec = LessonProgressRecord(
                    lessonId = c.getString(0),
                    currentStep = c.getInt(1),
                    mastered = c.getInt(2) == 1,
                    nextReviewEpochDay = c.getLong(3),
                    easeFactor = c.getDouble(4),
                    intervalDays = c.getInt(5)
                )
                map[rec.lessonId] = rec
            }
        }
        return map
    }

    fun saveLessonProgress(lessonId: String, step: Int, mastered: Boolean, xpAwarded: Int = 0) {
        val db = helper.writableDatabase
        val existing = getLessonProgressMap()[lessonId]
        val schedule = if (mastered) {
            Sm2Scheduler.review(
                currentEase = existing?.easeFactor ?: 2.5,
                currentInterval = existing?.intervalDays ?: 1,
                currentRepetitions = if (existing?.mastered == true) 2 else 0,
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
        }
        db.insertWithOnConflict("lesson_progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        if (xpAwarded > 0) {
            recordActivityAndXp(xpAwarded)
        }
        notifyChanged()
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
        fun pillarPct(pillar: String): Int {
            val total = allLessons.count { it.pillar == pillar }
            if (total == 0) return 0
            val done = allLessons.count { it.pillar == pillar && progress[it.id]?.mastered == true }
            return (done * 100) / total
        }

        var stats = UserProfileStats()
        helper.readableDatabase.rawQuery(
            "SELECT local_play_elo, elo_delta_month, puzzle_rating, puzzle_streak, best_puzzle_streak, daily_streak_days, total_xp FROM user_stats WHERE id = 1",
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
                    openingsMasteryPct = pillarPct("Openings"),
                    tacticsMasteryPct = pillarPct("Tactics"),
                    middlegameMasteryPct = pillarPct("Middlegame"),
                    endgameMasteryPct = pillarPct("Endgames")
                )
            }
        }
        return stats
    }

    fun exportBackupJson(preferences: AppPreferences, allLessons: List<LessonContent>): String {
        val payload = BackupPayload(
            exportedAtMillis = System.currentTimeMillis(),
            preferences = preferences,
            stats = getUserStats(allLessons),
            lessonProgress = getLessonProgressMap().values.toList(),
            repertoireMoves = getRepertoireMoves(),
            savedGames = getSavedGames(500)
        )
        return json.encodeToString(BackupPayload.serializer(), payload)
    }

    fun importBackupJson(rawJson: String): Result<AppPreferences> = runCatching {
        val payload = json.decodeFromString(BackupPayload.serializer(), rawJson)
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put("local_play_elo", payload.stats.localPlayElo)
                put("elo_delta_month", payload.stats.eloDeltaMonth)
                put("puzzle_rating", payload.stats.puzzleRating)
                put("puzzle_streak", payload.stats.puzzleStreak)
                put("best_puzzle_streak", payload.stats.bestPuzzleStreak)
                put("daily_streak_days", payload.stats.dailyStreakDays)
                put("total_xp", payload.stats.totalXp)
            }
            db.update("user_stats", cv, "id = 1", null)
            payload.lessonProgress.forEach { lp ->
                val lcv = ContentValues().apply {
                    put("lesson_id", lp.lessonId)
                    put("current_step", lp.currentStep)
                    put("mastered", if (lp.mastered) 1 else 0)
                    put("next_review_day", lp.nextReviewEpochDay)
                    put("ease_factor", lp.easeFactor)
                    put("interval_days", lp.intervalDays)
                }
                db.insertWithOnConflict("lesson_progress", null, lcv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            payload.repertoireMoves.forEach { rm -> upsertRepertoireMoveInternal(db, rm) }
            payload.savedGames.forEach { g ->
                val exists = db.rawQuery(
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
                    db.insertWithOnConflict("saved_games", null, gcv, SQLiteDatabase.CONFLICT_IGNORE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyChanged()
        payload.preferences
    }

    private class JournalOpenHelper(context: Context) : SQLiteOpenHelper(context, "chessme_journal.db", null, 1) {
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
                    total_xp INTEGER NOT NULL
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE lesson_progress (
                    lesson_id TEXT PRIMARY KEY,
                    current_step INTEGER NOT NULL,
                    mastered INTEGER NOT NULL,
                    next_review_day INTEGER NOT NULL,
                    ease_factor REAL NOT NULL,
                    interval_days INTEGER NOT NULL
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
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }
}
