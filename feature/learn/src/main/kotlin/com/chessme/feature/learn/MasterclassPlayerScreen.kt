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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.chessme.core.designsystem.components.ChessMeIconButton
import com.chessme.core.designsystem.components.ChessMePrimaryButton
import com.chessme.core.designsystem.components.ChessMeSecondaryButton
import com.chessme.core.designsystem.components.ChessMeSegmentedControl
import com.chessme.core.designsystem.components.HairlineCard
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
import kotlinx.coroutines.launch

/**
 * Full 5-Stage Interactive Grandmaster Masterclass Player:
 *   Stage 1: Move-by-Move Model Game + clickable "What if?" refutations + colored strategic square highlights
 *   Stage 2: Common Mistake Contrast (Bad vs GM) + Socratic "Why?" concept check
 *   Stage 3: 3+ Escalating Multi-Move Drills + Live Stockfish "Show Refutation" on any unscripted wrong move
 *   Stage 4: Objective-Verified Thematic Coach Sparring + progressive "Ask GM Coach" (Plan first -> Move arrow)
 *   Stage 5: GM Mental Trigger Checklist + SM-2 Mastery Ladder scheduling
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
    var stage by remember(lesson.id) { mutableIntStateOf(savedStep) } // 1..5
    var maxReachedStage by remember(lesson.id) { mutableIntStateOf(savedStep) }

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
    var frameIdx by remember(lesson.id) { mutableIntStateOf(0) }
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
    var contrastTab by remember(lesson.id) { mutableIntStateOf(0) } // 0=Common Mistake, 1=GM Principle
    var badLinePly by remember(lesson.id) { mutableIntStateOf(1.coerceAtMost(badLinePositions.lastIndex)) }
    var selectedWhyOption by remember(lesson.id) { mutableIntStateOf(-1) }
    val whyAnsweredCorrectly = selectedWhyOption == mc.contrast.correctOptionIndex

    // --- STAGE 3: Multi-Move Drills + Live Stockfish Refutation ---
    var drillIdx by remember(lesson.id) { mutableIntStateOf(0) }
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
    var allDrillsDone by remember(lesson.id) { mutableStateOf(savedStep >= 4) }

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
    var sparringEvalWhiteCp by remember(lesson.id) { mutableIntStateOf(0) }
    var coachHintStage by remember(lesson.id) { mutableIntStateOf(0) } // 0=off, 1=plan, 2=arrow
    var sparringArrow by remember(lesson.id) { mutableStateOf<List<BoardArrow>>(emptyList()) }
    val botSelector = remember(engine) { HumanizedBotMoveSelector(engine) }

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
                res.primaryLine?.score?.toWhiteCp(snap.sideToMove)?.let { sparringEvalWhiteCp = it }
            }
        }
    }

    val userPovCp = if (sparringUserSide == ChessColor.WHITE) sparringEvalWhiteCp else -sparringEvalWhiteCp
    val userWonGame = (sparringUserSide == ChessColor.WHITE && sparringGame.status.resultString == "1-0") ||
        (sparringUserSide == ChessColor.BLACK && sparringGame.status.resultString == "0-1")
    val isDrawOver = sparringGame.status.isOver && sparringGame.status.resultString == "1/2-1/2"
    val sparringObjectiveMet = when (mc.sparring.objectiveType) {
        "CHECKMATE" -> userWonGame || (sparringUserMoves >= mc.sparring.minUserMoves && userPovCp >= 450)
        "HOLD_DRAW" -> isDrawOver || userWonGame || (sparringUserMoves >= mc.sparring.minUserMoves && userPovCp >= mc.sparring.targetCp)
        "WIN_ADVANTAGE" -> userWonGame || (sparringUserMoves >= mc.sparring.minUserMoves && userPovCp >= mc.sparring.targetCp)
        else -> userWonGame || (sparringUserMoves >= mc.sparring.minUserMoves && userPovCp >= -100)
    }

    val stageLabel = when (stage) {
        1 -> "1 · Model game"
        2 -> "2 · Why check"
        3 -> "3 · Drills"
        4 -> "4 · Sparring"
        else -> "5 · Playbook"
    }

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
            if (contrastTab == 0) {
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
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // 5-Stage Progress Header
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChessMeIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = "Close masterclass",
                onClick = { tts.stop(); onClose() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (seg in 1..5) {
                        val canJump = seg <= maxReachedStage
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(16.dp)
                                .then(if (canJump) Modifier.clickable { stage = seg } else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (seg <= stage) palette.accent else palette.raisedSurface)
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stageLabel, style = ChessMeTypography.bodySmall, color = palette.accent)
                    Text("Tier ${lesson.tier} · +${lesson.xpReward} XP", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                }
            }
            ChessMeIconButton(
                icon = Icons.AutoMirrored.Outlined.VolumeUp,
                contentDescription = "Listen",
                onClick = {
                    if (!preferences.ttsEnabled) return@ChessMeIconButton
                    val spoken = when (stage) {
                        1 -> activeWhatIf?.commentary ?: "${activeFrame?.headline.orEmpty()}. ${activeFrame?.body.orEmpty()}"
                        2 -> if (contrastTab == 0) mc.contrast.badExplanation else mc.contrast.goodExplanation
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
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Stage 4 live eval strip
        if (stage == 4) {
            val whitePct = (WinProbabilityModel.winPercentFromWhiteCp(sparringEvalWhiteCp) / 100.0).toFloat().coerceIn(0.05f, 0.95f)
            val evalStr = run {
                val p = sparringEvalWhiteCp / 100.0
                if (sparringEvalWhiteCp >= 0) "+%.1f".format(p) else "%.1f".format(p)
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
                    Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(whitePct).background(palette.evalBarLight))
                }
                Text(evalStr, style = ChessMeTypography.monoSmall, color = palette.secondaryText)
            }
        }

        // Main Interactive ChessBoard with colored strategic highlights + arrows
        ChessBoard(
            position = boardPos,
            flipped = boardFlipped,
            interactive = (stage == 3 && !drillSolved && !waitingDrillReply) || (stage == 4 && !botThinking && !sparringGame.status.isOver),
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
                    val san = SanCodec.toSan(drillPos, move)
                    val expected = curDrill.solutionUci.getOrNull(drillMoveStep)
                    val afterMove = drillPos.makeMove(move)
                    val isImmediateMate = afterMove.isInCheck(afterMove.sideToMove) && afterMove.legalMoves().isEmpty()
                    val isAcceptedAlt = drillMoveStep == 0 && uci in curDrill.acceptableUci
                    if (uci == expected || isImmediateMate || isAcceptedAlt) {
                        drillPos = afterMove
                        drillLastMove = move.from to move.to
                        drillMoveStep++
                        drillShowHint = false
                        drillRefutationArrow = emptyList()
                        feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                        if (isImmediateMate || isAcceptedAlt || drillMoveStep >= curDrill.solutionUci.size) {
                            drillSolved = true
                            drillFeedback = curDrill.successBody
                            if (drillIdx == mc.drills.lastIndex) allDrillsDone = true
                        } else {
                            drillFeedback = "Strong move ($san)! Keep calculating after the opponent's reply."
                        }
                    } else {
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                        val scripted = curDrill.refutations[uci]
                        if (scripted != null) {
                            drillFeedback = scripted
                            drillRefutationArrow = emptyList()
                        } else {
                            val posAfterWrong = drillPos.makeMove(move)
                            val moverSide = drillPos.sideToMove
                            drillFeedback = "Checking $san with Stockfish..."
                            scope.launch {
                                val res = engine.analyzeOnce(posAfterWrong.toFen(), EngineSearchConfig(multiPv = 1, depth = 8, moveTimeMs = 180L))
                                val repMove = res.bestMoveUci?.let { posAfterWrong.findLegalUciMove(it) }
                                val repSan = repMove?.let { SanCodec.toSan(posAfterWrong, it) }
                                val cpMover = res.primaryLine?.score?.toWhiteCp(posAfterWrong.sideToMove)?.let { wcp ->
                                    if (moverSide == ChessColor.WHITE) wcp else -wcp
                                } ?: 0
                                drillRefutationArrow = if (repMove != null && cpMover < 150) {
                                    listOf(BoardArrow(repMove.from.index, repMove.to.index, ArrowKind.THREAT))
                                } else emptyList()
                                drillFeedback = when {
                                    cpMover >= 150 -> "$san is playable, though there's an even stronger thematic move here. Look for the lesson's key principle!"
                                    repSan != null -> "$san allows $repSan (shown in amber/red). Look for the forcing idea that fulfills the principle!"
                                    else -> "$san doesn't solve the position — scan Checks, Captures & Threats again."
                                }
                            }
                        }
                    }
                } else if (stage == 4 && !botThinking && !sparringGame.status.isOver) {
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

        Spacer(modifier = Modifier.height(10.dp))

        // Stage-Specific Teaching Dock
        when (stage) {
            1 -> {
                val wif = activeWhatIf
                HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (wif != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(wif.label, style = ChessMeTypography.titleMedium, color = palette.negative)
                                Text("Back to main", style = ChessMeTypography.labelMedium, color = palette.accent, modifier = Modifier.clickable { activeWhatIf = null })
                            }
                            Text(wif.commentary, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChessMeSecondaryButton("Prev", enabled = whatIfPly > 0, onClick = { whatIfPly = (whatIfPly - 1).coerceAtLeast(0) }, modifier = Modifier.weight(1f).height(38.dp))
                                ChessMeSecondaryButton(
                                    text = if (whatIfPly < whatIfPositions.lastIndex) "Next (${whatIfPly + 1}/${whatIfPositions.size})" else "Return",
                                    selected = true,
                                    onClick = { if (whatIfPly < whatIfPositions.lastIndex) whatIfPly++ else activeWhatIf = null },
                                    modifier = Modifier.weight(1.5f).height(38.dp)
                                )
                            }
                        } else if (activeFrame != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (activeFrame.moveSan.isNotBlank()) AlgebraicMoveKeycap(activeFrame.moveSan, highlighted = true)
                                Text("Frame ${frameIdx + 1} of ${mc.frames.size}", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                            }
                            Text(activeFrame.headline, style = ChessMeTypography.titleMedium, color = palette.primaryText)
                            Text(activeFrame.body, style = ChessMeTypography.bodyMedium, color = palette.primaryText)

                            if (activeFrame.whatIfs.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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

                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChessMeSecondaryButton(
                        text = "Prev",
                        leadingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        enabled = frameIdx > 0,
                        onClick = { activeWhatIf = null; frameIdx = (frameIdx - 1).coerceAtLeast(0) },
                        modifier = Modifier.weight(0.9f).height(46.dp)
                    )
                    ChessMePrimaryButton(
                        text = if (frameIdx < mc.frames.lastIndex) "Next move →" else "Compare Mistake & Why →",
                        onClick = {
                            activeWhatIf = null
                            if (frameIdx < mc.frames.lastIndex) {
                                frameIdx++
                                feedback.play(BoardSoundEvent.MOVE, preferences.soundEnabled, preferences.hapticsEnabled)
                            } else {
                                stage = 2
                                maxReachedStage = maxOf(maxReachedStage, 2)
                                journalRepo.saveLessonProgress(lesson.id, step = 2, mastered = false)
                            }
                        },
                        modifier = Modifier.weight(1.5f)
                    )
                }
            }

            2 -> {
                ChessMeSegmentedControl(
                    options = listOf("Mistake (${mc.contrast.badMoveSan})", "GM Move (${mc.contrast.goodMoveSan})"),
                    selectedIndex = contrastTab,
                    onSelected = { contrastTab = it },
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (contrastTab == 0) {
                            Text("Why ${mc.contrast.badMoveSan} fails", style = ChessMeTypography.titleMedium, color = palette.negative)
                            Text(mc.contrast.badExplanation, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                            if (badLinePositions.size > 2) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ChessMeSecondaryButton("Start", onClick = { badLinePly = 1 }, modifier = Modifier.weight(1f).height(36.dp))
                                    ChessMeSecondaryButton(
                                        text = if (badLinePly < badLinePositions.lastIndex) "See punishment →" else "Punishment shown",
                                        selected = true,
                                        onClick = { if (badLinePly < badLinePositions.lastIndex) badLinePly++ else badLinePly = 1 },
                                        modifier = Modifier.weight(1.5f).height(36.dp)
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
                                    .padding(12.dp)
                            ) {
                                Text(opt, style = ChessMeTypography.bodySmall, color = palette.primaryText)
                            }
                        }
                        if (whyAnsweredCorrectly) {
                            Text(mc.contrast.whyCorrectFeedback, style = ChessMeTypography.bodySmall, color = palette.positive)
                        }
                    }
                }

                ChessMePrimaryButton(
                    text = if (whyAnsweredCorrectly) "Start Multi-Move Drills →" else "Answer the 'Why?' check above",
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
                            Text(curDrill?.title ?: "Drill", style = ChessMeTypography.titleMedium, color = palette.primaryText, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${drillIdx + 1} / ${mc.drills.size}", style = ChessMeTypography.monoSmall, color = palette.accent)
                        }
                        Text(drillFeedback, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChessMeSecondaryButton("Hint", leadingIcon = Icons.Outlined.Lightbulb, onClick = { drillShowHint = true }, modifier = Modifier.weight(1f).height(38.dp))
                            ChessMeSecondaryButton(
                                text = "Retry",
                                leadingIcon = Icons.Outlined.Refresh,
                                onClick = {
                                    curDrill?.let { d ->
                                        drillPos = Position.fromFen(d.fen).getOrDefault(Position.INITIAL)
                                        drillMoveStep = 0
                                        drillSolved = false
                                        drillLastMove = null
                                        drillShowHint = false
                                        drillRefutationArrow = emptyList()
                                        drillFeedback = d.prompt
                                    }
                                },
                                modifier = Modifier.weight(1f).height(38.dp)
                            )
                        }
                    }
                }

                ChessMePrimaryButton(
                    text = when {
                        !drillSolved -> "Find the winning move on the board"
                        drillIdx + 1 < mc.drills.size -> "Next drill (${drillIdx + 2}/${mc.drills.size}) →"
                        else -> "Start Thematic Sparring →"
                    },
                    enabled = drillSolved || allDrillsDone,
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
                            Text("Thematic GM Sparring", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                            Text("$sparringUserMoves / ${mc.sparring.minUserMoves} moves", style = ChessMeTypography.monoSmall, color = if (sparringObjectiveMet) palette.positive else palette.accent)
                        }
                        Text(mc.sparring.goal, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                        if (coachHintStage >= 1) {
                            Text("GM Plan: ${mc.sparring.coachPlanHint}", style = ChessMeTypography.bodySmall, color = palette.accent)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChessMeSecondaryButton(
                                text = if (coachHintStage == 0) "Ask GM plan" else "Show move",
                                leadingIcon = Icons.Outlined.Lightbulb,
                                onClick = {
                                    if (coachHintStage == 0) {
                                        coachHintStage = 1
                                    } else {
                                        coachHintStage = 2
                                        val snap = sparringGame.currentPosition
                                        scope.launch {
                                            val res = engine.analyzeOnce(snap.toFen(), EngineSearchConfig(multiPv = 1, depth = 10, moveTimeMs = 220L))
                                            val best = res.bestMoveUci?.let { snap.findLegalUciMove(it) }
                                            if (best != null && sparringGame.currentPosition.zobristHash == snap.zobristHash) {
                                                sparringArrow = listOf(BoardArrow(best.from.index, best.to.index, ArrowKind.BEST_MOVE))
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1.2f).height(38.dp)
                            )
                            ChessMeSecondaryButton(
                                text = "Undo",
                                enabled = !botThinking && sparringGame.moves.size >= 2,
                                onClick = {
                                    sparringGame = sparringGame.undo(2)
                                    sparringUserMoves = (sparringUserMoves - 1).coerceAtLeast(0)
                                },
                                modifier = Modifier.weight(0.7f).height(38.dp)
                            )
                            ChessMeSecondaryButton(
                                text = "Reset",
                                onClick = {
                                    sparringGame = ChessGame(sparringStart)
                                    sparringUserMoves = 0
                                    sparringArrow = emptyList()
                                },
                                modifier = Modifier.weight(0.7f).height(38.dp)
                            )
                        }
                    }
                }

                ChessMePrimaryButton(
                    text = if (sparringObjectiveMet) "Objective verified · Unlock GM Playbook →"
                    else "Play ${(mc.sparring.minUserMoves - sparringUserMoves).coerceAtLeast(1)} solid move(s) to verify",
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
                        Text("GM Mental Trigger Checklist", style = ChessMeTypography.headlineMedium, color = palette.primaryText)
                        Text(
                            "Mastery Level 2 (Practiced) unlocked! Scheduled for fresh unseen SM-2 spaced recall so you never forget this concept.",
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
                    text = if (nextLessonId != null) "Next Masterclass →" else "Back to Academy",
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
