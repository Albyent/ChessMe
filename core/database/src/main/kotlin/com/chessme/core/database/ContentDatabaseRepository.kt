package com.chessme.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

/**
 * Read-only access to the pre-packaged offline chessme_content.db asset:
 * 3,865 ECO lines, move-frequency stats, 30 curated opening courses, 50 interactive lessons, and 5,500+ puzzles.
 */
class ContentDatabaseRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var db: SQLiteDatabase? = null

    private fun openDb(): SQLiteDatabase {
        db?.takeIf { it.isOpen }?.let { return it }
        synchronized(this) {
            db?.takeIf { it.isOpen }?.let { return it }
            val target = context.getDatabasePath(DB_NAME)
            val versionFile = File(target.parentFile, "$DB_NAME.v$DB_VERSION")
            if (!target.exists() || !versionFile.exists()) {
                target.parentFile?.mkdirs()
                context.assets.open("databases/$DB_NAME").use { input ->
                    FileOutputStream(target).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                }
                versionFile.writeText(DB_VERSION.toString())
            }
            val opened = SQLiteDatabase.openDatabase(target.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            db = opened
            return opened
        }
    }

    fun getAllLessons(): List<LessonContent> {
        val list = ArrayList<LessonContent>(50)
        openDb().rawQuery("SELECT * FROM lessons ORDER BY pillar, order_index", null).use { c ->
            while (c.moveToNext()) {
                val arrowsRaw = json.decodeFromString<List<List<String>>>(c.getString(11))
                val arrows = arrowsRaw.mapNotNull { arr ->
                    if (arr.size >= 3) LessonArrowSpec(arr[0], arr[1], arr[2]) else null
                }
                val refutations = runCatching {
                    json.decodeFromString<Map<String, String>>(c.getString(16))
                }.getOrDefault(emptyMap())

                list.add(
                    LessonContent(
                        id = c.getString(0),
                        pillar = c.getString(1),
                        orderIndex = c.getInt(2),
                        title = c.getString(3),
                        subtitle = c.getString(4),
                        keycapMove = c.getString(5),
                        estimatedMinutes = c.getInt(6),
                        xpReward = c.getInt(7),
                        conceptFen = c.getString(8),
                        conceptHeadline = c.getString(9),
                        conceptBody = c.getString(10),
                        conceptArrows = arrows,
                        practiceFen = c.getString(12),
                        practicePrompt = c.getString(13),
                        practiceSolutionUci = c.getString(14),
                        practiceSolutionSan = c.getString(15),
                        practiceRefutations = refutations,
                        practiceSuccessBody = c.getString(17),
                        playoutFen = c.getString(18),
                        playoutGoal = c.getString(19),
                        playoutBotElo = c.getInt(20)
                    )
                )
            }
        }
        return list
    }

    fun getLessonById(id: String): LessonContent? = getAllLessons().firstOrNull { it.id == id }

    fun getCourses(sideFilter: String = "All", query: String = ""): List<OpeningCourse> {
        val out = ArrayList<OpeningCourse>(30)
        val args = ArrayList<String>()
        val where = ArrayList<String>()
        if (sideFilter == "White" || sideFilter == "Black") {
            where.add("side = ?")
            args.add(sideFilter)
        }
        if (query.isNotBlank()) {
            where.add("(title LIKE ? OR eco LIKE ? OR main_line_pgn LIKE ?)")
            val q = "%${query.trim()}%"
            args.add(q); args.add(q); args.add(q)
        }
        val sql = buildString {
            append("SELECT * FROM opening_courses")
            if (where.isNotEmpty()) append(" WHERE ").append(where.joinToString(" AND "))
            append(" ORDER BY master_games DESC")
        }
        openDb().rawQuery(sql, args.toTypedArray()).use { c ->
            while (c.moveToNext()) {
                out.add(
                    OpeningCourse(
                        id = c.getString(0),
                        eco = c.getString(1),
                        title = c.getString(2),
                        side = c.getString(3),
                        difficulty = c.getString(4),
                        mainLinePgn = c.getString(5),
                        summary = c.getString(6),
                        history = c.getString(7),
                        plans = runCatching { json.decodeFromString<List<String>>(c.getString(8)) }.getOrDefault(emptyList()),
                        traps = runCatching { json.decodeFromString<List<String>>(c.getString(9)) }.getOrDefault(emptyList()),
                        drillLines = runCatching { json.decodeFromString<List<DrillLine>>(c.getString(10)) }.getOrDefault(emptyList()),
                        masterGames = c.getInt(11),
                        whiteWinPct = c.getInt(12),
                        drawPct = c.getInt(13),
                        blackWinPct = c.getInt(14),
                        positionCount = c.getInt(15)
                    )
                )
            }
        }
        return out
    }

    fun getCourseById(id: String): OpeningCourse? = getCourses().firstOrNull { it.id == id }

    fun searchEcoOpenings(
        query: String = "",
        sideFilter: String = "All",
        sortByWinRate: Boolean = false,
        limit: Int = 80
    ): List<EcoOpening> {
        val out = ArrayList<EcoOpening>(limit)
        val args = ArrayList<String>()
        val where = ArrayList<String>()
        if (sideFilter == "White" || sideFilter == "Black") {
            where.add("side = ?")
            args.add(sideFilter)
        }
        if (query.isNotBlank()) {
            where.add("(name LIKE ? OR eco LIKE ? OR pgn LIKE ?)")
            val q = "%${query.trim()}%"
            args.add(q); args.add(q); args.add(q)
        }
        val order = when {
            sortByWinRate && sideFilter == "Black" -> "black_win_pct DESC, master_games DESC"
            sortByWinRate -> "white_win_pct DESC, master_games DESC"
            else -> "popularity_rank ASC"
        }
        val sql = buildString {
            append("SELECT id, eco, name, pgn, side, ply_count, master_games, white_win_pct, draw_pct, black_win_pct, popularity_rank FROM eco_openings")
            if (where.isNotEmpty()) append(" WHERE ").append(where.joinToString(" AND "))
            append(" ORDER BY ").append(order).append(" LIMIT ").append(limit)
        }
        openDb().rawQuery(sql, args.toTypedArray()).use { c ->
            while (c.moveToNext()) {
                out.add(
                    EcoOpening(
                        id = c.getLong(0),
                        eco = c.getString(1),
                        name = c.getString(2),
                        pgn = c.getString(3),
                        side = c.getString(4),
                        plyCount = c.getInt(5),
                        masterGames = c.getInt(6),
                        whiteWinPct = c.getInt(7),
                        drawPct = c.getInt(8),
                        blackWinPct = c.getInt(9),
                        popularityRank = c.getInt(10)
                    )
                )
            }
        }
        return out
    }

    /**
     * Recognizes the deepest matching ECO opening name for a move sequence like "1. e4 e5 2. Nf3 Nc6 3. Bb5".
     */
    fun identifyOpeningByMoveList(sanMoves: List<String>): EcoOpening? {
        if (sanMoves.isEmpty()) return null
        val maxTry = sanMoves.size.coerceAtMost(14)
        for (len in maxTry downTo 1) {
            val pgn = formatPlainPgn(sanMoves.subList(0, len))
            openDb().rawQuery(
                "SELECT id, eco, name, pgn, side, ply_count, master_games, white_win_pct, draw_pct, black_win_pct, popularity_rank FROM eco_openings WHERE pgn = ? LIMIT 1",
                arrayOf(pgn)
            ).use { c ->
                if (c.moveToFirst()) {
                    return EcoOpening(
                        c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4),
                        c.getInt(5), c.getInt(6), c.getInt(7), c.getInt(8), c.getInt(9), c.getInt(10)
                    )
                }
            }
        }
        return null
    }

    fun getMoveStatsForPrefix(linePrefix: String): List<OpeningMoveStat> {
        val out = ArrayList<OpeningMoveStat>()
        openDb().rawQuery(
            "SELECT line_prefix, move_san, games, white_win_pct, draw_pct, black_win_pct, probability_pct FROM opening_stats WHERE line_prefix = ? ORDER BY games DESC LIMIT 10",
            arrayOf(linePrefix.trim())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    OpeningMoveStat(
                        linePrefix = c.getString(0),
                        moveSan = c.getString(1),
                        games = c.getInt(2),
                        whiteWinPct = c.getInt(3),
                        drawPct = c.getInt(4),
                        blackWinPct = c.getInt(5),
                        probabilityPct = c.getDouble(6)
                    )
                )
            }
        }
        return out
    }

    /**
     * Computes the highest-probability opponent replies not yet prepared in [savedPrefixes].
     */
    fun findBlindSpots(
        prefixesToInspect: List<String>,
        coveredMovesByPrefix: Map<String, Set<String>>,
        limit: Int = 6
    ): List<BlindSpotCandidate> {
        val results = ArrayList<BlindSpotCandidate>()
        for (prefix in prefixesToInspect.distinct()) {
            val covered = coveredMovesByPrefix[prefix].orEmpty()
            val stats = getMoveStatsForPrefix(prefix)
            for (st in stats) {
                if (st.moveSan !in covered && st.probabilityPct >= 2.0) {
                    results.add(
                        BlindSpotCandidate(
                            linePrefix = prefix,
                            opponentMoveSan = st.moveSan,
                            probabilityPct = st.probabilityPct,
                            games = st.games,
                            whiteWinPct = st.whiteWinPct,
                            drawPct = st.drawPct,
                            blackWinPct = st.blackWinPct
                        )
                    )
                }
            }
        }
        return results.sortedByDescending { it.probabilityPct }.take(limit)
    }

    fun getPuzzles(
        motif: String = "All",
        minRating: Int = 400,
        maxRating: Int = 2600,
        targetRating: Int? = null,
        excludeIds: Set<String> = emptySet(),
        limit: Int = 40
    ): List<PuzzleContent> {
        val out = ArrayList<PuzzleContent>(limit)
        val args = ArrayList<String>()
        val where = ArrayList<String>()
        where.add("rating BETWEEN ? AND ?")
        args.add(minRating.toString())
        args.add(maxRating.toString())
        if (motif != "All" && motif.isNotBlank()) {
            where.add("primary_motif = ?")
            args.add(motif)
        }
        val orderClause = if (targetRating != null) {
            "ABS(rating - $targetRating) ASC, popularity DESC, id ASC"
        } else {
            "popularity DESC, id ASC"
        }
        val fetchLimit = (limit + excludeIds.size).coerceAtMost(200)
        val sql = "SELECT id, fen, moves_uci, rating, popularity, themes, primary_motif FROM puzzles WHERE ${where.joinToString(" AND ")} ORDER BY $orderClause LIMIT $fetchLimit"
        openDb().rawQuery(sql, args.toTypedArray()).use { c ->
            while (c.moveToNext() && out.size < limit) {
                val id = c.getString(0)
                if (id in excludeIds) continue
                out.add(
                    PuzzleContent(
                        id = id,
                        fen = c.getString(1),
                        movesUci = c.getString(2).split(' ').filter { it.isNotBlank() },
                        rating = c.getInt(3),
                        popularity = c.getInt(4),
                        themes = c.getString(5).split(' ').filter { it.isNotBlank() },
                        primaryMotif = c.getString(6)
                    )
                )
            }
        }
        return out
    }

    fun getAvailablePuzzleMotifs(): List<String> {
        val list = mutableListOf("All")
        openDb().rawQuery(
            "SELECT primary_motif, COUNT(*) as cnt FROM puzzles GROUP BY primary_motif HAVING cnt >= 10 ORDER BY cnt DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(c.getString(0))
            }
        }
        return list
    }

    private fun formatPlainPgn(sans: List<String>): String = buildString {
        for (i in sans.indices) {
            if (i > 0) append(' ')
            if (i % 2 == 0) append("${i / 2 + 1}. ")
            append(sans[i])
        }
    }

    companion object {
        private const val DB_NAME = "chessme_content.db"
        private const val DB_VERSION = 2
    }
}
