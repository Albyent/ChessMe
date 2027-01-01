package com.chessme.feature.openings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chessme.core.chess.ChessGame
import com.chessme.core.chess.PgnCodec
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec
import com.chessme.core.coach.ArrowKind
import com.chessme.core.coach.BoardArrow
import com.chessme.core.database.AppPreferences
import com.chessme.core.database.ContentDatabaseRepository
import com.chessme.core.database.CoordinatesMode
import com.chessme.core.database.OpeningCourse
import com.chessme.core.database.RepertoireMoveRecord
import com.chessme.core.database.UserJournalRepository
import com.chessme.core.designsystem.board.ChessBoard
import com.chessme.core.designsystem.components.AlgebraicMoveKeycap
import com.chessme.core.designsystem.components.ChessMeIconButton
import com.chessme.core.designsystem.components.ChessMePrimaryButton
import com.chessme.core.designsystem.components.ChessMeSecondaryButton
import com.chessme.core.designsystem.components.ChessMeSegmentedControl
import com.chessme.core.designsystem.components.HairlineCard
import com.chessme.core.designsystem.components.HairlineDivider
import com.chessme.core.designsystem.components.WinDrawLossBar
import com.chessme.core.designsystem.media.BoardFeedbackController
import com.chessme.core.designsystem.media.BoardSoundEvent
import com.chessme.core.designsystem.theme.ChessMeRadii
import com.chessme.core.designsystem.theme.ChessMeTypography
import com.chessme.core.designsystem.theme.LocalChessMePalette
import java.time.LocalDate

@Composable
fun OpeningsExplorerScreen(
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    preferences: AppPreferences,
    revision: Long,
    onOpenCourse: (String) -> Unit,
    onOpenTrainer: (String) -> Unit
) {
    val palette = LocalChessMePalette.current
    var sectionIdx by remember { mutableIntStateOf(0) } // 0=Courses, 1=My repertoire, 2=Ranked ECO
    var sideFilter by remember { mutableStateOf("All") }
    var sortWinRate by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val masterclassChapterCounts = remember {
        contentRepo.getCoursesWithMasterclasses().associateWith { cid ->
            contentRepo.getOpeningChapters(cid).size
        }
    }
    val courses = remember(sideFilter, searchQuery, sortWinRate, masterclassChapterCounts) {
        val raw = contentRepo.getCourses(sideFilter, searchQuery)
        if (sortWinRate) {
            raw.sortedByDescending { if (sideFilter == "Black") it.blackWinPct else it.whiteWinPct }
        } else {
            raw.sortedWith(
                compareByDescending<OpeningCourse> { it.id == "london_system" }
                    .thenByDescending { (masterclassChapterCounts[it.id] ?: 0) > 0 }
                    .thenByDescending { it.masterGames }
            )
        }
    }
    val ecoLines = remember(sideFilter, searchQuery, sortWinRate) {
        contentRepo.searchEcoOpenings(searchQuery, sideFilter, sortWinRate, limit = 60)
    }
    val savedMoves = remember(revision) { journalRepo.getRepertoireMoves() }
    val today = remember { LocalDate.now().toEpochDay() }
    val featuredCourse = remember(courses, savedMoves) {
        val firstDueId = savedMoves.firstOrNull { it.nextDueEpochDay <= today }?.repertoireId
        courses.firstOrNull { it.id == firstDueId }
            ?: courses.firstOrNull { it.id == "caro_kann" }
            ?: courses.firstOrNull()
    }
    val dueForFeatured = remember(savedMoves, featuredCourse) {
        savedMoves.count { it.repertoireId == featuredCourse?.id && it.nextDueEpochDay <= today }
    }
    val savedForFeatured = remember(savedMoves, featuredCourse) {
        savedMoves.count { it.repertoireId == featuredCourse?.id }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        // Header matching Stitch Openings Explorer
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Openings", style = ChessMeTypography.headlineLarge, color = palette.primaryText)
            ChessMeIconButton(
                icon = if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search,
                contentDescription = "Search openings",
                onClick = { showSearch = !showSearch }
            )
        }

        if (showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search openings or ECO", style = ChessMeTypography.bodySmall) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
            )
        }

        ChessMeSegmentedControl(
            options = listOf("Courses", "My repertoire", "Ranked ECO"),
            selectedIndex = sectionIdx,
            onSelected = { sectionIdx = it }
        )

        // Filter row (8dp controls, no pill spam)
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("All", "White", "Black").forEach { side ->
                val active = sideFilter == side
                Box(
                    modifier = Modifier
                        .sizeIn(minHeight = 36.dp)
                        .clip(ChessMeRadii.control)
                        .background(if (active) palette.accentSoft else palette.cardSurface)
                        .border(1.dp, if (active) palette.accent else palette.hairline, ChessMeRadii.control)
                        .clickable(role = Role.Button) { sideFilter = side }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(side, style = ChessMeTypography.bodySmall, color = if (active) palette.accent else palette.secondaryText, maxLines = 1, softWrap = false)
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .sizeIn(minHeight = 36.dp)
                    .clip(ChessMeRadii.control)
                    .background(if (sortWinRate) palette.accentSoft else palette.cardSurface)
                    .border(1.dp, if (sortWinRate) palette.accent else palette.hairline, ChessMeRadii.control)
                    .clickable(role = Role.Button) { sortWinRate = !sortWinRate }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (sortWinRate) "Win rate" else "Popular",
                    style = ChessMeTypography.bodySmall,
                    color = if (sortWinRate) palette.accent else palette.secondaryText,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Featured Repertoire card on My Repertoire & Courses tabs
            if (sectionIdx != 2 && featuredCourse != null) {
                item {
                    val miniPos = remember(featuredCourse.mainLinePgn) {
                        PgnCodec.parse(featuredCourse.mainLinePgn).getOrNull()?.let { parsed ->
                            var g = ChessGame(parsed.initialPosition)
                            parsed.moves.forEach { g = g.playMove(it.move) }
                            g.currentPosition
                        } ?: Position.INITIAL
                    }
                    HairlineCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(84.dp)) {
                                    ChessBoard(
                                        position = miniPos,
                                        flipped = featuredCourse.side == "Black",
                                        interactive = false,
                                        pieceSet = preferences.pieceSet,
                                        hatchedDarkSquares = preferences.hatchedDarkSquares,
                                        coordinatesMode = CoordinatesMode.OFF
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${featuredCourse.side} · ${featuredCourse.eco} · ${featuredCourse.difficulty}",
                                        style = ChessMeTypography.monoSmall,
                                        color = palette.accent
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(featuredCourse.title, style = ChessMeTypography.titleMedium, color = palette.primaryText)
                                    Text(
                                        text = if (dueForFeatured > 0) "${featuredCourse.positionCount} positions · $dueForFeatured due"
                                        else "${featuredCourse.positionCount} positions · $savedForFeatured saved",
                                        style = ChessMeTypography.monoSmall,
                                        color = palette.secondaryText
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (featuredCourse.masterGames > 0) {
                                WinDrawLossBar(featuredCourse.whiteWinPct, featuredCourse.drawPct, featuredCourse.blackWinPct)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${featuredCourse.whiteWinPct}% W", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                                    Text("${featuredCourse.drawPct}% D", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                                    Text("${featuredCourse.blackWinPct}% B", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                                }
                                Text("Lichess · ${featuredCourse.masterGames} games in sample", style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChessMePrimaryButton(
                                    text = if (dueForFeatured > 0) "Train $dueForFeatured" else "Review line",
                                    onClick = { onOpenTrainer(featuredCourse.id) },
                                    modifier = Modifier.weight(1.3f)
                                )
                                ChessMeSecondaryButton(
                                    text = "Course",
                                    onClick = { onOpenCourse(featuredCourse.id) },
                                    modifier = Modifier.weight(1f).height(46.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (sectionIdx == 2) {
                // Ranked ECO ledger (3,865 bundled lines)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("ECO encyclopedia", style = ChessMeTypography.sectionTitle, color = palette.primaryText)
                        Text("${ecoLines.size} shown", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                    }
                }
                item {
                    HairlineCard {
                        if (ecoLines.isEmpty()) {
                            Text(
                                text = if (searchQuery.isNotBlank()) "No ECO openings match \"$searchQuery\"." else "No ECO openings for this filter.",
                                style = ChessMeTypography.bodyMedium,
                                color = palette.secondaryText,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else ecoLines.forEachIndexed { idx, line ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        // Open in Vienna/Repertoire explorer seeded with this ECO line
                                        onOpenTrainer("eco:${line.pgn}|${line.name}")
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(line.eco, style = ChessMeTypography.monoSmall, color = palette.accent)
                                        Text(
                                            line.name,
                                            style = ChessMeTypography.titleMedium,
                                            color = palette.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        if (line.masterGames > 0) formatGamesCount(line.masterGames) else "—",
                                        style = ChessMeTypography.monoSmall,
                                        color = palette.mutedText
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                AlgebraicMoveKeycap(notation = line.pgn)
                            }
                            if (idx < ecoLines.lastIndex) HairlineDivider()
                        }
                    }
                }
            } else {
                // Unified hairline-divided Popular lines / Courses ledger
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (sectionIdx == 0) "Opening courses" else "My repertoire & popular lines",
                            style = ChessMeTypography.sectionTitle,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text("${courses.size} courses", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                    }
                }
                item {
                    HairlineCard {
                        if (courses.isEmpty()) {
                            Text(
                                text = if (searchQuery.isNotBlank()) "No courses match \"$searchQuery\"." else "No courses for this filter.",
                                style = ChessMeTypography.bodyMedium,
                                color = palette.secondaryText,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else courses.forEachIndexed { idx, course ->
                            val savedCount = savedMoves.count { it.repertoireId == course.id }
                            val gmChapters = masterclassChapterCounts[course.id] ?: 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (sectionIdx == 0) onOpenCourse(course.id) else onOpenTrainer(course.id)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(course.eco, style = ChessMeTypography.monoSmall, color = palette.accent)
                                        Text(
                                            course.title,
                                            style = ChessMeTypography.titleMedium,
                                            color = palette.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AlgebraicMoveKeycap(
                                            notation = course.mainLinePgn,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Text(
                                            text = if (course.masterGames > 0) "${formatGamesCount(course.masterGames)} games" else "No sample",
                                            style = ChessMeTypography.bodySmall,
                                            color = palette.mutedText,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    if (gmChapters > 0) {
                                        Text(
                                            text = "$gmChapters chapters",
                                            style = ChessMeTypography.monoSmall,
                                            color = palette.accent,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Text(
                                        text = if (savedCount > 0) "$savedCount saved" else course.side,
                                        style = ChessMeTypography.monoSmall,
                                        color = if (savedCount > 0 && gmChapters == 0) palette.accent else palette.secondaryText,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            if (idx < courses.lastIndex) HairlineDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OpeningCourseDetailScreen(
    courseId: String,
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    preferences: AppPreferences,
    revision: Long = 0L,
    onBack: () -> Unit,
    onOpenTrainer: (String) -> Unit,
    onOpenChapter: (String, Int) -> Unit = { _, _ -> },
    onPlayFromFen: (String, String, String) -> Unit
) {
    val palette = LocalChessMePalette.current
    val course: OpeningCourse = remember(courseId) {
        contentRepo.getCourseById(courseId) ?: contentRepo.getCourses().first()
    }
    val chapters = remember(courseId) { contentRepo.getOpeningChapters(courseId) }
    val completedChapters = remember(revision, courseId) { journalRepo.getCompletedOpeningChapterIds() }
    val parsedMain = remember(course.mainLinePgn) { PgnCodec.parse(course.mainLinePgn).getOrNull() }
    val positions = remember(parsedMain) {
        val list = mutableListOf(Position.INITIAL)
        var cur = Position.INITIAL
        parsedMain?.moves?.forEach {
            cur = cur.makeMove(it.move)
            list.add(cur)
        }
        list
    }
    var plyIdx by remember(courseId) { mutableIntStateOf(positions.lastIndex) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChessMeIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                onClick = onBack
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(course.title, style = ChessMeTypography.headlineMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${course.eco} · ${course.side} · ${course.difficulty}", style = ChessMeTypography.monoSmall, color = palette.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        ChessBoard(
            position = positions[plyIdx.coerceIn(positions.indices)],
            flipped = course.side == "Black",
            interactive = false,
            pieceSet = preferences.pieceSet,
            hatchedDarkSquares = preferences.hatchedDarkSquares,
            coordinatesMode = preferences.coordinatesMode
        )

        // Tap-to-step move keycaps
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val moves = parsedMain?.moves.orEmpty()
            items(moves.size) { i ->
                val num = if (i % 2 == 0) "${i / 2 + 1}. " else ""
                AlgebraicMoveKeycap(
                    notation = "$num${moves[i].san}",
                    highlighted = plyIdx == i + 1,
                    onClick = { plyIdx = i + 1 }
                )
            }
        }

        if (chapters.isNotEmpty()) {
            val doneCount = chapters.count { it.id in completedChapters }
            HairlineCard(
                modifier = Modifier.padding(bottom = 12.dp),
                accentBorder = palette.accent.copy(alpha = 0.45f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Interactive chapters", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                        Text("$doneCount/${chapters.size} done", style = ChessMeTypography.monoSmall, color = palette.accent)
                    }
                    Text(
                        "Step move-by-move through every opponent setup, clickable 'What if?' refutations, branch drills, and thematic sparring.",
                        style = ChessMeTypography.bodySmall,
                        color = palette.secondaryText
                    )
                    chapters.forEach { ch ->
                        val isDone = ch.id in completedChapters
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ChessMeRadii.control)
                                .background(if (isDone) palette.accentSoft else palette.raisedSurface)
                                .border(1.dp, if (isDone) palette.accent.copy(alpha = 0.5f) else palette.hairline, ChessMeRadii.control)
                                .clickable(role = Role.Button) { onOpenChapter(course.id, ch.chapterIndex) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Ch. ${ch.chapterIndex} · ${ch.title}",
                                    style = ChessMeTypography.labelMedium,
                                    color = palette.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ch.subtitle,
                                    style = ChessMeTypography.bodySmall,
                                    color = palette.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (isDone) "Done" else "Study →",
                                style = ChessMeTypography.monoSmall,
                                color = palette.accent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        HairlineCard(modifier = Modifier.padding(bottom = 12.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Overview & history", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                Text(course.summary, style = ChessMeTypography.bodyMedium, color = palette.secondaryText)
                Text(course.history, style = ChessMeTypography.bodySmall, color = palette.mutedText)
                Text("Lichess · November 2025 · 250,000 rated games, all speeds. Results shown for exact move orders with at least 100 games.", style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                if (course.masterGames > 0) {
                    WinDrawLossBar(course.whiteWinPct, course.drawPct, course.blackWinPct)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("White ${course.whiteWinPct}%", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                        Text("Draw ${course.drawPct}%", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                        Text("Black ${course.blackWinPct}%", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                    }
                    Text("Lichess · ${course.masterGames} games in sample", style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                }

            }
        }

        HairlineCard(modifier = Modifier.padding(bottom = 12.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Core strategic plans", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                course.plans.forEachIndexed { idx, plan ->
                    Text("${idx + 1}. $plan", style = ChessMeTypography.bodyMedium, color = palette.secondaryText)
                }
            }
        }

        HairlineCard(modifier = Modifier.padding(bottom = 14.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Common tactical traps", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                course.traps.forEach { trap ->
                    Text("• $trap", style = ChessMeTypography.bodyMedium, color = palette.secondaryText)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChessMePrimaryButton(
                text = "Train repertoire",
                onClick = { onOpenTrainer(course.id) },
                modifier = Modifier.weight(1.3f)
            )
            ChessMeSecondaryButton(
                text = "Play bot",
                onClick = { onPlayFromFen(positions.last().toFen(), course.title, course.side) },
                modifier = Modifier.weight(1f).height(46.dp)
            )
        }
    }
}

/**
 * Matches Stitch "Repertoire Trainer & Blind Spot" screen:
 * Interactive repertoire board + breadcrumb keycaps + Saved Moves + Offline Blind Spot Finder + SM-2 Drill Mode.
 */
@Composable
fun RepertoireTrainerScreen(
    targetId: String,
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    revision: Long,
    startInDrillMode: Boolean = false,
    onBack: () -> Unit
) {
    val palette = LocalChessMePalette.current
    val isEcoSeed = targetId.startsWith("eco:")
    val course = remember(targetId) {
        if (isEcoSeed) null else contentRepo.getCourseById(targetId) ?: contentRepo.getCourseById("vienna_gambit")
    }
    val title = remember(targetId, course) {
        if (isEcoSeed) targetId.removePrefix("eco:").substringAfter("|", "Opening explorer")
        else course?.title ?: "Vienna Gambit"
    }
    val repertoireKey = course?.id ?: "custom_repertoire"
    val side = course?.side ?: "White"

    val initialPgn = remember(targetId, course) {
        when {
            isEcoSeed -> targetId.removePrefix("eco:").substringBefore("|")
            course?.id == "vienna_gambit" -> "1. e4 e5 2. Nc3 Nf6 3. f4 d5"
            else -> course?.mainLinePgn ?: "1. e4 e5"
        }
    }

    fun gameFromPrefix(prefix: String): ChessGame {
        var g = ChessGame()
        if (prefix.isBlank()) return g
        for (san in prefix.split(' ').filter { it.isNotBlank() }) {
            val m = SanCodec.parseSan(g.currentPosition, san) ?: break
            g = g.playMove(m)
        }
        return g
    }

    var game by remember(targetId) {
        mutableStateOf(
            PgnCodec.parse(initialPgn).getOrNull()?.let { parsed ->
                var g = ChessGame(parsed.initialPosition)
                parsed.moves.forEach { g = g.playMove(it.move) }
                g
            } ?: ChessGame()
        )
    }

    val savedMoves = remember(revision, repertoireKey) { journalRepo.getRepertoireMoves(repertoireKey) }
    val today = remember { LocalDate.now().toEpochDay() }
    val drillQueue = remember(savedMoves) {
        val due = savedMoves.filter { it.nextDueEpochDay <= today }
        (if (due.isNotEmpty()) due else savedMoves).sortedBy { it.linePrefix.length }
    }

    var activeDrillQueue by remember(targetId) {
        mutableStateOf(if (startInDrillMode) drillQueue else emptyList())
    }
    var drillMode by remember(targetId) { mutableStateOf(startInDrillMode && drillQueue.isNotEmpty()) }
    var drillIdx by remember(targetId) { mutableIntStateOf(0) }
    var drillFeedback by remember(targetId) {
        mutableStateOf(if (startInDrillMode && drillQueue.isNotEmpty()) "Play your saved repertoire move from memory" else null)
    }

    LaunchedEffect(targetId, startInDrillMode) {
        if (startInDrillMode && drillQueue.isNotEmpty()) {
            activeDrillQueue = drillQueue
            drillMode = true
            drillIdx = 0
            game = gameFromPrefix(drillQueue.first().linePrefix)
        }
    }

    LaunchedEffect(savedMoves.size) {
        if (savedMoves.isEmpty() && drillMode) {
            drillMode = false
            activeDrillQueue = emptyList()
            drillFeedback = null
        }
    }

    val currentPrefix = remember(game.moves) { game.moves.joinToString(" ") { it.san } }
    val currentStats = remember(currentPrefix) { contentRepo.getMoveStatsForPrefix(currentPrefix) }
    val savedAtCurrent = remember(savedMoves, currentPrefix) {
        savedMoves.filter { it.linePrefix == currentPrefix }
    }

    // Build offline Blind Spot Finder across every prefix in this line!
    val blindSpots = remember(game.moves, savedMoves) {
        val prefixes = (0..game.moves.size).map { len ->
            game.moves.take(len).joinToString(" ") { it.san }
        }
        val covered = savedMoves.groupBy { it.linePrefix }.mapValues { (_, v) -> v.map { it.moveSan }.toSet() }
        contentRepo.findBlindSpots(prefixes, covered, limit = 4)
    }

    val candidateArrow = remember(currentStats, savedAtCurrent, game.currentPosition) {
        val topSan = savedAtCurrent.firstOrNull()?.moveSan ?: currentStats.firstOrNull()?.moveSan
        val m = topSan?.let { SanCodec.parseSan(game.currentPosition, it) }
        if (m != null) listOf(BoardArrow(m.from.index, m.to.index, ArrowKind.CANDIDATE)) else emptyList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // Top header matching Stitch Repertoire Trainer
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChessMeIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack
                )
                Text(
                    text = title,
                    style = ChessMeTypography.headlineMedium,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val canTrain = savedMoves.isNotEmpty()
            Box(
                modifier = Modifier
                    .sizeIn(minHeight = 38.dp)
                    .clip(ChessMeRadii.control)
                    .background(
                        when {
                            !canTrain -> palette.raisedSurface
                            drillMode -> palette.accent
                            else -> palette.primaryButtonBg
                        }
                    )
                    .clickable(enabled = canTrain, role = Role.Button) {
                        if (!drillMode) {
                            val snapshot = drillQueue
                            activeDrillQueue = snapshot
                            drillMode = snapshot.isNotEmpty()
                            drillIdx = 0
                            val first = snapshot.firstOrNull()
                            if (first != null) {
                                game = gameFromPrefix(first.linePrefix)
                                drillFeedback = "Drill 1 of ${snapshot.size} — play your saved move from memory"
                            }
                        } else {
                            drillMode = false
                            activeDrillQueue = emptyList()
                            drillFeedback = null
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        !canTrain -> "No moves"
                        drillMode -> "Exit drill"
                        else -> "Train ${savedMoves.size}"
                    },
                    style = ChessMeTypography.labelMedium,
                    color = when {
                        !canTrain -> palette.mutedText
                        drillMode -> palette.onAccent
                        else -> palette.primaryButtonFg
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Algebraic move keycap breadcrumb strip
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                AlgebraicMoveKeycap(
                    notation = "Start",
                    highlighted = game.moves.isEmpty(),
                    onClick = { game = ChessGame() }
                )
            }
            items(game.moves.size) { i ->
                val node = game.moves[i]
                val prefixNum = if (i % 2 == 0) "${i / 2 + 1}. " else ""
                AlgebraicMoveKeycap(
                    notation = "$prefixNum${node.san}",
                    highlighted = i == game.moves.lastIndex,
                    onClick = {
                        var rebuilt = ChessGame()
                        for (k in 0..i) rebuilt = rebuilt.playMove(game.moves[k].move)
                        game = rebuilt
                    }
                )
            }
        }

        // Interactive repertoire board
        ChessBoard(
            position = game.currentPosition,
            flipped = side == "Black",
            interactive = true,
            pieceSet = preferences.pieceSet,
            hatchedDarkSquares = preferences.hatchedDarkSquares,
            coordinatesMode = preferences.coordinatesMode,
            lastMove = game.moves.lastOrNull()?.let { it.move.from to it.move.to },
            arrows = if (drillMode) emptyList() else candidateArrow,
            onMoveAttempt = { move ->
                val san = SanCodec.toSan(game.currentPosition, move)
                if (drillMode && savedAtCurrent.isNotEmpty()) {
                    val match = savedAtCurrent.firstOrNull { it.moveSan == san }
                    if (match != null) {
                        journalRepo.reviewRepertoireMove(match.id, quality = 4)
                        feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                        val queue = activeDrillQueue.ifEmpty { drillQueue }
                        val nextIdx = drillIdx + 1
                        if (nextIdx < queue.size) {
                            drillIdx = nextIdx
                            game = gameFromPrefix(queue[nextIdx].linePrefix)
                            drillFeedback = "Correct ($san) — next drill ${nextIdx + 1} of ${queue.size}"
                        } else {
                            game = game.playMove(move)
                            drillMode = false
                            activeDrillQueue = emptyList()
                            drillFeedback = "All ${queue.size} repertoire drills completed and scheduled via SM-2"
                        }
                    } else {
                        drillFeedback = "Expected ${savedAtCurrent.first().moveSan} in your repertoire — try again"
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                    }
                } else {
                    game = game.playMove(move)
                    feedback.play(
                        if (move.isCapture) BoardSoundEvent.CAPTURE else BoardSoundEvent.MOVE,
                        preferences.soundEnabled,
                        preferences.hapticsEnabled
                    )
                }
            }
        )

        if (drillFeedback != null) {
            Spacer(modifier = Modifier.height(10.dp))
            HairlineCard(accentBorder = palette.accent.copy(alpha = 0.5f)) {
                Text(
                    text = drillFeedback!!,
                    style = ChessMeTypography.bodyMedium,
                    color = palette.primaryText,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Saved moves & top continuations card
        HairlineCard(modifier = Modifier.padding(bottom = 12.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Saved moves", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                    val topStat = currentStats.firstOrNull()
                    Text(
                        text = topStat?.let { "${formatGamesCount(it.games)} games" } ?: "Explore on board",
                        style = ChessMeTypography.monoSmall,
                        color = palette.mutedText
                    )
                }

                if (drillMode) {
                    Text(
                        text = "Memory drill active — play your saved repertoire move on the board above.",
                        style = ChessMeTypography.bodySmall,
                        color = palette.secondaryText
                    )
                } else if (savedAtCurrent.isNotEmpty()) {
                    savedAtCurrent.forEach { saved ->
                        val st = currentStats.firstOrNull { it.moveSan == saved.moveSan }
                        val moveNum = "${game.moves.size / 2 + 1}${if (game.moves.size % 2 == 0) "." else "..."} ${saved.moveSan}"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    SanCodec.parseSan(game.currentPosition, saved.moveSan)?.let {
                                        game = game.playMove(it)
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AlgebraicMoveKeycap(notation = moveNum, highlighted = true)
                            if (st != null) {
                                WinDrawLossBar(st.whiteWinPct, st.drawPct, st.blackWinPct, Modifier.weight(1f))
                                Text("${st.whiteWinPct}% W", style = ChessMeTypography.monoSmall, color = palette.secondaryText)
                            } else Text("No sample", style = ChessMeTypography.bodySmall, color = palette.mutedText, modifier = Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 36.dp, minHeight = 36.dp)
                                    .clip(ChessMeRadii.tag)
                                    .clickable(role = Role.Button) {
                                        journalRepo.deleteRepertoireMove(saved.id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove ${saved.moveSan}",
                                    tint = palette.mutedText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                } else if (currentStats.isNotEmpty()) {
                    currentStats.take(3).forEach { st ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    SanCodec.parseSan(game.currentPosition, st.moveSan)?.let {
                                        game = game.playMove(it)
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AlgebraicMoveKeycap(notation = st.moveSan)
                            WinDrawLossBar(st.whiteWinPct, st.drawPct, st.blackWinPct, modifier = Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .sizeIn(minHeight = 36.dp)
                                    .clip(ChessMeRadii.tag)
                                    .background(palette.raisedSurface)
                                    .border(1.dp, palette.hairline, ChessMeRadii.tag)
                                    .clickable(role = Role.Button) {
                                        journalRepo.addRepertoireMove(
                                            RepertoireMoveRecord(
                                                repertoireId = repertoireKey,
                                                side = side,
                                                linePrefix = currentPrefix,
                                                moveSan = st.moveSan
                                            )
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Save", style = ChessMeTypography.bodySmall, color = palette.accent, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                } else if (game.moves.isNotEmpty()) {
                    val lastMoveSan = game.moves.last().san
                    val prevPrefix = game.moves.dropLast(1).joinToString(" ") { it.san }
                    ChessMeSecondaryButton(
                        text = "Save $lastMoveSan to repertoire",
                        leadingIcon = Icons.Outlined.Add,
                        onClick = {
                            journalRepo.addRepertoireMove(
                                RepertoireMoveRecord(
                                    repertoireId = repertoireKey,
                                    side = side,
                                    linePrefix = prevPrefix,
                                    moveSan = lastMoveSan
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Offline Blind Spot Finder card matching Stitch design
        HairlineCard(modifier = Modifier.padding(bottom = 18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ManageSearch, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    Column {
                        Text("Blind spot finder", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                        Text(
                            "Most likely opponent replies you haven't prepared yet",
                            style = ChessMeTypography.bodySmall,
                            color = palette.mutedText
                        )
                    }
                }

                if (blindSpots.isEmpty()) {
                    Text(
                        "No major unprepared replies detected on this line.",
                        style = ChessMeTypography.bodySmall,
                        color = palette.secondaryText
                    )
                } else {
                    blindSpots.forEachIndexed { idx, spot ->
                        val plyNum = spot.linePrefix.split(' ').filter { it.isNotBlank() }.size
                        val label = "${plyNum / 2 + 1}${if (plyNum % 2 == 0) ". " else "... "}${spot.opponentMoveSan}"
                        val maxProb = blindSpots.first().probabilityPct.coerceAtLeast(1.0)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(label, style = ChessMeTypography.monoMedium, color = palette.primaryText)
                                    Text(
                                        "%.1f%%".format(spot.probabilityPct),
                                        style = ChessMeTypography.monoSmall,
                                        color = if (idx == 0) palette.accent else palette.secondaryText
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(palette.raisedSurface)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((spot.probabilityPct / maxProb).toFloat().coerceIn(0.08f, 1f))
                                            .height(4.dp)
                                            .background(if (idx == 0) palette.accent else palette.mutedText)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .sizeIn(minHeight = 36.dp)
                                    .clip(ChessMeRadii.tag)
                                    .background(palette.raisedSurface)
                                    .border(1.dp, palette.hairline, ChessMeRadii.tag)
                                    .clickable(role = Role.Button) {
                                        journalRepo.addRepertoireMove(
                                            RepertoireMoveRecord(
                                                repertoireId = repertoireKey,
                                                side = side,
                                                linePrefix = spot.linePrefix,
                                                moveSan = spot.opponentMoveSan,
                                                note = "Added from Blind spot finder"
                                            )
                                        )
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Add", style = ChessMeTypography.bodySmall, color = palette.primaryText, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatGamesCount(count: Int): String = when {
    count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0)
    count >= 1_000 -> "%.1fk".format(count / 1_000.0)
    else -> count.toString()
}
