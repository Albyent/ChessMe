package com.chessme.feature.learn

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chessme.core.chess.ChessGame
import com.chessme.core.chess.Move
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec
import com.chessme.core.chess.Square
import com.chessme.core.coach.ArrowKind
import com.chessme.core.coach.BoardArrow
import com.chessme.core.coach.CoachExplanationGenerator
import com.chessme.core.coach.MoveClassification
import com.chessme.core.database.AppPreferences
import com.chessme.core.database.ContentDatabaseRepository
import com.chessme.core.database.CoordinatesMode
import com.chessme.core.database.LessonArrowSpec
import com.chessme.core.database.LessonContent
import com.chessme.core.database.LessonProgressRecord
import com.chessme.core.database.PuzzleContent
import com.chessme.core.database.UserJournalRepository
import com.chessme.core.designsystem.board.ChessBoard
import com.chessme.core.designsystem.components.AlgebraicMoveKeycap
import com.chessme.core.designsystem.components.ChessMeIconButton
import com.chessme.core.designsystem.components.ChessMePrimaryButton
import com.chessme.core.designsystem.components.ChessMeSecondaryButton
import com.chessme.core.designsystem.components.HairlineCard
import com.chessme.core.designsystem.components.HairlineDivider
import com.chessme.core.designsystem.components.MoveClassificationLabel
import com.chessme.core.designsystem.media.BoardFeedbackController
import com.chessme.core.designsystem.media.BoardSoundEvent
import com.chessme.core.designsystem.media.OfflineCoachTts
import com.chessme.core.designsystem.theme.ChessMeRadii
import com.chessme.core.designsystem.theme.ChessMeTypography
import com.chessme.core.designsystem.theme.LocalChessMePalette
import com.chessme.core.engine.BotCatalog
import com.chessme.core.engine.HumanizedBotMoveSelector
import com.chessme.core.engine.UciEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class PillarMeta(val key: String, val label: String, val icon: ImageVector)

private val FIVE_PILLARS = listOf(
    PillarMeta("Foundations", "Foundations", Icons.Outlined.CheckCircle),
    PillarMeta("Tactics", "Tactics & calculation", Icons.Outlined.Bolt),
    PillarMeta("Openings", "Openings & repertoires", Icons.AutoMirrored.Outlined.MenuBook),
    PillarMeta("Middlegame", "Middlegame strategy", Icons.Outlined.Hub),
    PillarMeta("Endgames", "Endgame mastery", Icons.Outlined.EmojiEvents)
)

@Composable
fun LearnHomeScreen(
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    preferences: AppPreferences,
    revision: Long,
    onOpenLesson: (String) -> Unit,
    onOpenPillar: (String) -> Unit,
    onOpenPuzzles: () -> Unit,
    onOpenReviewDue: () -> Unit,
    onOpenThemeStudio: () -> Unit
) {
    val palette = LocalChessMePalette.current
    val allLessons = remember { contentRepo.getAllLessons() }
    val progressMap = remember(revision) { journalRepo.getLessonProgressMap() }
    val stats = remember(revision) { journalRepo.getUserStats(allLessons) }
    val dueDrills = remember(revision) { journalRepo.getDueDrillCount() }

    val featuredLesson = remember(allLessons, progressMap) {
        allLessons.firstOrNull { it.id == "t_01" && progressMap[it.id]?.mastered != true }
            ?: allLessons.firstOrNull { progressMap[it.id]?.mastered != true }
            ?: allLessons.first()
    }
    val featuredStep = (progressMap[featuredLesson.id]?.currentStep ?: 1).coerceIn(1, 4)
    val previewPos = remember(featuredLesson) {
        Position.fromFen(featuredLesson.conceptFen).getOrDefault(Position.INITIAL)
    }
    val previewArrows = remember(featuredLesson) { featuredLesson.conceptArrows.toBoardArrows() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // Quiet editorial top bar matching Stitch Learn Home
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ChessMe",
                style = ChessMeTypography.headlineLarge,
                color = palette.primaryText
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${stats.dailyStreakDays}d streak",
                    style = ChessMeTypography.monoSmall,
                    color = palette.secondaryText
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(ChessMeRadii.control)
                        .background(palette.cardSurface)
                        .border(1.dp, palette.hairline, ChessMeRadii.control)
                        .clickable(onClick = onOpenThemeStudio),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = "Appearance studio",
                        tint = palette.primaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        HairlineDivider()
        Spacer(modifier = Modifier.height(16.dp))

        // Focal "Continue study" card
        HairlineCard(modifier = Modifier.padding(bottom = 12.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${featuredLesson.pillar} · Lesson ${featuredLesson.orderIndex}",
                                style = ChessMeTypography.bodySmall,
                                color = palette.accent
                            )
                            AlgebraicMoveKeycap(notation = featuredLesson.keycapMove)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = featuredLesson.title,
                            style = ChessMeTypography.headlineLarge,
                            color = palette.primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${featuredLesson.subtitle} · Step $featuredStep of 4",
                            style = ChessMeTypography.bodySmall,
                            color = palette.secondaryText,
                            maxLines = 2
                        )
                    }

                    Box(modifier = Modifier.size(104.dp)) {
                        ChessBoard(
                            position = previewPos,
                            interactive = false,
                            pieceSet = preferences.pieceSet,
                            hatchedDarkSquares = preferences.hatchedDarkSquares,
                            coordinatesMode = CoordinatesMode.OFF,
                            arrows = previewArrows
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                ChessMePrimaryButton(
                    text = "Continue lesson",
                    onClick = { onOpenLesson(featuredLesson.id) }
                )
            }
        }

        // Quiet hairline due-drills row
        HairlineCard(
            modifier = Modifier
                .padding(bottom = 20.dp)
                .clickable(onClick = onOpenReviewDue)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                        contentDescription = null,
                        tint = palette.secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "$dueDrills drills due",
                        style = ChessMeTypography.titleMedium,
                        color = palette.primaryText
                    )
                }
                Text(
                    text = "Review →",
                    style = ChessMeTypography.labelMedium,
                    color = palette.accent
                )
            }
        }

        // Unified 5-pillar mastery path hairline ledger
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "5-pillar mastery path",
                style = ChessMeTypography.sectionTitle,
                color = palette.primaryText
            )
            Text(
                text = "0 → 2000+ Elo",
                style = ChessMeTypography.monoSmall,
                color = palette.mutedText
            )
        }

        HairlineCard(modifier = Modifier.padding(bottom = 14.dp)) {
            FIVE_PILLARS.forEachIndexed { idx, pillar ->
                val pillarLessons = allLessons.filter { it.pillar == pillar.key }
                val mastered = pillarLessons.count { progressMap[it.id]?.mastered == true }
                val pct = if (pillarLessons.isEmpty()) 0 else (mastered * 100) / pillarLessons.size

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPillar(pillar.key) }
                        .padding(horizontal = 16.dp, vertical = 13.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = pillar.icon,
                                contentDescription = null,
                                tint = if (pct > 0) palette.accent else palette.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = pillar.label,
                                style = ChessMeTypography.titleMedium,
                                color = palette.primaryText
                            )
                        }
                        Text(
                            text = "$pct%",
                            style = ChessMeTypography.monoSmall,
                            color = if (pct > 0) palette.accent else palette.mutedText
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(palette.raisedSurface)
                    ) {
                        if (pct > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(pct / 100f)
                                    .height(3.dp)
                                    .background(palette.accent)
                            )
                        }
                    }
                }
                if (idx < FIVE_PILLARS.lastIndex) HairlineDivider()
            }
        }

        // Daily offline puzzles row
        HairlineCard(
            modifier = Modifier
                .padding(bottom = 16.dp)
                .clickable(onClick = onOpenPuzzles)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(ChessMeRadii.control)
                            .background(palette.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Extension,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily puzzles",
                            style = ChessMeTypography.titleMedium,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Rating ${stats.puzzleRating} · ${stats.puzzleStreak} streak · 5,500 offline",
                            style = ChessMeTypography.monoSmall,
                            color = palette.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = "Open puzzles",
                    tint = palette.mutedText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun PillarCatalogScreen(
    pillarKey: String,
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    revision: Long,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit
) {
    val palette = LocalChessMePalette.current
    val lessons = remember(pillarKey) { contentRepo.getAllLessons().filter { it.pillar == pillarKey } }
    val progressMap = remember(revision) { journalRepo.getLessonProgressMap() }
    val title = FIVE_PILLARS.firstOrNull { it.key == pillarKey }?.label ?: pillarKey

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChessMeIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                onClick = onBack
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = ChessMeTypography.headlineMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${lessons.size} open lessons · tap any to start", style = ChessMeTypography.bodySmall, color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        HairlineDivider()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(lessons, key = { it.id }) { lesson ->
                val prog: LessonProgressRecord? = progressMap[lesson.id]
                val statusText = when {
                    prog?.mastered == true -> "Mastered"
                    prog != null && prog.currentStep > 0 -> "Step ${prog.currentStep} of 4"
                    else -> "${lesson.estimatedMinutes} min"
                }
                HairlineCard(modifier = Modifier.clickable { onOpenLesson(lesson.id) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Lesson ${lesson.orderIndex}",
                                    style = ChessMeTypography.monoSmall,
                                    color = palette.mutedText
                                )
                                AlgebraicMoveKeycap(notation = lesson.keycapMove)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(lesson.title, style = ChessMeTypography.titleMedium, color = palette.primaryText)
                            Text(lesson.subtitle, style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                        }
                        Text(
                            text = statusText,
                            style = ChessMeTypography.monoSmall,
                            color = if (prog?.mastered == true) palette.accent else palette.secondaryText
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full 4-Step Interactive Coach Lesson Screen:
 * Step 1: Concept & "Why" (with arrows + offline TTS "Listen")
 * Step 2: Guided Practice (interactive board with wrong-move refutations + Hint / Show why / Retry)
 * Step 3: Play It Out vs. Bot (live conversion drill against local Stockfish)
 * Step 4: Mastered & SM-2 Scheduled
 */
@Composable
fun InteractiveLessonScreen(
    lessonId: String,
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    engine: UciEngine,
    feedback: BoardFeedbackController,
    tts: OfflineCoachTts,
    preferences: AppPreferences,
    onClose: () -> Unit,
    onNextLesson: (String) -> Unit
) {
    val palette = LocalChessMePalette.current
    val scope = rememberCoroutineScope()
    val allLessons = remember { contentRepo.getAllLessons() }
    val lesson = remember(lessonId) { allLessons.firstOrNull { it.id == lessonId } ?: allLessons.first() }
    val nextLessonId = remember(lessonId, allLessons) {
        val idx = allLessons.indexOfFirst { it.id == lesson.id }
        allLessons.getOrNull(idx + 1)?.id
    }

    val savedStep = remember(lessonId) {
        val rec = journalRepo.getLessonProgressMap()[lesson.id]
        if (rec == null || rec.mastered) 1 else rec.currentStep.coerceIn(1, 3)
    }
    var step by remember(lessonId) { mutableIntStateOf(savedStep) } // 1=Concept, 2=Practice, 3=PlayOut, 4=Mastered
    var maxReachedStep by remember(lessonId) { mutableIntStateOf(savedStep) }
    var practicePosition by remember(lessonId) {
        mutableStateOf(Position.fromFen(lesson.practiceFen).getOrDefault(Position.INITIAL))
    }
    var practiceSolved by remember(lessonId) { mutableStateOf(savedStep > 2) }
    var practiceFeedback by remember(lessonId) { mutableStateOf(lesson.practicePrompt) }
    var practiceLastMove by remember(lessonId) { mutableStateOf<Pair<Square, Square>?>(null) }
    var showHintArrow by remember(lessonId) { mutableStateOf(false) }
    var showWhyArrows by remember(lessonId) { mutableStateOf(false) }

    // Step 3: Live Play-It-Out vs. Stockfish
    var playoutGame by remember(lessonId) {
        mutableStateOf(ChessGame(Position.fromFen(lesson.playoutFen).getOrDefault(Position.INITIAL)))
    }
    var botThinking by remember(lessonId) { mutableStateOf(false) }
    var playoutUserMoves by remember(lessonId) { mutableIntStateOf(0) }
    val botSelector = remember(engine) { HumanizedBotMoveSelector(engine) }
    val conceptSide = remember(lessonId) {
        Position.fromFen(lesson.conceptFen).getOrDefault(Position.INITIAL).sideToMove
    }
    val practiceUserSide = remember(lessonId) {
        Position.fromFen(lesson.practiceFen).getOrDefault(Position.INITIAL).sideToMove
    }
    val playoutUserSide = remember(lessonId) {
        Position.fromFen(lesson.playoutFen).getOrDefault(Position.INITIAL).sideToMove
    }

    DisposableEffect(Unit) {
        onDispose { tts.stop() }
    }

    val stepLabel = when (step) {
        1 -> "Concept"
        2 -> "Practice"
        3 -> "Play it out"
        else -> "Mastered"
    }

    // Drive Step 3 bot replies via LaunchedEffect so Reset/Undo/Next Lesson cancel cleanly with zero crash risk
    LaunchedEffect(lessonId, step, playoutGame.moves.size) {
        if (step == 3 && !playoutGame.status.isOver && playoutGame.currentPosition.sideToMove != playoutUserSide) {
            botThinking = true
            try {
                val expectedHash = playoutGame.currentPosition.zobristHash
                delay(240)
                val bot = BotCatalog.bots.minBy { kotlin.math.abs(it.elo - lesson.playoutBotElo) }
                val reply = botSelector.chooseMove(playoutGame.currentPosition, bot, playoutGame.moves.size)
                if (reply != null && playoutGame.currentPosition.zobristHash == expectedHash) {
                    playoutGame = playoutGame.playMove(reply)
                    feedback.play(
                        if (reply.isCapture) BoardSoundEvent.CAPTURE else BoardSoundEvent.MOVE,
                        preferences.soundEnabled,
                        preferences.hapticsEnabled
                    )
                }
            } finally {
                botThinking = false
            }
        }
    }

    val activeBoardPosition = when (step) {
        1 -> Position.fromFen(lesson.conceptFen).getOrDefault(Position.INITIAL)
        2 -> practicePosition
        3 -> playoutGame.currentPosition
        else -> practicePosition
    }

    val boardFlipped = when (step) {
        1 -> conceptSide == com.chessme.core.chess.Color.BLACK
        2 -> practiceUserSide == com.chessme.core.chess.Color.BLACK
        3 -> playoutUserSide == com.chessme.core.chess.Color.BLACK
        else -> practiceUserSide == com.chessme.core.chess.Color.BLACK
    }

    val activeArrows: List<BoardArrow> = when (step) {
        1 -> lesson.conceptArrows.toBoardArrows()
        2 -> {
            val out = mutableListOf<BoardArrow>()
            if (practiceSolved || showWhyArrows) {
                out.addAll(lesson.conceptArrows.toBoardArrows())
            } else if (showHintArrow) {
                val hintMove = Position.fromFen(lesson.practiceFen).getOrNull()?.findLegalUciMove(lesson.practiceSolutionUci)
                if (hintMove != null) {
                    out.add(BoardArrow(hintMove.from.index, hintMove.to.index, ArrowKind.CANDIDATE))
                }
            }
            out
        }
        else -> emptyList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // Top 4-step mastery progress bar matching Stitch Interactive Coach Lesson
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ChessMeIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = "Close lesson",
                onClick = {
                    tts.stop()
                    onClose()
                }
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (seg in 1..4) {
                        val canJump = seg <= maxReachedStep
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(16.dp)
                                .then(if (canJump) Modifier.clickable { step = seg } else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (seg <= step) palette.accent else palette.raisedSurface)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stepLabel, style = ChessMeTypography.bodySmall, color = palette.accent)
                    Text("Step $step of 4", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                }
            }

            Text(
                text = "+${lesson.xpReward} XP",
                style = ChessMeTypography.monoSmall,
                color = palette.secondaryText
            )
        }

        // Editorial header + offline TTS "Listen" button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Lesson ${lesson.orderIndex} · ${lesson.pillar}",
                style = ChessMeTypography.bodySmall,
                color = palette.accent,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            ChessMeSecondaryButton(
                text = "Listen",
                leadingIcon = Icons.AutoMirrored.Outlined.VolumeUp,
                enabled = preferences.ttsEnabled,
                onClick = {
                    if (!preferences.ttsEnabled) return@ChessMeSecondaryButton
                    val spoken = when (step) {
                        1 -> "${lesson.conceptHeadline}. ${lesson.conceptBody}"
                        2 -> CoachExplanationGenerator.toSpokenTts(lesson.practiceSolutionSan, practiceFeedback)
                        3 -> lesson.playoutGoal
                        else -> "Lesson mastered. ${lesson.practiceSuccessBody}"
                    }
                    tts.speak(spoken)
                },
                modifier = Modifier.height(38.dp)
            )
        }

        Text(
            text = when (step) {
                1 -> lesson.conceptHeadline
                2 -> lesson.title
                3 -> "Play it out against the coach"
                else -> "Lesson mastered"
            },
            style = ChessMeTypography.headlineLarge,
            color = palette.primaryText,
            maxLines = 2
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = when (step) {
                1 -> lesson.conceptBody
                2 -> lesson.practicePrompt
                3 -> "${lesson.playoutGoal} ($playoutUserMoves moves played)"
                else -> "Scheduled into your spaced-repetition review queue"
            },
            style = ChessMeTypography.bodySmall,
            color = palette.secondaryText,
            maxLines = 3
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Main interactive chessboard
        ChessBoard(
            position = activeBoardPosition,
            flipped = boardFlipped,
            interactive = (step == 2 && !practiceSolved) || (step == 3 && !botThinking && !playoutGame.status.isOver),
            allowedSide = when (step) {
                2 -> practiceUserSide
                3 -> playoutUserSide
                else -> null
            },
            pieceSet = preferences.pieceSet,
            hatchedDarkSquares = preferences.hatchedDarkSquares,
            coordinatesMode = preferences.coordinatesMode,
            lastMove = when (step) {
                2 -> practiceLastMove
                3 -> playoutGame.moves.lastOrNull()?.let { it.move.from to it.move.to }
                else -> null
            },
            arrows = activeArrows,
            moveConfirmation = preferences.moveConfirmation,
            onMoveAttempt = { move ->
                if (step == 2) {
                    val uci = move.toUci()
                    val san = SanCodec.toSan(practicePosition, move)
                    if (uci == lesson.practiceSolutionUci) {
                        practicePosition = practicePosition.makeMove(move)
                        practiceLastMove = move.from to move.to
                        practiceSolved = true
                        showHintArrow = false
                        practiceFeedback = lesson.practiceSuccessBody
                        feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                        journalRepo.saveLessonProgress(lesson.id, step = 2, mastered = false)
                    } else {
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                        practiceFeedback = lesson.practiceRefutations[uci]
                            ?: "$san does not achieve the main idea here. Look for a forcing move that creates an immediate threat."
                    }
                } else if (step == 3 && !botThinking && !playoutGame.status.isOver) {
                    playoutGame = playoutGame.playMove(move)
                    playoutUserMoves++
                    feedback.play(
                        if (move.isCapture) BoardSoundEvent.CAPTURE else BoardSoundEvent.MOVE,
                        preferences.soundEnabled,
                        preferences.hapticsEnabled
                    )
                    if (playoutGame.status.isOver) {
                        feedback.play(BoardSoundEvent.GAME_OVER, preferences.soundEnabled, preferences.hapticsEnabled)
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Coach dock with AlgebraicMoveKeycap + calm feedback + controls
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                if (step == 2 && practiceSolved) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AlgebraicMoveKeycap(notation = lesson.practiceSolutionSan, highlighted = true)
                        MoveClassificationLabel(MoveClassification.BRILLIANT)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = when {
                        step == 1 -> "Study the arrows on the board, then find the winning idea yourself."
                        step == 2 -> practiceFeedback
                        step == 3 && botThinking -> "Coach bot is responding..."
                        step == 3 && playoutGame.status.isOver -> "Position finished (${playoutGame.status.resultString}). Tap Mark mastered to save progress."
                        step == 3 -> "Play at least 3 solid moves or finish checkmate to prove you grasp the technique."
                        else -> "Earned +${lesson.xpReward} XP and added this concept to your spaced-repetition deck."
                    },
                    style = ChessMeTypography.bodyMedium,
                    color = palette.secondaryText
                )
            }

            Column(modifier = Modifier.padding(bottom = 16.dp)) {
                if (step == 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChessMeSecondaryButton(
                            text = "Hint",
                            leadingIcon = Icons.Outlined.Lightbulb,
                            onClick = { showHintArrow = true },
                            modifier = Modifier.weight(1f)
                        )
                        ChessMeSecondaryButton(
                            text = "Show why",
                            leadingIcon = Icons.AutoMirrored.Outlined.HelpOutline,
                            onClick = { showWhyArrows = !showWhyArrows },
                            selected = showWhyArrows,
                            modifier = Modifier.weight(1f)
                        )
                        ChessMeSecondaryButton(
                            text = "Retry",
                            leadingIcon = Icons.Outlined.Refresh,
                            onClick = {
                                practicePosition = Position.fromFen(lesson.practiceFen).getOrDefault(Position.INITIAL)
                                practiceSolved = false
                                practiceLastMove = null
                                showHintArrow = false
                                practiceFeedback = lesson.practicePrompt
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else if (step == 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChessMeSecondaryButton(
                            text = "Undo",
                            leadingIcon = Icons.Outlined.Refresh,
                            enabled = !botThinking && playoutGame.moves.size >= 2,
                            onClick = {
                                if (!botThinking && playoutGame.moves.size >= 2) {
                                    playoutGame = playoutGame.undo(2)
                                    playoutUserMoves = (playoutUserMoves - 1).coerceAtLeast(0)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ChessMeSecondaryButton(
                            text = "Reset drill",
                            onClick = {
                                playoutGame = ChessGame(Position.fromFen(lesson.playoutFen).getOrDefault(Position.INITIAL))
                                playoutUserMoves = 0
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                ChessMePrimaryButton(
                    text = when (step) {
                        1 -> "Start practice →"
                        2 -> if (practiceSolved) "Play it out vs. bot →" else "Play your move"
                        3 -> "Mark mastered"
                        else -> if (nextLessonId != null) "Next lesson →" else "Back to curriculum"
                    },
                    enabled = step != 2 || practiceSolved,
                    onClick = {
                        when (step) {
                            1 -> {
                                step = 2
                                maxReachedStep = maxOf(maxReachedStep, 2)
                                journalRepo.saveLessonProgress(lesson.id, step = 2, mastered = false)
                            }
                            2 -> {
                                step = 3
                                maxReachedStep = maxOf(maxReachedStep, 3)
                                journalRepo.saveLessonProgress(lesson.id, step = 3, mastered = false)
                            }
                            3 -> {
                                step = 4
                                maxReachedStep = 4
                                journalRepo.saveLessonProgress(lesson.id, step = 4, mastered = true, xpAwarded = lesson.xpReward)
                                feedback.play(BoardSoundEvent.GAME_OVER, preferences.soundEnabled, preferences.hapticsEnabled)
                            }
                            else -> {
                                if (nextLessonId != null) onNextLesson(nextLessonId) else onClose()
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun PuzzleTrainerScreen(
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    revision: Long,
    onBack: () -> Unit
) {
    val palette = LocalChessMePalette.current
    val motifs = remember { contentRepo.getAvailablePuzzleMotifs() }
    var selectedMotif by remember { mutableStateOf("All") }
    val stats = remember(revision) { journalRepo.getUserStats(emptyList()) }
    var solvedSessionIds by remember { mutableStateOf(emptySet<String>()) }

    val initialTargetRating = remember(selectedMotif) { stats.puzzleRating }
    val puzzles = remember(selectedMotif, initialTargetRating) {
        val narrow = contentRepo.getPuzzles(
            motif = selectedMotif,
            minRating = (initialTargetRating - 280).coerceAtLeast(400),
            maxRating = (initialTargetRating + 280).coerceAtMost(2600),
            targetRating = initialTargetRating,
            excludeIds = solvedSessionIds,
            limit = 60
        )
        if (narrow.size >= 15) narrow else contentRepo.getPuzzles(
            motif = selectedMotif,
            minRating = 400,
            maxRating = 2600,
            targetRating = initialTargetRating,
            excludeIds = solvedSessionIds,
            limit = 60
        )
    }
    var puzzleIndex by remember(selectedMotif) { mutableIntStateOf(0) }
    val puzzle: PuzzleContent? = puzzles.getOrNull(puzzleIndex)

    var position by remember(puzzle?.id) {
        mutableStateOf(
            puzzle?.let { Position.fromFen(it.fen).getOrDefault(Position.INITIAL) } ?: Position.INITIAL
        )
    }
    var moveStepIndex by remember(puzzle?.id) { mutableIntStateOf(0) }
    var lastMove by remember(puzzle?.id) { mutableStateOf<Pair<Square, Square>?>(null) }
    var statusText by remember(puzzle?.id) { mutableStateOf("Find the best move") }
    var solved by remember(puzzle?.id) { mutableStateOf(false) }
    var failedOnce by remember(puzzle?.id) { mutableStateOf(false) }
    var showHint by remember(puzzle?.id) { mutableStateOf(false) }
    var waitingForOpponent by remember(puzzle?.id) { mutableStateOf(true) }

    // Lichess puzzles start with move 0 as opponent's setup move, and subsequent even steps are forced opponent replies.
    // Driving both setup and forced replies via LaunchedEffect guarantees clean cancellation on Skip or Motif change.
    LaunchedEffect(puzzle?.id, moveStepIndex) {
        val p = puzzle ?: return@LaunchedEffect
        if (moveStepIndex == 0) {
            waitingForOpponent = true
            val startPos = Position.fromFen(p.fen).getOrNull() ?: return@LaunchedEffect
            position = startPos
            solved = false
            failedOnce = false
            showHint = false
            val setupMove = startPos.findLegalUciMove(p.movesUci.first())
            if (setupMove != null) {
                delay(280)
                position = startPos.makeMove(setupMove)
                lastMove = setupMove.from to setupMove.to
                moveStepIndex = 1
                waitingForOpponent = false
                val sideName = if (position.sideToMove == com.chessme.core.chess.Color.WHITE) "White" else "Black"
                statusText = "$sideName to move · ${p.primaryMotif} (${p.rating})"
            }
        } else if (!solved && moveStepIndex % 2 == 0 && moveStepIndex < p.movesUci.size) {
            waitingForOpponent = true
            delay(260)
            val oppUci = p.movesUci[moveStepIndex]
            val oppMove = position.findLegalUciMove(oppUci)
            if (oppMove != null) {
                position = position.makeMove(oppMove)
                lastMove = oppMove.from to oppMove.to
                moveStepIndex++
                statusText = "Keep calculating — find the follow-up"
            }
            waitingForOpponent = false
        }
    }

    val playerSide = remember(puzzle?.id) {
        val startPos = puzzle?.let { Position.fromFen(it.fen).getOrNull() }
        startPos?.sideToMove?.opposite ?: com.chessme.core.chess.Color.WHITE
    }

    val hintArrows = remember(showHint, puzzle?.id, moveStepIndex, position) {
        if (!showHint || puzzle == null || moveStepIndex >= puzzle.movesUci.size) emptyList()
        else {
            val m = position.findLegalUciMove(puzzle.movesUci[moveStepIndex])
            if (m != null) listOf(BoardArrow(m.from.index, m.to.index, ArrowKind.CANDIDATE)) else emptyList()
        }
    }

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
            horizontalArrangement = Arrangement.SpaceBetween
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
                    "Offline puzzles",
                    style = ChessMeTypography.headlineMedium,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Elo ${stats.puzzleRating} · ${stats.puzzleStreak} streak",
                style = ChessMeTypography.monoSmall,
                color = palette.accent,
                maxLines = 1,
                softWrap = false
            )
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(motifs) { motif ->
                val active = motif == selectedMotif
                Box(
                    modifier = Modifier
                        .clip(ChessMeRadii.control)
                        .background(if (active) palette.accentSoft else palette.cardSurface)
                        .border(1.dp, if (active) palette.accent else palette.hairline, ChessMeRadii.control)
                        .clickable { selectedMotif = motif }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = motif,
                        style = ChessMeTypography.bodySmall,
                        color = if (active) palette.accent else palette.secondaryText,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (puzzle != null) {
            ChessBoard(
                position = position,
                flipped = playerSide == com.chessme.core.chess.Color.BLACK,
                interactive = !solved && !waitingForOpponent && moveStepIndex >= 1,
                allowedSide = playerSide,
                pieceSet = preferences.pieceSet,
                hatchedDarkSquares = preferences.hatchedDarkSquares,
                coordinatesMode = preferences.coordinatesMode,
                lastMove = lastMove,
                arrows = hintArrows,
                moveConfirmation = preferences.moveConfirmation,
                onMoveAttempt = { move ->
                    if (waitingForOpponent || solved) return@ChessBoard
                    val expected = puzzle.movesUci.getOrNull(moveStepIndex) ?: return@ChessBoard
                    if (move.toUci() == expected) {
                        val afterUser = position.makeMove(move)
                        position = afterUser
                        lastMove = move.from to move.to
                        showHint = false
                        moveStepIndex++
                        feedback.play(BoardSoundEvent.MOVE, preferences.soundEnabled, preferences.hapticsEnabled)

                        if (moveStepIndex >= puzzle.movesUci.size) {
                            solved = true
                            solvedSessionIds = solvedSessionIds + puzzle.id
                            val delta = if (!failedOnce) {
                                journalRepo.recordPuzzleResult(puzzle.rating, solved = true)
                            } else 0
                            val deltaStr = if (delta >= 0) "+$delta" else "$delta"
                            statusText = "Solved cleanly · $deltaStr Elo"
                            feedback.play(BoardSoundEvent.GAME_OVER, preferences.soundEnabled, preferences.hapticsEnabled)
                        } else {
                            waitingForOpponent = true
                        }
                    } else {
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                        if (!failedOnce) {
                            failedOnce = true
                            journalRepo.recordPuzzleResult(puzzle.rating, solved = false)
                        }
                        statusText = "Not the strongest reply. Look for checks, captures, and threats."
                    }
                }
            )

            Spacer(modifier = Modifier.height(14.dp))
            HairlineCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(puzzle.primaryMotif, style = ChessMeTypography.titleMedium, color = palette.primaryText)
                        Text("#${puzzle.id} · ${puzzle.rating}", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(statusText, style = ChessMeTypography.bodyMedium, color = palette.secondaryText)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChessMeSecondaryButton(
                    text = "Hint",
                    leadingIcon = Icons.Outlined.Lightbulb,
                    onClick = { showHint = true },
                    modifier = Modifier.weight(1f).height(46.dp)
                )
                ChessMePrimaryButton(
                    text = if (solved) "Next puzzle →" else "Skip puzzle",
                    onClick = { puzzleIndex = (puzzleIndex + 1) % puzzles.size },
                    modifier = Modifier.weight(1.6f)
                )
            }
        }
    }
}

private fun List<LessonArrowSpec>.toBoardArrows(): List<BoardArrow> = mapNotNull { spec ->
    val from = Square.fromAlgebraic(spec.from) ?: return@mapNotNull null
    val to = Square.fromAlgebraic(spec.to) ?: return@mapNotNull null
    val kind = runCatching { ArrowKind.valueOf(spec.kind) }.getOrDefault(ArrowKind.BEST_MOVE)
    BoardArrow(from.index, to.index, kind)
}
