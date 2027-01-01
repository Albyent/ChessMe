package com.chessme.feature.openings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lightbulb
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chessme.core.chess.ChessGame
import com.chessme.core.chess.Color as ChessColor
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec
import com.chessme.core.chess.Square
import com.chessme.core.coach.ArrowKind
import com.chessme.core.coach.BoardArrow
import com.chessme.core.coach.WinProbabilityModel
import com.chessme.core.database.AppPreferences
import com.chessme.core.database.ContentDatabaseRepository
import com.chessme.core.database.LessonArrowSpec
import com.chessme.core.database.OpeningChapter
import com.chessme.core.database.SquareHighlightSpec
import com.chessme.core.database.UserJournalRepository
import com.chessme.core.database.WhatIfBranch
import com.chessme.core.designsystem.board.ChessBoard
import com.chessme.core.designsystem.board.SquareHighlight
import com.chessme.core.designsystem.board.SquareHighlightKind
import com.chessme.core.designsystem.components.AlgebraicMoveKeycap
import com.chessme.core.designsystem.components.ChessMeIconButton
import com.chessme.core.designsystem.components.ChessMePrimaryButton
import com.chessme.core.designsystem.components.ChessMeSecondaryButton
import com.chessme.core.designsystem.components.HairlineCard
import com.chessme.core.designsystem.components.HairlineDivider
import com.chessme.core.designsystem.media.BoardFeedbackController
import com.chessme.core.designsystem.media.BoardSoundEvent
import com.chessme.core.designsystem.media.OfflineCoachTts
import com.chessme.core.designsystem.theme.ChessMeRadii
import com.chessme.core.designsystem.theme.ChessMeTypography
import com.chessme.core.designsystem.theme.LocalChessMePalette
import com.chessme.core.engine.BotCatalog
import com.chessme.core.engine.EngineSearchConfig
import com.chessme.core.engine.HumanizedBotMoveSelector
import com.chessme.core.engine.UciEngine
import kotlinx.coroutines.delay

/**
 * Interactive 3-stage GM Opening Chapter Studio:
 * Stage 1: Move-by-move annotated GM walkthrough with colored strategic square highlights & clickable "What if?" refutations
 * Stage 2: Interactive opponent-deviation Branch Drills with live Stockfish "Show Refutation" on any wrong move
 * Stage 3: Thematic Stockfish sparring with Plan + key opening takeaways
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpeningMasterclassScreen(
    courseId: String,
    chapterIndex: Int,
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    engine: UciEngine,
    feedback: BoardFeedbackController,
    tts: OfflineCoachTts,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onOpenChapter: (String, Int) -> Unit
) {
    val palette = LocalChessMePalette.current
    val chapters = remember(courseId) { contentRepo.getOpeningChapters(courseId) }
    val chapter: OpeningChapter? = remember(chapters, chapterIndex) {
        chapters.firstOrNull { it.chapterIndex == chapterIndex } ?: chapters.firstOrNull()
    }
    if (chapter == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val nextChapter = remember(chapters, chapter) {
        chapters.firstOrNull { it.chapterIndex == chapter.chapterIndex + 1 }
    }
    val isBlack = chapter.side.equals("Black", ignoreCase = true)

    DisposableEffect(Unit) { onDispose { tts.stop() } }

    var stage by remember(chapter.id) { mutableIntStateOf(1) } // 1=Walkthrough, 2=Drills, 3=Sparring

    // Stage 1 state: main-line positions + active What-If branch
    val mainPositions = remember(chapter.id) {
        val list = ArrayList<Pair<Position, Pair<Square, Square>?>>()
        var cur = Position.fromFen(chapter.startFen).getOrDefault(Position.INITIAL)
        chapter.frames.forEach { fr ->
            val uci = fr.moveUci
            if (uci != null) {
                val mv = cur.findLegalUciMove(uci)
                if (mv != null) {
                    cur = cur.makeMove(mv)
                    list.add(cur to (mv.from to mv.to))
                } else {
                    list.add(cur to null)
                }
            } else {
                list.add(cur to null)
            }
        }
        list
    }
    var frameIdx by remember(chapter.id) { mutableIntStateOf(0) }
    var activeWhatIf by remember(chapter.id, frameIdx) { mutableStateOf<WhatIfBranch?>(null) }
    var whatIfPly by remember(activeWhatIf) { mutableIntStateOf(0) }

    val whatIfPositions = remember(activeWhatIf, frameIdx, mainPositions) {
        val wif = activeWhatIf ?: return@remember emptyList<Pair<Position, Pair<Square, Square>?>>()
        val baseIdx = if (wif.fromPrev && frameIdx > 0) frameIdx - 1 else frameIdx
        var cur = mainPositions.getOrNull(baseIdx)?.first ?: Position.INITIAL
        val list = mutableListOf<Pair<Position, Pair<Square, Square>?>>(cur to null)
        wif.movesUci.forEach { uci ->
            val mv = cur.findLegalUciMove(uci)
            if (mv != null) {
                cur = cur.makeMove(mv)
                list.add(cur to (mv.from to mv.to))
            }
        }
        list
    }

    // Stage 2 state: multi-move branch drills + live Stockfish refutation
    var drillIdx by remember(chapter.id) { mutableIntStateOf(0) }
    val currentDrill = chapter.drills.getOrNull(drillIdx)
    var drillPos by remember(chapter.id, drillIdx) {
        mutableStateOf(
            currentDrill?.let { Position.fromFen(it.fen).getOrDefault(Position.INITIAL) } ?: Position.INITIAL
        )
    }
    var drillMoveStep by remember(chapter.id, drillIdx) { mutableIntStateOf(0) }
    var drillSolved by remember(chapter.id, drillIdx) { mutableStateOf(false) }
    var drillLastMove by remember(chapter.id, drillIdx) { mutableStateOf<Pair<Square, Square>?>(null) }
    var drillFeedback by remember(chapter.id, drillIdx) { mutableStateOf(currentDrill?.prompt ?: "") }
    var drillRefutationArrow by remember(chapter.id, drillIdx) { mutableStateOf<List<BoardArrow>>(emptyList()) }
    var assisted by remember(chapter.id, drillIdx) { mutableStateOf(false) }
    var hintUsed by remember(chapter.id, drillIdx) { mutableStateOf(false) }
    var drillShowHint by remember(chapter.id, drillIdx) { mutableStateOf(false) }
    var drillsCompletedCount by remember(chapter.id) { mutableIntStateOf(0) }
    var waitingDrillReply by remember(chapter.id, drillIdx) { mutableStateOf(false) }

    // Auto-play opponent's forced reply inside multi-move branch drills
    LaunchedEffect(chapter.id, drillIdx, drillMoveStep, stage) {
        val d = currentDrill ?: return@LaunchedEffect
        if (stage == 2 && !drillSolved && drillMoveStep % 2 == 1 && drillMoveStep < d.solutionUci.size) {
            waitingDrillReply = true
            delay(360)
            val reply = drillPos.findLegalUciMove(d.solutionUci[drillMoveStep])
            if (reply != null) {
                drillPos = drillPos.makeMove(reply)
                drillLastMove = reply.from to reply.to
                drillMoveStep++
                feedback.play(
                    if (reply.isCapture) BoardSoundEvent.CAPTURE else BoardSoundEvent.MOVE,
                    preferences.soundEnabled,
                    preferences.hapticsEnabled
                )
            }
            waitingDrillReply = false
        }
    }

    // Stage 3 state: thematic Stockfish sparring
    val sparringStart = remember(chapter.id) {
        Position.fromFen(chapter.sparringFen).getOrDefault(Position.INITIAL)
    }
    var sparringGame by remember(chapter.id) { mutableStateOf(ChessGame(sparringStart)) }
    var sparringUserMoves by remember(chapter.id) { mutableIntStateOf(0) }
    var botThinking by remember(chapter.id) { mutableStateOf(false) }
    var showCoachHintLevel by remember(chapter.id, stage, sparringGame) { mutableIntStateOf(0) } // 0=hidden, 1=plan, 2=move arrow
    var sparringHintArrow by remember(chapter.id, stage, sparringGame) { mutableStateOf<List<BoardArrow>>(emptyList()) }
    var chapterMarkedDone by remember(chapter.id) { mutableStateOf(false) }
    val botSelector = remember(engine) { HumanizedBotMoveSelector(engine) }
    val sparringUserSide = if (isBlack) ChessColor.BLACK else ChessColor.WHITE

    val learnerTurn = !botThinking && !sparringGame.status.isOver &&
        sparringGame.currentPosition.sideToMove == sparringUserSide
    var moveHint by remember(chapter.id, stage, sparringGame) { mutableStateOf<String?>(null) }
    if (showCoachHintLevel == 2 && learnerTurn) {
        LaunchedEffect(chapter.id, stage, sparringGame) {
            val snap = sparringGame.currentPosition
            val result = engine.analyzeOnce(snap.toFen(), EngineSearchConfig(multiPv = 1, depth = 10, moveTimeMs = 220L))
            val best = result.bestMoveUci?.let(snap::findLegalUciMove)
            if (best != null) {
                sparringHintArrow = listOf(BoardArrow(best.from.index, best.to.index, ArrowKind.BEST_MOVE))
                moveHint = "${SanCodec.toSan(snap, best)} · ${best.from} to ${best.to}"
            } else {
                moveHint = "Move suggestion unavailable. Follow the plan and check for threats."
            }
        }
    }

    LaunchedEffect(chapter.id, stage, sparringGame.moves.size) {
        if (stage == 3 && !sparringGame.status.isOver && sparringGame.currentPosition.sideToMove != sparringUserSide) {
            botThinking = true
            try {
                val hash = sparringGame.currentPosition.zobristHash
                delay(240)
                val bot = BotCatalog.bots.minBy { kotlin.math.abs(it.elo - 1100) }
                val reply = botSelector.chooseMove(sparringGame.currentPosition, bot, sparringGame.moves.size)
                if (reply != null && sparringGame.currentPosition.zobristHash == hash) {
                    sparringGame = sparringGame.playMove(reply)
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

    val activeFrame = chapter.frames.getOrNull(frameIdx)
    val boardPos: Position
    val boardLastMove: Pair<Square, Square>?
    val boardArrows: List<BoardArrow>
    val boardHighlights: List<SquareHighlight>

    when (stage) {
        1 -> {
            val wif = activeWhatIf
            if (wif != null && whatIfPositions.isNotEmpty()) {
                val p = whatIfPositions[whatIfPly.coerceIn(whatIfPositions.indices)]
                boardPos = p.first
                boardLastMove = p.second
                boardArrows = if (whatIfPly == whatIfPositions.lastIndex) wif.arrows.toOpeningArrows() else emptyList()
                boardHighlights = if (whatIfPly == whatIfPositions.lastIndex) wif.highlights.toOpeningHighlights() else emptyList()
            } else {
                val p = mainPositions.getOrNull(frameIdx)
                boardPos = p?.first ?: Position.INITIAL
                boardLastMove = p?.second
                boardArrows = activeFrame?.arrows.orEmpty().toOpeningArrows()
                boardHighlights = activeFrame?.highlights.orEmpty().toOpeningHighlights()
            }
        }
        2 -> {
            boardPos = drillPos
            boardLastMove = drillLastMove
            boardArrows = when {
                drillRefutationArrow.isNotEmpty() -> drillRefutationArrow
                drillShowHint && currentDrill != null && drillMoveStep < currentDrill.solutionUci.size -> {
                    val m = drillPos.findLegalUciMove(currentDrill.solutionUci[drillMoveStep])
                    if (m != null) listOf(BoardArrow(m.from.index, m.to.index, ArrowKind.CANDIDATE)) else emptyList()
                }
                drillSolved -> currentDrill?.arrows.orEmpty().toOpeningArrows()
                else -> emptyList()
            }
            boardHighlights = if (drillSolved) currentDrill?.highlights.orEmpty().toOpeningHighlights() else emptyList()
        }
        else -> {
            boardPos = sparringGame.currentPosition
            boardLastMove = sparringGame.moves.lastOrNull()?.let { it.move.from to it.move.to }
            boardArrows = sparringHintArrow
            boardHighlights = emptyList()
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
        // Header + 3-stage bar
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChessMeIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                onClick = { tts.stop(); onBack() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ch. ${chapter.chapterIndex} · ${chapter.title}",
                    style = ChessMeTypography.titleMedium,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("1. Walkthrough", "2. Branch drills", "3. Sparring").forEachIndexed { i, lbl ->
                        val st = i + 1
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (st <= stage) palette.accent else palette.raisedSurface)
                                .clickable { stage = st }
                        )
                    }
                }
            }
            ChessMeIconButton(
                icon = Icons.AutoMirrored.Outlined.VolumeUp,
                contentDescription = "Listen",
                onClick = {
                    if (!preferences.ttsEnabled) return@ChessMeIconButton
                    val spoken = when (stage) {
                        1 -> activeWhatIf?.commentary ?: "${activeFrame?.headline.orEmpty()}. ${activeFrame?.body.orEmpty()}"
                        2 -> drillFeedback
                        else -> "${chapter.sparringGoal}. ${chapter.sparringCoachHint}"
                    }
                    tts.speak(spoken)
                }
            )
        }

        // Interactive Board
        ChessBoard(
            position = boardPos,
            flipped = isBlack,
            interactive = (stage == 2 && !drillSolved && !waitingDrillReply) || (stage == 3 && learnerTurn),
            allowedSide = when (stage) {
                2 -> drillPos.sideToMove
                3 -> sparringUserSide
                else -> null
            },
            pieceSet = preferences.pieceSet,
            hatchedDarkSquares = preferences.hatchedDarkSquares,
            coordinatesMode = preferences.coordinatesMode,
            lastMove = boardLastMove,
            arrows = boardArrows,
            squareHighlights = boardHighlights,
            moveConfirmation = preferences.moveConfirmation,
            onMoveAttempt = { move ->
                if (stage == 2 && currentDrill != null && !drillSolved && !waitingDrillReply) {
                    val uci = move.toUci()
                    val san = SanCodec.toSan(drillPos, move)
                    val expected = currentDrill.solutionUci.getOrNull(drillMoveStep)
                    val afterMove = drillPos.makeMove(move)
                    val isImmediateMate = afterMove.isInCheck(afterMove.sideToMove) && afterMove.legalMoves().isEmpty()
                    val isAcceptedAlt = drillMoveStep == 0 && uci in currentDrill.acceptableUci
                    if (uci == expected || isImmediateMate || isAcceptedAlt) {
                        drillPos = afterMove
                        drillLastMove = move.from to move.to
                        drillMoveStep++
                        drillShowHint = false
                        hintUsed = false
                        drillRefutationArrow = emptyList()
                        feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                        if (isImmediateMate || isAcceptedAlt || drillMoveStep >= currentDrill.solutionUci.size) {
                            drillSolved = true
                            journalRepo.recordPractice("${chapter.id}/$drillIdx", chapter.id, !assisted)
                            drillsCompletedCount = maxOf(drillsCompletedCount, drillIdx + 1)
                            drillFeedback = currentDrill.successBody
                        } else {
                            drillFeedback = "After $san, watch the reply and finish the line."
                        }
                    } else {
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                        assisted = true
                        val scripted = if (drillMoveStep == 0) currentDrill.refutations[uci] else null
                        if (scripted != null) {
                            drillFeedback = scripted
                            drillRefutationArrow = emptyList()
                        } else {
                            drillFeedback = "$san follows a different line. ${currentDrill.prompt}"
                            drillRefutationArrow = emptyList()
                        }
                    }
                } else if (stage == 3 && learnerTurn) {
                    sparringGame = sparringGame.playMove(move)
                    sparringUserMoves++
                    sparringHintArrow = emptyList()
                    feedback.play(
                        if (move.isCapture) BoardSoundEvent.CAPTURE else BoardSoundEvent.MOVE,
                        preferences.soundEnabled,
                        preferences.hapticsEnabled
                    )
                }
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Stage content dock
        when (stage) {
            1 -> {
                val wif = activeWhatIf
                HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (wif != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(wif.label, style = ChessMeTypography.titleMedium, color = palette.negative)
                                Text(
                                    "Back to main line",
                                    style = ChessMeTypography.labelMedium,
                                    color = palette.accent,
                                    modifier = Modifier.clickable { activeWhatIf = null }
                                )
                            }
                            Text(wif.commentary, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChessMeSecondaryButton(
                                    text = "Prev",
                                    enabled = whatIfPly > 0,
                                    onClick = { whatIfPly = (whatIfPly - 1).coerceAtLeast(0) },
                                    modifier = Modifier.weight(1f)
                                )
                                ChessMeSecondaryButton(
                                    text = if (whatIfPly < whatIfPositions.lastIndex) "Next reply (${whatIfPly + 1}/${whatIfPositions.lastIndex})" else "Return to line",
                                    selected = true,
                                    onClick = {
                                        if (whatIfPly < whatIfPositions.lastIndex) whatIfPly++
                                        else activeWhatIf = null
                                    },
                                    modifier = Modifier.weight(1.6f)
                                )
                            }
                        } else if (activeFrame != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (activeFrame.moveSan.isNotBlank()) {
                                        AlgebraicMoveKeycap(notation = activeFrame.moveSan, highlighted = true)
                                    }
                                    Text(
                                        text = "Step ${frameIdx + 1} of ${chapter.frames.size}",
                                        style = ChessMeTypography.monoSmall,
                                        color = palette.mutedText
                                    )
                                }
                            }
                            Text(activeFrame.headline, style = ChessMeTypography.titleMedium, color = palette.primaryText)
                            Text(activeFrame.body, style = ChessMeTypography.bodyMedium, color = palette.primaryText)

                            if (activeFrame.whatIfs.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    activeFrame.whatIfs.forEach { branch ->
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minHeight = 34.dp)
                                                .clip(ChessMeRadii.control)
                                                .background(palette.accentSoft)
                                                .border(1.dp, palette.accent.copy(alpha = 0.5f), ChessMeRadii.control)
                                                .clickable(role = Role.Button) {
                                                    activeWhatIf = branch
                                                    whatIfPly = 1.coerceAtMost(branch.movesUci.size)
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(branch.label, style = ChessMeTypography.bodySmall, color = palette.accent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChessMeSecondaryButton(
                        text = "Prev",
                        leadingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        enabled = frameIdx > 0,
                        onClick = {
                            activeWhatIf = null
                            frameIdx = (frameIdx - 1).coerceAtLeast(0)
                        },
                        modifier = Modifier.weight(0.9f).height(46.dp)
                    )
                    ChessMePrimaryButton(
                        text = if (frameIdx < chapter.frames.lastIndex) "Next move →" else "Start branch drills →",
                        onClick = {
                            activeWhatIf = null
                            if (frameIdx < chapter.frames.lastIndex) {
                                frameIdx++
                                feedback.play(BoardSoundEvent.MOVE, preferences.soundEnabled, preferences.hapticsEnabled)
                            } else {
                                stage = if (chapter.drills.isNotEmpty()) 2 else 3
                            }
                        },
                        modifier = Modifier.weight(1.5f)
                    )
                }
            }

            2 -> {
                HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                currentDrill?.title ?: "Branch drill",
                                style = ChessMeTypography.titleMedium,
                                color = palette.primaryText,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Drill ${drillIdx + 1}/${chapter.drills.size}",
                                style = ChessMeTypography.monoSmall,
                                color = palette.accent
                            )
                        }
                        val shownMove = if (drillShowHint) currentDrill?.solutionUci?.getOrNull(drillMoveStep)
                            ?.let(drillPos::findLegalUciMove) else null
                        Text(shownMove?.let { "${SanCodec.toSan(drillPos, it)} · ${it.from} to ${it.to}" } ?: drillFeedback,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChessMeSecondaryButton(
                                text = if (hintUsed) "Show move" else "Hint",
                                leadingIcon = Icons.Outlined.Lightbulb,
                                onClick = {
                                    assisted = true
                                    if (hintUsed) drillShowHint = true else {
                                        hintUsed = true
                                        drillFeedback = if (drillMoveStep == 0) currentDrill?.explanation.orEmpty() else "Look for a forcing reply. ${currentDrill?.prompt.orEmpty()}"
                                    }
                                }, enabled = !drillSolved && !waitingDrillReply,
                                modifier = Modifier.weight(1f)
                            )
                            ChessMeSecondaryButton(
                                text = "Reset",
                                leadingIcon = Icons.Outlined.Refresh,
                                onClick = {
                                    currentDrill?.let { d ->
                                        drillPos = Position.fromFen(d.fen).getOrDefault(Position.INITIAL)
                                        waitingDrillReply = false
                                        hintUsed = false
                                        assisted = true
                                        drillMoveStep = 0
                                        drillSolved = false
                                        drillLastMove = null
                                        drillShowHint = false
                                        drillRefutationArrow = emptyList()
                                        drillFeedback = d.prompt
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                ChessMePrimaryButton(
                    text = when {
                        !drillSolved -> "Play your move on the board"
                        drillIdx + 1 < chapter.drills.size -> "Next branch drill →"
                        else -> "Play thematic sparring →"
                    },
                    enabled = drillSolved,
                    onClick = {
                        if (drillIdx + 1 < chapter.drills.size) {
                            drillIdx++
                        } else {
                            stage = 3
                        }
                    },
                    modifier = Modifier.padding(bottom = 18.dp)
                )
            }

            else -> {
                HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Thematic sparring", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                            Text("$sparringUserMoves / 4 moves", style = ChessMeTypography.monoSmall, color = palette.accent)
                        }
                        Text(chapter.sparringGoal, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                        if (showCoachHintLevel >= 1) {
                            Text(
                                "Plan · ${chapter.sparringCoachHint}",
                                style = ChessMeTypography.bodySmall,
                                color = palette.accent
                            )
                        }
                        if (showCoachHintLevel == 2 && learnerTurn) {
                            Text(moveHint ?: "Checking the position…",
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChessMeSecondaryButton(
                                text = if (showCoachHintLevel == 0) "Plan" else "Show move",
                                leadingIcon = Icons.Outlined.Lightbulb,
                                enabled = learnerTurn && showCoachHintLevel < 2,
                                onClick = { showCoachHintLevel++ },
                                modifier = Modifier.weight(1.2f)
                            )
                            ChessMeSecondaryButton(
                                text = "Reset",
                                onClick = {
                                    showCoachHintLevel = 0
                                    moveHint = null
                                    sparringGame = ChessGame(sparringStart)
                                    sparringUserMoves = 0
                                    sparringHintArrow = emptyList()
                                },
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                    }
                }

                // Key Ideas takeaway checklist
                HairlineCard(modifier = Modifier.padding(bottom = 12.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Chapter takeaways", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                        chapter.keyIdeas.forEach { idea ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Outlined.CheckCircle, null, tint = palette.accent, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                Text(idea, style = ChessMeTypography.bodySmall, color = palette.primaryText)
                            }
                        }
                    }
                }

                val won = sparringGame.status.resultString == if (sparringUserSide == ChessColor.WHITE) "1-0" else "0-1"
                val canFinish = if (sparringGame.status.isOver) won || sparringGame.status.resultString == "1/2-1/2"
                    else sparringUserMoves >= 4 && sparringGame.currentPosition.sideToMove == sparringUserSide && !botThinking
                ChessMePrimaryButton(
                    text = when {
                        !canFinish && sparringGame.status.isOver -> "Reset to try again"
                        !canFinish && sparringGame.currentPosition.sideToMove != sparringUserSide -> "Opponent’s turn"
                        !canFinish -> "Play ${(4 - sparringUserMoves).coerceAtLeast(1)} more moves"
                        chapterMarkedDone && nextChapter != null -> "Next: Ch. ${nextChapter.chapterIndex} →"
                        chapterMarkedDone -> "Back to opening course"
                        else -> "Complete chapter"
                    },
                    enabled = canFinish,
                    onClick = {
                        if (!chapterMarkedDone) {
                            chapterMarkedDone = true
                            journalRepo.saveOpeningChapterProgress(chapter.id, courseId, completed = true, drillsPassed = drillsCompletedCount)
                            feedback.play(BoardSoundEvent.GAME_OVER, preferences.soundEnabled, preferences.hapticsEnabled)
                        } else if (nextChapter != null) {
                            onOpenChapter(courseId, nextChapter.chapterIndex)
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier.padding(bottom = 20.dp)
                )
            }
        }
    }
}

private fun List<LessonArrowSpec>.toOpeningArrows(): List<BoardArrow> = mapNotNull { spec ->
    val f = Square.fromAlgebraic(spec.from) ?: return@mapNotNull null
    val t = Square.fromAlgebraic(spec.to) ?: return@mapNotNull null
    val kind = runCatching { ArrowKind.valueOf(spec.kind) }.getOrDefault(ArrowKind.BEST_MOVE)
    BoardArrow(f.index, t.index, kind)
}

private fun List<SquareHighlightSpec>.toOpeningHighlights(): List<SquareHighlight> = mapNotNull { spec ->
    val sq = Square.fromAlgebraic(spec.square) ?: return@mapNotNull null
    val kind = runCatching { SquareHighlightKind.valueOf(spec.kind) }.getOrDefault(SquareHighlightKind.KEY_SQUARE)
    SquareHighlight(sq, kind)
}
