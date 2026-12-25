package com.chessme.feature.analyze

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chessme.core.chess.CastlingRights
import com.chessme.core.chess.ChessGame
import com.chessme.core.chess.Color as ChessColor
import com.chessme.core.chess.PgnCodec
import com.chessme.core.chess.Piece
import com.chessme.core.chess.PieceType
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec
import com.chessme.core.chess.Square
import com.chessme.core.coach.ArrowKind
import com.chessme.core.coach.BoardArrow
import com.chessme.core.coach.CoachPvCandidate
import com.chessme.core.coach.GameReviewEngine
import com.chessme.core.coach.GameReviewReport
import com.chessme.core.coach.MoveAnalysisReport
import com.chessme.core.coach.WinProbabilityModel
import com.chessme.core.database.AppPreferences
import com.chessme.core.database.ContentDatabaseRepository
import com.chessme.core.database.SavedGameRecord
import com.chessme.core.database.UserJournalRepository
import com.chessme.core.designsystem.board.ChessBoard
import com.chessme.core.designsystem.board.ChessPieceVectorRenderer.drawableResFor
import com.chessme.core.designsystem.board.SquareBadge
import com.chessme.core.designsystem.components.AlgebraicMoveKeycap
import com.chessme.core.designsystem.components.ChessMeIconButton
import com.chessme.core.designsystem.components.ChessMePrimaryButton
import com.chessme.core.designsystem.components.ChessMeSecondaryButton
import com.chessme.core.designsystem.components.ChessMeSegmentedControl
import com.chessme.core.designsystem.components.HairlineCard
import com.chessme.core.designsystem.components.HairlineDivider
import com.chessme.core.designsystem.components.MoveClassificationLabel
import com.chessme.core.designsystem.media.BoardFeedbackController
import com.chessme.core.designsystem.media.BoardSoundEvent
import com.chessme.core.designsystem.media.OfflineCoachTts
import com.chessme.core.designsystem.theme.ChessMeRadii
import com.chessme.core.designsystem.theme.ChessMeTypography
import com.chessme.core.designsystem.theme.LocalChessMePalette
import com.chessme.core.engine.EngineAnalysis
import com.chessme.core.engine.EngineSearchConfig
import com.chessme.core.engine.EvalScore
import com.chessme.core.engine.UciEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

@Composable
fun AnalyzeHubScreen(
    journalRepo: UserJournalRepository,
    revision: Long,
    onOpenGameReview: (Long) -> Unit,
    onOpenSandbox: (String) -> Unit,
    onOpenBoardEditor: () -> Unit
) {
    val palette = LocalChessMePalette.current
    val games = remember(revision) { journalRepo.getSavedGames(50) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var gamePendingDelete by remember { mutableStateOf<SavedGameRecord?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Analyze", style = ChessMeTypography.headlineLarge, color = palette.primaryText)
            Text("Multi-PV local", style = ChessMeTypography.monoSmall, color = palette.mutedText)
        }
        HairlineDivider()
        Spacer(modifier = Modifier.height(14.dp))

        // Quick tools row
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChessMeSecondaryButton(
                text = "Sandbox",
                leadingIcon = Icons.Outlined.Science,
                onClick = { onOpenSandbox(Position.INITIAL_FEN) },
                modifier = Modifier.weight(1f)
            )
            ChessMeSecondaryButton(
                text = "Editor",
                leadingIcon = Icons.Outlined.Edit,
                onClick = onOpenBoardEditor,
                modifier = Modifier.weight(1f)
            )
            ChessMeSecondaryButton(
                text = "Import",
                leadingIcon = Icons.Outlined.UploadFile,
                onClick = { showImportDialog = true },
                modifier = Modifier.weight(0.95f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Saved games", style = ChessMeTypography.sectionTitle, color = palette.primaryText)
            Text(
                "${games.size} ${if (games.size == 1) "game" else "games"}",
                style = ChessMeTypography.monoSmall,
                color = palette.mutedText
            )
        }

        if (games.isEmpty()) {
            HairlineCard {
                Text(
                    "Finish a bot or pass-and-play game, or import a PGN to run an offline coach review.",
                    style = ChessMeTypography.bodyMedium,
                    color = palette.secondaryText,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(games, key = { it.id }) { g ->
                    HairlineCard(onClick = { onOpenGameReview(g.id) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    "${g.whiteName} vs. ${g.blackName}",
                                    style = ChessMeTypography.titleMedium,
                                    color = palette.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "${g.openingName} · ${g.result}",
                                    style = ChessMeTypography.bodySmall,
                                    color = palette.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Column(horizontalAlignment = Alignment.End) {
                                    if (g.whiteAccuracy != null) {
                                        Text(
                                            "%.1f%%".format(g.whiteAccuracy),
                                            style = ChessMeTypography.monoMedium,
                                            color = palette.accent
                                        )
                                    }
                                    Text("Review →", style = ChessMeTypography.bodySmall, color = palette.accent, maxLines = 1, softWrap = false)
                                }
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                                        .clip(ChessMeRadii.tag)
                                        .clickable(role = Role.Button) { gamePendingDelete = g },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete game",
                                        tint = palette.mutedText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingDelete = gamePendingDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { gamePendingDelete = null },
            title = { Text("Delete saved game", style = ChessMeTypography.headlineMedium) },
            text = {
                Text(
                    "Remove ${pendingDelete.whiteName} vs. ${pendingDelete.blackName} from your local journal?",
                    style = ChessMeTypography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    journalRepo.deleteSavedGame(pendingDelete.id)
                    gamePendingDelete = null
                }) { Text("Delete", color = palette.negative) }
            },
            dismissButton = {
                TextButton(onClick = { gamePendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import PGN or FEN", style = ChessMeTypography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = importText,
                        onValueChange = {
                            importText = it
                            importError = null
                        },
                        placeholder = { Text("Paste PGN moves or a FEN string", style = ChessMeTypography.bodySmall) },
                        minLines = 4,
                        maxLines = 7,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (importError != null) {
                        Text(importError!!, style = ChessMeTypography.bodySmall, color = palette.negative)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = importText.trim()
                    if (trimmed.isEmpty()) {
                        importError = "Paste a PGN or FEN first"
                        return@TextButton
                    }
                    val fenParsed = Position.fromFen(trimmed)
                    if (fenParsed.isSuccess) {
                        showImportDialog = false
                        onOpenSandbox(trimmed)
                    } else {
                        val pgnParsed = PgnCodec.parse(trimmed)
                        if (pgnParsed.isSuccess && pgnParsed.getOrThrow().moves.isNotEmpty()) {
                            val parsed = pgnParsed.getOrThrow()
                            val id = journalRepo.saveGame(
                                SavedGameRecord(
                                    createdAtMillis = System.currentTimeMillis(),
                                    whiteName = parsed.headers["White"] ?: "White",
                                    blackName = parsed.headers["Black"] ?: "Black",
                                    result = parsed.result,
                                    mode = "IMPORTED",
                                    openingName = parsed.headers["Opening"] ?: "Imported PGN",
                                    pgn = trimmed
                                )
                            )
                            showImportDialog = false
                            onOpenGameReview(id)
                        } else {
                            importError = "Could not parse as valid FEN or PGN"
                        }
                    }
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Matches Stitch "Post-Game Coach Review" screen pixel-for-pixel:
 * Unclipped 24dp vertical Eval Bar, Area Eval Graph, Coach "Why" card, Show Best Line, Listen TTS, and Retry Mistakes drill!
 */
@Composable
fun GameReviewScreen(
    gameId: Long,
    engine: UciEngine,
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    tts: OfflineCoachTts,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit = {}
) {
    val palette = LocalChessMePalette.current
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val json = remember { Json { ignoreUnknownKeys = true } }

    val savedGame = remember(gameId) { journalRepo.getSavedGameById(gameId) ?: journalRepo.getSavedGames(1).firstOrNull() }
    val parsedPgn = remember(savedGame?.pgn) {
        savedGame?.let { PgnCodec.parse(it.pgn).getOrNull() }
    }

    var report by remember(gameId) {
        mutableStateOf(
            savedGame?.reviewJson?.let { runCatching { json.decodeFromString<GameReviewReport>(it) }.getOrNull() }
        )
    }
    var reviewProgress by remember(gameId) { mutableStateOf(0f) }
    var reviewRunning by remember(gameId) { mutableStateOf(false) }

    var currentPly by remember(gameId) { mutableIntStateOf(0) }
    var autoPlaying by remember(gameId) { mutableStateOf(false) }
    var showingBestLine by remember(gameId) { mutableStateOf(false) }
    var bestLinePreviewPos by remember(gameId) { mutableStateOf<Position?>(null) }
    var flipped by remember(gameId, savedGame?.blackName, preferences.profileName) {
        mutableStateOf(
            savedGame != null &&
                savedGame.blackName.equals(preferences.profileName, ignoreCase = true) &&
                !savedGame.whiteName.equals(preferences.profileName, ignoreCase = true)
        )
    }
    var copiedPgnBanner by remember(gameId) { mutableStateOf(false) }

    // Interactive "Retry Mistakes" drill state (keyed on gameId)
    var retryMistakesMode by remember(gameId) { mutableStateOf(false) }
    var retryIdx by remember(gameId) { mutableIntStateOf(0) }
    var retryMissesOnCurrent by remember(gameId) { mutableIntStateOf(0) }
    var retryFeedback by remember(gameId) { mutableStateOf<String?>(null) }

    val notationListState = rememberLazyListState()

    DisposableEffect(Unit) {
        onDispose { tts.stop() }
    }

    LaunchedEffect(copiedPgnBanner) {
        if (copiedPgnBanner) {
            delay(1600)
            copiedPgnBanner = false
        }
    }

    LaunchedEffect(currentPly) {
        if (currentPly > 0) {
            notationListState.animateScrollToItem((currentPly - 1).coerceAtLeast(0))
        }
    }

    // Automatically run offline Stockfish 19 Game Review if not cached yet (including ECO BOOK detection)
    LaunchedEffect(gameId, parsedPgn) {
        if (report != null || parsedPgn == null || savedGame == null) return@LaunchedEffect
        reviewRunning = true
        val bookByPosKey = HashMap<String, String>()
        var tmpPos = parsedPgn.initialPosition
        val sanAccum = ArrayList<String>(16)
        for (idx in 0 until minOf(16, parsedPgn.moves.size)) {
            val node = parsedPgn.moves[idx]
            tmpPos = tmpPos.makeMove(node.move)
            sanAccum.add(node.san)
            val eco = contentRepo.identifyOpeningByMoveList(sanAccum)
            if (eco != null && eco.plyCount == sanAccum.size) {
                bookByPosKey[tmpPos.positionKey()] = "${eco.name} (${eco.eco})"
            }
        }
        val reviewer = GameReviewEngine()
        val res = reviewer.reviewGame(
            initialPosition = parsedPgn.initialPosition,
            moves = parsedPgn.moves,
            openingLookup = { posKey -> bookByPosKey[posKey] },
            evaluatePosition = { fen ->
                val pos = Position.fromFen(fen).getOrDefault(Position.INITIAL)
                val analysis = engine.analyzeOnce(
                    fen,
                    EngineSearchConfig(multiPv = 2, depth = 10, moveTimeMs = 120L)
                )
                analysis.lines.map { line ->
                    val whiteCp = line.score.toWhiteCp(pos.sideToMove)
                    val mateWhite = (line.score.toWhitePov(pos.sideToMove) as? EvalScore.Mate)?.moves
                    CoachPvCandidate(line.pvUci, whiteCp, mateWhite)
                }
            },
            onProgress = { idx, total ->
                reviewProgress = if (total == 0) 1f else idx.toFloat() / total.toFloat()
            }
        )
        report = res
        reviewRunning = false
        currentPly = res.mistakePlies.firstOrNull() ?: res.moves.size
        journalRepo.saveGame(
            savedGame.copy(
                whiteAccuracy = res.whiteAccuracy,
                blackAccuracy = res.blackAccuracy,
                reviewJson = json.encodeToString(GameReviewReport.serializer(), res)
            )
        )
    }

    // Auto playback stepper
    LaunchedEffect(autoPlaying, currentPly, report) {
        val total = report?.moves?.size ?: parsedPgn?.moves?.size ?: 0
        if (!autoPlaying) return@LaunchedEffect
        if (currentPly >= total) {
            autoPlaying = false
            return@LaunchedEffect
        }
        delay(850)
        currentPly++
    }

    val moveReport: MoveAnalysisReport? = report?.moves?.getOrNull(currentPly - 1)
    val retryableMistakes = remember(report) {
        report?.mistakePlies.orEmpty().filter { ply ->
            report?.moves?.getOrNull(ply - 1)?.bestMoveUci != null
        }
    }

    // Best-line playback driven by LaunchedEffect so scrubbing/closing cancels cleanly with zero flicker
    LaunchedEffect(showingBestLine, currentPly, moveReport?.fenBefore) {
        if (!showingBestLine || moveReport == null || moveReport.bestLineSan.isEmpty()) {
            bestLinePreviewPos = null
            return@LaunchedEffect
        }
        var p = Position.fromFen(moveReport.fenBefore).getOrDefault(Position.INITIAL)
        bestLinePreviewPos = p
        for (san in moveReport.bestLineSan.take(4)) {
            delay(650)
            val m = SanCodec.parseSan(p, san) ?: break
            p = p.makeMove(m)
            bestLinePreviewPos = p
        }
    }
    val displayPos: Position = remember(bestLinePreviewPos, currentPly, parsedPgn, retryMistakesMode, moveReport) {
        when {
            bestLinePreviewPos != null -> bestLinePreviewPos!!
            retryMistakesMode && moveReport != null ->
                Position.fromFen(moveReport.fenBefore).getOrDefault(Position.INITIAL)
            moveReport != null -> Position.fromFen(moveReport.fenAfter).getOrDefault(Position.INITIAL)
            parsedPgn != null -> {
                var p = parsedPgn.initialPosition
                for (i in 0 until currentPly.coerceAtMost(parsedPgn.moves.size)) {
                    p = p.makeMove(parsedPgn.moves[i].move)
                }
                p
            }
            else -> Position.INITIAL
        }
    }

    val currentWhiteCp = moveReport?.evalAfterWhiteCp ?: report?.evalGraphWhiteCp?.firstOrNull() ?: 20
    val evalLabel = remember(currentWhiteCp, moveReport?.mateAfterWhitePov) {
        val mate = moveReport?.mateAfterWhitePov
        when {
            mate != null -> if (mate > 0) "M$mate" else "-M${-mate}"
            else -> {
                val p = currentWhiteCp / 100.0
                if (currentWhiteCp >= 0) "+%.1f".format(p) else "%.1f".format(p)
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
        // Top bar matching Stitch Post-Game Coach Review
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChessMeIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    onClick = {
                        tts.stop()
                        onBack()
                    }
                )
                Text(
                    "Game review",
                    style = ChessMeTypography.headlineMedium,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                ChessMeIconButton(
                    icon = Icons.Outlined.Flip,
                    contentDescription = "Flip board",
                    selected = flipped,
                    onClick = { flipped = !flipped }
                )
                ChessMeIconButton(
                    icon = Icons.Outlined.ContentCopy,
                    contentDescription = "Copy PGN",
                    selected = copiedPgnBanner,
                    onClick = {
                        savedGame?.pgn?.let {
                            clipboard.setText(AnnotatedString(it))
                            copiedPgnBanner = true
                        }
                    }
                )

                if (retryableMistakes.isNotEmpty()) {
                    ChessMeSecondaryButton(
                        text = if (retryMistakesMode) "Exit retry" else "Retry ${retryableMistakes.size}",
                        selected = retryMistakesMode,
                        onClick = {
                            autoPlaying = false
                            showingBestLine = false
                            bestLinePreviewPos = null
                            retryMistakesMode = !retryMistakesMode
                            if (retryMistakesMode) {
                                retryIdx = 0
                                retryMissesOnCurrent = 0
                                currentPly = retryableMistakes.first()
                                retryFeedback = "Find a stronger move than ${report?.moves?.getOrNull(currentPly - 1)?.san ?: ""}"
                            } else {
                                retryFeedback = null
                            }
                        },
                        modifier = Modifier.height(38.dp)
                    )
                }
            }
        }
        if (copiedPgnBanner) {
            Text("PGN copied to clipboard", style = ChessMeTypography.monoSmall, color = palette.accent, modifier = Modifier.padding(bottom = 4.dp))
        }

        if (reviewRunning) {
            HairlineCard(modifier = Modifier.padding(vertical = 8.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Analyzing with local Stockfish 19...", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                    LinearProgressIndicator(
                        progress = { reviewProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = palette.accent,
                        trackColor = palette.raisedSurface
                    )
                }
            }
        }

        // Accuracy & Area Evaluation Graph card
        report?.let { rep ->
            HairlineCard(modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("White", style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                            Text("%.1f%%".format(rep.whiteAccuracy), style = ChessMeTypography.monoMedium, color = palette.primaryText)
                        }
                        Text("Est. ${rep.estimatedWhiteElo}", style = ChessMeTypography.monoSmall, color = palette.accent)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Black", style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                            Text("%.1f%%".format(rep.blackAccuracy), style = ChessMeTypography.monoMedium, color = palette.primaryText)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    EvalAreaGraph(
                        evalsWhiteCp = rep.evalGraphWhiteCp,
                        selectedPly = currentPly,
                        mistakePlies = rep.mistakePlies,
                        onSelectPly = { ply ->
                            autoPlaying = false
                            showingBestLine = false
                            bestLinePreviewPos = null
                            retryMistakesMode = false
                            retryFeedback = null
                            currentPly = ply
                        }
                    )
                }
            }
        }

        // Dynamic-height 32dp Vertical Eval Bar matched exactly to 8x8 ChessBoard width
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val evalBarWidth = 32.dp
            val gap = 8.dp
            val boardHeight = (maxWidth - evalBarWidth - gap).coerceAtLeast(180.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VerticalEvalBar(
                    whiteCp = currentWhiteCp,
                    label = evalLabel,
                    flipped = flipped,
                    modifier = Modifier
                        .width(evalBarWidth)
                        .height(boardHeight)
                )
                val squareBadge = if (!retryMistakesMode && bestLinePreviewPos == null && moveReport != null) {
                    val playedMove = Position.fromFen(moveReport.fenBefore).getOrNull()?.findLegalUciMove(moveReport.uci)
                    playedMove?.let { SquareBadge(it.to, moveReport.classification) }
                } else null

                ChessBoard(
                    position = displayPos,
                    flipped = flipped,
                    interactive = retryMistakesMode && moveReport != null,
                    pieceSet = preferences.pieceSet,
                    hatchedDarkSquares = preferences.hatchedDarkSquares,
                    coordinatesMode = preferences.coordinatesMode,
                    lastMove = if (bestLinePreviewPos == null && !retryMistakesMode && moveReport != null) {
                        Position.fromFen(moveReport.fenBefore).getOrNull()?.findLegalUciMove(moveReport.uci)?.let { it.from to it.to }
                    } else null,
                    arrows = if (retryMistakesMode || bestLinePreviewPos != null) emptyList() else moveReport?.arrows.orEmpty(),
                    squareBadge = squareBadge,
                    modifier = Modifier.weight(1f),
                    onMoveAttempt = { move ->
                        if (retryMistakesMode && moveReport != null) {
                            val best = moveReport.bestMoveUci
                            val afterMove = displayPos.makeMove(move)
                            val isImmediateMate = afterMove.isInCheck(afterMove.sideToMove) && afterMove.legalMoves().isEmpty()
                            if (move.toUci() == best || isImmediateMate) {
                                feedback.play(BoardSoundEvent.CHECK, preferences.soundEnabled, preferences.hapticsEnabled)
                                retryMissesOnCurrent = 0
                                if (retryIdx + 1 < retryableMistakes.size) {
                                    retryIdx++
                                    currentPly = retryableMistakes[retryIdx]
                                    retryFeedback = "Found ${moveReport.bestMoveSan} — next mistake loaded"
                                } else {
                                    retryMistakesMode = false
                                    retryFeedback = "All mistakes retried cleanly"
                                }
                            } else {
                                feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                                retryMissesOnCurrent++
                                retryFeedback = if (retryMissesOnCurrent == 1) {
                                    "Not quite — check forcing threats or safer squares and try once more"
                                } else {
                                    "Hint: try ${moveReport.bestMoveSan ?: "a safer move"} instead"
                                }
                            }
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Coach "Why" Explanation Card
        HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (retryFeedback != null) {
                    Text(
                        text = if (retryMistakesMode) "Retry mistake" else "Mistakes retried",
                        style = ChessMeTypography.titleMedium,
                        color = palette.accent
                    )
                    Text(retryFeedback!!, style = ChessMeTypography.bodyMedium, color = palette.primaryText)
                } else if (moveReport != null) {
                    val moveNumPrefix = "${(moveReport.ply - 1) / 2 + 1}${if ((moveReport.ply - 1) % 2 == 0) ". " else "... "}"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AlgebraicMoveKeycap(
                            notation = "$moveNumPrefix${moveReport.san}${if (moveReport.classification.isMistakeOrWorse) moveReport.classification.symbol else ""}",
                            highlighted = true
                        )
                        MoveClassificationLabel(moveReport.classification)
                        Text(evalLabel, style = ChessMeTypography.monoSmall, color = palette.mutedText)
                    }
                    Text(moveReport.explanation, style = ChessMeTypography.bodyMedium, color = palette.secondaryText)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (moveReport.bestLineSan.isNotEmpty()) {
                            ChessMeSecondaryButton(
                                text = if (showingBestLine) "Back to game" else "Show best line",
                                leadingIcon = Icons.Outlined.Route,
                                selected = showingBestLine,
                                onClick = {
                                    autoPlaying = false
                                    showingBestLine = !showingBestLine
                                },
                                modifier = Modifier.height(38.dp)
                            )
                        }
                        ChessMeSecondaryButton(
                            text = "Listen",
                            leadingIcon = Icons.AutoMirrored.Outlined.VolumeUp,
                            enabled = preferences.ttsEnabled,
                            onClick = { if (preferences.ttsEnabled) tts.speak(moveReport.spokenExplanation) },
                            modifier = Modifier.height(38.dp)
                        )
                    }
                } else {
                    Text("Starting position", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                    Text("Use the playback controls below or tap any point on the eval graph to inspect moves.", style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                }
            }
        }

        // Bottom notation strip + playback controls
        val moves = parsedPgn?.moves.orEmpty()
        HairlineCard(modifier = Modifier.padding(bottom = 16.dp)) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(state = notationListState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(moves.size) { i ->
                        val ply = i + 1
                        val repMove = report?.moves?.getOrNull(i)
                        val num = if (i % 2 == 0) "${i / 2 + 1}. " else ""
                        AlgebraicMoveKeycap(
                            notation = "$num${moves[i].san}",
                            highlighted = currentPly == ply,
                            accentBorder = if (repMove?.classification?.isMistakeOrWorse == true) palette.negative.copy(alpha = 0.65f) else null,
                            onClick = {
                                autoPlaying = false
                                bestLinePreviewPos = null
                                showingBestLine = false
                                retryMistakesMode = false
                                retryFeedback = null
                                currentPly = ply
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlaybackBtn(Icons.Outlined.FastRewind, "Start", Modifier.weight(1f)) {
                        autoPlaying = false; showingBestLine = false; bestLinePreviewPos = null; retryMistakesMode = false; retryFeedback = null; currentPly = 0
                    }
                    PlaybackBtn(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Prev", Modifier.weight(1f)) {
                        autoPlaying = false; showingBestLine = false; bestLinePreviewPos = null; retryMistakesMode = false; retryFeedback = null; currentPly = (currentPly - 1).coerceAtLeast(0)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1.2f)
                            .height(40.dp)
                            .clip(ChessMeRadii.control)
                            .background(palette.primaryButtonBg)
                            .clickable(role = Role.Button) {
                                showingBestLine = false
                                retryMistakesMode = false
                                retryFeedback = null
                                autoPlaying = !autoPlaying
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (autoPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (autoPlaying) "Pause" else "Play",
                            tint = palette.primaryButtonFg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    PlaybackBtn(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next", Modifier.weight(1f)) {
                        autoPlaying = false; showingBestLine = false; bestLinePreviewPos = null; retryMistakesMode = false; retryFeedback = null; currentPly = (currentPly + 1).coerceAtMost(moves.size)
                    }
                    PlaybackBtn(Icons.Outlined.FastForward, "End", Modifier.weight(1f)) {
                        autoPlaying = false; showingBestLine = false; bestLinePreviewPos = null; retryMistakesMode = false; retryFeedback = null; currentPly = moves.size
                    }
                }
            }
        }

        // Game-Review -> GM Academy Prescription Loop
        val prescribedLessons = remember(report) {
            val rep = report ?: return@remember emptyList<Pair<String, String>>()
            val badMoves = rep.moves.filter { it.classification.isMistakeOrWorse }
            if (badMoves.isEmpty()) return@remember emptyList<Pair<String, String>>()
            val recs = LinkedHashMap<String, String>()
            for (m in badMoves) {
                val motifsUpper = m.motifs.joinToString(" ") { it.name.uppercase() }
                val expLower = m.explanation.lowercase()
                when {
                    "FORK" in motifsUpper || "fork" in expLower ->
                        recs.putIfAbsent("t1_05", "The Fork: Geometry of Double Attacks")
                    "PIN" in motifsUpper || "SKEWER" in motifsUpper || "pin" in expLower ->
                        recs.putIfAbsent("t1_06", "Pins & Skewers (PP on the PP)")
                    "BACK_RANK" in motifsUpper || "back rank" in expLower || "checkmate" in expLower ->
                        recs.putIfAbsent("t1_08", "Back-Rank Weakness & Creating Luft")
                    "HANGING" in motifsUpper || "undefended" in expLower || "free" in expLower ->
                        recs.putIfAbsent("t1_01", "The Blunder-Check Routine & Curing Hope Chess")
                    m.ply <= 14 ->
                        recs.putIfAbsent("t1_02", "The Three Golden Opening Laws & Tempo")
                    m.ply >= 46 ->
                        recs.putIfAbsent("t2_09", "King Activity, Opposition & Key Squares")
                    else ->
                        recs.putIfAbsent("t2_01", "The CCT Calculation Method")
                }
                if (recs.size >= 3) break
            }
            recs.entries.map { it.key to it.value }
        }
        if (prescribedLessons.isNotEmpty()) {
            HairlineCard(
                modifier = Modifier.padding(bottom = 16.dp),
                accentBorder = palette.accent.copy(alpha = 0.4f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Recommended GM Academy study", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                    Text(
                        "Based on the mistakes detected in this game, study these targeted Masterclasses:",
                        style = ChessMeTypography.bodySmall,
                        color = palette.secondaryText
                    )
                    prescribedLessons.forEach { (lessonId, title) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ChessMeRadii.control)
                                .background(palette.raisedSurface)
                                .border(1.dp, palette.hairline, ChessMeRadii.control)
                                .clickable(role = Role.Button) { onOpenLesson(lessonId) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = title,
                                style = ChessMeTypography.labelMedium,
                                color = palette.primaryText,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("Study →", style = ChessMeTypography.monoSmall, color = palette.accent, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalChessMePalette.current
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(ChessMeRadii.control)
            .background(palette.raisedSurface)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = palette.primaryText, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun VerticalEvalBar(
    whiteCp: Int,
    label: String,
    modifier: Modifier = Modifier,
    flipped: Boolean = false
) {
    val palette = LocalChessMePalette.current
    val whiteFraction = (WinProbabilityModel.winPercentFromWhiteCp(whiteCp) / 100.0).toFloat().coerceIn(0.05f, 0.95f)
    val compactLabel = remember(label) {
        if (label.length > 4 && !label.contains("M")) {
            val v = label.toDoubleOrNull()
            if (v != null && kotlin.math.abs(v) >= 10.0) {
                if (v >= 0) "+${v.toInt()}" else "${v.toInt()}"
            } else label
        } else label
    }
    val whiteOnTop = flipped
    val labelAlign = when {
        whiteCp >= 0 && whiteOnTop -> Alignment.TopCenter
        whiteCp >= 0 -> Alignment.BottomCenter
        whiteOnTop -> Alignment.BottomCenter
        else -> Alignment.TopCenter
    }
    Box(
        modifier = modifier
            .clip(ChessMeRadii.tag)
            .background(palette.evalBarDark)
            .border(1.dp, palette.hairline, ChessMeRadii.tag)
            .semantics { contentDescription = "Evaluation $label" }
    ) {
        Box(
            modifier = Modifier
                .align(if (whiteOnTop) Alignment.TopCenter else Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(whiteFraction)
                .background(palette.evalBarLight)
        )
        Text(
            text = compactLabel,
            style = ChessMeTypography.monoSmall.copy(fontSize = 11.sp),
            color = if (whiteCp >= 0) palette.onEvalBarLight else palette.onEvalBarDark,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(labelAlign)
                .padding(vertical = 4.dp, horizontal = 1.dp)
        )
    }
}

@Composable
private fun EvalAreaGraph(
    evalsWhiteCp: List<Int>,
    selectedPly: Int,
    mistakePlies: List<Int>,
    onSelectPly: (Int) -> Unit
) {
    val palette = LocalChessMePalette.current
    if (evalsWhiteCp.size < 2) return
    val mistakeSet = remember(mistakePlies) { mistakePlies.toSet() }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(ChessMeRadii.tag)
            .background(palette.raisedSurface.copy(alpha = 0.65f))
            .semantics { contentDescription = "Game evaluation graph, ply $selectedPly of ${evalsWhiteCp.lastIndex}" }
            .pointerInput(evalsWhiteCp.size) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val ply = (ratio * (evalsWhiteCp.size - 1)).toInt()
                    onSelectPly(ply)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val stepX = w / (evalsWhiteCp.size - 1).coerceAtLeast(1)

        // 0.0 midline
        drawLine(palette.hairline, Offset(0f, midY), Offset(w, midY), strokeWidth = 1.5f)

        val linePath = Path()
        val fillPath = Path()
        fillPath.moveTo(0f, h)

        evalsWhiteCp.forEachIndexed { i, cp ->
            val wp = (WinProbabilityModel.winPercentFromWhiteCp(cp) / 100.0).toFloat()
            val x = i * stepX
            val y = h * (1f - wp)
            if (i == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
            fillPath.lineTo(x, y)
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(fillPath, color = palette.accent.copy(alpha = 0.16f))
        drawPath(linePath, color = palette.accent, style = Stroke(width = 2.5f, cap = StrokeCap.Round))

        // Turning point dots for mistakes
        for (mPly in mistakeSet) {
            if (mPly in evalsWhiteCp.indices) {
                val wp = (WinProbabilityModel.winPercentFromWhiteCp(evalsWhiteCp[mPly]) / 100.0).toFloat()
                drawCircle(color = palette.negative, radius = 4.5f, center = Offset(mPly * stepX, h * (1f - wp)))
            }
        }

        // Active scrubber line
        val selX = selectedPly.coerceIn(0, evalsWhiteCp.lastIndex) * stepX
        drawLine(palette.primaryText.copy(alpha = 0.45f), Offset(selX, 0f), Offset(selX, h), strokeWidth = 2f)
    }
}

/**
 * Free Analysis Sandbox with Live Multi-PV Top-3 Stockfish Lines + ECO Transposition Recognition.
 */
@Composable
fun AnalysisSandboxScreen(
    initialFen: String,
    engine: UciEngine,
    contentRepo: ContentDatabaseRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onOpenBoardEditor: () -> Unit
) {
    val palette = LocalChessMePalette.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val startPos = remember(initialFen) { Position.fromFen(initialFen).getOrDefault(Position.INITIAL) }
    var game by remember(initialFen) { mutableStateOf(ChessGame(startPos)) }
    var flipped by remember { mutableStateOf(false) }
    var analysis by remember { mutableStateOf<EngineAnalysis?>(null) }
    var copiedFen by remember { mutableStateOf(false) }

    LaunchedEffect(copiedFen) {
        if (copiedFen) {
            delay(1500)
            copiedFen = false
        }
    }

    val ecoMatch = remember(game.moves) {
        contentRepo.identifyOpeningByMoveList(game.moves.map { it.san })
    }

    LaunchedEffect(game.currentPosition.zobristHash) {
        analysis = null
        engine.analyzeStream(
            fen = game.currentPosition.toFen(),
            config = EngineSearchConfig(multiPv = 3, depth = 14, moveTimeMs = 1000L)
        ).collect { update ->
            analysis = update
        }
    }

    val pvArrows = remember(analysis, game.currentPosition) {
        val lines = analysis?.lines.orEmpty().take(2)
        lines.mapIndexedNotNull { idx, line ->
            val uci = line.pvUci.firstOrNull() ?: return@mapIndexedNotNull null
            val m = game.currentPosition.findLegalUciMove(uci) ?: return@mapIndexedNotNull null
            BoardArrow(m.from.index, m.to.index, if (idx == 0) ArrowKind.BEST_MOVE else ArrowKind.CANDIDATE)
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
            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text("Analysis board", style = ChessMeTypography.headlineMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        ecoMatch?.let { "${it.name} · ${it.eco}" } ?: engine.engineName,
                        style = ChessMeTypography.monoSmall,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                ChessMeIconButton(
                    icon = Icons.Outlined.Flip,
                    contentDescription = "Flip board",
                    selected = flipped,
                    onClick = { flipped = !flipped }
                )
                ChessMeIconButton(
                    icon = Icons.Outlined.Edit,
                    contentDescription = "Board editor",
                    onClick = onOpenBoardEditor
                )
            }
        }

        // Top-3 Multi-PV Stockfish engine lines strip
        HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val lines = analysis?.lines.orEmpty().take(3)
                if (lines.isEmpty()) {
                    Text("Calculating top 3 lines...", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                } else {
                    lines.forEach { line ->
                        val evalStr = line.score.formatWhitePov(game.currentPosition.sideToMove)
                        val sanPreview = remember(line.pvUci, game.currentPosition) {
                            var p = game.currentPosition
                            line.pvUci.take(5).mapNotNull { uci ->
                                val m = p.findLegalUciMove(uci) ?: return@mapNotNull null
                                val s = SanCodec.toSan(p, m)
                                p = p.makeMove(m)
                                s
                            }.joinToString(" ")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(evalStr, style = ChessMeTypography.monoMedium, color = palette.accent, modifier = Modifier.width(46.dp))
                            Text(sanPreview, style = ChessMeTypography.monoSmall, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        val whiteCp = analysis?.primaryLine?.score?.toWhiteCp(game.currentPosition.sideToMove) ?: 20
        val evalStr = analysis?.primaryLine?.score?.formatWhitePov(game.currentPosition.sideToMove) ?: "+0.2"

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val evalBarWidth = 32.dp
            val gap = 8.dp
            val boardHeight = (maxWidth - evalBarWidth - gap).coerceAtLeast(180.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VerticalEvalBar(
                    whiteCp = whiteCp,
                    label = evalStr,
                    flipped = flipped,
                    modifier = Modifier.width(evalBarWidth).height(boardHeight)
                )
                ChessBoard(
                    position = game.currentPosition,
                    flipped = flipped,
                    interactive = true,
                    pieceSet = preferences.pieceSet,
                    hatchedDarkSquares = preferences.hatchedDarkSquares,
                    coordinatesMode = preferences.coordinatesMode,
                    lastMove = game.moves.lastOrNull()?.let { it.move.from to it.move.to },
                    arrows = pvArrows,
                    modifier = Modifier.weight(1f),
                    onMoveAttempt = { move ->
                        game = game.playMove(move)
                        feedback.play(
                            if (move.isCapture) BoardSoundEvent.CAPTURE else BoardSoundEvent.MOVE,
                            preferences.soundEnabled,
                            preferences.hapticsEnabled
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChessMeSecondaryButton("Undo", onClick = { game = game.undo(1) }, enabled = game.moves.isNotEmpty(), modifier = Modifier.weight(1f))
            ChessMeSecondaryButton("Reset", onClick = { game = ChessGame(startPos) }, modifier = Modifier.weight(1f))
            ChessMeSecondaryButton(
                text = if (copiedFen) "Copied" else "Copy FEN",
                leadingIcon = Icons.Outlined.ContentCopy,
                selected = copiedFen,
                onClick = {
                    clipboard.setText(AnnotatedString(game.currentPosition.toFen()))
                    copiedFen = true
                },
                modifier = Modifier.weight(1.2f)
            )
        }
    }
}

/**
 * Visual Board Editor: tap any piece from palette, tap squares to place/remove, validate FEN, and analyze or play!
 */
@Composable
fun BoardEditorScreen(
    preferences: AppPreferences,
    onBack: () -> Unit,
    onAnalyzeFen: (String) -> Unit,
    onPlayFen: (String) -> Unit
) {
    val palette = LocalChessMePalette.current
    var boardMap by remember {
        mutableStateOf(
            Position.INITIAL.pieces().toMap()
        )
    }
    var selectedTool by remember { mutableStateOf<Piece?>(Piece.WHITE_QUEEN) } // null = eraser
    var sideToMove by remember { mutableStateOf(ChessColor.WHITE) }

    val builtPos = remember(boardMap, sideToMove) {
        val wkHome = boardMap[Square.fromAlgebraic("e1")!!] == Piece.WHITE_KING
        val bkHome = boardMap[Square.fromAlgebraic("e8")!!] == Piece.BLACK_KING
        var inferredCastling = CastlingRights.NONE
        if (wkHome && boardMap[Square.fromAlgebraic("h1")!!] == Piece.WHITE_ROOK) inferredCastling = inferredCastling or CastlingRights.WHITE_KINGSIDE
        if (wkHome && boardMap[Square.fromAlgebraic("a1")!!] == Piece.WHITE_ROOK) inferredCastling = inferredCastling or CastlingRights.WHITE_QUEENSIDE
        if (bkHome && boardMap[Square.fromAlgebraic("h8")!!] == Piece.BLACK_ROOK) inferredCastling = inferredCastling or CastlingRights.BLACK_KINGSIDE
        if (bkHome && boardMap[Square.fromAlgebraic("a8")!!] == Piece.BLACK_ROOK) inferredCastling = inferredCastling or CastlingRights.BLACK_QUEENSIDE
        Position.fromBoard(boardMap, sideToMove, inferredCastling)
    }
    val fenValidation = remember(builtPos) { Position.fromFen(builtPos.toFen()) }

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
                Text("Board editor", style = ChessMeTypography.headlineMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChessMeSecondaryButton("Start", onClick = { boardMap = Position.INITIAL.pieces().toMap() }, modifier = Modifier.height(38.dp))
                ChessMeSecondaryButton("Clear", onClick = {
                    boardMap = mapOf(Square.fromAlgebraic("e1")!! to Piece.WHITE_KING, Square.fromAlgebraic("e8")!! to Piece.BLACK_KING)
                }, modifier = Modifier.height(38.dp))
            }
        }

        ChessBoard(
            position = builtPos,
            interactive = true,
            pieceSet = preferences.pieceSet,
            hatchedDarkSquares = preferences.hatchedDarkSquares,
            coordinatesMode = preferences.coordinatesMode,
            onSquareTapped = { sq ->
                val mutable = boardMap.toMutableMap()
                val tool = selectedTool
                if (tool == null || mutable[sq] == tool) {
                    mutable.remove(sq)
                } else {
                    mutable[sq] = tool
                }
                boardMap = mutable
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Piece palette (White row + Black row + Eraser)
        HairlineCard(modifier = Modifier.padding(bottom = 10.dp)) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ChessColor.WHITE, ChessColor.BLACK).forEach { color ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PieceType.entries.forEach { pt ->
                            val piece = Piece.of(color, pt)
                            val active = selectedTool == piece
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(ChessMeRadii.control)
                                    .background(if (active) palette.accentSoft else palette.raisedSurface)
                                    .border(1.dp, if (active) palette.accent else palette.hairline, ChessMeRadii.control)
                                    .clickable { selectedTool = piece },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(drawableResFor(preferences.pieceSet, color, pt)),
                                    contentDescription = piece.name,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChessMeSecondaryButton(
                        text = "Eraser",
                        leadingIcon = Icons.Outlined.DeleteOutline,
                        selected = selectedTool == null,
                        onClick = { selectedTool = null },
                        modifier = Modifier.weight(1f)
                    )
                    ChessMeSegmentedControl(
                        options = listOf("White", "Black"),
                        selectedIndex = if (sideToMove == ChessColor.WHITE) 0 else 1,
                        onSelected = { sideToMove = if (it == 0) ChessColor.WHITE else ChessColor.BLACK },
                        modifier = Modifier.weight(2f)
                    )
                }
            }
        }

        if (fenValidation.isFailure) {
            Text(
                text = fenValidation.exceptionOrNull()?.message ?: "Invalid position",
                style = ChessMeTypography.bodySmall,
                color = palette.negative,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChessMePrimaryButton(
                text = "Analyze position",
                enabled = fenValidation.isSuccess,
                onClick = { onAnalyzeFen(builtPos.toFen()) },
                modifier = Modifier.weight(1.2f)
            )
            ChessMeSecondaryButton(
                text = "Play vs. bot",
                enabled = fenValidation.isSuccess,
                onClick = { onPlayFen(builtPos.toFen()) },
                modifier = Modifier.weight(1f).height(46.dp)
            )
        }
    }
}
