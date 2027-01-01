package com.chessme.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

/**
 * Read-only access to the pre-packaged offline chessme_content.db asset:
 * 3,865 ECO lines, move-frequency stats, 30 curated opening courses, 60 interactive lessons, and 5,500+ puzzles.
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
            val edition = context.assets.open("databases/edition.txt").bufferedReader().use { it.readText().trim() }
            fun matches(file: File): Boolean {
                val hash = java.security.MessageDigest.getInstance("SHA-256")
                file.inputStream().buffered().use { stream ->
                    val block = ByteArray(65536)
                    while (true) {
                        val n = stream.read(block)
                        if (n < 0) break
                        hash.update(block, 0, n)
                    }
                }
                return hash.digest().joinToString("") { "%02x".format(it) } == edition
            }
            val intact = versionFile.isFile && target.length() > 0 && runCatching {
                if (versionFile.readText() != edition || !matches(target)) return@runCatching false
                SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY).use {
                    it.version == DB_VERSION && it.isDatabaseIntegrityOk
                }
            }.getOrDefault(false)
            if (!intact) {
                target.parentFile?.mkdirs()
                context.assets.open("databases/$DB_NAME").use { input ->
                    val staged = File(target.parentFile, "$DB_NAME.install")
                    FileOutputStream(staged).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                        output.fd.sync()
                    }
                    check(matches(staged))
                    SQLiteDatabase.openDatabase(staged.path, null, SQLiteDatabase.OPEN_READONLY).use { check(it.isDatabaseIntegrityOk && it.version == DB_VERSION) }
                    android.system.Os.rename(staged.path, target.path)
                }
                versionFile.writeText(edition)
            }
            val opened = SQLiteDatabase.openDatabase(target.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            db = opened
            return opened
        }
    }

    @Volatile
    private var cachedLessons: List<LessonContent>? = null

    fun visionTasks(mental: Boolean): List<VisionTask> =
        openDb().rawQuery("SELECT payload_json FROM vision WHERE id LIKE ? ORDER BY id", arrayOf(if (mental) "m%" else "t%")).use { c ->
            buildList { while (c.moveToNext()) add(json.decodeFromString<VisionTask>(c.getString(0))) }
        }

    fun knightRoutes(): List<KnightRoute> =
        openDb().rawQuery("SELECT payload_json FROM knight_routes ORDER BY id", null).use { c ->
            buildList { while (c.moveToNext()) add(json.decodeFromString<KnightRoute>(c.getString(0))) }
        }

    fun getAllLessons(): List<LessonContent> {
        cachedLessons?.let { return it }
        val list = ArrayList<LessonContent>(60)
        openDb().rawQuery("SELECT * FROM lessons ORDER BY tier ASC, order_index ASC", null).use { c ->
            val colTier = c.getColumnIndex("tier")
            val colBand = c.getColumnIndex("elo_band")
            val colMotifs = c.getColumnIndex("motif_tags_json")
            val colMc = c.getColumnIndex("masterclass_json")
            while (c.moveToNext()) {
                val arrowsRaw = runCatching {
                    json.decodeFromString<List<List<String>>>(c.getString(11))
                }.getOrDefault(emptyList())
                val arrows = arrowsRaw.mapNotNull { arr ->
                    if (arr.size >= 3) LessonArrowSpec(arr[0], arr[1], arr[2]) else null
                }
                val refutations = runCatching {
                    json.decodeFromString<Map<String, String>>(c.getString(16))
                }.getOrDefault(emptyMap())
                val tierVal = if (colTier >= 0) c.getInt(colTier) else 0
                val eloBandVal = if (colBand >= 0 && !c.isNull(colBand)) c.getString(colBand) else "0–600"
                val motifTagsVal = if (colMotifs >= 0 && !c.isNull(colMotifs)) {
                    runCatching { json.decodeFromString<List<String>>(c.getString(colMotifs)) }.getOrDefault(emptyList())
                } else emptyList()
                val mcVal = if (colMc >= 0 && !c.isNull(colMc)) {
                    runCatching { json.decodeFromString<MasterclassPayload>(c.getString(colMc)) }.getOrNull()
                } else null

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
                        playoutBotElo = c.getInt(20),
                        tier = tierVal,
                        eloBand = eloBandVal,
                        motifTags = motifTagsVal,
                        masterclass = mcVal
                    )
                )
            }
        }
        cachedLessons = list
        return list
    }

    fun getLessonById(id: String): LessonContent? = getAllLessons().firstOrNull { it.id == id }

    fun getLessonsByTier(tier: Int): List<LessonContent> = getAllLessons().filter { it.tier == tier }

    fun getOpeningChapters(courseId: String): List<OpeningChapter> {
        val out = ArrayList<OpeningChapter>()
        runCatching {
            openDb().rawQuery(
                "SELECT payload_json FROM opening_chapters WHERE course_id = ? ORDER BY chapter_index ASC",
                arrayOf(courseId)
            ).use { c ->
                while (c.moveToNext()) {
                    runCatching { json.decodeFromString<OpeningChapter>(c.getString(0)) }
                        .getOrNull()?.let(out::add)
                }
            }
        }
        return out
    }

    fun getCoursesWithMasterclasses(): Set<String> {
        val out = LinkedHashSet<String>()
        runCatching {
            openDb().rawQuery("SELECT DISTINCT course_id FROM opening_chapters", null).use { c ->
                while (c.moveToNext()) out.add(c.getString(0))
            }
        }
        return out
    }

    fun getPlacementQuestions(): List<PlacementQuestion> {
        val out = ArrayList<PlacementQuestion>()
        runCatching {
            openDb().rawQuery("SELECT payload_json FROM placement_questions ORDER BY difficulty_elo ASC", null).use { c ->
                while (c.moveToNext()) {
                    runCatching { json.decodeFromString<PlacementQuestion>(c.getString(0)) }
                        .getOrNull()?.let(out::add)
                }
            }
        }
        return out
    }

    fun getTierExam(tier: Int): List<TierExamItem> {
        val out = ArrayList<TierExamItem>()
        runCatching {
            openDb().rawQuery(
                "SELECT payload_json FROM tier_exams WHERE tier = ? ORDER BY id ASC",
                arrayOf(tier.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    runCatching { json.decodeFromString<TierExamItem>(c.getString(0)) }
                        .getOrNull()?.let(out::add)
                }
            }
        }
        return out
    }

    fun getWoodpeckerSets(): List<WoodpeckerSet> {
        val out = ArrayList<WoodpeckerSet>()
        runCatching {
            openDb().rawQuery("SELECT payload_json FROM woodpecker_sets ORDER BY min_rating ASC", null).use { c ->
                while (c.moveToNext()) {
                    runCatching { json.decodeFromString<WoodpeckerSet>(c.getString(0)) }
                        .getOrNull()?.let(out::add)
                }
            }
        }
        return out
    }

    fun getFreshRecallPuzzles(
        motifTags: List<String>,
        targetRating: Int,
        excludeIds: Set<String> = emptySet(),
        limit: Int = 5,
        minRating: Int = 0,
        maxRating: Int = 3500
    ): List<PuzzleContent> {
        val out = ArrayList<PuzzleContent>(limit)
        val seen = HashSet(excludeIds)
        val cleanTags = motifTags.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanTags.isNotEmpty()) {
            val likeClauses = cleanTags.joinToString(" OR ") { "instr(' ' || themes || ' ', ?) > 0" }
            val args = cleanTags.map { " $it " }.toTypedArray()
            val sql = "SELECT id, fen, moves_uci, rating, popularity, themes, primary_motif, game_url, alternatives_json FROM puzzles WHERE ($likeClauses) AND rating BETWEEN $minRating AND $maxRating ORDER BY ABS(rating - $targetRating), popularity DESC, id LIMIT ${limit + seen.size}"
            openDb().rawQuery(sql, args).use { c ->
                while (c.moveToNext() && out.size < limit) {
                    val id = c.getString(0)
                    if (!seen.add(id)) continue
                    out.add(
                        PuzzleContent(
                            id = id,
                            fen = c.getString(1),
                            movesUci = c.getString(2).split(' ').filter { it.isNotBlank() },
                            rating = c.getInt(3),
                            popularity = c.getInt(4),
                            themes = c.getString(5).split(' ').filter { it.isNotBlank() },
                            primaryMotif = c.getString(6), gameUrl = c.getString(7),
                            alternatives = json.decodeFromString(c.getString(8))
                        )
                    )
                }
            }
        }
        return out
    }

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
        minRating: Int = 0,
        maxRating: Int = 3500,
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
        val fetchLimit = limit + excludeIds.size
        val sql = "SELECT id, fen, moves_uci, rating, popularity, themes, primary_motif, game_url, alternatives_json FROM puzzles WHERE ${where.joinToString(" AND ")} ORDER BY $orderClause LIMIT $fetchLimit"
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
                        primaryMotif = c.getString(6), gameUrl = c.getString(7),
                            alternatives = json.decodeFromString(c.getString(8))
                    )
                )
            }
        }
        return out
    }

    fun getAvailablePuzzleMotifs(): List<String> {
        val list = mutableListOf("All")
        openDb().rawQuery(
            "SELECT primary_motif, COUNT(*) as cnt FROM puzzles GROUP BY primary_motif ORDER BY cnt DESC",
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
        private const val DB_VERSION = 5
    }
}
