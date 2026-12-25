package com.chessme.feature.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.chessme.core.designsystem.components.ChessMePrimaryButton
import com.chessme.core.designsystem.components.ChessMeSecondaryButton
import com.chessme.core.designsystem.components.ChessMeSegmentedControl
import com.chessme.core.designsystem.components.HairlineCard
import com.chessme.core.designsystem.components.HairlineDivider
import com.chessme.core.designsystem.media.BoardFeedbackController
import com.chessme.core.designsystem.media.BoardSoundEvent
import com.chessme.core.designsystem.theme.ChessMeRadii
import com.chessme.core.designsystem.theme.ChessMeTypography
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
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    revision: Long,
    onBack: () -> Unit
) {
    val palette = LocalChessMePalette.current
    var modeIdx by remember { mutableIntStateOf(0) } // 0=Coords, 1=Safety, 2=Knight, 3=Mental
    val visionStats = remember(revision) { journalRepo.getVisionStats() }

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
            ChessMeIconButton(icon = Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", onClick = onBack)
            Column(modifier = Modifier.weight(1f)) {
                Text("Board Vision Gym", style = ChessMeTypography.headlineMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Train raw board sight & calculation muscle", style = ChessMeTypography.bodySmall, color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        ChessMeSegmentedControl(
            options = listOf("Coords", "Threats", "Knight", "Mental"),
            selectedIndex = modeIdx,
            onSelected = { modeIdx = it },
            modifier = Modifier.padding(bottom = 12.dp)
        )

        when (modeIdx) {
            0 -> CoordinateBlitzDrill(journalRepo, feedback, preferences, visionStats["coords"]?.bestScore ?: 0)
            1 -> ThreatScannerDrill(journalRepo, feedback, preferences, visionStats["threats"]?.bestScore ?: 0)
            2 -> KnightPathDrill(journalRepo, feedback, preferences, visionStats["knight"]?.bestScore ?: 0)
            else -> MentalCalcDrill(journalRepo, feedback, preferences, visionStats["mental"]?.bestScore ?: 0)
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
    var statusMsg by remember { mutableStateOf("Tap the target square fast — coordinates hidden so your sight becomes automatic.") }

    fun nextTarget() {
        targetSq = Square.of(Random.nextInt(8), Random.nextInt(8))
    }

    LaunchedEffect(running, secondsLeft) {
        if (!running) return@LaunchedEffect
        if (secondsLeft <= 0) {
            running = false
            journalRepo.recordVisionDrill("coords", score)
            statusMsg = "Time's up! Scored $score in 30s (Best: ${maxOf(score, bestScore)})."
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
            Column {
                Text(
                    text = if (running) (if (askColorMode) "Color of ${targetSq.toAlgebraic()}?" else "Tap ${targetSq.toAlgebraic()}") else "Coordinate & Color Blitz",
                    style = ChessMeTypography.headlineLarge,
                    color = palette.accent
                )
                Text("Score $score · Best $bestScore", style = ChessMeTypography.monoSmall, color = palette.secondaryText)
            }
            Text("${secondsLeft}s", style = ChessMeTypography.clockLarge, color = palette.primaryText)
        }
    }

    ChessBoard(
        position = Position.INITIAL,
        interactive = running && !askColorMode,
        pieceSet = preferences.pieceSet,
        hatchedDarkSquares = preferences.hatchedDarkSquares,
        coordinatesMode = CoordinatesMode.OFF,
        squareHighlights = flashHighlight,
        onSquareTapped = { tapped ->
            if (!running || askColorMode) return@ChessBoard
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
                modifier = Modifier.weight(1f).height(46.dp)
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
                modifier = Modifier.weight(1f).height(46.dp)
            )
        }
    }

    Text(statusMsg, style = ChessMeTypography.bodySmall, color = palette.secondaryText, modifier = Modifier.padding(bottom = 10.dp))

    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChessMePrimaryButton(
            text = if (running) "Restart 30s" else "Start 30s blitz",
            onClick = {
                score = 0
                secondsLeft = 30
                flashHighlight = emptyList()
                nextTarget()
                running = true
                statusMsg = "Stay sharp — trust your visual memory!"
            },
            modifier = Modifier.weight(1.3f)
        )
        ChessMeSecondaryButton(
            text = if (askColorMode) "Tap mode" else "Color mode",
            onClick = { askColorMode = !askColorMode; flashHighlight = emptyList() },
            modifier = Modifier.weight(1f).height(46.dp)
        )
    }
}

private data class ThreatScenario(
    val fen: String,
    val prompt: String,
    val targetSquare: String,
    val explanation: String
)

private val CLEAN_THREAT_SCENARIOS = listOf(
    ThreatScenario("r1bqk1nr/pppp1ppp/2n5/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4", "Tap the weakest square in Black's camp — guarded ONLY by Black's king.", "f7", "f7 is defended only by the Black king. Every Italian/Fried Liver attack targets f7."),
    ThreatScenario("r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5Q2/PPPP1PPP/RNB1K1NR w KQkq - 4 4", "Black just played ...Nf6! Tap the UNDEFENDED White pawn Black is threatening to capture for free.", "e4", "Your e4 pawn has ZERO defenders! Scanning opponent threats before moving cures 80% of 600-Elo blunders."),
    ThreatScenario("rnbqk2r/ppp2ppp/3p1n2/2b1p3/2B1P3/2NP4/PPP2PPP/R1BQK1NR w KQkq - 0 5", "Loose Pieces Drop Off! Tap the Black minor piece that has ZERO defenders right now.", "c5", "Black's c5 bishop is completely undefended — always scan for undefended enemy pieces to create forks and double attacks."),
    ThreatScenario("r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/3P1N2/PPP2PPP/RNBQ1RK1 b kq - 0 5", "Prophylaxis scan: tap the square where Black's c8 bishop wants to pin White's f3 knight.", "g4", "...Bg4 pins your knight to your queen. Playing h3 stops it before it happens."),
    ThreatScenario("r2qkb1r/ppp2ppp/2n1bn2/3pp3/4P3/2N2N2/PPPPBPPP/R1BQK2R w KQkq - 0 6", "Tap the central pawn currently attacked TWICE by Black and defended ONLY ONCE by White.", "e4", "d5 and f6 both attack e4, while only your c3 knight defends it! Counting attackers vs. defenders saves pawns every game."),
    ThreatScenario("3r2k1/5ppp/8/8/8/8/5PPP/3QR1K1 w - - 0 1", "Back-rank scan: tap the square Black's king is trapped behind — the mating target!", "d8", "Black's king on g8 has zero escape squares (no luft), so 1. Qxd8# delivers instant checkmate on d8!")
)

@Composable
private fun ThreatScannerDrill(
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    bestScore: Int
) {
    val palette = LocalChessMePalette.current
    var idx by remember { mutableIntStateOf(0) }
    var solvedCount by remember { mutableIntStateOf(0) }
    var answered by remember { mutableStateOf(false) }
    var feedbackMsg by remember { mutableStateOf("") }
    var highlights by remember { mutableStateOf<List<SquareHighlight>>(emptyList()) }
    val sc = CLEAN_THREAT_SCENARIOS[idx % CLEAN_THREAT_SCENARIOS.size]
    val pos = remember(sc.fen) { Position.fromFen(sc.fen).getOrDefault(Position.INITIAL) }

    HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Safety & Threat Scanner", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                Text("${idx + 1}/${CLEAN_THREAT_SCENARIOS.size} · Score $solvedCount (Best $bestScore)", style = ChessMeTypography.monoSmall, color = palette.accent)
            }
            Text(sc.prompt, style = ChessMeTypography.bodyMedium, color = palette.secondaryText)
        }
    }

    ChessBoard(
        position = pos,
        interactive = !answered,
        pieceSet = preferences.pieceSet,
        hatchedDarkSquares = preferences.hatchedDarkSquares,
        coordinatesMode = preferences.coordinatesMode,
        squareHighlights = highlights,
        onSquareTapped = { tapped ->
            if (answered) return@ChessBoard
            val target = Square.fromAlgebraic(sc.targetSquare)!!
            if (tapped == target) {
                solvedCount++
                answered = true
                highlights = listOf(SquareHighlight(target, SquareHighlightKind.KEY_SQUARE))
                feedbackMsg = "Spot on! ${sc.explanation}"
                feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
            } else {
                highlights = listOf(SquareHighlight(tapped, SquareHighlightKind.WEAK_TARGET))
                feedbackMsg = "Not ${tapped.toAlgebraic()} — scan undefended pieces and direct attacks again!"
                feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
            }
        }
    )

    if (feedbackMsg.isNotBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        HairlineCard {
            Text(feedbackMsg, style = ChessMeTypography.bodyMedium, color = palette.primaryText, modifier = Modifier.padding(12.dp))
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    ChessMePrimaryButton(
        text = if (idx + 1 < CLEAN_THREAT_SCENARIOS.size) "Next scan →" else "Finish & save score",
        enabled = answered,
        onClick = {
            if (idx + 1 < CLEAN_THREAT_SCENARIOS.size) {
                idx++
                answered = false
                feedbackMsg = ""
                highlights = emptyList()
            } else {
                journalRepo.recordVisionDrill("threats", solvedCount)
                idx = 0
                solvedCount = 0
                answered = false
                highlights = emptyList()
                feedbackMsg = "Saved! Run again anytime to sharpen blunder immunity."
            }
        },
        modifier = Modifier.padding(bottom = 18.dp)
    )
}

private data class KnightPuzzle(val startSq: String, val targetSq: String, val parHops: Int, val blockedSq: String?)
private val KNIGHT_PUZZLES = listOf(
    KnightPuzzle("b1", "e5", 3, "c3"),
    KnightPuzzle("g1", "d6", 4, "f3"),
    KnightPuzzle("a1", "e4", 3, "c2"),
    KnightPuzzle("h1", "d5", 4, "f2"),
    KnightPuzzle("c3", "g7", 4, "e4")
)

@Composable
private fun KnightPathDrill(
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    bestScore: Int
) {
    val palette = LocalChessMePalette.current
    var puzzleIdx by remember { mutableIntStateOf(0) }
    val p = KNIGHT_PUZZLES[puzzleIdx % KNIGHT_PUZZLES.size]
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
        if (blockedSq != null) map[blockedSq] = Piece.BLACK_PAWN
        Position.fromBoard(map, ChessColor.WHITE)
    }

    val highlights = buildList {
        add(SquareHighlight(targetSq, SquareHighlightKind.KEY_SQUARE))
        if (blockedSq != null) add(SquareHighlight(blockedSq, SquareHighlightKind.WEAK_TARGET))
    }

    HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Knight Pathfinding", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                Text("Hops: $hops (Par ${p.parHops}) · Best $bestScore", style = ChessMeTypography.monoSmall, color = palette.accent)
            }
            Text(
                text = if (solved) "Reached ${p.targetSq} in $hops hops! Knight routes are pure geometry."
                else "Jump the White knight from ${knightSq.toAlgebraic()} to ${p.targetSq} (green) without landing on the blocked red square.",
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
        onSquareTapped = { tapped ->
            val kingA8 = Square.fromAlgebraic("a8")!!
            val kingH8 = Square.fromAlgebraic("h8")!!
            if (solved || tapped == blockedSq || tapped == kingA8 || tapped == kingH8) {
                feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                return@ChessBoard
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
            onClick = { knightSq = Square.fromAlgebraic(p.startSq)!!; hops = 0; solved = false },
            modifier = Modifier.weight(1f).height(46.dp)
        )
        ChessMePrimaryButton(
            text = "Next route →",
            enabled = solved,
            onClick = { puzzleIdx++ },
            modifier = Modifier.weight(1.4f)
        )
    }
}

private data class MentalCalcExercise(
    val fen: String,
    val sequenceText: String,
    val question: String,
    val answerSquare: String,
    val explanation: String
)

private val MENTAL_CALC_EXERCISES = listOf(
    MentalCalcExercise(
        "r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4",
        "Visualize: 1. Ng5 d5 2. exd5 Nxd5 3. Nxf7 Kxf7 4. Qf3+",
        "Without moving pieces: tap the square of the pinned Black knight attacked by both Qf3 and Bc4!",
        "d5",
        "After 4. Qf3+, the White queen attacks both the f7 king AND the d5 knight — classic Fried Liver visualization!"
    ),
    MentalCalcExercise(
        "3r2k1/5ppp/8/8/3q4/8/2Q2PPP/3R2K1 w - - 0 1",
        "Visualize: 1. Rxd4 Rxd4 2. Qc8+ Rd8 3. Qxd8#",
        "After 1. Rxd4!! deflects Black's rook off the 8th rank and 2. Qc8+ Rd8, tap the exact square where your Queen delivers checkmate!",
        "d8",
        "Deflection visualized 3 moves ahead: 1. Rxd4!! pulls Black's overloaded rook off the 8th rank, forcing 2. Qc8+ Rd8 3. Qxd8#!"
    ),
    MentalCalcExercise(
        "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4",
        "Visualize: 1. Nxe5 Nxe5 2. d4",
        "After 2. d4, your pawn forks TWO Black pieces — tap the square of the Black bishop being forked!",
        "c5",
        "The center-fork trick (Nxe5 Nxe5 d4) forks both the e5 knight and c5 bishop, instantly winning your piece back with central control."
    ),
    MentalCalcExercise(
        "6k1/5ppp/8/8/8/3B4/5PPP/3Q2K1 w - - 0 1",
        "Visualize: 1. Bxh7+ Kxh7 2. Qh5+ Kg8",
        "In this Greek Gift calculation, after 1. Bxh7+ Kxh7 2. Qh5+ Kg8, tap the square the White bishop originally sacrificed on!",
        "h7",
        "Tracking piece removals mentally (h7 pawn gone, king dragged to h7 then back to g8) is the heart of 3-ply GM calculation."
    )
)

@Composable
private fun MentalCalcDrill(
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    bestScore: Int
) {
    val palette = LocalChessMePalette.current
    var idx by remember { mutableIntStateOf(0) }
    var solved by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var msg by remember { mutableStateOf("") }
    var highlights by remember { mutableStateOf<List<SquareHighlight>>(emptyList()) }
    val ex = MENTAL_CALC_EXERCISES[idx % MENTAL_CALC_EXERCISES.size]
    val pos = remember(ex.fen) { Position.fromFen(ex.fen).getOrDefault(Position.INITIAL) }

    HairlineCard(modifier = Modifier.padding(bottom = 10.dp), accentBorder = palette.accent.copy(alpha = 0.45f)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mental Calculation Ladder", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                Text("${idx + 1}/${MENTAL_CALC_EXERCISES.size} · Best $bestScore", style = ChessMeTypography.monoSmall, color = palette.accent)
            }
            Text(ex.sequenceText, style = ChessMeTypography.monoMedium, color = palette.accent)
            Text(ex.question, style = ChessMeTypography.bodySmall, color = palette.secondaryText)
        }
    }

    ChessBoard(
        position = pos,
        interactive = !solved,
        pieceSet = preferences.pieceSet,
        hatchedDarkSquares = preferences.hatchedDarkSquares,
        coordinatesMode = preferences.coordinatesMode,
        squareHighlights = highlights,
        onSquareTapped = { tapped ->
            if (solved) return@ChessBoard
            val ans = Square.fromAlgebraic(ex.answerSquare)!!
            if (tapped == ans) {
                solved = true
                score++
                journalRepo.recordVisionDrill("mental", score)
                highlights = listOf(SquareHighlight(ans, SquareHighlightKind.KEY_SQUARE))
                msg = "Correct! ${ex.explanation}"
                feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
            } else {
                highlights = listOf(SquareHighlight(tapped, SquareHighlightKind.WEAK_TARGET))
                msg = "Not ${tapped.toAlgebraic()} — replay the sequence slowly in your mind's eye!"
                feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
            }
        }
    )

    if (msg.isNotBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        HairlineCard { Text(msg, style = ChessMeTypography.bodySmall, color = palette.primaryText, modifier = Modifier.padding(12.dp)) }
    }

    Spacer(modifier = Modifier.height(10.dp))
    ChessMePrimaryButton(
        text = "Next mental puzzle →",
        enabled = solved,
        onClick = { idx++; solved = false; msg = ""; highlights = emptyList() },
        modifier = Modifier.padding(bottom = 18.dp)
    )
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
            Text("GM Placement Diagnostic", style = ChessMeTypography.headlineMedium, color = palette.primaryText, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        "Score: $correctCount / ${questions.size} · Est. ${est.estimatedElo} ± ${est.confidenceMargin} Elo",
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
                        "Recommended starting point: Tier ${est.recommendedTier} (${tierLabel(est.recommendedTier)}). All 6 Tiers remain open anytime, and your Learn hub Roadmap is now tuned to your level.",
                        style = ChessMeTypography.bodyMedium,
                        color = palette.secondaryText
                    )
                    ChessMePrimaryButton(
                        text = "Start Tier ${est.recommendedTier} Masterclasses →",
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
                            if (gotRight) "Correct!" else "Best move was $expectedSan",
                            style = ChessMeTypography.titleMedium,
                            color = if (gotRight) palette.positive else palette.negative
                        )
                        Text(q.explanation, style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            ChessMePrimaryButton(
                text = if (qIdx + 1 < questions.size) "Next position →" else "Calculate my Elo & Tier",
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
                            if (gotRight) "Correct — hidden concept unlocked" else "Missed — solution was $expectedSan",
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
 * 4. FRESH-POSITION SPACED CONCEPT RECALL (anti-"one-and-done" SM-2 engine)
 */
@Composable
fun FreshConceptReviewScreen(
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    revision: Long,
    onBack: () -> Unit,
    onOpenRepertoireDue: () -> Unit
) {
    val palette = LocalChessMePalette.current
    val allLessons = remember { contentRepo.getAllLessons() }
    val stats = remember(revision) { journalRepo.getUserStats(allLessons) }
    val dueLessons = remember(revision) {
        val ids = journalRepo.getDueConceptLessonIds()
        val matched = ids.mapNotNull { id -> allLessons.firstOrNull { it.id == id } }
        if (matched.isNotEmpty()) matched else allLessons.filter { it.tier == stats.recommendedTier }.take(3)
    }

    var lessonIdx by remember { mutableIntStateOf(0) }
    val lesson = dueLessons.getOrNull(lessonIdx)
    val freshPuzzle: PuzzleContent? = remember(lesson?.id) {
        lesson?.let {
            contentRepo.getFreshRecallPuzzles(it.motifTags, targetRating = stats.puzzleRating, limit = 1).firstOrNull()
        }
    }

    val freshStartPos = remember(freshPuzzle?.id) {
        freshPuzzle?.let { Position.fromFen(it.fen).getOrDefault(Position.INITIAL) } ?: Position.INITIAL
    }
    // Lichess puzzles play ply 0 as opponent's setup move, so the solver plays the opposite side
    val solverSide = freshStartPos.sideToMove.opposite
    var pos by remember(freshPuzzle?.id) { mutableStateOf(freshStartPos) }
    var moveStep by remember(freshPuzzle?.id) { mutableIntStateOf(0) }
    var lastMove by remember(freshPuzzle?.id) { mutableStateOf<Pair<Square, Square>?>(null) }
    var solved by remember(freshPuzzle?.id) { mutableStateOf(false) }
    var missedOnce by remember(freshPuzzle?.id) { mutableStateOf(false) }
    var statusMsg by remember(freshPuzzle?.id) { mutableStateOf("Fresh unseen position — apply the principle!") }

    // Lichess puzzles play move 0 (opponent setup) automatically
    LaunchedEffect(freshPuzzle?.id, moveStep) {
        val p = freshPuzzle ?: return@LaunchedEffect
        if (!solved && moveStep % 2 == 0 && moveStep < p.movesUci.size) {
            delay(360)
            val m = pos.findLegalUciMove(p.movesUci[moveStep])
            if (m != null) {
                pos = pos.makeMove(m)
                lastMove = m.from to m.to
                moveStep++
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
                Text("Spaced Concept Recall", style = ChessMeTypography.headlineMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Fresh unseen positions · SM-2 Mastery Ladder", style = ChessMeTypography.bodySmall, color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("${(lessonIdx + 1).coerceAtMost(dueLessons.size)}/${dueLessons.size}", style = ChessMeTypography.monoSmall, color = palette.accent)
        }

        if (lesson == null || freshPuzzle == null) {
            HairlineCard(modifier = Modifier.padding(top = 12.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("All concept recalls complete!", style = ChessMeTypography.headlineMedium, color = palette.primaryText)
                    Text("Your Mastery Ladder intervals have been pushed forward via SM-2.", style = ChessMeTypography.bodyMedium, color = palette.secondaryText)
                    ChessMePrimaryButton(text = "Drill due opening repertoire →", onClick = onOpenRepertoireDue)
                }
            }
        } else {
            HairlineCard(modifier = Modifier.padding(bottom = 10.dp), accentBorder = palette.accent.copy(alpha = 0.4f)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Concept: ${lesson.title}", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                    val trigger = lesson.masterclass?.triggers?.firstOrNull()
                    if (trigger != null) {
                        Text("Trigger: $trigger", style = ChessMeTypography.bodySmall, color = palette.accent)
                    }
                    Text(statusMsg, style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                }
            }

            ChessBoard(
                position = pos,
                flipped = solverSide == ChessColor.BLACK,
                interactive = !solved && moveStep % 2 == 1,
                allowedSide = solverSide,
                pieceSet = preferences.pieceSet,
                hatchedDarkSquares = preferences.hatchedDarkSquares,
                coordinatesMode = preferences.coordinatesMode,
                lastMove = lastMove,
                onMoveAttempt = { move ->
                    val expected = freshPuzzle.movesUci.getOrNull(moveStep)
                    val afterMove = pos.makeMove(move)
                    val isImmediateMate = afterMove.isInCheck(afterMove.sideToMove) && afterMove.legalMoves().isEmpty()
                    if (move.toUci() == expected || isImmediateMate) {
                        pos = afterMove
                        lastMove = move.from to move.to
                        moveStep++
                        feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                        if (isImmediateMate || moveStep >= freshPuzzle.movesUci.size) {
                            solved = true
                            journalRepo.recordConceptRecall(lesson.id, passed = !missedOnce)
                            statusMsg = if (!missedOnce) "Retained! Mastery Ladder upgraded and rescheduled." else "Solved! Kept on short SM-2 interval so it sticks."
                        }
                    } else {
                        missedOnce = true
                        statusMsg = "Not quite — pause and check Checks, Captures, and Threats!"
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                    }
                }
            )

            Spacer(modifier = Modifier.height(12.dp))
            ChessMePrimaryButton(
                text = if (lessonIdx + 1 < dueLessons.size) "Next due concept →" else "Finish recall session",
                enabled = solved,
                onClick = { lessonIdx++ },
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
                Text("Repeat fixed sets faster each cycle to build instant instinct", style = ChessMeTypography.bodySmall, color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    limit = activeSet.count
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

            if (finished || p == null) {
                val acc = if (puzzles.isEmpty()) 100 else (cleanCount * 100) / puzzles.size
                HairlineCard(accentBorder = palette.accent, modifier = Modifier.padding(top = 12.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Woodpecker cycle complete!", style = ChessMeTypography.headlineMedium, color = palette.primaryText)
                        Text("Time: ${elapsedSec}s · Accuracy: $acc% ($cleanCount/${puzzles.size})", style = ChessMeTypography.monoMedium, color = palette.accent)
                        Text("Repeat this exact set in 2–3 days and try to cut your time in half!", style = ChessMeTypography.bodySmall, color = palette.secondaryText)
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
                        if (move.toUci() == expected || isImmediateMate) {
                            pos = afterMove
                            lastMove = move.from to move.to
                            moveStep++
                            feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                            if (isImmediateMate || moveStep >= p.movesUci.size) {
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

/**
 * 6. ADAPTIVE DAILY 15-MINUTE GM WORKOUT (Zero decision fatigue)
 */
@Composable
fun DailyWorkoutScreen(
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    revision: Long,
    onBack: () -> Unit,
    onOpenVisionGym: () -> Unit,
    onOpenConceptRecall: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenOpeningCourse: (String) -> Unit
) {
    val palette = LocalChessMePalette.current
    val allLessons = remember { contentRepo.getAllLessons() }
    val progress = remember(revision) { journalRepo.getLessonProgressMap() }
    val stats = remember(revision) { journalRepo.getUserStats(allLessons) }
    val dueConcepts = remember(revision) { journalRepo.getDueConceptLessonIds().size }
    val nextLesson = remember(allLessons, progress, stats) {
        allLessons.firstOrNull { it.tier == stats.recommendedTier && progress[it.id]?.mastered != true }
            ?: allLessons.firstOrNull { progress[it.id]?.mastered != true }
            ?: allLessons.first()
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
                Text("Today's 15-min GM Workout", style = ChessMeTypography.headlineMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Balanced daily habit for steady rating growth", style = ChessMeTypography.bodySmall, color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        WorkoutStepCard(
            stepNumber = "1",
            duration = "2 min",
            title = "Board Vision & Threat Warmup",
            subtitle = "Wake up your blunder scanner and coordinate sight before calculating.",
            actionLabel = "Warm up →",
            onClick = onOpenVisionGym
        )
        WorkoutStepCard(
            stepNumber = "2",
            duration = "4 min",
            title = if (dueConcepts > 0) "Fresh Spaced Recall ($dueConcepts due)" else "Fresh Concept Recall",
            subtitle = "Prove old concepts in brand-new positions so nothing ever fades.",
            actionLabel = "Recall →",
            onClick = onOpenConceptRecall
        )
        WorkoutStepCard(
            stepNumber = "3",
            duration = "6 min",
            title = "Next Masterclass: ${nextLesson.title}",
            subtitle = "Tier ${nextLesson.tier} · Deep 5-stage walkthrough, drills, and verified sparring.",
            actionLabel = "Study →",
            onClick = { onOpenLesson(nextLesson.id) }
        )
        WorkoutStepCard(
            stepNumber = "4",
            duration = "3 min",
            title = "Opening Blueprint: London System",
            subtitle = "Step through a GM opening chapter so your first 10 moves feel effortless.",
            actionLabel = "Open →",
            onClick = { onOpenOpeningCourse("london_system") }
        )
    }
}

@Composable
private fun WorkoutStepCard(
    stepNumber: String,
    duration: String,
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    val palette = LocalChessMePalette.current
    HairlineCard(modifier = Modifier.padding(bottom = 10.dp), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(ChessMeRadii.control)
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(stepNumber, style = ChessMeTypography.monoMedium, color = palette.accent)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("$duration · $title", style = ChessMeTypography.titleMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = ChessMeTypography.bodySmall, color = palette.secondaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(actionLabel, style = ChessMeTypography.labelMedium, color = palette.accent, maxLines = 1, softWrap = false)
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
