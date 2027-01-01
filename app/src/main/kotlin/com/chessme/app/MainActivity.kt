package com.chessme.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessme.core.chess.Color as ChessColor
import com.chessme.core.chess.Position
import com.chessme.core.database.AppPreferences
import com.chessme.core.designsystem.components.ChessMeBottomBar
import com.chessme.core.designsystem.components.ChessMeTab
import com.chessme.core.designsystem.theme.ChessMeTheme
import com.chessme.core.designsystem.theme.LocalChessMePalette
import com.chessme.feature.analyze.AnalysisSandboxScreen
import com.chessme.feature.analyze.AnalyzeHubScreen
import com.chessme.feature.analyze.BoardEditorScreen
import com.chessme.feature.analyze.GameReviewScreen
import com.chessme.feature.learn.BoardVisionGymScreen
import com.chessme.feature.learn.StudyScreen
import com.chessme.feature.learn.InteractiveLessonScreen
import com.chessme.feature.learn.LearnHomeScreen
import com.chessme.feature.learn.PillarCatalogScreen
import com.chessme.feature.learn.PlacementDiagnosticScreen
import com.chessme.feature.learn.PuzzleTrainerScreen
import com.chessme.feature.learn.TierExamScreen
import com.chessme.feature.learn.WoodpeckerCycleScreen
import com.chessme.feature.openings.OpeningCourseDetailScreen
import com.chessme.feature.openings.OpeningMasterclassScreen
import com.chessme.feature.openings.OpeningsExplorerScreen
import com.chessme.feature.openings.RepertoireTrainerScreen
import com.chessme.feature.play.ActiveMatchScreen
import com.chessme.feature.play.AssistPreset
import com.chessme.feature.play.MatchLaunchConfig
import com.chessme.feature.play.PassPlayOrientation
import com.chessme.feature.play.PlayHubScreen
import com.chessme.feature.play.TimeControlPreset
import com.chessme.feature.you.PieceStudioScreen
import com.chessme.feature.you.YouProfileScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

sealed interface ChessMeRoute {
    data object TabHome : ChessMeRoute
    data class PillarCatalog(val pillarKey: String) : ChessMeRoute
    data class Lesson(val lessonId: String) : ChessMeRoute
    data object Puzzles : ChessMeRoute
    data class OpeningCourse(val courseId: String) : ChessMeRoute
    data class OpeningChapterStudio(val courseId: String, val chapterIndex: Int) : ChessMeRoute
    data class RepertoireTrainer(val targetId: String, val startInDrillMode: Boolean = false) : ChessMeRoute
    data object BoardVisionGym : ChessMeRoute
    data object PlacementDiagnostic : ChessMeRoute
    data class TierExam(val tier: Int) : ChessMeRoute
    data object FreshConceptReview : ChessMeRoute
    data object WoodpeckerCycles : ChessMeRoute
    data object DailyWorkout : ChessMeRoute
    data class ActiveMatch(val config: MatchLaunchConfig) : ChessMeRoute
    data class GameReview(val gameId: Long) : ChessMeRoute
    data class AnalysisSandbox(val fen: String) : ChessMeRoute
    data object BoardEditor : ChessMeRoute
    data object PieceStudio : ChessMeRoute
}

@Serializable
private data class SavedRouteDto(
    val kind: String,
    val arg1: String = "",
    val arg2: String = "",
    val flag: Boolean = false,
    val longArg: Long = 0L,
    val isPassAndPlay: Boolean = false,
    val botId: String = "mateo",
    val playerWhite: Boolean = true,
    val assistOrdinal: Int = 0,
    val timeOrdinal: Int = 1,
    val passOrdinal: Int = 0,
    val titleOverride: String? = null
)

private val routeJson = Json { ignoreUnknownKeys = true }

private fun ChessMeRoute.toDto(): SavedRouteDto = when (this) {
    is ChessMeRoute.TabHome -> SavedRouteDto("home")
    is ChessMeRoute.PillarCatalog -> SavedRouteDto("pillar", arg1 = pillarKey)
    is ChessMeRoute.Lesson -> SavedRouteDto("lesson", arg1 = lessonId)
    is ChessMeRoute.Puzzles -> SavedRouteDto("puzzles")
    is ChessMeRoute.OpeningCourse -> SavedRouteDto("course", arg1 = courseId)
    is ChessMeRoute.OpeningChapterStudio -> SavedRouteDto("opening_ch", arg1 = courseId, longArg = chapterIndex.toLong())
    is ChessMeRoute.RepertoireTrainer -> SavedRouteDto("repertoire", arg1 = targetId, flag = startInDrillMode)
    is ChessMeRoute.BoardVisionGym -> SavedRouteDto("vision")
    is ChessMeRoute.PlacementDiagnostic -> SavedRouteDto("placement")
    is ChessMeRoute.TierExam -> SavedRouteDto("tier_exam", longArg = tier.toLong())
    is ChessMeRoute.FreshConceptReview -> SavedRouteDto("concept_recall")
    is ChessMeRoute.WoodpeckerCycles -> SavedRouteDto("woodpecker")
    is ChessMeRoute.DailyWorkout -> SavedRouteDto("daily_workout")
    is ChessMeRoute.ActiveMatch -> SavedRouteDto(
        kind = "match",
        arg1 = config.startingFen,
        isPassAndPlay = config.isPassAndPlay,
        botId = config.botId,
        playerWhite = config.playerSide == ChessColor.WHITE,
        assistOrdinal = config.assistPreset.ordinal,
        timeOrdinal = config.timeControl.ordinal,
        passOrdinal = config.passPlayOrientation.ordinal,
        titleOverride = config.titleOverride
    )
    is ChessMeRoute.GameReview -> SavedRouteDto("review", longArg = gameId)
    is ChessMeRoute.AnalysisSandbox -> SavedRouteDto("sandbox", arg1 = fen)
    is ChessMeRoute.BoardEditor -> SavedRouteDto("editor")
    is ChessMeRoute.PieceStudio -> SavedRouteDto("pieces")
}

private fun SavedRouteDto.toRoute(): ChessMeRoute = when (kind) {
    "pillar" -> ChessMeRoute.PillarCatalog(arg1)
    "lesson" -> ChessMeRoute.Lesson(arg1)
    "puzzles" -> ChessMeRoute.Puzzles
    "course" -> ChessMeRoute.OpeningCourse(arg1)
    "opening_ch" -> ChessMeRoute.OpeningChapterStudio(arg1, longArg.toInt().coerceAtLeast(1))
    "repertoire" -> ChessMeRoute.RepertoireTrainer(arg1, startInDrillMode = flag)
    "vision" -> ChessMeRoute.BoardVisionGym
    "placement" -> ChessMeRoute.PlacementDiagnostic
    "tier_exam" -> ChessMeRoute.TierExam(longArg.toInt().coerceIn(0, 5))
    "concept_recall" -> ChessMeRoute.FreshConceptReview
    "woodpecker" -> ChessMeRoute.WoodpeckerCycles
    "daily_workout" -> ChessMeRoute.DailyWorkout
    "match" -> ChessMeRoute.ActiveMatch(
        MatchLaunchConfig(
            isPassAndPlay = isPassAndPlay,
            botId = botId,
            playerSide = if (playerWhite) ChessColor.WHITE else ChessColor.BLACK,
            assistPreset = AssistPreset.entries.getOrElse(assistOrdinal) { AssistPreset.COACH },
            timeControl = TimeControlPreset.entries.getOrElse(timeOrdinal) { TimeControlPreset.RAPID_10 },
            passPlayOrientation = PassPlayOrientation.entries.getOrElse(passOrdinal) { PassPlayOrientation.TABLETOP_180 },
            startingFen = arg1.ifBlank { Position.INITIAL_FEN },
            titleOverride = titleOverride
        )
    )
    "review" -> ChessMeRoute.GameReview(longArg)
    "sandbox" -> ChessMeRoute.AnalysisSandbox(arg1.ifBlank { Position.INITIAL_FEN })
    "editor" -> ChessMeRoute.BoardEditor
    "pieces" -> ChessMeRoute.PieceStudio
    else -> ChessMeRoute.TabHome
}

private val BackStackSaver: Saver<List<ChessMeRoute>, String> = Saver(
    save = { stack -> routeJson.encodeToString(stack.map { it.toDto() }) },
    restore = { raw ->
        runCatching {
            routeJson.decodeFromString<List<SavedRouteDto>>(raw).map { it.toRoute() }
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: listOf(ChessMeRoute.TabHome)
    }
)

class MainActivity : ComponentActivity() {
    private val container: ChessMeAppContainer
        get() = (application as ChessMeApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by container.prefsRepo.preferences.collectAsStateWithLifecycle(initialValue = AppPreferences())
            val isDark = prefs.appTheme.isDark

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
            }

            DisposableEffect(Unit) {
                onDispose {
                    container.tts.stop()
                }
            }

            ChessMeTheme(preferences = prefs) {
                ChessMeRootApp(container = container, preferences = prefs)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            container.tts.stop()
            CoroutineScope(Dispatchers.IO).launch { container.engine.stop() }
        }
    }
}

@Composable
fun ChessMeRootApp(
    container: ChessMeAppContainer,
    preferences: AppPreferences
) {
    val palette = LocalChessMePalette.current
    val layoutDirection = LocalLayoutDirection.current
    val revision by container.journalRepo.revision.collectAsStateWithLifecycle()

    androidx.compose.runtime.LaunchedEffect(preferences.soundPack) {
        container.feedback.soundPack = preferences.soundPack
    }

    var currentTabOrdinal by rememberSaveable { mutableIntStateOf(ChessMeTab.LEARN.ordinal) }
    val currentTab = ChessMeTab.entries.getOrElse(currentTabOrdinal) { ChessMeTab.LEARN }
    var backStack by rememberSaveable(stateSaver = BackStackSaver) {
        mutableStateOf<List<ChessMeRoute>>(listOf(ChessMeRoute.TabHome))
    }

    val activeRoute = backStack.lastOrNull() ?: ChessMeRoute.TabHome

    fun push(route: ChessMeRoute) {
        backStack = backStack + route
    }

    fun pop() {
        if (backStack.size > 1) {
            backStack = backStack.dropLast(1)
        }
    }

    fun switchTab(tab: ChessMeTab) {
        currentTabOrdinal = tab.ordinal
        backStack = listOf(ChessMeRoute.TabHome)
    }

    BackHandler(enabled = backStack.size > 1) {
        pop()
    }

    val showBottomBar = activeRoute is ChessMeRoute.TabHome

    Scaffold(
        containerColor = palette.pageBackground,
        bottomBar = {
            if (showBottomBar) {
                ChessMeBottomBar(
                    currentTab = currentTab,
                    onTabSelected = ::switchTab
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                    bottom = innerPadding.calculateBottomPadding()
                )
        ) {
            when (val route = activeRoute) {
                is ChessMeRoute.TabHome -> when (currentTab) {
                    ChessMeTab.LEARN -> LearnHomeScreen(
                        contentRepo = container.contentRepo,
                        journalRepo = container.journalRepo,
                        preferences = preferences,
                        revision = revision,
                        onOpenLesson = { push(ChessMeRoute.Lesson(it)) },
                        onOpenPillar = { push(ChessMeRoute.PillarCatalog(it)) },
                        onOpenPuzzles = { push(ChessMeRoute.Puzzles) },
                        onOpenReviewDue = {
                            val dueId = container.journalRepo.getFirstDueRepertoireId() ?: "vienna_gambit"
                            push(ChessMeRoute.RepertoireTrainer(dueId, startInDrillMode = true))
                        },
                        onOpenThemeStudio = { switchTab(ChessMeTab.YOU) },
                        onOpenDailyWorkout = { push(ChessMeRoute.DailyWorkout) },
                        onOpenVisionGym = { push(ChessMeRoute.BoardVisionGym) },
                        onOpenWoodpecker = { push(ChessMeRoute.WoodpeckerCycles) },
                        onOpenPlacement = { push(ChessMeRoute.PlacementDiagnostic) },
                        onOpenConceptRecall = { push(ChessMeRoute.FreshConceptReview) }
                    )
                    ChessMeTab.OPENINGS -> OpeningsExplorerScreen(
                        contentRepo = container.contentRepo,
                        journalRepo = container.journalRepo,
                        preferences = preferences,
                        revision = revision,
                        onOpenCourse = { push(ChessMeRoute.OpeningCourse(it)) },
                        onOpenTrainer = { push(ChessMeRoute.RepertoireTrainer(it)) }
                    )
                    ChessMeTab.PLAY -> PlayHubScreen(
                        journalRepo = container.journalRepo,
                        preferences = preferences,
                        revision = revision,
                        onStartMatch = { push(ChessMeRoute.ActiveMatch(it)) },
                        onOpenRecentReview = { push(ChessMeRoute.GameReview(it)) },
                        onOpenBoardEditor = { push(ChessMeRoute.BoardEditor) }
                    )
                    ChessMeTab.ANALYZE -> AnalyzeHubScreen(
                        journalRepo = container.journalRepo,
                        revision = revision,
                        onOpenGameReview = { push(ChessMeRoute.GameReview(it)) },
                        onOpenSandbox = { push(ChessMeRoute.AnalysisSandbox(it)) },
                        onOpenBoardEditor = { push(ChessMeRoute.BoardEditor) }
                    )
                    ChessMeTab.YOU -> YouProfileScreen(
                        contentRepo = container.contentRepo,
                        journalRepo = container.journalRepo,
                        prefsRepo = container.prefsRepo,
                        feedback = container.feedback,
                        preferences = preferences,
                        revision = revision,
                        onOpenPieceStudio = { push(ChessMeRoute.PieceStudio) }
                    )
                }

                is ChessMeRoute.PillarCatalog -> PillarCatalogScreen(
                    pillarKey = route.pillarKey,
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    revision = revision,
                    onBack = ::pop,
                    onOpenLesson = { push(ChessMeRoute.Lesson(it)) },
                    onOpenTierExam = { tier -> push(ChessMeRoute.TierExam(tier)) }
                )

                is ChessMeRoute.BoardVisionGym -> BoardVisionGymScreen(
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    feedback = container.feedback,
                    preferences = preferences,
                    revision = revision,
                    onBack = ::pop
                )

                is ChessMeRoute.PlacementDiagnostic -> PlacementDiagnosticScreen(
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    feedback = container.feedback,
                    preferences = preferences,
                    onBack = ::pop,
                    onStartRecommendedTier = { tier ->
                        backStack = listOf(ChessMeRoute.TabHome, ChessMeRoute.PillarCatalog("tier_$tier"))
                    }
                )

                is ChessMeRoute.TierExam -> TierExamScreen(
                    tier = route.tier,
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    feedback = container.feedback,
                    preferences = preferences,
                    onBack = ::pop,
                    onOpenLesson = { push(ChessMeRoute.Lesson(it)) }
                )

                is ChessMeRoute.FreshConceptReview -> StudyScreen(
                    recallOnly = true,
                    onOpenLesson = { push(ChessMeRoute.Lesson(it)) },
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    feedback = container.feedback,
                    preferences = preferences,
                    onBack = ::pop,
                    onOpenRepertoireDue = {
                        val dueId = container.journalRepo.getFirstDueRepertoireId() ?: "vienna_gambit"
                        backStack = backStack.dropLast(1) + ChessMeRoute.RepertoireTrainer(dueId, startInDrillMode = true)
                    }
                )

                is ChessMeRoute.WoodpeckerCycles -> WoodpeckerCycleScreen(
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    feedback = container.feedback,
                    preferences = preferences,
                    revision = revision,
                    onBack = ::pop
                )

                is ChessMeRoute.DailyWorkout -> StudyScreen(
                    recallOnly = false,
                    onOpenLesson = { push(ChessMeRoute.Lesson(it)) },
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    feedback = container.feedback,
                    preferences = preferences,
                    onBack = ::pop,
                    onOpenRepertoireDue = {
                        val dueId = container.journalRepo.getFirstDueRepertoireId() ?: "vienna_gambit"
                        backStack = backStack.dropLast(1) + ChessMeRoute.RepertoireTrainer(dueId, startInDrillMode = true)
                    }
                )

                is ChessMeRoute.Lesson -> InteractiveLessonScreen(
                    lessonId = route.lessonId,
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    engine = container.engine,
                    feedback = container.feedback,
                    tts = container.tts,
                    preferences = preferences,
                    onClose = ::pop,
                    onNextLesson = { nextId ->
                        backStack = backStack.dropLast(1) + ChessMeRoute.Lesson(nextId)
                    }
                )

                is ChessMeRoute.Puzzles -> PuzzleTrainerScreen(
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    feedback = container.feedback,
                    preferences = preferences,
                    revision = revision,
                    onBack = ::pop
                )

                is ChessMeRoute.OpeningCourse -> OpeningCourseDetailScreen(
                    courseId = route.courseId,
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    preferences = preferences,
                    revision = revision,
                    onBack = ::pop,
                    onOpenTrainer = { push(ChessMeRoute.RepertoireTrainer(it)) },
                    onOpenChapter = { cid, chIdx -> push(ChessMeRoute.OpeningChapterStudio(cid, chIdx)) },
                    onPlayFromFen = { fen, name, side ->
                        push(
                            ChessMeRoute.ActiveMatch(
                                MatchLaunchConfig(
                                    startingFen = fen,
                                    playerSide = if (side.equals("Black", ignoreCase = true)) ChessColor.BLACK else ChessColor.WHITE,
                                    titleOverride = name
                                )
                            )
                        )
                    }
                )

                is ChessMeRoute.OpeningChapterStudio -> OpeningMasterclassScreen(
                    courseId = route.courseId,
                    chapterIndex = route.chapterIndex,
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    engine = container.engine,
                    feedback = container.feedback,
                    tts = container.tts,
                    preferences = preferences,
                    onBack = ::pop,
                    onOpenChapter = { cid, chIdx ->
                        backStack = backStack.dropLast(1) + ChessMeRoute.OpeningChapterStudio(cid, chIdx)
                    }
                )

                is ChessMeRoute.RepertoireTrainer -> RepertoireTrainerScreen(
                    targetId = route.targetId,
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    feedback = container.feedback,
                    preferences = preferences,
                    revision = revision,
                    startInDrillMode = route.startInDrillMode,
                    onBack = ::pop
                )

                is ChessMeRoute.ActiveMatch -> ActiveMatchScreen(
                    config = route.config,
                    engine = container.engine,
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    feedback = container.feedback,
                    preferences = preferences,
                    onExit = ::pop,
                    onOpenGameReview = { id ->
                        backStack = backStack.dropLast(1) + ChessMeRoute.GameReview(id)
                    }
                )

                is ChessMeRoute.GameReview -> GameReviewScreen(
                    gameId = route.gameId,
                    engine = container.engine,
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    feedback = container.feedback,
                    tts = container.tts,
                    preferences = preferences,
                    onBack = ::pop,
                    onOpenLesson = { push(ChessMeRoute.Lesson(it)) }
                )

                is ChessMeRoute.AnalysisSandbox -> AnalysisSandboxScreen(
                    initialFen = route.fen,
                    engine = container.engine,
                    contentRepo = container.contentRepo,
                    feedback = container.feedback,
                    preferences = preferences,
                    onBack = ::pop,
                    onOpenBoardEditor = { push(ChessMeRoute.BoardEditor) }
                )

                is ChessMeRoute.BoardEditor -> BoardEditorScreen(
                    preferences = preferences,
                    onBack = ::pop,
                    onAnalyzeFen = { fen -> push(ChessMeRoute.AnalysisSandbox(fen)) },
                    onPlayFen = { fen ->
                        val side = Position.fromFen(fen).getOrNull()?.sideToMove ?: ChessColor.WHITE
                        push(
                            ChessMeRoute.ActiveMatch(
                                MatchLaunchConfig(
                                    startingFen = fen,
                                    playerSide = side,
                                    titleOverride = "Custom position"
                                )
                            )
                        )
                    }
                )

                is ChessMeRoute.PieceStudio -> PieceStudioScreen(
                    prefsRepo = container.prefsRepo,
                    preferences = preferences,
                    onBack = ::pop
                )
            }
        }
    }
}
