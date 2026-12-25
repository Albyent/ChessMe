package com.chessme.feature.play

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chessme.core.chess.ChessGame
import com.chessme.core.chess.Color as ChessColor
import com.chessme.core.chess.GameStatus
import com.chessme.core.chess.Move
import com.chessme.core.chess.PieceType
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec
import com.chessme.core.coach.ArrowKind
import com.chessme.core.coach.BoardArrow
import com.chessme.core.coach.CoachExplanationGenerator
import com.chessme.core.coach.MoveClassification
import com.chessme.core.coach.TacticalMotifDetector
import com.chessme.core.coach.WinProbabilityModel
import com.chessme.core.database.AppPreferences
import com.chessme.core.database.ContentDatabaseRepository
import com.chessme.core.database.SavedGameRecord
import com.chessme.core.database.UserJournalRepository
import com.chessme.core.designsystem.board.ChessBoard
import com.chessme.core.designsystem.board.ChessPieceVectorRenderer.drawableResFor
import com.chessme.core.designsystem.components.AlgebraicMoveKeycap
import com.chessme.core.designsystem.components.ChessMeIconButton
import com.chessme.core.designsystem.components.ChessMePrimaryButton
import com.chessme.core.designsystem.components.ChessMeSecondaryButton
import com.chessme.core.designsystem.components.ChessMeSegmentedControl
import com.chessme.core.designsystem.components.HairlineCard
import com.chessme.core.designsystem.components.HairlineDivider
import com.chessme.core.designsystem.components.PieceCrestBadge
import com.chessme.core.designsystem.media.BoardFeedbackController
import com.chessme.core.designsystem.media.BoardSoundEvent
import com.chessme.core.designsystem.theme.ChessMeRadii
import com.chessme.core.designsystem.theme.ChessMeTypography
import com.chessme.core.designsystem.theme.LocalChessMePalette
import com.chessme.core.engine.BotCatalog
import com.chessme.core.engine.BotPersona
import com.chessme.core.engine.EngineSearchConfig
import com.chessme.core.engine.HumanizedBotMoveSelector
import com.chessme.core.engine.UciEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AssistPreset(val title: String, val subtitle: String) {
    COACH("Coach", "Hints + why"),
    ASSISTED("Assisted", "Eval bar"),
    PURE("Pure", "No help")
}

enum class TimeControlPreset(val label: String, val baseSeconds: Long, val incrementSeconds: Long) {
    UNLIMITED("Unlimited", 0L, 0L),
    RAPID_10("10+0", 600L, 0L),
    BLITZ_5_3("5+3", 300L, 3L),
    BLITZ_3_2("3+2", 180L, 2L)
}

enum class PassPlayOrientation(val label: String) {
    TABLETOP_180("180° tabletop"),
    AUTO_FLIP("Auto-flip"),
    FIXED("Fixed")
}

data class MatchLaunchConfig(
    val isPassAndPlay: Boolean = false,
    val botId: String = "mateo",
    val playerSide: ChessColor = ChessColor.WHITE,
    val assistPreset: AssistPreset = AssistPreset.COACH,
    val timeControl: TimeControlPreset = TimeControlPreset.RAPID_10,
    val passPlayOrientation: PassPlayOrientation = PassPlayOrientation.TABLETOP_180,
    val startingFen: String = Position.INITIAL_FEN,
    val titleOverride: String? = null
)

@Composable
fun PlayHubScreen(
    journalRepo: UserJournalRepository,
    preferences: AppPreferences,
    revision: Long,
    onStartMatch: (MatchLaunchConfig) -> Unit,
    onOpenRecentReview: (Long) -> Unit,
    onOpenBoardEditor: () -> Unit
) {
    val palette = LocalChessMePalette.current
    var modeIdx by rememberSaveable { mutableIntStateOf(0) } // 0=Bots, 1=Pass & play, 2=Position
    var selectedBotId by rememberSaveable { mutableStateOf("mateo") }
    val selectedBot = remember(selectedBotId) { BotCatalog.byId(selectedBotId) }
    var showAllBots by rememberSaveable { mutableStateOf(false) }
    var sideIdx by rememberSaveable { mutableIntStateOf(0) } // 0=White, 1=Random, 2=Black
    var assistOrdinal by rememberSaveable { mutableIntStateOf(AssistPreset.COACH.ordinal) }
    val assistPreset = AssistPreset.entries[assistOrdinal]
    var timeControlOrdinal by rememberSaveable { mutableIntStateOf(TimeControlPreset.RAPID_10.ordinal) }
    val timeControl = TimeControlPreset.entries[timeControlOrdinal]
    var passOrientationOrdinal by rememberSaveable { mutableIntStateOf(PassPlayOrientation.TABLETOP_180.ordinal) }
    val passOrientation = PassPlayOrientation.entries[passOrientationOrdinal]
    var customFenInput by rememberSaveable { mutableStateOf(Position.INITIAL_FEN) }
    var fenError by remember { mutableStateOf<String?>(null) }

    val recentGame = remember(revision) { journalRepo.getSavedGames(1).firstOrNull() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // Header matching Stitch Play Hub
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Play", style = ChessMeTypography.headlineLarge, color = palette.primaryText)
            Text("Stockfish local", style = ChessMeTypography.monoSmall, color = palette.mutedText)
        }

        ChessMeSegmentedControl(
            options = listOf("Bots", "Pass & play", "Position"),
            selectedIndex = modeIdx,
            onSelected = { modeIdx = it }
        )
        Spacer(modifier = Modifier.height(14.dp))

        when (modeIdx) {
            0 -> {
                // Bots mode matching Stitch Play Hub
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Select opponent", style = ChessMeTypography.sectionTitle, color = palette.primaryText)
                    Box(
                        modifier = Modifier
                            .sizeIn(minHeight = 36.dp)
                            .clip(ChessMeRadii.tag)
                            .clickable(role = Role.Button) { showAllBots = !showAllBots }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (showAllBots) "Show top 4" else "${BotCatalog.bots.size} bots →",
                            style = ChessMeTypography.monoSmall,
                            color = palette.accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                val visibleBots = if (showAllBots) BotCatalog.bots else BotCatalog.featuredFour
                visibleBots.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { bot ->
                            val isSel = bot.id == selectedBot.id
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(ChessMeRadii.card)
                                    .background(if (isSel) palette.accentSoft else palette.cardSurface)
                                    .border(1.dp, if (isSel) palette.accent else palette.hairline, ChessMeRadii.card)
                                    .clickable(role = Role.Button) { selectedBotId = bot.id }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PieceCrestBadge(
                                    pieceType = bot.crestPiece,
                                    selected = isSel,
                                    pieceSet = preferences.pieceSet
                                )
                                Column {
                                    Text(
                                        bot.name,
                                        style = ChessMeTypography.titleMedium,
                                        color = palette.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${bot.elo}",
                                        style = ChessMeTypography.monoSmall,
                                        color = if (isSel) palette.accent else palette.secondaryText
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Text(
                    text = "${selectedBot.name}: ${selectedBot.description}",
                    style = ChessMeTypography.bodySmall,
                    color = palette.secondaryText,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                )

                if (recentGame != null) {
                    val opponentName = if (recentGame.blackName.equals(preferences.profileName, ignoreCase = true)) {
                        recentGame.whiteName
                    } else {
                        recentGame.blackName
                    }
                    HairlineCard(
                        modifier = Modifier.padding(bottom = 12.dp),
                        onClick = { onOpenRecentReview(recentGame.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Recent match", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                                Text(
                                    text = "$opponentName · ${recentGame.result}",
                                    style = ChessMeTypography.bodySmall,
                                    color = palette.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text("Review →", style = ChessMeTypography.labelMedium, color = palette.accent)
                        }
                    }
                }

                // Unified Match Setup card
                HairlineCard(modifier = Modifier.padding(bottom = 14.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Play as", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                            ChessMeSegmentedControl(
                                options = listOf("White", "Random", "Black"),
                                selectedIndex = sideIdx,
                                onSelected = { sideIdx = it }
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Coach assist", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AssistPreset.entries.forEach { preset ->
                                    val active = assistPreset == preset
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(ChessMeRadii.control)
                                            .background(if (active) palette.accentSoft else palette.raisedSurface)
                                            .border(1.dp, if (active) palette.accent else palette.hairline, ChessMeRadii.control)
                                            .clickable(role = Role.Button) { assistOrdinal = preset.ordinal }
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            preset.title,
                                            style = ChessMeTypography.labelMedium,
                                            color = if (active) palette.accent else palette.primaryText,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            preset.subtitle,
                                            style = ChessMeTypography.bodySmall,
                                            color = palette.secondaryText,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Time control", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TimeControlPreset.entries.forEach { tc ->
                                    val active = timeControl == tc
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .clip(ChessMeRadii.control)
                                            .background(if (active) palette.primaryButtonBg else palette.raisedSurface)
                                            .clickable(role = Role.Button) { timeControlOrdinal = tc.ordinal }
                                            .padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            tc.label,
                                            style = ChessMeTypography.monoSmall,
                                            color = if (active) palette.primaryButtonFg else palette.primaryText,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        HairlineDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { modeIdx = 2 },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Starting position", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                            Text("Standard · Opening or FEN →", style = ChessMeTypography.bodySmall, color = palette.accent)
                        }
                    }
                }

                ChessMePrimaryButton(
                    text = "Start match",
                    onClick = {
                        val chosenSide = when (sideIdx) {
                            0 -> ChessColor.WHITE
                            2 -> ChessColor.BLACK
                            else -> if (kotlin.random.Random.nextBoolean()) ChessColor.WHITE else ChessColor.BLACK
                        }
                        onStartMatch(
                            MatchLaunchConfig(
                                isPassAndPlay = false,
                                botId = selectedBot.id,
                                playerSide = chosenSide,
                                assistPreset = assistPreset,
                                timeControl = timeControl
                            )
                        )
                    }
                )
            }

            1 -> {
                // Pass & Play configuration
                HairlineCard(modifier = Modifier.padding(bottom = 14.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Over-the-board pass & play", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                        Text(
                            "Play offline with a friend on one device. Tabletop 180° rotates Black's clock and pieces so you can lay the phone flat between you.",
                            style = ChessMeTypography.bodySmall,
                            color = palette.secondaryText
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Board orientation", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                            ChessMeSegmentedControl(
                                options = PassPlayOrientation.entries.map { it.label },
                                selectedIndex = passOrientation.ordinal,
                                onSelected = { passOrientationOrdinal = it }
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Chess clock", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TimeControlPreset.entries.forEach { tc ->
                                    val active = timeControl == tc
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .clip(ChessMeRadii.control)
                                            .background(if (active) palette.primaryButtonBg else palette.raisedSurface)
                                            .clickable(role = Role.Button) { timeControlOrdinal = tc.ordinal }
                                            .padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            tc.label,
                                            style = ChessMeTypography.monoSmall,
                                            color = if (active) palette.primaryButtonFg else palette.primaryText,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                ChessMePrimaryButton(
                    text = "Start pass & play",
                    onClick = {
                        onStartMatch(
                            MatchLaunchConfig(
                                isPassAndPlay = true,
                                timeControl = timeControl,
                                passPlayOrientation = passOrientation
                            )
                        )
                    }
                )
            }

            else -> {
                // Start from Position / Custom FEN
                HairlineCard(modifier = Modifier.padding(bottom = 14.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Play from custom FEN", style = ChessMeTypography.titleMedium, color = palette.primaryText)
                        OutlinedTextField(
                            value = customFenInput,
                            onValueChange = {
                                customFenInput = it
                                fenError = null
                            },
                            label = { Text("FEN string", style = ChessMeTypography.bodySmall) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (fenError != null) {
                            Text(fenError!!, style = ChessMeTypography.bodySmall, color = palette.negative)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChessMeSecondaryButton(
                                text = "Board editor",
                                onClick = onOpenBoardEditor,
                                modifier = Modifier.weight(1f)
                            )
                            ChessMeSecondaryButton(
                                text = "Lucena endgame",
                                onClick = { customFenInput = "1K1k4/1P6/8/8/8/8/2R5/1r6 w - - 0 1" },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                ChessMePrimaryButton(
                    text = "Play position vs. ${selectedBot.name}",
                    onClick = {
                        val parsed = Position.fromFen(customFenInput)
                        if (parsed.isSuccess) {
                            onStartMatch(
                                MatchLaunchConfig(
                                    isPassAndPlay = false,
                                    botId = selectedBot.id,
                                    playerSide = parsed.getOrThrow().sideToMove,
                                    assistPreset = assistPreset,
                                    timeControl = TimeControlPreset.UNLIMITED,
                                    startingFen = customFenInput,
                                    titleOverride = "Custom position"
                                )
                            )
                        } else {
                            fenError = parsed.exceptionOrNull()?.message ?: "Invalid FEN"
                        }
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun ActiveMatchScreen(
    config: MatchLaunchConfig,
    engine: UciEngine,
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    onExit: () -> Unit,
    onOpenGameReview: (Long) -> Unit
) {
    val palette = LocalChessMePalette.current
    val scope = rememberCoroutineScope()
    val bot: BotPersona = remember(config.botId) { BotCatalog.byId(config.botId) }
    val botSelector = remember(engine) { HumanizedBotMoveSelector(engine) }

    val startPos = remember(config.startingFen) {
        Position.fromFen(config.startingFen).getOrDefault(Position.INITIAL)
    }
    var game by remember(config) { mutableStateOf(ChessGame(startPos)) }
    var botThinking by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var passOrientation by remember(config) { mutableStateOf(config.passPlayOrientation) }
    var whiteMillis by remember(config) { mutableLongStateOf(config.timeControl.baseSeconds * 1000L) }
    var blackMillis by remember(config) { mutableLongStateOf(config.timeControl.baseSeconds * 1000L) }
    var liveCoachNote by remember(config) { mutableStateOf<String?>(null) }
    var hintArrows by remember(config) { mutableStateOf<List<BoardArrow>>(emptyList()) }
    var evalWhiteCp by remember(config) { mutableIntStateOf(20) }
    var blunderGuardEnabled by remember(config) { mutableStateOf(!config.isPassAndPlay && config.assistPreset == AssistPreset.COACH) }
    var pendingBlunderMove by remember(config) { mutableStateOf<Move?>(null) }
    var pendingBlunderMessage by remember(config) { mutableStateOf<String?>(null) }
    var guardChecking by remember(config) { mutableStateOf(false) }
    var savedGameId by remember(config) { mutableStateOf<Long?>(null) }
    var pendingConfirmAction by remember(config) { mutableStateOf<String?>(null) } // "resign" | "draw" | "leave"

    val hasClock = config.timeControl.baseSeconds > 0L
    val lifecycleOwner = LocalLifecycleOwner.current

    // Auto-pause timed games when app goes into background so clocks never flag unseen
    DisposableEffect(lifecycleOwner, hasClock) {
        val observer = LifecycleEventObserver { _, event ->
            if (hasClock && (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP)) {
                paused = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun requestExit() {
        if (!game.status.isOver && game.moves.size >= 2) {
            pendingConfirmAction = "leave"
        } else {
            onExit()
        }
    }

    BackHandler(enabled = !game.status.isOver && game.moves.size >= 2) {
        pendingConfirmAction = "leave"
    }

    fun persistFinishedGame(finalGame: ChessGame) {
        if (savedGameId != null) return
        val opening = contentRepo.identifyOpeningByMoveList(finalGame.moves.map { it.san })?.name ?: "Custom game"
        val whiteName = if (config.isPassAndPlay) "White" else if (config.playerSide == ChessColor.WHITE) preferences.profileName else "${bot.name} (${bot.elo})"
        val blackName = if (config.isPassAndPlay) "Black" else if (config.playerSide == ChessColor.BLACK) preferences.profileName else "${bot.name} (${bot.elo})"
        val pgn = finalGame.toPgn(mapOf("White" to whiteName, "Black" to blackName, "Opening" to opening))
        val id = journalRepo.saveGame(
            SavedGameRecord(
                createdAtMillis = System.currentTimeMillis(),
                whiteName = whiteName,
                blackName = blackName,
                result = finalGame.status.resultString,
                mode = if (config.isPassAndPlay) "PASS_AND_PLAY" else "BOT",
                openingName = opening,
                pgn = pgn
            )
        )
        savedGameId = id
        if (!config.isPassAndPlay && config.assistPreset == AssistPreset.PURE) {
            val score = when (finalGame.status) {
                GameStatus.CHECKMATE_WHITE_WINS, GameStatus.RESIGNED_BLACK, GameStatus.TIMEOUT_WHITE_WINS ->
                    if (config.playerSide == ChessColor.WHITE) 1.0 else 0.0
                GameStatus.CHECKMATE_BLACK_WINS, GameStatus.RESIGNED_WHITE, GameStatus.TIMEOUT_BLACK_WINS ->
                    if (config.playerSide == ChessColor.BLACK) 1.0 else 0.0
                else -> 0.5
            }
            journalRepo.recordBotMatchResult(bot.elo, score)
        }
    }

    // Live chess clock ticker
    LaunchedEffect(hasClock, paused, game.status, game.currentPosition.sideToMove) {
        if (!hasClock || paused || game.status.isOver) return@LaunchedEffect
        while (!paused && !game.status.isOver) {
            delay(100)
            if (game.currentPosition.sideToMove == ChessColor.WHITE) {
                whiteMillis = (whiteMillis - 100L).coerceAtLeast(0L)
                if (whiteMillis == 0L) {
                    game = game.copy(forcedStatus = GameStatus.TIMEOUT_BLACK_WINS)
                    persistFinishedGame(game)
                    feedback.play(BoardSoundEvent.GAME_OVER, preferences.soundEnabled, preferences.hapticsEnabled)
                }
            } else {
                blackMillis = (blackMillis - 100L).coerceAtLeast(0L)
                if (blackMillis == 0L) {
                    game = game.copy(forcedStatus = GameStatus.TIMEOUT_WHITE_WINS)
                    persistFinishedGame(game)
                    feedback.play(BoardSoundEvent.GAME_OVER, preferences.soundEnabled, preferences.hapticsEnabled)
                }
            }
        }
    }

    // Trigger bot move whenever it's the bot's turn (try/finally prevents Rematch lock if cancelled mid-think)
    LaunchedEffect(game.moves.size, game.status, paused) {
        if (config.isPassAndPlay || paused || game.status.isOver) return@LaunchedEffect
        if (game.currentPosition.sideToMove != config.playerSide) {
            botThinking = true
            try {
                val expectedHash = game.currentPosition.zobristHash
                delay(220)
                val reply = botSelector.chooseMove(game.currentPosition, bot, game.moves.size)
                if (reply != null && game.currentPosition.zobristHash == expectedHash && !game.status.isOver) {
                    val nextGame = game.playMove(reply)
                    if (hasClock) {
                        if (config.playerSide == ChessColor.WHITE) blackMillis += config.timeControl.incrementSeconds * 1000L
                        else whiteMillis += config.timeControl.incrementSeconds * 1000L
                    }
                    game = nextGame
                    val evt = when {
                        nextGame.status.isOver -> BoardSoundEvent.GAME_OVER
                        nextGame.currentPosition.isInCheck() -> BoardSoundEvent.CHECK
                        reply.isCapture -> BoardSoundEvent.CAPTURE
                        else -> BoardSoundEvent.MOVE
                    }
                    feedback.play(evt, preferences.soundEnabled, preferences.hapticsEnabled)
                    if (nextGame.status.isOver) persistFinishedGame(nextGame)
                }
            } finally {
                botThinking = false
            }
        }
    }

    // Keep the Assisted/Coach evaluation strip synced after bot replies & Undo
    LaunchedEffect(game.currentPosition.zobristHash, config.assistPreset, botThinking, game.status) {
        if (config.isPassAndPlay || config.assistPreset == AssistPreset.PURE || botThinking || game.status.isOver) return@LaunchedEffect
        if (game.currentPosition.sideToMove == config.playerSide) {
            val snapshotPos = game.currentPosition
            val eval = engine.analyzeOnce(snapshotPos.toFen(), EngineSearchConfig(multiPv = 1, depth = 8, moveTimeMs = 150L))
            if (game.currentPosition.zobristHash == snapshotPos.zobristHash) {
                eval.primaryLine?.score?.toWhiteCp(snapshotPos.sideToMove)?.let { evalWhiteCp = it }
            }
        }
    }

    fun commitPlayerMove(move: Move) {
        pendingBlunderMove = null
        pendingBlunderMessage = null
        val posBefore = game.currentPosition
        val san = SanCodec.toSan(posBefore, move)
        val nextGame = game.playMove(move)
        hintArrows = emptyList()
        if (hasClock) {
            if (posBefore.sideToMove == ChessColor.WHITE) whiteMillis += config.timeControl.incrementSeconds * 1000L
            else blackMillis += config.timeControl.incrementSeconds * 1000L
        }
        game = nextGame
        val evt = when {
            nextGame.status.isOver -> BoardSoundEvent.GAME_OVER
            nextGame.currentPosition.isInCheck() -> BoardSoundEvent.CHECK
            move.isCapture -> BoardSoundEvent.CAPTURE
            else -> BoardSoundEvent.MOVE
        }
        feedback.play(evt, preferences.soundEnabled, preferences.hapticsEnabled)
        if (nextGame.status.isOver) {
            persistFinishedGame(nextGame)
            return
        }

        // Coach Mode live blunder warning & eval update (guarded by move count so stale arrows never land)
        if (!config.isPassAndPlay && config.assistPreset != AssistPreset.PURE) {
            val expectedPlyCount = nextGame.moves.size
            scope.launch {
                val evalBefore = engine.analyzeOnce(posBefore.toFen(), EngineSearchConfig(multiPv = 1, depth = 8, moveTimeMs = 150L))
                val evalAfter = engine.analyzeOnce(nextGame.currentPosition.toFen(), EngineSearchConfig(multiPv = 1, depth = 8, moveTimeMs = 150L))
                if (game.moves.size < expectedPlyCount) return@launch
                val cpBefore = evalBefore.primaryLine?.score?.toWhiteCp(posBefore.sideToMove) ?: evalWhiteCp
                val cpAfter = evalAfter.primaryLine?.score?.toWhiteCp(nextGame.currentPosition.sideToMove) ?: cpBefore
                evalWhiteCp = cpAfter

                if (config.assistPreset == AssistPreset.COACH && game.moves.size <= expectedPlyCount + 1) {
                    val wpBefore = WinProbabilityModel.moverWinPercent(cpBefore, posBefore.sideToMove)
                    val wpAfter = WinProbabilityModel.moverWinPercent(cpAfter, posBefore.sideToMove)
                    val drop = wpBefore - wpAfter
                    if (drop >= 14.0) {
                        val bestUci = evalBefore.bestMoveUci
                        val bestSan = bestUci?.let { posBefore.findLegalUciMove(it)?.let { m -> SanCodec.toSan(posBefore, m) } }
                        val tactics = TacticalMotifDetector.analyzeMove(posBefore, move, nextGame.currentPosition, MoveClassification.BLUNDER, bestUci, null, null)
                        val (note, _) = CoachExplanationGenerator.generate(posBefore, move, san, MoveClassification.BLUNDER, bestSan, tactics)
                        liveCoachNote = "$san? — $note"
                        if (game.moves.size == expectedPlyCount) hintArrows = tactics.arrows
                    } else if (drop <= 1.5) {
                        liveCoachNote = "$san keeps your position strong"
                    } else {
                        liveCoachNote = null
                    }
                }
            }
        }
    }

    fun handlePlayerMove(move: Move) {
        if (!config.isPassAndPlay && config.assistPreset == AssistPreset.COACH && blunderGuardEnabled && !guardChecking) {
            val posBefore = game.currentPosition
            val san = SanCodec.toSan(posBefore, move)
            val posAfter = posBefore.makeMove(move)
            val afterLegalEmpty = posAfter.legalMoves().isEmpty()
            // Never block a move that delivers immediate checkmate!
            if (afterLegalEmpty && posAfter.isInCheck(posAfter.sideToMove)) {
                commitPlayerMove(move)
                return
            }
            val snapHash = posBefore.zobristHash
            guardChecking = true
            scope.launch {
                try {
                    val beforeEval = engine.analyzeOnce(posBefore.toFen(), EngineSearchConfig(multiPv = 1, depth = 8, moveTimeMs = 130L))
                    val isStalemate = afterLegalEmpty && !posAfter.isInCheck(posAfter.sideToMove)
                    val afterEval = if (isStalemate) null else engine.analyzeOnce(posAfter.toFen(), EngineSearchConfig(multiPv = 1, depth = 8, moveTimeMs = 130L))
                    if (game.currentPosition.zobristHash != snapHash) return@launch
                    val cpBefore = beforeEval.primaryLine?.score?.toWhiteCp(posBefore.sideToMove) ?: evalWhiteCp
                    val cpAfter = if (isStalemate) 0 else (afterEval?.primaryLine?.score?.toWhiteCp(posAfter.sideToMove) ?: cpBefore)
                    val moverSign = if (posBefore.sideToMove == ChessColor.WHITE) 1 else -1
                    val cpLoss = (cpBefore - cpAfter) * moverSign
                    val wpBefore = WinProbabilityModel.moverWinPercent(cpBefore, posBefore.sideToMove)
                    val wpAfter = WinProbabilityModel.moverWinPercent(cpAfter, posBefore.sideToMove)
                    val wpDrop = wpBefore - wpAfter
                    if (cpLoss >= 250 && wpDrop >= 18.0) {
                        val oppReply = afterEval?.bestMoveUci?.let { posAfter.findLegalUciMove(it) }
                        val oppSan = oppReply?.let { SanCodec.toSan(posAfter, it) }
                        pendingBlunderMove = move
                        pendingBlunderMessage = when {
                            isStalemate -> "Blunder Guard: $san causes STALEMATE, throwing away a winning position into a draw! Leave the enemy king a legal square or deliver checkmate."
                            oppSan != null -> "Blunder Guard: $san lets your opponent punish you with $oppSan! Pause and scan Checks, Captures & Threats."
                            else -> "Blunder Guard: $san drops significant material or safety. Pause and check all threats first."
                        }
                        hintArrows = if (oppReply != null) {
                            listOf(BoardArrow(oppReply.from.index, oppReply.to.index, ArrowKind.THREAT))
                        } else emptyList()
                        feedback.play(BoardSoundEvent.ERROR, preferences.soundEnabled, preferences.hapticsEnabled)
                        return@launch
                    }
                } finally {
                    guardChecking = false
                }
                commitPlayerMove(move)
            }
            return
        }
        commitPlayerMove(move)
    }

    val isTabletop180 = config.isPassAndPlay && passOrientation == PassPlayOrientation.TABLETOP_180
    val boardFlipped = when {
        config.isPassAndPlay && passOrientation == PassPlayOrientation.AUTO_FLIP ->
            game.currentPosition.sideToMove == ChessColor.BLACK
        config.isPassAndPlay -> false
        else -> config.playerSide == ChessColor.BLACK
    }

    val (capByWhite, capByBlack) = remember(game.moves.size) { game.capturedPieces() }
    val balance = remember(game.moves.size) { game.currentPosition.materialBalance() }
    val lastMoveNode = game.moves.lastOrNull()
    val lastMoveLabel = lastMoveNode?.let {
        val n = (game.moves.size - 1) / 2 + 1
        if ((game.moves.size - 1) % 2 == 0) "$n. ${it.san}" else "$n... ${it.san}"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Match header (always exposes Exit/Back cleanly in both Bot and Pass & Play modes)
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChessMeIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Leave match",
                    onClick = ::requestExit
                )
                Text(
                    text = config.titleOverride ?: if (config.isPassAndPlay) "Pass & play" else "vs. ${bot.name}",
                    style = ChessMeTypography.titleMedium,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!config.isPassAndPlay && config.assistPreset == AssistPreset.COACH) {
                    Box(
                        modifier = Modifier
                            .clip(ChessMeRadii.tag)
                            .background(if (blunderGuardEnabled) palette.accentSoft else palette.raisedSurface)
                            .border(1.dp, if (blunderGuardEnabled) palette.accent.copy(alpha = 0.6f) else palette.hairline, ChessMeRadii.tag)
                            .clickable(role = Role.Button) {
                                blunderGuardEnabled = !blunderGuardEnabled
                                pendingBlunderMove = null
                                pendingBlunderMessage = null
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (blunderGuardEnabled) "Guard ON" else "Guard OFF",
                            style = ChessMeTypography.monoSmall,
                            color = if (blunderGuardEnabled) palette.accent else palette.mutedText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Text(
                    text = when {
                        paused -> "Paused"
                        guardChecking -> "Checking..."
                        botThinking -> "Thinking..."
                        config.isPassAndPlay -> passOrientation.label
                        else -> config.assistPreset.title
                    },
                    style = ChessMeTypography.monoSmall,
                    color = palette.accent,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // TOP PLAYER BAR (rotated 180° in Tabletop mode matching Stitch Pass & Play!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { rotationZ = if (isTabletop180) 180f else 0f }
        ) {
            val topIsBlack = !boardFlipped
            val topActive = !game.status.isOver && game.currentPosition.sideToMove == (if (topIsBlack) ChessColor.BLACK else ChessColor.WHITE)
            PlayerBarCard(
                name = if (config.isPassAndPlay) (if (topIsBlack) "Black" else "White") else "${bot.name} (${bot.elo})",
                initial = if (topIsBlack) "B" else "W",
                isActiveTurn = topActive,
                turnLabel = if (config.isPassAndPlay) "To move" else if (botThinking) "Thinking..." else "Bot turn",
                clockMillis = if (hasClock) (if (topIsBlack) blackMillis else whiteMillis) else null,
                captured = if (topIsBlack) capByBlack else capByWhite,
                advantage = if (topIsBlack) (-balance).coerceAtLeast(0) else balance.coerceAtLeast(0),
                pieceColor = if (topIsBlack) ChessColor.WHITE else ChessColor.BLACK,
                pieceSet = preferences.pieceSet
            )

            if (isTabletop180 && lastMoveLabel != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Last move", style = ChessMeTypography.bodySmall, color = palette.mutedText)
                    AlgebraicMoveKeycap(notation = lastMoveLabel)
                }
            }
        }

        // Live horizontal evaluation strip for Assisted & Coach modes
        if (!config.isPassAndPlay && config.assistPreset != AssistPreset.PURE) {
            val whitePct = (WinProbabilityModel.winPercentFromWhiteCp(evalWhiteCp) / 100.0).toFloat().coerceIn(0.05f, 0.95f)
            val evalStr = run {
                val p = evalWhiteCp / 100.0
                if (evalWhiteCp >= 0) "+%.1f".format(p) else "%.1f".format(p)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(whitePct)
                            .background(palette.evalBarLight)
                    )
                }
                Text(evalStr, style = ChessMeTypography.monoSmall, color = palette.secondaryText, maxLines = 1, softWrap = false)
            }
        }

        // CENTER CHESSBOARD + UTILITY STRIP
        Column(modifier = Modifier.fillMaxWidth()) {
            ChessBoard(
                position = game.currentPosition,
                flipped = boardFlipped,
                interactive = !paused && !botThinking && !game.status.isOver,
                tabletopRotateBlack = isTabletop180,
                pieceSet = preferences.pieceSet,
                hatchedDarkSquares = preferences.hatchedDarkSquares,
                coordinatesMode = preferences.coordinatesMode,
                lastMove = lastMoveNode?.let { it.move.from to it.move.to },
                arrows = hintArrows,
                allowedSide = if (config.isPassAndPlay) null else config.playerSide,
                moveConfirmation = preferences.moveConfirmation,
                onMoveAttempt = ::handlePlayerMove
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Utility strip matching Stitch Tabletop / Match bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ChessMeRadii.control)
                    .background(palette.cardSurface)
                    .border(1.dp, palette.hairline, ChessMeRadii.control)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (config.isPassAndPlay) {
                    UtilityChip(
                        icon = if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                        label = if (paused) "Resume" else "Pause",
                        modifier = Modifier.weight(1f),
                        onClick = { paused = !paused }
                    )
                    UtilityChip(
                        icon = Icons.Outlined.ScreenRotation,
                        label = if (isTabletop180) "180°" else "Flip",
                        selected = isTabletop180,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            passOrientation = if (passOrientation == PassPlayOrientation.TABLETOP_180) {
                                PassPlayOrientation.AUTO_FLIP
                            } else {
                                PassPlayOrientation.TABLETOP_180
                            }
                        }
                    )
                    UtilityChip(
                        icon = Icons.Outlined.Refresh,
                        label = "Undo",
                        enabled = !game.status.isOver && game.moves.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (!game.status.isOver && game.moves.isNotEmpty()) {
                                game = game.undo(1)
                            }
                        }
                    )
                } else {
                    if (hasClock) {
                        UtilityChip(
                            icon = if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                            label = if (paused) "Resume" else "Pause",
                            modifier = Modifier.weight(1f),
                            onClick = { paused = !paused }
                        )
                    }
                    if (config.assistPreset != AssistPreset.PURE) {
                        UtilityChip(
                            icon = Icons.Outlined.Lightbulb,
                            label = "Hint",
                            enabled = !botThinking && !game.status.isOver,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (botThinking || game.status.isOver) return@UtilityChip
                                val posSnapshot = game.currentPosition
                                scope.launch {
                                    val res = engine.analyzeOnce(posSnapshot.toFen(), EngineSearchConfig(multiPv = 1, depth = 10, moveTimeMs = 250L))
                                    if (game.currentPosition.zobristHash != posSnapshot.zobristHash) return@launch
                                    val best = res.bestMoveUci?.let { posSnapshot.findLegalUciMove(it) }
                                    if (best != null) {
                                        hintArrows = listOf(BoardArrow(best.from.index, best.to.index, ArrowKind.BEST_MOVE))
                                        liveCoachNote = "Coach suggests ${SanCodec.toSan(posSnapshot, best)}"
                                    }
                                }
                            }
                        )
                        UtilityChip(
                            icon = Icons.Outlined.Refresh,
                            label = "Undo",
                            enabled = !botThinking && !game.status.isOver && game.moves.size >= 2,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (!botThinking && !game.status.isOver && game.moves.size >= 2) {
                                    game = game.undo(2)
                                    hintArrows = emptyList()
                                    liveCoachNote = null
                                }
                            }
                        )
                    }
                }
                UtilityChip(
                    icon = Icons.Outlined.Handshake,
                    label = "Draw",
                    enabled = !game.status.isOver,
                    modifier = Modifier.weight(1f),
                    onClick = { if (!game.status.isOver) pendingConfirmAction = "draw" }
                )
                UtilityChip(
                    icon = Icons.Outlined.Flag,
                    label = "Resign",
                    enabled = !game.status.isOver,
                    modifier = Modifier.weight(1f),
                    onClick = { if (!game.status.isOver) pendingConfirmAction = "resign" }
                )
            }

            // Lightweight inline confirmation bar for destructive match actions (Resign / Draw / Leave)
            val confirmAction = pendingConfirmAction
            if (confirmAction != null && !game.status.isOver) {
                Spacer(modifier = Modifier.height(8.dp))
                HairlineCard(accentBorder = palette.negative.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (confirmAction) {
                                "resign" -> "Resign this match?"
                                "draw" -> "Agree to a draw?"
                                else -> "Leave match in progress?"
                            },
                            style = ChessMeTypography.labelMedium,
                            color = palette.primaryText,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChessMeSecondaryButton(
                                text = "Cancel",
                                onClick = { pendingConfirmAction = null },
                                modifier = Modifier.height(36.dp)
                            )
                            ChessMeSecondaryButton(
                                text = when (confirmAction) {
                                    "resign" -> "Resign"
                                    "draw" -> "Draw"
                                    else -> "Leave"
                                },
                                selected = true,
                                onClick = {
                                    pendingConfirmAction = null
                                    when (confirmAction) {
                                        "resign" -> {
                                            val resigningSide = if (config.isPassAndPlay) game.currentPosition.sideToMove else config.playerSide
                                            val res = if (resigningSide == ChessColor.WHITE) GameStatus.RESIGNED_WHITE else GameStatus.RESIGNED_BLACK
                                            game = game.copy(forcedStatus = res)
                                            persistFinishedGame(game)
                                            feedback.play(BoardSoundEvent.GAME_OVER, preferences.soundEnabled, preferences.hapticsEnabled)
                                        }
                                        "draw" -> {
                                            game = game.copy(forcedStatus = GameStatus.DRAW_AGREEMENT)
                                            persistFinishedGame(game)
                                            feedback.play(BoardSoundEvent.GAME_OVER, preferences.soundEnabled, preferences.hapticsEnabled)
                                        }
                                        else -> onExit()
                                    }
                                },
                                modifier = Modifier.height(36.dp)
                            )
                        }
                    }
                }
            }

            val blunderMove = pendingBlunderMove
            if (blunderMove != null && pendingBlunderMessage != null && !game.status.isOver) {
                Spacer(modifier = Modifier.height(8.dp))
                HairlineCard(accentBorder = palette.negative.copy(alpha = 0.65f)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = pendingBlunderMessage!!,
                            style = ChessMeTypography.bodySmall,
                            color = palette.primaryText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChessMePrimaryButton(
                                text = "Rethink move",
                                onClick = {
                                    pendingBlunderMove = null
                                    pendingBlunderMessage = null
                                    hintArrows = emptyList()
                                },
                                modifier = Modifier.weight(1.2f)
                            )
                            ChessMeSecondaryButton(
                                text = "Play anyway",
                                onClick = { commitPlayerMove(blunderMove) },
                                modifier = Modifier.weight(1f).height(46.dp)
                            )
                        }
                    }
                }
            }

            if (liveCoachNote != null && !game.status.isOver) {
                Spacer(modifier = Modifier.height(8.dp))
                HairlineCard {
                    Text(
                        text = liveCoachNote!!,
                        style = ChessMeTypography.bodySmall,
                        color = palette.secondaryText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (game.status.isOver) {
                Spacer(modifier = Modifier.height(8.dp))
                HairlineCard(accentBorder = palette.accent) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = formatGameStatus(game.status),
                            style = ChessMeTypography.titleMedium,
                            color = palette.primaryText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChessMePrimaryButton(
                                text = "Review game",
                                onClick = { savedGameId?.let(onOpenGameReview) },
                                enabled = savedGameId != null,
                                modifier = Modifier.weight(1.4f)
                            )
                            ChessMeSecondaryButton(
                                text = "Rematch",
                                onClick = {
                                    game = ChessGame(startPos)
                                    savedGameId = null
                                    botThinking = false
                                    paused = false
                                    pendingConfirmAction = null
                                    whiteMillis = config.timeControl.baseSeconds * 1000L
                                    blackMillis = config.timeControl.baseSeconds * 1000L
                                    liveCoachNote = null
                                    hintArrows = emptyList()
                                    evalWhiteCp = 20
                                },
                                modifier = Modifier.weight(1f).height(46.dp)
                            )
                        }
                    }
                }
            }
        }

        // BOTTOM PLAYER BAR (upright)
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            if (lastMoveLabel != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Last move", style = ChessMeTypography.bodySmall, color = palette.mutedText)
                    AlgebraicMoveKeycap(notation = lastMoveLabel)
                }
            }
            val bottomIsWhite = !boardFlipped
            PlayerBarCard(
                name = if (config.isPassAndPlay) (if (bottomIsWhite) "White" else "Black") else preferences.profileName,
                initial = if (bottomIsWhite) "W" else "B",
                isActiveTurn = !game.status.isOver && game.currentPosition.sideToMove == (if (bottomIsWhite) ChessColor.WHITE else ChessColor.BLACK),
                turnLabel = if (config.isPassAndPlay) "To move" else "Your turn",
                clockMillis = if (hasClock) (if (bottomIsWhite) whiteMillis else blackMillis) else null,
                captured = if (bottomIsWhite) capByWhite else capByBlack,
                advantage = if (bottomIsWhite) balance.coerceAtLeast(0) else (-balance).coerceAtLeast(0),
                pieceColor = if (bottomIsWhite) ChessColor.BLACK else ChessColor.WHITE,
                pieceSet = preferences.pieceSet
            )
        }
    }
}

@Composable
private fun PlayerBarCard(
    name: String,
    initial: String,
    isActiveTurn: Boolean,
    turnLabel: String,
    clockMillis: Long?,
    captured: List<PieceType>,
    advantage: Int,
    pieceColor: ChessColor,
    pieceSet: com.chessme.core.database.PieceSetId
) {
    val palette = LocalChessMePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ChessMeRadii.card)
            .background(palette.cardSurface)
            .border(1.dp, if (isActiveTurn) palette.accent else palette.hairline, ChessMeRadii.card)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(ChessMeRadii.control)
                    .background(if (isActiveTurn) palette.accent else palette.raisedSurface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    initial,
                    style = ChessMeTypography.labelMedium,
                    color = if (isActiveTurn) palette.onAccent else palette.primaryText
                )
            }
            Column {
                Text(name, style = ChessMeTypography.titleMedium, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (isActiveTurn) {
                        Text(turnLabel, style = ChessMeTypography.bodySmall, color = palette.positive, maxLines = 1, softWrap = false)
                        if (advantage > 0) Spacer(modifier = Modifier.width(6.dp))
                    }
                    captured.take(6).forEach { pt ->
                        Image(
                            painter = painterResource(drawableResFor(pieceSet, pieceColor, pt)),
                            contentDescription = pt.name,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    if (advantage > 0) {
                        Text("+$advantage", style = ChessMeTypography.monoSmall, color = palette.secondaryText)
                    }
                }
            }
        }

        if (clockMillis != null) {
            Box(
                modifier = Modifier
                    .clip(ChessMeRadii.control)
                    .background(if (isActiveTurn) palette.primaryButtonBg else palette.raisedSurface)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = formatClock(clockMillis),
                    style = ChessMeTypography.clockLarge,
                    color = if (isActiveTurn) palette.primaryButtonFg else palette.secondaryText,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun UtilityChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = LocalChessMePalette.current
    Row(
        modifier = modifier
            .sizeIn(minHeight = 38.dp)
            .clip(ChessMeRadii.tag)
            .background(if (selected && enabled) palette.accentSoft else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = when {
                !enabled -> palette.mutedText.copy(alpha = 0.5f)
                selected -> palette.accent
                else -> palette.secondaryText
            },
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = ChessMeTypography.bodySmall,
            color = when {
                !enabled -> palette.mutedText.copy(alpha = 0.6f)
                selected -> palette.accent
                else -> palette.primaryText
            },
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatGameStatus(status: GameStatus): String = when (status) {
    GameStatus.CHECKMATE_WHITE_WINS -> "Checkmate · White wins (1-0)"
    GameStatus.CHECKMATE_BLACK_WINS -> "Checkmate · Black wins (0-1)"
    GameStatus.RESIGNED_WHITE -> "White resigned · Black wins (0-1)"
    GameStatus.RESIGNED_BLACK -> "Black resigned · White wins (1-0)"
    GameStatus.TIMEOUT_WHITE_WINS -> "Timeout · White wins (1-0)"
    GameStatus.TIMEOUT_BLACK_WINS -> "Timeout · Black wins (0-1)"
    GameStatus.STALEMATE -> "Draw by stalemate (½-½)"
    GameStatus.DRAW_FIFTY_MOVE -> "Draw by fifty-move rule (½-½)"
    GameStatus.DRAW_THREEFOLD -> "Draw by repetition (½-½)"
    GameStatus.DRAW_INSUFFICIENT_MATERIAL -> "Draw · insufficient material (½-½)"
    GameStatus.DRAW_AGREEMENT -> "Draw by agreement (½-½)"
    GameStatus.IN_PROGRESS -> "In progress"
}

private fun formatClock(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}
