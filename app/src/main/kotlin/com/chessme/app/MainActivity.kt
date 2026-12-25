package com.chessme.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessme.core.database.AppPreferences
import com.chessme.core.designsystem.components.ChessMeBottomBar
import com.chessme.core.designsystem.components.ChessMeTab
import com.chessme.core.designsystem.theme.ChessMeTheme
import com.chessme.core.designsystem.theme.LocalChessMePalette
import com.chessme.feature.analyze.AnalysisSandboxScreen
import com.chessme.feature.analyze.AnalyzeHubScreen
import com.chessme.feature.analyze.BoardEditorScreen
import com.chessme.feature.analyze.GameReviewScreen
import com.chessme.feature.learn.InteractiveLessonScreen
import com.chessme.feature.learn.LearnHomeScreen
import com.chessme.feature.learn.PillarCatalogScreen
import com.chessme.feature.learn.PuzzleTrainerScreen
import com.chessme.feature.openings.OpeningCourseDetailScreen
import com.chessme.feature.openings.OpeningsExplorerScreen
import com.chessme.feature.openings.RepertoireTrainerScreen
import com.chessme.feature.play.ActiveMatchScreen
import com.chessme.feature.play.MatchLaunchConfig
import com.chessme.feature.play.PlayHubScreen
import com.chessme.feature.you.PieceStudioScreen
import com.chessme.feature.you.YouProfileScreen

sealed interface ChessMeRoute {
    data object TabHome : ChessMeRoute
    data class PillarCatalog(val pillarKey: String) : ChessMeRoute
    data class Lesson(val lessonId: String) : ChessMeRoute
    data object Puzzles : ChessMeRoute
    data class OpeningCourse(val courseId: String) : ChessMeRoute
    data class RepertoireTrainer(val targetId: String) : ChessMeRoute
    data class ActiveMatch(val config: MatchLaunchConfig) : ChessMeRoute
    data class GameReview(val gameId: Long) : ChessMeRoute
    data class AnalysisSandbox(val fen: String) : ChessMeRoute
    data object BoardEditor : ChessMeRoute
    data object PieceStudio : ChessMeRoute
}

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
        }
    }
}

@Composable
fun ChessMeRootApp(
    container: ChessMeAppContainer,
    preferences: AppPreferences
) {
    val palette = LocalChessMePalette.current
    val revision by container.journalRepo.revision.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(ChessMeTab.LEARN) }
    var backStack by remember { mutableStateOf<List<ChessMeRoute>>(listOf(ChessMeRoute.TabHome)) }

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
        currentTab = tab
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
                .padding(bottom = innerPadding.calculateBottomPadding())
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
                        onOpenReviewDue = { push(ChessMeRoute.RepertoireTrainer("vienna_gambit")) },
                        onOpenThemeStudio = { switchTab(ChessMeTab.YOU) }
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
                    onOpenLesson = { push(ChessMeRoute.Lesson(it)) }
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
                    preferences = preferences,
                    onBack = ::pop,
                    onOpenTrainer = { push(ChessMeRoute.RepertoireTrainer(it)) },
                    onPlayFromFen = { fen, name ->
                        push(
                            ChessMeRoute.ActiveMatch(
                                MatchLaunchConfig(
                                    startingFen = fen,
                                    titleOverride = name
                                )
                            )
                        )
                    }
                )

                is ChessMeRoute.RepertoireTrainer -> RepertoireTrainerScreen(
                    targetId = route.targetId,
                    contentRepo = container.contentRepo,
                    journalRepo = container.journalRepo,
                    feedback = container.feedback,
                    preferences = preferences,
                    revision = revision,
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
                    onBack = ::pop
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
                        push(
                            ChessMeRoute.ActiveMatch(
                                MatchLaunchConfig(startingFen = fen, titleOverride = "Custom position")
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
