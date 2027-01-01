package com.chessme.feature.learn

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import com.chessme.core.database.sparringMet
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.chessme.core.chess.ChessGame
import com.chessme.core.chess.Color as ChessColor
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec
import com.chessme.core.chess.Square
import com.chessme.core.coach.ArrowKind
import com.chessme.core.coach.BoardArrow
import com.chessme.core.coach.CoachExplanationGenerator
import com.chessme.core.coach.WinProbabilityModel
import com.chessme.core.database.AppPreferences
import com.chessme.core.database.LessonArrowSpec
import com.chessme.core.database.LessonContent
import com.chessme.core.database.MasterclassPayload
import com.chessme.core.database.SquareHighlightSpec
import com.chessme.core.database.UserJournalRepository
import com.chessme.core.database.WhatIfBranch
import com.chessme.core.designsystem.board.ChessBoard
import com.chessme.core.designsystem.board.SquareHighlight
import com.chessme.core.designsystem.board.SquareHighlightKind
import com.chessme.core.designsystem.components.AlgebraicMoveKeycap
import com.chessme.core.designsystem.components.ChessMeBoardActions
import com.chessme.core.designsystem.components.ChessMeIconButton
import com.chessme.core.designsystem.components.chessSessionWidth
import com.chessme.core.designsystem.components.ChessMePrimaryButton
import com.chessme.core.designsystem.components.ChessMeSecondaryButton
import com.chessme.core.designsystem.components.ChessMeSegmentedControl
import com.chessme.core.designsystem.components.ChessMeTextButton
import com.chessme.core.designsystem.components.HairlineCard
import com.chessme.core.designsystem.media.BoardFeedbackController
import com.chessme.core.designsystem.media.BoardSoundEvent
import com.chessme.core.designsystem.media.OfflineCoachTts
import com.chessme.core.designsystem.theme.ChessMeRadii
import com.chessme.core.designsystem.theme.ChessMeTypography
import com.chessme.core.designsystem.theme.ChessMeSpacing
import com.chessme.core.designsystem.theme.LocalChessMePalette
import com.chessme.core.engine.BotCatalog
import com.chessme.core.engine.EngineSearchConfig
import com.chessme.core.engine.HumanizedBotMoveSelector
import com.chessme.core.engine.UciEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val lessonStages = listOf("Understand", "Predict and explain", "Practice", "Apply", "Retain")

/**
 * Full 5-Stage Interactive Grandmaster Masterclass Player:
 *   Stage 1: Move-by-Move Model Game + clickable "What if?" refutations + colored strategic square highlights
 *   Stage 2: Common Mistake Contrast (Bad vs GM) + Socratic "Why?" concept check
 *   Stage 3: 3+ Escalating Multi-Move Drills + Live Stockfish "Show Refutation" on any unscripted wrong move
 *   Stage 4: Objective-Verified Thematic Coach Sparring + progressive "Ask GM Coach" (Plan first -> Move arrow)
 *   Stage 5: What to remember + SM-2 Mastery Ladder scheduling
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MasterclassPlayerScreen(
    lesson: LessonContent,
    mc: MasterclassPayload,
    nextLessonId: String?,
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

    val savedStep = remember(lesson.id) {
        val rec = journalRepo.getLessonProgressMap()[lesson.id]
        if (rec == null || rec.mastered) 1 else rec.currentStep.coerceIn(1, 4)
    }
    var stage by rememberSaveable(lesson.id) { mutableIntStateOf(savedStep) } // 1..5
    var maxReachedStage by rememberSaveable(lesson.id) { mutableIntStateOf(savedStep) }

    DisposableEffect(Unit) { onDispose { tts.stop() } }

    // --- STAGE 1: Model Game + What-If Branches ---
    val modelPositions = remember(lesson.id) {
        val list = ArrayList<Pair<Position, Pair<Square, Square>?>>()
        var cur = Position.fromFen(mc.startFen).getOrDefault(Position.INITIAL)
        mc.frames.forEach { fr ->
            val uci = fr.moveUci
            if (uci != null) {
                val mv = cur.findLegalUciMove(uci)
                if (mv != null) {
                    cur = cur.makeMove(mv)
                    list.add(cur to (mv.from to mv.to))
                } else list.add(cur to null)
            } else list.add(cur to null)
        }
        list
    }
    val modelSideIsBlack = remember(lesson.id) {
        val studentFen = mc.drills.firstOrNull()?.fen ?: mc.startFen
        Position.fromFen(studentFen).getOrDefault(Position.INITIAL).sideToMove == ChessColor.BLACK
    }
    var frameIdx by rememberSaveable(lesson.id) { mutableIntStateOf(0) }
    var activeWhatIf by remember(lesson.id, frameIdx) { mutableStateOf<WhatIfBranch?>(null) }
    var whatIfPly by remember(activeWhatIf) { mutableIntStateOf(0) }

    val whatIfPositions = remember(activeWhatIf, frameIdx, modelPositions) {
        val wif = activeWhatIf ?: return@remember emptyList<Pair<Position, Pair<Square, Square>?>>()
        val baseIdx = if (wif.fromPrev && frameIdx > 0) frameIdx - 1 else frameIdx
        var cur = modelPositions.getOrNull(baseIdx)?.first ?: Position.INITIAL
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

    // --- STAGE 2: Mistake Contrast + Socratic "Why?" Check ---
    val contrastStart = remember(lesson.id) { Position.fromFen(mc.contrast.fen).getOrDefault(Position.INITIAL) }
    val badLinePositions = remember(lesson.id) {
        val list = mutableListOf<Pair<Position, Pair<Square, Square>?>>(contrastStart to null)
        var cur = contrastStart
        (listOf(mc.contrast.badMoveUci) + mc.contrast.badRefutationUci).forEach { uci ->
            val mv = cur.findLegalUciMove(uci)
            if (mv != null) {
                cur = cur.makeMove(mv)
                list.add(cur to (mv.from to mv.to))
            }
        }
        list
    }
    val goodPosPair = remember(lesson.id) {
        val mv = contrastStart.findLegalUciMove(mc.contrast.goodMoveUci)
        if (mv != null) contrastStart.makeMove(mv) to (mv.from to mv.to) else contrastStart to null
    }
    var prediction by rememberSaveable(lesson.id) { mutableStateOf<String?>(null) }
    var contrastTab by rememberSaveable(lesson.id) { mutableIntStateOf(0) } // 0=Common Mistake, 1=GM Principle
    var badLinePly by rememberSaveable(lesson.id) { mutableIntStateOf(1.coerceAtMost(badLinePositions.lastIndex)) }
    var selectedWhyOption by rememberSaveable(lesson.id) { mutableIntStateOf(-1) }
    val whyAnsweredCorrectly = selectedWhyOption == mc.contrast.correctOptionIndex

    // --- STAGE 3: Multi-Move Drills + Live Stockfish Refutation ---
    var drillIdx by rememberSaveable(lesson.id) { mutableIntStateOf(0) }
    val curDrill = mc.drills.getOrNull(drillIdx)
    var drillPos by remember(lesson.id, drillIdx) {
        mutableStateOf(curDrill?.let { Position.fromFen(it.fen).getOrDefault(Position.INITIAL) } ?: Position.INITIAL)
    }
    var drillMoveStep by remember(lesson.id, drillIdx) { mutableIntStateOf(0) }
    var drillSolved by remember(lesson.id, drillIdx) { mutableStateOf(false) }
    var drillLastMove by remember(lesson.id, drillIdx) { mutableStateOf<Pair<Square, Square>?>(null) }
    var drillFeedback by remember(lesson.id, drillIdx) { mutableStateOf(curDrill?.prompt ?: "") }
    var drillShowHint by remember(lesson.id, drillIdx) { mutableStateOf(false) }
    var drillRefutationArrow by remember(lesson.id, drillIdx) { mutableStateOf<List<BoardArrow>>(emptyList()) }
    var waitingDrillReply by remember(lesson.id, drillIdx) { mutableStateOf(false) }
    var assisted by rememberSaveable(lesson.id, drillIdx) { mutableStateOf(false) }
    var firstHint by remember(lesson.id, drillIdx) { mutableStateOf(false) }
    var attempt by remember(lesson.id, drillIdx) { mutableIntStateOf(0) }

    LaunchedEffect(lesson.id, stage, drillIdx, drillMoveStep) {
        val d = curDrill ?: return@LaunchedEffect
        if (stage == 3 && !drillSolved && drillMoveStep % 2 == 1 && drillMoveStep < d.solutionUci.size) {
            waitingDrillReply = true
            delay(360)
            val rep = drillPos.findLegalUciMove(d.solutionUci[drillMoveStep])
            if (rep != null) {
                drillPos = drillPos.makeMove(rep)
                drillLastMove = rep.from to rep.to
                drillMoveStep++
                feedback.play(
                    if (rep.isCapture) BoardSoundEvent.CAPTURE else BoardSoundEvent.MOVE,
                    preferences.soundEnabled,
                    preferences.hapticsEnabled
                )
            }
            waitingDrillReply = false
        }
    }

    // --- STAGE 4: Objective-Verified Thematic Sparring ---
    val sparringStart = remember(lesson.id) { Position.fromFen(mc.sparring.fen).getOrDefault(Position.INITIAL) }
    val sparringUserSide = remember(lesson.id) {
        when (mc.sparring.userSide?.lowercase()) {
            "white" -> ChessColor.WHITE
            "black" -> ChessColor.BLACK
            else -> sparringStart.sideToMove
        }
    }
    var sparringGame by remember(lesson.id) { mutableStateOf(ChessGame(sparringStart)) }
    var sparringUserMoves by remember(lesson.id) { mutableIntStateOf(0) }
    var botThinking by remember(lesson.id) { mutableStateOf(false) }
    var evaluatedHash by remember(lesson.id) { mutableStateOf<Long?>(null) }
    var sparringEvalWhiteCp by remember(lesson.id) { mutableIntStateOf(0) }
    var coachHintStage by remember(lesson.id, stage, sparringGame) { mutableIntStateOf(0) } // 0=off, 1=plan, 2=arrow
    var sparringArrow by remember(lesson.id, stage, sparringGame) { mutableStateOf<List<BoardArrow>>(emptyList()) }
    val botSelector = remember(engine) { HumanizedBotMoveSelector(engine) }

    val learnerTurn = !botThinking && !sparringGame.status.isOver &&
        sparringGame.currentPosition.sideToMove == sparringUserSide
    var moveHint by remember(lesson.id, stage, sparringGame) { mutableStateOf<String?>(null) }
    if (coachHintStage == 2 && learnerTurn) {
        LaunchedEffect(lesson.id, stage, sparringGame) {
            val snap = sparringGame.currentPosition
            val result = engine.analyzeOnce(snap.toFen(), EngineSearchConfig(multiPv = 1, depth = 10, moveTimeMs = 220L))
            val best = result.bestMoveUci?.let(snap::findLegalUciMove)
            if (best != null) {
                sparringArrow = listOf(BoardArrow(best.from.index, best.to.index, ArrowKind.BEST_MOVE))
                moveHint = "${SanCodec.toSan(snap, best)} · ${best.from} to ${best.to}"
            } else {
                moveHint = "Move suggestion unavailable. Follow the plan and check for threats."
            }
        }
    }

    LaunchedEffect(lesson.id, stage, sparringGame.moves.size) {
        if (stage != 4) return@LaunchedEffect
        val snap = sparringGame.currentPosition
        if (!sparringGame.status.isOver && snap.sideToMove != sparringUserSide) {
            botThinking = true
            try {
                val hash = snap.zobristHash
                delay(240)
                val bot = BotCatalog.bots.minBy { kotlin.math.abs(it.elo - mc.sparring.botElo) }
                val reply = botSelector.chooseMove(snap, bot, sparringGame.moves.size)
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
        } else if (!sparringGame.status.isOver) {
            val res = engine.analyzeOnce(snap.toFen(), EngineSearchConfig(multiPv = 1, depth = 8, moveTimeMs = 150L))
            if (sparringGame.currentPosition.zobristHash == snap.zobristHash) {
                res.primaryLine?.score?.toWhiteCp(snap.sideToMove)?.let { sparringEvalWhiteCp = it; evaluatedHash = snap.zobristHash }
            }
        }
    }

    val userPovCp = if (sparringUserSide == ChessColor.WHITE) sparringEvalWhiteCp else -sparringEvalWhiteCp
    val evaluated = !botThinking && evaluatedHash == sparringGame.currentPosition.zobristHash
    val sparringObjectiveMet = sparringMet(mc.sparring, sparringGame, sparringUserSide, sparringUserMoves, userPovCp.takeIf { evaluated })

    val stageLabel = "$stage · ${lessonStages[stage - 1]}"
    var stageMenu by remember { mutableStateOf(false) }

    // Compute board props for active stage
    val activeFrame = mc.frames.getOrNull(frameIdx)
    val boardPos: Position
    val boardFlipped: Boolean
    val boardLastMove: Pair<Square, Square>?
    val boardArrows: List<BoardArrow>
    val boardHighlights: List<SquareHighlight>

    when (stage) {
        1 -> {
            boardFlipped = modelSideIsBlack
            val wif = activeWhatIf
            if (wif != null && whatIfPositions.isNotEmpty()) {
                val p = whatIfPositions[whatIfPly.coerceIn(whatIfPositions.indices)]
                boardPos = p.first
                boardLastMove = p.second
                boardArrows = if (whatIfPly == whatIfPositions.lastIndex) wif.arrows.toMcArrows() else emptyList()
                boardHighlights = if (whatIfPly == whatIfPositions.lastIndex) wif.highlights.toMcHighlights() else emptyList()
            } else {
                val p = modelPositions.getOrNull(frameIdx)
                boardPos = p?.first ?: Position.INITIAL
                boardLastMove = p?.second
                boardArrows = activeFrame?.arrows.orEmpty().toMcArrows()
                boardHighlights = activeFrame?.highlights.orEmpty().toMcHighlights()
            }
        }
        2 -> {
            boardFlipped = contrastStart.sideToMove == ChessColor.BLACK
            if (prediction == null) {
                boardPos = contrastStart
                boardLastMove = null
                boardArrows = emptyList()
                boardHighlights = emptyList()
            } else if (contrastTab == 0) {
                val p = badLinePositions[badLinePly.coerceIn(badLinePositions.indices)]
                boardPos = p.first
                boardLastMove = p.second
                boardArrows = emptyList()
                boardHighlights = p.second?.let { listOf(SquareHighlight(it.second, SquareHighlightKind.WEAK_TARGET)) }.orEmpty()
            } else {
                boardPos = goodPosPair.first
                boardLastMove = goodPosPair.second
                boardArrows = emptyList()
                boardHighlights = goodPosPair.second?.let { listOf(SquareHighlight(it.second, SquareHighlightKind.KEY_SQUARE)) }.orEmpty()
            }
        }
        3 -> {
            val dStartSide = curDrill?.let { Position.fromFen(it.fen).getOrDefault(Position.INITIAL).sideToMove } ?: ChessColor.WHITE
            boardFlipped = dStartSide == ChessColor.BLACK
            boardPos = drillPos
            boardLastMove = drillLastMove
            boardArrows = when {
                drillRefutationArrow.isNotEmpty() -> drillRefutationArrow
                drillShowHint && curDrill != null && drillMoveStep < curDrill.solutionUci.size -> {
                    val hm = drillPos.findLegalUciMove(curDrill.solutionUci[drillMoveStep])
                    if (hm != null) listOf(BoardArrow(hm.from.index, hm.to.index, ArrowKind.CANDIDATE)) else emptyList()
                }
                drillSolved -> curDrill?.arrows.orEmpty().toMcArrows()
                else -> emptyList()
            }
            boardHighlights = if (drillSolved) curDrill?.highlights.orEmpty().toMcHighlights() else emptyList()
        }
        4 -> {
            boardFlipped = sparringUserSide == ChessColor.BLACK
            boardPos = sparringGame.currentPosition
            boardLastMove = sparringGame.moves.lastOrNull()?.let { it.move.from to it.move.to }
            boardArrows = sparringArrow
            boardHighlights = emptyList()
        }
        else -> {
            boardFlipped = modelSideIsBlack
            boardPos = modelPositions.lastOrNull()?.first ?: Position.INITIAL
            boardLastMove = modelPositions.lastOrNull()?.second
            boardArrows = mc.frames.lastOrNull()?.arrows.orEmpty().toMcArrows()
            boardHighlights = mc.frames.lastOrNull()?.highlights.orEmpty().toMcHighlights()
        }
    }

    Column(
        modifier = Modifier
            .chessSessionWidth()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ChessMeSpacing.page)
    ) {
        // 5-Stage Progress Header
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChessMeIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = "Close lesson",
                onClick = { tts.stop(); onClose() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (seg in 1..lessonStages.size) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (seg <= stage) palette.accent else palette.raisedSurface)
                        )
                    }
                }
                if (maxReachedStage == 1) {
                    Text(stageLabel, style = ChessMeTypography.bodySmall, color = palette.accent, modifier = Modifier.padding(top = 4.dp))
                } else {
                    Box {
                        ChessMeTextButton("$stageLabel ▾", { stageMenu = true })
                        DropdownMenu(expanded = stageMenu, onDismissRequest = { stageMenu = false }) {
                            lessonStages.take(maxReachedStage).forEachIndexed { index, label ->
                                DropdownMenuItem(
                                    text = { Text("${index + 1} · $label") },
                                    onClick = {
                                        stage = index + 1
                                        stageMenu = false
                                    }
                                )
                            }
                        }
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
                        2 -> if (prediction == null) "Which move applies the lesson?" else if (contrastTab == 0) mc.contrast.badExplanation else mc.contrast.goodExplanation
                        3 -> CoachExplanationGenerator.toSpokenTts("", drillFeedback)
                        4 -> "${mc.sparring.goal}. ${mc.sparring.coachPlanHint}"
                        else -> "Masterclass completed. ${mc.triggers.joinToString(". ")}"
                    }
                    tts.speak(spoken)
                }
            )
        }

        Text(
            text = lesson.title,
            style = ChessMeTypography.headlineMedium,
            color = palette.primaryText,
            modifier = Modifier.padding(bottom = 8.dp).semantics { heading() }
        )

        if ((stage == 2 && prediction == null) || (stage == 3 && !drillSolved)) {
            val side = if (boardPos.sideToMove == ChessColor.BLACK) "Black to move" else "White to move"
            Text(if (waitingDrillReply && stage == 3) "Opponent’s reply" else side,
                style = ChessMeTypography.bodySmall, color = palette.accent)
            Text(
                if (stage == 2) "Which move applies the lesson?" else curDrill?.prompt.orEmpty(),
                style = ChessMeTypography.bodyMedium, color = palette.primaryText,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        // Stage 4 live eval strip
        if (stage == 4 && evaluated) {
            val learnerPct = (WinProbabilityModel.winPercentFromWhiteCp(userPovCp) / 100.0).toFloat().coerceIn(0.05f, 0.95f)
            val evalStr = run {
                val p = userPovCp / 100.0
                if (userPovCp >= 0) "+%.1f".format(p) else "%.1f".format(p)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.evalBarDark)
                        .border(0.5.dp, palette.hairline, RoundedCornerShape(4.dp))
                ) {
                    Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(learnerPct).background(palette.accent))
                }
                Text("You · $evalStr", style = ChessMeTypography.monoSmall, color = palette.secondaryText)
            }
        }

        // Main Interactive ChessBoard with colored strategic highlights + arrows
        ChessBoard(
            position = boardPos,
            flipped = boardFlipped,
            interactive = (stage == 3 && !drillSolved && !waitingDrillReply) || (stage == 4 && learnerTurn),
            allowedSide = when (stage) {
                3 -> drillPos.sideToMove
                4 -> sparringUserSide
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
                if (stage == 3 && curDrill != null && !drillSolved && !waitingDrillReply) {
                    val uci = move.toUci()
                    val token = ++attempt
                    val san = SanCodec.toSan(drillPos, move)
                    val expected = curDrill.solutionUci.getOrNull(drillMoveStep)
                    val afterMove = drillPos.makeMove(move)
                    val isImmediateMate = afterMove.isInCheck(afterMove.sideToMove) && afterMove.legalMoves().isEmpty()
                    val isAcceptedAlt = curDrill.solutionUci.size == 1 && drillMoveStep == 0 && uci in curDrill.acceptableUci
                    if (uci == expected || isImmediateMate || isAcceptedAlt) {
                        drillPos = afterMove
                        drillLastMove = move.from to move.to
                        drillMoveStep++
                        drillShowHint = false
                        firstHint = false
                        drillRefutationArrow = emptyList()
                        feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                        if (isImmediateMate || isAcceptedAlt || drillMoveStep >= curDrill.solutionUci.size) {
                            drillSolved = true
                            drillFeedback = curDrill.successBody
                            journalRepo.recordPractice("${lesson.id}/$drillIdx", lesson.id, !assisted)
                        } else {
                            drillFeedback = "$san. Keep calculating after the opponent’s reply."
                        }
                    } else {
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                        assisted = true
                        val scripted = if (drillMoveStep == 0) curDrill.refutations[uci] else null
                        if (scripted != null) {
                            drillFeedback = scripted
                            drillRefutationArrow = emptyList()
                        } else {
                            val posAfterWrong = drillPos.makeMove(move)
                            drillFeedback = "Checking $san…"
                            scope.launch {
                                val res = engine.analyzeOnce(posAfterWrong.toFen(), EngineSearchConfig(multiPv = 1, depth = 8, moveTimeMs = 180L))
                                if (token != attempt || drillSolved || curDrill != mc.drills.getOrNull(drillIdx)) return@launch
                                val repMove = res.bestMoveUci?.let { posAfterWrong.findLegalUciMove(it) }
                                val repSan = repMove?.let { SanCodec.toSan(posAfterWrong, it) }
                                drillRefutationArrow = emptyList()
                                drillFeedback = when {
                                    repSan != null -> "After $san, consider $repSan. Try the lesson line. ${curDrill.explanation}"
                                    else -> "$san differs from the example. ${curDrill.explanation}"
                                }
                            }
                        }
                    }
                } else if (stage == 4 && learnerTurn) {
                    sparringGame = sparringGame.playMove(move)
                    sparringUserMoves++
                    sparringArrow = emptyList()
                    feedback.play(
                        if (move.isCapture) BoardSoundEvent.CAPTURE else BoardSoundEvent.MOVE,
                        preferences.soundEnabled,
                        preferences.hapticsEnabled
                    )
                    if (sparringGame.status.isOver) {
                        feedback.play(BoardSoundEvent.GAME_OVER, preferences.soundEnabled, preferences.hapticsEnabled)
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(ChessMeSpacing.gap))

        // Stage-Specific Teaching Dock
        when (stage) {
            1 -> {
                val branch = activeWhatIf
                Column(verticalArrangement = Arrangement.spacedBy(ChessMeSpacing.gap)) {
                    if (branch != null) {
                        Text(branch.label, style = ChessMeTypography.titleMedium, color = palette.primaryText)
                        Text(branch.commentary, style = ChessMeTypography.bodyMedium, color = palette.secondaryText)
                        ChessMeBoardActions(
                            primary = { action ->
                                ChessMePrimaryButton(
                                    if (whatIfPly < whatIfPositions.lastIndex) "Next move" else "Back to main",
                                    {
                                        if (whatIfPly < whatIfPositions.lastIndex) whatIfPly++
                                        else activeWhatIf = null
                                    },
                                    action
                                )
                            },
                            secondary = { action ->
                                ChessMeTextButton("Previous move", {
                                    whatIfPly = (whatIfPly - 1).coerceAtLeast(0)
                                }, action, enabled = whatIfPly > 0)
                            }
                        )
                        if (whatIfPly < whatIfPositions.lastIndex) {
                            ChessMeTextButton("Back to main", { activeWhatIf = null })
                        }
                    } else {
                        if (activeFrame != null) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(ChessMeSpacing.gap),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (activeFrame.moveSan.isNotBlank()) AlgebraicMoveKeycap(activeFrame.moveSan, highlighted = true)
                                Text("${frameIdx + 1} of ${mc.frames.size}", style = ChessMeTypography.monoSmall,
                                    color = palette.secondaryText, modifier = Modifier.padding(vertical = 4.dp))
                            }
                            if (activeFrame.headline.substringAfterLast(". ") != activeFrame.moveSan) {
                                Text(activeFrame.headline, style = ChessMeTypography.titleMedium, color = palette.primaryText)
                            }
                            Text(activeFrame.body, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                        }
                        ChessMeBoardActions(
                            primary = { action ->
                                ChessMePrimaryButton(
                                    text = if (frameIdx < mc.frames.lastIndex) "Next move" else "Compare the moves",
                                    onClick = {
                                        if (frameIdx < mc.frames.lastIndex) {
                                            frameIdx++
                                            feedback.play(BoardSoundEvent.MOVE, preferences.soundEnabled, preferences.hapticsEnabled)
                                        } else {
                                            stage = 2
                                            maxReachedStage = maxOf(maxReachedStage, 2)
                                            journalRepo.saveLessonProgress(lesson.id, step = 2, mastered = false)
                                        }
                                    },
                                    modifier = action
                                )
                            },
                            secondary = { action ->
                                ChessMeTextButton("Previous move", { frameIdx-- }, action, enabled = frameIdx > 0)
                            }
                        )
                        activeFrame?.whatIfs?.forEach { alternative ->
                            ChessMeTextButton(alternative.label, {
                                activeWhatIf = alternative
                                whatIfPly = 1.coerceAtMost(alternative.movesUci.size)
                            })
                        }
                    }
                }
                Spacer(Modifier.height(ChessMeSpacing.page))
            }

            2 -> if (prediction == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(mc.contrast.goodMoveSan, mc.contrast.badMoveSan).sorted().forEach { candidate ->
                        ChessMeSecondaryButton(candidate, {
                            prediction = candidate
                            contrastTab = if (candidate == mc.contrast.goodMoveSan) 1 else 0
                        }, Modifier.weight(1f))
                    }
                }
            } else {
                Text("Your prediction · $prediction", style = ChessMeTypography.bodyMedium, color = palette.primaryText,
                    modifier = Modifier.padding(bottom = 8.dp))
                ChessMeSegmentedControl(
                    options = listOf("Compare ${mc.contrast.badMoveSan}", "Lesson · ${mc.contrast.goodMoveSan}"),
                    selectedIndex = contrastTab,
                    onSelected = { contrastTab = it },
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (contrastTab == 0) {
                            Text("After ${mc.contrast.badMoveSan}", style = ChessMeTypography.titleMedium, color = palette.negative)
                            Text(mc.contrast.badExplanation, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                            if (badLinePositions.size > 2) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ChessMeSecondaryButton("Start", onClick = { badLinePly = 1 }, modifier = Modifier.weight(1f))
                                    ChessMeSecondaryButton(
                                        text = if (badLinePly < badLinePositions.lastIndex) "Play reply" else "Replay",
                                        selected = true,
                                        onClick = { if (badLinePly < badLinePositions.lastIndex) badLinePly++ else badLinePly = 1 },
                                        modifier = Modifier.weight(1.5f)
                                    )
                                }
                            }
                        } else {
                            Text("Why ${mc.contrast.goodMoveSan} works", style = ChessMeTypography.titleMedium, color = palette.positive)
                            Text(mc.contrast.goodExplanation, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                        }
                    }
                }

                // Socratic "Why?" concept check
                HairlineCard(modifier = Modifier.padding(bottom = 12.dp), accentBorder = palette.accent.copy(alpha = 0.4f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Check your understanding", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                        Text(mc.contrast.whyQuestion, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                        mc.contrast.whyOptions.forEachIndexed { idx, opt ->
                            val isSelected = selectedWhyOption == idx
                            val isRight = idx == mc.contrast.correctOptionIndex
                            val bg = when {
                                isSelected && isRight -> palette.accentSoft
                                isSelected && !isRight -> palette.negative.copy(alpha = 0.14f)
                                else -> palette.raisedSurface
                            }
                            val border = when {
                                isSelected && isRight -> palette.accent
                                isSelected && !isRight -> palette.negative
                                else -> palette.hairline
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ChessMeRadii.control)
                                    .background(bg)
                                    .border(1.dp, border, ChessMeRadii.control)
                                    .clickable(role = Role.Button) {
                                        selectedWhyOption = idx
                                        feedback.play(
                                            if (isRight) BoardSoundEvent.CHECK else BoardSoundEvent.ERROR,
                                            preferences.soundEnabled,
                                            preferences.hapticsEnabled
                                        )
                                    }
                                    .heightIn(min = 48.dp).padding(12.dp)
                            ) {
                                Text(opt, style = ChessMeTypography.bodySmall, color = palette.primaryText)
                            }
                        }
                        if (selectedWhyOption >= 0 && !whyAnsweredCorrectly) {
                            Text("Try again. ${mc.triggers.first()}", style = ChessMeTypography.bodyMedium, color = palette.negative)
                        }
                        if (whyAnsweredCorrectly) {
                            Text(mc.contrast.whyCorrectFeedback, style = ChessMeTypography.bodySmall, color = palette.positive)
                        }
                    }
                }

                ChessMePrimaryButton(
                    text = if (whyAnsweredCorrectly) "Start practice" else "Choose an answer above",
                    enabled = whyAnsweredCorrectly,
                    onClick = {
                        stage = 3
                        maxReachedStage = maxOf(maxReachedStage, 3)
                        journalRepo.saveLessonProgress(lesson.id, step = 3, mastered = false, masteryLevelOverride = 1)
                    },
                    modifier = Modifier.padding(bottom = 18.dp)
                )
            }

            3 -> {
                HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(curDrill?.title ?: "Drill", style = ChessMeTypography.titleMedium, color = palette.primaryText, modifier = Modifier.weight(1f))
                            Text("${drillIdx + 1} / ${mc.drills.size}", style = ChessMeTypography.monoSmall, color = palette.accent)
                        }
                        val shownMove = if (drillShowHint) curDrill?.solutionUci?.getOrNull(drillMoveStep)
                            ?.let(drillPos::findLegalUciMove) else null
                        if (shownMove != null || drillFeedback != curDrill?.prompt || drillSolved) {
                            Text(shownMove?.let { "${SanCodec.toSan(drillPos, it)} · ${it.from} to ${it.to}" } ?: drillFeedback,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!drillSolved) ChessMeTextButton(if (firstHint) "Show move" else "Hint", enabled = !waitingDrillReply, onClick = {
                                assisted = true
                                attempt++
                                if (firstHint) drillShowHint = true else {
                                    firstHint = true
                                    drillFeedback = curDrill?.explanation.orEmpty().ifBlank { mc.triggers.first() }
                                }
                            }, modifier = Modifier.weight(1f))
                            ChessMeTextButton(
                                text = "Retry",
                                onClick = {
                                    curDrill?.let { d ->
                                        drillPos = Position.fromFen(d.fen).getOrDefault(Position.INITIAL)
                                        attempt++
                                        assisted = true
                                        firstHint = false
                                        waitingDrillReply = false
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

                if (drillSolved) ChessMePrimaryButton(
                    text = if (drillIdx + 1 < mc.drills.size) "Next drill" else "Play the position",
                    onClick = {
                        if (drillIdx + 1 < mc.drills.size) {
                            drillIdx++
                        } else {
                            stage = 4
                            maxReachedStage = maxOf(maxReachedStage, 4)
                            journalRepo.saveLessonProgress(lesson.id, step = 4, mastered = false, masteryLevelOverride = 1)
                        }
                    },
                    modifier = Modifier.padding(bottom = 18.dp)
                )
            }

            4 -> {
                HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Play the position", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                            Text(if (mc.sparring.objectiveType == "CHECKMATE") "$sparringUserMoves moves" else "$sparringUserMoves / ${mc.sparring.minUserMoves} moves", style = ChessMeTypography.monoSmall, color = if (sparringObjectiveMet) palette.positive else palette.accent)
                        }
                        Text(mc.sparring.goal, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                        if (coachHintStage >= 1) {
                            Text("Plan · ${mc.sparring.coachPlanHint}", style = ChessMeTypography.bodySmall, color = palette.accent)
                        }
                        if (coachHintStage == 2 && learnerTurn) {
                            Text(moveHint ?: "Checking the position…",
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChessMeSecondaryButton(
                                text = if (coachHintStage == 0) "Plan" else "Show move",
                                leadingIcon = Icons.Outlined.Lightbulb,
                                enabled = learnerTurn && coachHintStage < 2,
                                onClick = { coachHintStage++ },
                                modifier = Modifier.weight(1.2f)
                            )
                            ChessMeSecondaryButton(
                                text = "Undo",
                                enabled = !botThinking && sparringGame.moves.size >= 2,
                                onClick = {
                                    evaluatedHash = null
                                    sparringArrow = emptyList()
                                    sparringGame = sparringGame.undo(2)
                                    sparringUserMoves = (sparringUserMoves - 1).coerceAtLeast(0)
                                },
                                modifier = Modifier.weight(0.7f)
                            )
                            ChessMeSecondaryButton(
                                text = "Reset",
                                onClick = {
                                    evaluatedHash = null
                                    coachHintStage = 0
                                    moveHint = null
                                    sparringGame = ChessGame(sparringStart)
                                    sparringUserMoves = 0
                                    sparringArrow = emptyList()
                                },
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                    }
                }

                ChessMePrimaryButton(
                    text = when {
                        sparringObjectiveMet -> "Goal reached · Review lesson"
                        sparringGame.status.isOver -> "Goal missed · Reset to try again"
                        botThinking || sparringGame.currentPosition.sideToMove != sparringUserSide -> "Opponent’s turn"
                        mc.sparring.objectiveType == "CHECKMATE" -> "Play to checkmate"
                        else -> if (sparringUserSide == ChessColor.WHITE) "White to move" else "Black to move"
                    },
                    enabled = sparringObjectiveMet,
                    onClick = {
                        stage = 5
                        maxReachedStage = 5
                        journalRepo.saveLessonProgress(lesson.id, step = 5, mastered = true, xpAwarded = lesson.xpReward, masteryLevelOverride = 2)
                        feedback.play(BoardSoundEvent.GAME_OVER, preferences.soundEnabled, preferences.hapticsEnabled)
                    },
                    modifier = Modifier.padding(bottom = 18.dp)
                )
            }

            else -> {
                HairlineCard(modifier = Modifier.padding(bottom = 14.dp), accentBorder = palette.accent) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("What to remember", style = ChessMeTypography.headlineMedium, color = palette.primaryText)
                        Text(
                            "Lesson complete. A review will appear in daily practice when it’s due.",
                            style = ChessMeTypography.bodySmall,
                            color = palette.accent
                        )
                        mc.triggers.forEach { trig ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Outlined.CheckCircle, null, tint = palette.accent, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                                Text(trig, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                            }
                        }
                    }
                }

                ChessMePrimaryButton(
                    text = if (nextLessonId != null) "Next lesson" else "Back to Academy",
                    onClick = { if (nextLessonId != null) onNextLesson(nextLessonId) else onClose() },
                    modifier = Modifier.padding(bottom = 20.dp)
                )
            }
        }
    }
}

private fun List<LessonArrowSpec>.toMcArrows(): List<BoardArrow> = mapNotNull { spec ->
    val f = Square.fromAlgebraic(spec.from) ?: return@mapNotNull null
    val t = Square.fromAlgebraic(spec.to) ?: return@mapNotNull null
    val kind = runCatching { ArrowKind.valueOf(spec.kind) }.getOrDefault(ArrowKind.BEST_MOVE)
    BoardArrow(f.index, t.index, kind)
}

private fun List<SquareHighlightSpec>.toMcHighlights(): List<SquareHighlight> = mapNotNull { spec ->
    val sq = Square.fromAlgebraic(spec.square) ?: return@mapNotNull null
    val kind = runCatching { SquareHighlightKind.valueOf(spec.kind) }.getOrDefault(SquareHighlightKind.KEY_SQUARE)
    SquareHighlight(sq, kind)
}
