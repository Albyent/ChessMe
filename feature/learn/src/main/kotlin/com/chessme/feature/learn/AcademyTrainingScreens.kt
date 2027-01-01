package com.chessme.feature.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import com.chessme.core.database.KnightRoute
import com.chessme.core.database.VisionTask
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chessme.core.chess.Color as ChessColor
import com.chessme.core.chess.Move
import com.chessme.core.chess.Piece
import com.chessme.core.chess.PieceType
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec
import com.chessme.core.chess.Square
import com.chessme.core.coach.ArrowKind
import com.chessme.core.coach.BoardArrow
import com.chessme.core.database.AppPreferences
import com.chessme.core.database.ContentDatabaseRepository
import com.chessme.core.database.CoordinatesMode
import com.chessme.core.database.LessonContent
import com.chessme.core.database.PuzzleContent
import com.chessme.core.database.UserJournalRepository
import com.chessme.core.designsystem.board.ChessBoard
import com.chessme.core.designsystem.board.SquareHighlight
import com.chessme.core.designsystem.board.SquareHighlightKind
import com.chessme.core.designsystem.components.AlgebraicMoveKeycap
import com.chessme.core.designsystem.components.ChessMeIconButton
import com.chessme.core.designsystem.components.chessSessionWidth
import com.chessme.core.designsystem.components.ChessMeBoardActions
import com.chessme.core.designsystem.components.ChessMeScreenHeader
import com.chessme.core.designsystem.components.ChessMeTextButton
import com.chessme.core.designsystem.components.ChessMePrimaryButton
import com.chessme.core.designsystem.components.ChessMeSecondaryButton
import com.chessme.core.designsystem.components.ChessMeSegmentedControl
import com.chessme.core.designsystem.components.HairlineCard
import com.chessme.core.designsystem.components.HairlineDivider
import com.chessme.core.designsystem.media.BoardFeedbackController
import com.chessme.core.designsystem.media.BoardSoundEvent
import com.chessme.core.designsystem.theme.ChessMeRadii
import com.chessme.core.designsystem.theme.ChessMeTypography
import com.chessme.core.designsystem.theme.ChessMeSpacing
import com.chessme.core.designsystem.theme.LocalChessMePalette
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 1. BOARD VISION & VISUALIZATION GYM (4 GM Board-Sight Drills)
 *   - Coordinate & Square-Color Blitz
 *   - Hanging-Piece & Threat Scanner (cures 600-Elo 1-move blunders)
 *   - Knight Pathfinding (minimum-hop knight geometry avoiding enemy attacks)
 *   - Progressive 2-to-3-Ply Mental Calculation (visualize without moving pieces)
 */
@Composable
fun BoardVisionGymScreen(
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    revision: Long,
    onBack: () -> Unit
) {
    val palette = LocalChessMePalette.current
    var modeIdx by rememberSaveable { mutableIntStateOf(0) } // 0=Coords, 1=Safety, 2=Knight, 3=Mental
    val visionStats = remember(revision) { journalRepo.getVisionStats() }

    Column(
        modifier = Modifier
            .chessSessionWidth()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ChessMeSpacing.page)
    ) {
        ChessMeScreenHeader("Board Vision Gym", onBack)

        BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            val columns = if (maxWidth < 254.dp * LocalDensity.current.fontScale) 2 else 4
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Coords", "Threats", "Knight", "Mental").chunked(columns).forEachIndexed { row, labels ->
                    val offset = row * columns
                    ChessMeSegmentedControl(
                        options = labels,
                        selectedIndex = modeIdx - offset,
                        onSelected = { modeIdx = offset + it }
                    )
                }
            }
        }

        when (modeIdx) {
            0 -> CoordinateBlitzDrill(journalRepo, feedback, preferences, visionStats["coords"]?.bestScore ?: 0)
            1 -> ScanDrill(remember { contentRepo.visionTasks(false) }, journalRepo, feedback, preferences, false)
            2 -> KnightPathDrill(remember { contentRepo.knightRoutes() }, journalRepo, feedback, preferences, visionStats["knight"]?.bestScore ?: 0)
            else -> ScanDrill(remember { contentRepo.visionTasks(true) }, journalRepo, feedback, preferences, true)
        }
    }
}

@Composable
private fun CoordinateBlitzDrill(
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    bestScore: Int
) {
    val palette = LocalChessMePalette.current
    var running by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(30) }
    var score by remember { mutableIntStateOf(0) }
    var askColorMode by remember { mutableStateOf(false) }
    var targetSq by remember { mutableStateOf(Square.fromAlgebraic("e4")!!) }
    var flashHighlight by remember { mutableStateOf<List<SquareHighlight>>(emptyList()) }
    var statusMsg by remember { mutableStateOf("") }

    fun nextTarget() {
        targetSq = Square.of(Random.nextInt(8), Random.nextInt(8))
    }

    LaunchedEffect(running, secondsLeft) {
        if (!running) return@LaunchedEffect
        if (secondsLeft <= 0) {
            running = false
            journalRepo.recordVisionDrill("coords", score)
            statusMsg = "Time’s up. You scored $score in 30 seconds."
            feedback.play(BoardSoundEvent.GAME_OVER, preferences.soundEnabled, preferences.hapticsEnabled)
            return@LaunchedEffect
        }
        delay(1000)
        secondsLeft--
    }

    HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = when {
                        !running -> if (askColorMode) "Square colors" else "Find the square"
                        askColorMode -> "Color of ${targetSq.toAlgebraic()}?"
                        else -> "Tap ${targetSq.toAlgebraic()}"
                    },
                    style = ChessMeTypography.headlineMedium,
                    color = palette.accent
                )
                Text("Score $score · Best $bestScore", style = ChessMeTypography.monoSmall, color = palette.secondaryText)
            }
            Text("${secondsLeft}s", style = ChessMeTypography.clockLarge, color = palette.primaryText, softWrap = false)
        }
    }

    ChessBoard(
        position = Position.INITIAL,
        interactive = running && !askColorMode,
        pieceSet = preferences.pieceSet,
        hatchedDarkSquares = preferences.hatchedDarkSquares,
        coordinatesMode = CoordinatesMode.OFF,
        squareHighlights = flashHighlight,
        onSquareTapped = if (!running || askColorMode) null else { tapped ->
            if (tapped == targetSq) {
                score++
                flashHighlight = listOf(SquareHighlight(tapped, SquareHighlightKind.KEY_SQUARE))
                feedback.play(BoardSoundEvent.MOVE, preferences.soundEnabled, preferences.hapticsEnabled)
                nextTarget()
            } else {
                flashHighlight = listOf(
                    SquareHighlight(tapped, SquareHighlightKind.WEAK_TARGET),
                    SquareHighlight(targetSq, SquareHighlightKind.KEY_SQUARE)
                )
                feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
            }
        }
    )

    Spacer(modifier = Modifier.height(10.dp))
    if (running && askColorMode) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChessMeSecondaryButton(
                text = "Light square",
                onClick = {
                    if (targetSq.isLight) {
                        score++
                        feedback.play(BoardSoundEvent.MOVE, preferences.soundEnabled, preferences.hapticsEnabled)
                    } else {
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                    }
                    nextTarget()
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            )
            ChessMeSecondaryButton(
                text = "Dark square",
                onClick = {
                    if (!targetSq.isLight) {
                        score++
                        feedback.play(BoardSoundEvent.MOVE, preferences.soundEnabled, preferences.hapticsEnabled)
                    } else {
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                    }
                    nextTarget()
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            )
        }
    }

    val instruction = if (askColorMode) "Choose the color of the named square."
        else "Tap the named square. The board labels are hidden."
    Text(statusMsg.ifEmpty { instruction }, style = ChessMeTypography.bodySmall, color = palette.secondaryText,
        modifier = Modifier.padding(bottom = 10.dp))

    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChessMePrimaryButton(
            text = if (running) "Restart" else "Start 30s",
            onClick = {
                score = 0
                secondsLeft = 30
                flashHighlight = emptyList()
                nextTarget()
                running = true
                statusMsg = ""
            },
            modifier = Modifier.weight(1.3f)
        )
        ChessMeSecondaryButton(
            text = if (askColorMode) "Tap mode" else "Color mode",
            onClick = { askColorMode = !askColorMode; flashHighlight = emptyList(); statusMsg = "" },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
        )
    }
}

@Composable
private fun ScanDrill(
    tasks: List<VisionTask>, journal: UserJournalRepository, feedback: BoardFeedbackController,
    prefs: AppPreferences, mental: Boolean
) {
    val palette = LocalChessMePalette.current
    val mode = if (mental) "mental" else "threats"
    var index by rememberSaveable(mode) { mutableIntStateOf(0) }
    var score by rememberSaveable(mode) { mutableIntStateOf(0) }
    if (tasks.isEmpty()) {
        Text("Exercises unavailable. Reopen the gym to try again.", color = palette.primaryText)
        return
    }
    if (index >= tasks.size) {
        Text("$score of ${tasks.size} solved independently", style = ChessMeTypography.headlineMedium, color = palette.primaryText)
        Text("Best score · ${journal.getVisionStats()[mode]?.bestScore ?: 0}", color = palette.secondaryText)
        Spacer(Modifier.height(16.dp))
        ChessMePrimaryButton("Practice again", onClick = { score = 0; index = 0 })
        return
    }
    val task = tasks[index]
    var assisted by rememberSaveable(task.id) { mutableStateOf(false) }
    var answered by rememberSaveable(task.id) { mutableStateOf(false) }
    var wrong by rememberSaveable(task.id) { mutableStateOf("") }
    var ply by rememberSaveable(task.id) { mutableIntStateOf(0) }
    val line = remember(task) {
        val start = Position.fromFen(task.fen).getOrThrow()
        task.movesUci.runningFold(start) { pos, u -> pos.makeMove(requireNotNull(pos.findLegalUciMove(u))) }
    }
    val goal = Square.fromAlgebraic(task.target)!!
    val side = if (line.first().sideToMove == ChessColor.WHITE) "White" else "Black"
    val isMove = task.kind in setOf("pin","mate")
    val showStart = task.kind in setOf("block","loose")
    val answerPly = if (showStart) 0 else line.lastIndex
    val label = when {
        answered && ply > 0 -> "After " + SanCodec.toSan(line[ply-1], line[ply-1].findLegalUciMove(task.movesUci[ply-1])!!)
        answered -> "Starting position"
        mental -> "Visualize the line"
        isMove -> "$side to move"
        else -> "Study the position"
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChessMeSpacing.gap)) {
        Text(label, style = ChessMeTypography.bodySmall, color = palette.accent, modifier = Modifier.weight(1f))
        Text("${index + 1}/${tasks.size} · Score $score", style = ChessMeTypography.monoSmall, color = palette.secondaryText)
    }
    Spacer(Modifier.height(4.dp))
    if (mental) {
        val shown = if (task.kind == "finish") task.movesUci.dropLast(1) else task.movesUci
        Text(shown.mapIndexed { i, u ->
            val b = line[i]
            (if (b.sideToMove == ChessColor.WHITE) "${b.fullMoveNumber}. " else "") + SanCodec.toSan(b, b.findLegalUciMove(u)!!)
        }.joinToString(" "), style = ChessMeTypography.titleMedium, color = palette.accent)
    }
    Text(task.prompt, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
    Spacer(Modifier.height(ChessMeSpacing.gap))
    val final = answered && ply == answerPly
    val marks = buildList {
        if (final) {
            add(SquareHighlight(goal, SquareHighlightKind.KEY_SQUARE))
            task.evidence.forEach { add(SquareHighlight(Square.fromAlgebraic(it)!!, SquareHighlightKind.STRATEGIC_ZONE)) }
        } else if (!answered && wrong.isNotEmpty()) add(SquareHighlight(Square.fromAlgebraic(wrong)!!, SquareHighlightKind.WEAK_TARGET))
    }
    val arrows = when {
        final && task.kind == "pin" -> listOf(BoardArrow(goal.index, Square.fromAlgebraic("d1")!!.index, ArrowKind.PIN_RAY))
        final && task.kind in setOf("attack","count") -> task.evidence.map { BoardArrow(Square.fromAlgebraic(it)!!.index,goal.index,ArrowKind.CANDIDATE) }
        else -> emptyList()
    }
    ChessBoard(position = line[ply], interactive = !answered, pieceSet = prefs.pieceSet,
        coordinatesMode = prefs.coordinatesMode, hatchedDarkSquares = prefs.hatchedDarkSquares,
        squareHighlights = marks, arrows = arrows,
        lastMove = if (ply == 0) null else line[ply-1].findLegalUciMove(task.movesUci[ply-1])!!.let { it.from to it.to },
        onSquareTapped = if (answered) null else { sq ->
            if (!answered) {
                if (sq == goal) {
                    if (!assisted) score++
                    answered = true
                    ply = answerPly
                    feedback.play(BoardSoundEvent.CHECK, prefs.soundEnabled, prefs.hapticsEnabled)
                } else {
                    wrong = sq.toAlgebraic()
                    assisted = true
                    feedback.play(BoardSoundEvent.ERROR, prefs.soundEnabled, prefs.hapticsEnabled)
                }
            }
        })
    Spacer(Modifier.height(ChessMeSpacing.gap))
    if (answered) {
        Column(
            Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(if (assisted) "With help · ${task.target}" else "Correct · ${task.target}",
                style = ChessMeTypography.titleMedium, color = palette.accent)
            Text(when {
                final -> task.explanation
                showStart && task.kind == "block" -> "After …d6 the bishop can reach g4 on a later turn if the diagonal stays open."
                showStart -> "After d3, the pawn on d3 protects e4."
                else -> "Move $ply of ${line.lastIndex}. Trace the line on the board."
            }, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
        }
        Spacer(Modifier.height(ChessMeSpacing.gap))
        val nextLabel = if (index == tasks.lastIndex) "Finish" else "Next"
        val advance: () -> Unit = {
            if (index == tasks.lastIndex) journal.recordVisionDrill(mode, score)
            index++
        }
        if (line.size > 1) ChessMeBoardActions(
            primary = { ChessMePrimaryButton(nextLabel, advance, it) },
            secondary = {
                ChessMeTextButton(when {
                    showStart && final -> if (task.kind == "block") "Show …d6" else "Show d3"
                    showStart -> "Go back"
                    final -> "Replay"
                    else -> "Step"
                }, onClick = { ply = (ply + 1) % line.size }, modifier = it)
            }
        ) else ChessMePrimaryButton(nextLabel, advance)
    } else if (assisted) {
        Text(if (wrong.isEmpty()) task.hint else "Check $wrong again. ${task.hint}",
            style = ChessMeTypography.bodyMedium, color = palette.primaryText,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        ChessMeTextButton("Show answer", onClick = { answered = true; ply = answerPly })
    } else ChessMeTextButton("Hint", onClick = { assisted = true })
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun KnightPathDrill(
    routes: List<KnightRoute>,
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    bestScore: Int
) {
    val palette = LocalChessMePalette.current
    var puzzleIdx by remember { mutableIntStateOf(0) }
    val p = routes[puzzleIdx % routes.size]
    var knightSq by remember(puzzleIdx) { mutableStateOf(Square.fromAlgebraic(p.startSq)!!) }
    var hops by remember(puzzleIdx) { mutableIntStateOf(0) }
    var solved by remember(puzzleIdx) { mutableStateOf(false) }
    var cleared by remember { mutableIntStateOf(0) }
    val targetSq = Square.fromAlgebraic(p.targetSq)!!
    val blockedSq = p.blockedSq?.let { Square.fromAlgebraic(it) }

    val pos = remember(knightSq, blockedSq) {
        val map = mutableMapOf(
            Square.fromAlgebraic("a8")!! to Piece.BLACK_KING,
            Square.fromAlgebraic("h8")!! to Piece.WHITE_KING,
            knightSq to Piece.WHITE_KNIGHT
        )
        // Blocked squares are geometry constraints, not capturable pieces.
        Position.fromBoard(map, ChessColor.WHITE)
    }

    val highlights = buildList {
        add(SquareHighlight(targetSq, SquareHighlightKind.KEY_SQUARE))
        if (blockedSq != null) add(SquareHighlight(blockedSq, SquareHighlightKind.WEAK_TARGET))
    }

    HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Knight routes", modifier = Modifier.weight(1f), style = ChessMeTypography.titleMedium, color = palette.primaryText)
                Text("Best · $bestScore", style = ChessMeTypography.monoSmall, color = palette.accent)
            }
            Text(
                text = if (solved) "Reached ${p.targetSq} in $hops hops. Shortest path · ${p.parHops}."
                else "From ${knightSq.toAlgebraic()} reach ${p.targetSq}. Avoid ${p.blockedSq}, a8 and h8. Hops · $hops   Shortest · ${p.parHops}",
                style = ChessMeTypography.bodySmall,
                color = palette.secondaryText
            )
        }
    }

    ChessBoard(
        position = pos,
        interactive = !solved,
        pieceSet = preferences.pieceSet,
        hatchedDarkSquares = preferences.hatchedDarkSquares,
        coordinatesMode = preferences.coordinatesMode,
        squareHighlights = highlights,
        onSquareTapped = if (solved) null else hop@{ tapped ->
            val kingA8 = Square.fromAlgebraic("a8")!!
            val kingH8 = Square.fromAlgebraic("h8")!!
            if (tapped == blockedSq || tapped == kingA8 || tapped == kingH8) {
                feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                return@hop
            }
            val df = abs(tapped.file - knightSq.file)
            val dr = abs(tapped.rank - knightSq.rank)
            if ((df == 1 && dr == 2) || (df == 2 && dr == 1)) {
                knightSq = tapped
                hops++
                if (tapped == targetSq) {
                    solved = true
                    cleared++
                    journalRepo.recordVisionDrill("knight", cleared)
                    feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                } else {
                    feedback.play(BoardSoundEvent.MOVE, preferences.soundEnabled, preferences.hapticsEnabled)
                }
            } else {
                feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
            }
        }
    )

    Spacer(modifier = Modifier.height(10.dp))
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChessMeSecondaryButton(
            text = "Reset",
            onClick = { knightSq = Square.fromAlgebraic(p.startSq)!!; hops = 0; solved = false; if (cleared > puzzleIdx) cleared = puzzleIdx },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
        )
        ChessMePrimaryButton(
            text = "Next route →",
            enabled = solved,
            onClick = { puzzleIdx++ },
            modifier = Modifier.weight(1.4f)
        )
    }
}

/**
 * Difficulty-weighted regularized logistic MLE Elo estimator over multi-domain placement questions.
 * Returns (estimatedElo, confidenceMarginElo, recommendedTier).
 */
internal data class PlacementEstimate(
    val estimatedElo: Int,
    val confidenceMargin: Int,
    val recommendedTier: Int
)

internal fun estimatePlacementElo(
    outcomes: List<Pair<Int, Boolean>>
): PlacementEstimate {
    if (outcomes.isEmpty()) return PlacementEstimate(600, 150, 0)
    val priorMean = 1050.0
    val priorSigma = 520.0
    val k = ln(10.0) / 400.0

    var bestR = 1050.0
    var bestLogLik = Double.NEGATIVE_INFINITY
    var r = 400.0
    while (r <= 2100.0) {
        val priorTerm = -0.5 * ((r - priorMean) / priorSigma).pow(2)
        var ll = priorTerm
        for ((diff, passed) in outcomes) {
            val p = (1.0 / (1.0 + 10.0.pow((diff - r) / 400.0))).coerceIn(1e-6, 1.0 - 1e-6)
            ll += if (passed) ln(p) else ln(1.0 - p)
        }
        if (ll > bestLogLik) {
            bestLogLik = ll
            bestR = r
        }
        r += 10.0
    }

    // Fisher Information for realistic +/- Elo confidence band
    var fisher = 1.0 / (priorSigma * priorSigma)
    for ((diff, _) in outcomes) {
        val p = 1.0 / (1.0 + 10.0.pow((diff - bestR) / 400.0))
        fisher += k * k * p * (1.0 - p)
    }
    val se = (1.0 / sqrt(fisher)).roundToInt().coerceIn(70, 220)
    val elo = bestR.roundToInt().coerceIn(450, 2050)
    val recTier = when {
        elo < 650 -> 0
        elo < 950 -> 1
        elo < 1350 -> 2
        elo < 1650 -> 3
        elo < 1900 -> 4
        else -> 5
    }
    return PlacementEstimate(elo, se, recTier)
}

/**
 * 2. PLACEMENT DIAGNOSTIC (16 Stockfish-verified Multi-Domain positions -> Logistic MLE Elo & Tier 0..5)
 */
@Composable
fun PlacementDiagnosticScreen(
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onStartRecommendedTier: (Int) -> Unit
) {
    val palette = LocalChessMePalette.current
    val questions = remember { contentRepo.getPlacementQuestions() }
    var qIdx by remember { mutableIntStateOf(0) }
    var resultsByIndex by remember { mutableStateOf<Map<Int, Boolean>>(emptyMap()) }
    var finished by remember { mutableStateOf(false) }

    val q = questions.getOrNull(qIdx)
    val startPos = remember(q?.id) { q?.let { Position.fromFen(it.fen).getOrDefault(Position.INITIAL) } ?: Position.INITIAL }
    val solverSide = startPos.sideToMove
    var pos by remember(q?.id) { mutableStateOf(startPos) }
    var stepIdx by remember(q?.id) { mutableIntStateOf(0) }
    var answered by remember(q?.id) { mutableStateOf(false) }
    var gotRight by remember(q?.id) { mutableStateOf(false) }
    var lastMove by remember(q?.id) { mutableStateOf<Pair<Square, Square>?>(null) }

    LaunchedEffect(q?.id, stepIdx) {
        val cur = q ?: return@LaunchedEffect
        if (!answered && stepIdx % 2 == 1 && stepIdx < cur.solutionUci.size) {
            delay(340)
            val rep = pos.findLegalUciMove(cur.solutionUci[stepIdx])
            if (rep != null) {
                pos = pos.makeMove(rep)
                lastMove = rep.from to rep.to
                stepIdx++
            }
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
        Row(modifier = Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChessMeIconButton(icon = Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", onClick = onBack)
            Text("Find your level", style = ChessMeTypography.headlineMedium, color = palette.primaryText, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!finished && questions.isNotEmpty()) {
                Text("${qIdx + 1}/${questions.size}", style = ChessMeTypography.monoSmall, color = palette.accent)
            }
        }

        if (finished || q == null) {
            val outcomes = questions.mapIndexed { idx, pq -> pq.difficultyElo to (resultsByIndex[idx] == true) }
            val est = estimatePlacementElo(outcomes)
            val correctCount = resultsByIndex.values.count { it }
            val domainOrder = listOf("Tactics", "Openings", "Strategy", "Endgames")
            val domainScores = domainOrder.mapNotNull { dom ->
                val domQs = questions.mapIndexedNotNull { idx, pq -> if (pq.category == dom) idx else null }
                if (domQs.isEmpty()) null else Triple(dom, domQs.count { resultsByIndex[it] == true }, domQs.size)
            }
            HairlineCard(modifier = Modifier.padding(top = 12.dp, bottom = 16.dp), accentBorder = palette.accent) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Diagnostic complete", style = ChessMeTypography.headlineLarge, color = palette.primaryText)
                    Text(
                        "Score $correctCount / ${questions.size} · Placement ${est.estimatedElo}",
                        style = ChessMeTypography.monoMedium,
                        color = palette.accent
                    )
                    if (domainScores.isNotEmpty()) {
                        HairlineDivider()
                        Text("4-Pillar Skill Breakdown", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                        domainScores.forEach { (dom, got, total) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(dom, style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                                Text("$got / $total", style = ChessMeTypography.monoSmall, color = if (got * 2 >= total) palette.positive else palette.accent)
                            }
                        }
                        HairlineDivider()
                    }
                    Text(
                        "Start with Tier ${est.recommendedTier} (${tierLabel(est.recommendedTier)}). All tiers stay open. Placement leaves your playing and puzzle ratings unchanged.",
                        style = ChessMeTypography.bodyMedium,
                        color = palette.secondaryText
                    )
                    ChessMePrimaryButton(
                        text = "Open Tier ${est.recommendedTier}",
                        onClick = { onStartRecommendedTier(est.recommendedTier) }
                    )
                }
            }
        } else {
            LinearProgressIndicator(
                progress = { (qIdx + 1).toFloat() / questions.size.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = palette.accent,
                trackColor = palette.raisedSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("Est. ${q.difficultyElo} Elo · ${q.category}", style = ChessMeTypography.monoSmall, color = palette.accent)
            Text(q.prompt, style = ChessMeTypography.titleMedium, color = palette.primaryText, modifier = Modifier.padding(bottom = 10.dp))

            ChessBoard(
                position = pos,
                flipped = solverSide == ChessColor.BLACK,
                interactive = !answered && stepIdx % 2 == 0,
                allowedSide = solverSide,
                pieceSet = preferences.pieceSet,
                hatchedDarkSquares = preferences.hatchedDarkSquares,
                coordinatesMode = preferences.coordinatesMode,
                lastMove = lastMove,
                onMoveAttempt = { move ->
                    val uci = move.toUci()
                    val expected = q.solutionUci.getOrNull(stepIdx)
                    val afterMove = pos.makeMove(move)
                    val isImmediateMate = afterMove.isInCheck(afterMove.sideToMove) && afterMove.legalMoves().isEmpty()
                    val isAcceptedAlt = stepIdx == 0 && uci in q.acceptableUci
                    if (uci == expected || isImmediateMate || isAcceptedAlt) {
                        pos = afterMove
                        lastMove = move.from to move.to
                        stepIdx++
                        feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                        if (isImmediateMate || isAcceptedAlt || stepIdx >= q.solutionUci.size) {
                            answered = true
                            gotRight = true
                            resultsByIndex = resultsByIndex + (qIdx to true)
                        }
                    } else {
                        answered = true
                        gotRight = false
                        resultsByIndex = resultsByIndex + (qIdx to false)
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                    }
                }
            )

            if (answered) {
                val expectedSan = remember(q.id, stepIdx, pos) {
                    val uci = q.solutionUci.getOrNull(stepIdx) ?: q.solutionUci.firstOrNull().orEmpty()
                    val legal = pos.findLegalUciMove(uci)
                    if (legal != null) SanCodec.toSan(pos, legal) else uci
                }
                Spacer(modifier = Modifier.height(10.dp))
                HairlineCard(accentBorder = if (gotRight) palette.positive else palette.negative) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (gotRight) "Correct!" else "Lesson move · $expectedSan",
                            style = ChessMeTypography.titleMedium,
                            color = if (gotRight) palette.positive else palette.negative
                        )
                        Text(q.explanation, style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            ChessMePrimaryButton(
                text = if (qIdx + 1 < questions.size) "Next position →" else "See my placement",
                enabled = answered,
                onClick = {
                    if (qIdx + 1 < questions.size) {
                        qIdx++
                    } else {
                        val outcomes = questions.mapIndexed { idx, pq -> pq.difficultyElo to (resultsByIndex[idx] == true) }
                        val est = estimatePlacementElo(outcomes)
                        journalRepo.savePlacementResult(est.recommendedTier, est.estimatedElo)
                        finished = true
                    }
                },
                modifier = Modifier.padding(bottom = 18.dp)
            )
        }
    }
}

/**
 * 3. BLIND MIXED TIER PROMOTION EXAM (8 positions with hidden motifs — >= 6/8 earns Tier Mastery Badge!)
 */
@Composable
fun TierExamScreen(
    tier: Int,
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit
) {
    val palette = LocalChessMePalette.current
    val items = remember(tier) { contentRepo.getTierExam(tier) }
    var idx by remember(tier) { mutableIntStateOf(0) }
    var score by remember(tier) { mutableIntStateOf(0) }
    var missedLessons by remember(tier) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var finished by remember(tier) { mutableStateOf(false) }

    val item = items.getOrNull(idx)
    val startPos = remember(item?.id) { item?.let { Position.fromFen(it.fen).getOrDefault(Position.INITIAL) } ?: Position.INITIAL }
    val solverSide = startPos.sideToMove
    var pos by remember(item?.id) { mutableStateOf(startPos) }
    var stepIdx by remember(item?.id) { mutableIntStateOf(0) }
    var answered by remember(item?.id) { mutableStateOf(false) }
    var gotRight by remember(item?.id) { mutableStateOf(false) }
    var lastMove by remember(item?.id) { mutableStateOf<Pair<Square, Square>?>(null) }

    LaunchedEffect(item?.id, stepIdx) {
        val cur = item ?: return@LaunchedEffect
        if (!answered && stepIdx % 2 == 1 && stepIdx < cur.solutionUci.size) {
            delay(340)
            val rep = pos.findLegalUciMove(cur.solutionUci[stepIdx])
            if (rep != null) {
                pos = pos.makeMove(rep)
                lastMove = rep.from to rep.to
                stepIdx++
            }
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
        Row(modifier = Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChessMeIconButton(icon = Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", onClick = onBack)
            Column(modifier = Modifier.weight(1f)) {
                Text("Tier $tier Blind Exam", style = ChessMeTypography.headlineMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("No motif hints — prove real-game recognition", style = ChessMeTypography.bodySmall, color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!finished && items.isNotEmpty()) {
                Text("${idx + 1}/${items.size}", style = ChessMeTypography.monoSmall, color = palette.accent)
            }
        }

        if (finished || item == null) {
            val passed = score * 100 >= (items.size.coerceAtLeast(1)) * 75
            HairlineCard(modifier = Modifier.padding(top = 12.dp, bottom = 14.dp), accentBorder = if (passed) palette.positive else palette.accent) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.EmojiEvents, null, tint = if (passed) palette.positive else palette.accent, modifier = Modifier.size(24.dp))
                        Text(
                            if (passed) "Passed · ${tierBadgeTitle(tier)} earned!" else "Score: $score / ${items.size} (Need 6/8)",
                            style = ChessMeTypography.headlineMedium,
                            color = palette.primaryText
                        )
                    }
                    Text(
                        if (passed) "You recognized $score of ${items.size} hidden concepts cold — just like a real tournament game."
                        else "Review the missed concepts below and retake the blind exam anytime.",
                        style = ChessMeTypography.bodyMedium,
                        color = palette.secondaryText
                    )
                    if (missedLessons.isNotEmpty()) {
                        HairlineDivider()
                        Text("Recommended review:", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                        missedLessons.distinctBy { it.first }.forEach { (lid, reveal) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ChessMeRadii.control)
                                    .background(palette.raisedSurface)
                                    .clickable { onOpenLesson(lid) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(reveal, style = ChessMeTypography.bodySmall, color = palette.primaryText, modifier = Modifier.weight(1f).padding(end = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Review →", style = ChessMeTypography.monoSmall, color = palette.accent)
                            }
                        }
                    }
                    ChessMePrimaryButton(text = "Back to Tier $tier", onClick = onBack)
                }
            }
        } else {
            LinearProgressIndicator(
                progress = { (idx + 1).toFloat() / items.size.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = palette.accent,
                trackColor = palette.raisedSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(item.prompt, style = ChessMeTypography.titleMedium, color = palette.primaryText, modifier = Modifier.padding(bottom = 10.dp))

            ChessBoard(
                position = pos,
                flipped = solverSide == ChessColor.BLACK,
                interactive = !answered && stepIdx % 2 == 0,
                allowedSide = solverSide,
                pieceSet = preferences.pieceSet,
                hatchedDarkSquares = preferences.hatchedDarkSquares,
                coordinatesMode = preferences.coordinatesMode,
                lastMove = lastMove,
                onMoveAttempt = { move ->
                    val uci = move.toUci()
                    val expected = item.solutionUci.getOrNull(stepIdx)
                    val afterMove = pos.makeMove(move)
                    val isImmediateMate = afterMove.isInCheck(afterMove.sideToMove) && afterMove.legalMoves().isEmpty()
                    val isAcceptedAlt = stepIdx == 0 && uci in item.acceptableUci
                    if (uci == expected || isImmediateMate || isAcceptedAlt) {
                        pos = afterMove
                        lastMove = move.from to move.to
                        stepIdx++
                        feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                        if (isImmediateMate || isAcceptedAlt || stepIdx >= item.solutionUci.size) {
                            answered = true
                            gotRight = true
                            score++
                        }
                    } else {
                        answered = true
                        gotRight = false
                        missedLessons = missedLessons + (item.linkedLessonId to item.conceptReveal)
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                    }
                }
            )

            if (answered) {
                val expectedSan = remember(item.id, stepIdx, pos) {
                    val uci = item.solutionUci.getOrNull(stepIdx) ?: item.solutionUci.firstOrNull().orEmpty()
                    val legal = pos.findLegalUciMove(uci)
                    if (legal != null) SanCodec.toSan(pos, legal) else uci
                }
                Spacer(modifier = Modifier.height(10.dp))
                HairlineCard(accentBorder = if (gotRight) palette.positive else palette.negative) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (gotRight) "Correct" else "Missed — solution was $expectedSan",
                            style = ChessMeTypography.titleMedium,
                            color = if (gotRight) palette.positive else palette.negative
                        )
                        Text(item.conceptReveal, style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            ChessMePrimaryButton(
                text = if (idx + 1 < items.size) "Next exam position →" else "Grade exam",
                enabled = answered,
                onClick = {
                    if (idx + 1 < items.size) {
                        idx++
                    } else {
                        journalRepo.saveTierExamResult(tier, score, items.size)
                        finished = true
                    }
                },
                modifier = Modifier.padding(bottom = 18.dp)
            )
        }
    }
}

/**
 * 5. WOODPECKER SPEED-CYCLE MODE (24-puzzle repeat cycles halving solving time)
 */
@Composable
fun WoodpeckerCycleScreen(
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    revision: Long,
    onBack: () -> Unit
) {
    val palette = LocalChessMePalette.current
    val sets = remember { contentRepo.getWoodpeckerSets() }
    val progressMap = remember(revision) { journalRepo.getWoodpeckerProgress() }
    var activeSetId by remember { mutableStateOf<String?>(null) }
    val activeSet = sets.firstOrNull { it.id == activeSetId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChessMeIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                onClick = { if (activeSet != null) activeSetId = null else onBack() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(activeSet?.title ?: "Woodpecker Cycles", style = ChessMeTypography.headlineMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Repeat a fixed set and compare accuracy and time", style = ChessMeTypography.bodySmall, color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (activeSet == null) {
            sets.forEach { set ->
                val rec = progressMap[set.id]
                HairlineCard(
                    modifier = Modifier.padding(bottom = 10.dp),
                    onClick = { activeSetId = set.id }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(set.title, style = ChessMeTypography.titleMedium, color = palette.primaryText)
                            Text("${set.count} puzzles", style = ChessMeTypography.monoSmall, color = palette.accent)
                        }
                        Text(set.subtitle, style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                        Text(
                            text = if (rec != null && rec.cycleNum > 0) "Cycle ${rec.cycleNum} done · Best ${rec.bestSeconds}s · ${rec.bestAccuracy}% accuracy"
                            else "Cycle 1 ready · ${set.minRating}–${set.maxRating} Elo",
                            style = ChessMeTypography.monoSmall,
                            color = palette.mutedText
                        )
                    }
                }
            }
        } else {
            val puzzles = remember(activeSet.id) {
                contentRepo.getFreshRecallPuzzles(
                    motifTags = activeSet.themes,
                    targetRating = (activeSet.minRating + activeSet.maxRating) / 2,
                    limit = activeSet.count, minRating = activeSet.minRating, maxRating = activeSet.maxRating
                )
            }
            var idx by remember(activeSet.id) { mutableIntStateOf(0) }
            var cleanCount by remember(activeSet.id) { mutableIntStateOf(0) }
            var elapsedSec by remember(activeSet.id) { mutableIntStateOf(0) }
            var finished by remember(activeSet.id) { mutableStateOf(false) }

            LaunchedEffect(activeSet.id, finished) {
                while (!finished) {
                    delay(1000)
                    elapsedSec++
                }
            }

            val p = puzzles.getOrNull(idx)
            val wpStartPos = remember(p?.id) { p?.let { Position.fromFen(it.fen).getOrDefault(Position.INITIAL) } ?: Position.INITIAL }
            // Lichess puzzles play ply 0 as opponent's setup move, so the solver plays the opposite side
            val wpSolverSide = wpStartPos.sideToMove.opposite
            var pos by remember(p?.id) { mutableStateOf(wpStartPos) }
            var moveStep by remember(p?.id) { mutableIntStateOf(0) }
            var lastMove by remember(p?.id) { mutableStateOf<Pair<Square, Square>?>(null) }
            var missedThis by remember(p?.id) { mutableStateOf(false) }

            LaunchedEffect(p?.id, moveStep) {
                val cur = p ?: return@LaunchedEffect
                if (!finished && moveStep % 2 == 0 && moveStep < cur.movesUci.size) {
                    delay(280)
                    val m = pos.findLegalUciMove(cur.movesUci[moveStep])
                    if (m != null) {
                        pos = pos.makeMove(m)
                        lastMove = m.from to m.to
                        moveStep++
                    }
                }
            }

            if (puzzles.isEmpty()) {
                Text("No matching positions are available.", color = palette.secondaryText)
            } else if (finished || p == null) {
                val acc = (cleanCount * 100) / puzzles.size
                HairlineCard(accentBorder = palette.accent, modifier = Modifier.padding(top = 12.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Woodpecker cycle complete!", style = ChessMeTypography.headlineMedium, color = palette.primaryText)
                        Text("Time: ${elapsedSec}s · Accuracy: $acc% ($cleanCount/${puzzles.size})", style = ChessMeTypography.monoMedium, color = palette.accent)
                        Text("Repeat in a few days. Aim for accurate moves before improving your time.", style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                        ChessMePrimaryButton(text = "Back to Woodpecker sets", onClick = { activeSetId = null })
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Puzzle ${idx + 1} / ${puzzles.size}", style = ChessMeTypography.monoMedium, color = palette.accent)
                    Text("${elapsedSec}s", style = ChessMeTypography.monoMedium, color = palette.primaryText)
                }
                ChessBoard(
                    position = pos,
                    flipped = wpSolverSide == ChessColor.BLACK,
                    interactive = moveStep % 2 == 1,
                    allowedSide = wpSolverSide,
                    pieceSet = preferences.pieceSet,
                    hatchedDarkSquares = preferences.hatchedDarkSquares,
                    coordinatesMode = preferences.coordinatesMode,
                    lastMove = lastMove,
                    onMoveAttempt = { move ->
                        val expected = p.movesUci.getOrNull(moveStep)
                        val afterMove = pos.makeMove(move)
                        val isImmediateMate = afterMove.isInCheck(afterMove.sideToMove) && afterMove.legalMoves().isEmpty()
                        val alternate = move.toUci() in p.alternatives[moveStep - 1].orEmpty()
                        if (move.toUci() == expected || isImmediateMate || alternate) {
                            pos = afterMove
                            lastMove = move.from to move.to
                            moveStep++
                            feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                            if (alternate || isImmediateMate || moveStep >= p.movesUci.size) {
                                journalRepo.recordPractice("puzzle/${p.id}", "motif/${p.primaryMotif}", !missedThis)
                                if (!missedThis) cleanCount++
                                if (idx + 1 < puzzles.size) {
                                    idx++
                                } else {
                                    finished = true
                                    val acc = (cleanCount * 100) / puzzles.size.coerceAtLeast(1)
                                    journalRepo.recordWoodpeckerCycle(activeSet.id, elapsedSec, acc)
                                }
                            }
                        } else {
                            missedThis = true
                            feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                ChessMeSecondaryButton(
                    text = "Skip puzzle",
                    onClick = {
                        if (idx + 1 < puzzles.size) idx++
                        else {
                            finished = true
                            val acc = (cleanCount * 100) / puzzles.size.coerceAtLeast(1)
                            journalRepo.recordWoodpeckerCycle(activeSet.id, elapsedSec, acc)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp)
                )
            }
        }
    }
}

internal fun tierLabel(tier: Int): String = when (tier) {
    0 -> "Absolute Zero · Rules & Sight"
    1 -> "Blunder-Proofing & Core Tactics"
    2 -> "Tactical Vision & Calculation"
    3 -> "Imbalances & 8 Pawn Structures"
    4 -> "Prophylaxis, Attack & Game Craft"
    else -> "Practical & Theoretical Endgames"
}

internal fun tierBadgeTitle(tier: Int): String = when (tier) {
    0 -> "Novice"
    1 -> "Apprentice"
    2 -> "Club Tactician"
    3 -> "Positional Strategist"
    4 -> "Candidate Expert"
    else -> "Grandmaster Path"
}
