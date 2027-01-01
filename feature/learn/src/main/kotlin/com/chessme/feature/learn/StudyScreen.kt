package com.chessme.feature.learn

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.chessme.core.chess.*
import com.chessme.core.coach.ArrowKind
import com.chessme.core.coach.BoardArrow
import com.chessme.core.database.*
import com.chessme.core.designsystem.board.ChessBoard
import com.chessme.core.designsystem.components.*
import com.chessme.core.designsystem.media.*
import com.chessme.core.designsystem.theme.*

@Composable
fun StudyScreen(
    contentRepo: ContentDatabaseRepository, journalRepo: UserJournalRepository, feedback: BoardFeedbackController,
    preferences: AppPreferences, recallOnly: Boolean, onBack: () -> Unit, onOpenLesson: (String) -> Unit,
    onOpenRepertoireDue: () -> Unit
) {
    val mode = if (recallOnly) "review" else "daily"
    val colors = LocalChessMePalette.current
    var session by remember(mode) {
        mutableStateOf(journalRepo.loadSession(mode)?.takeIf { it.current != null }
            ?: StudyPlanner.plan(contentRepo, journalRepo, preferences.profileName, recallOnly))
    }
    LaunchedEffect(mode) { journalRepo.saveSession(mode, session) }
    fun save(next: StudySession) {
        journalRepo.saveSession(mode, next)
        session = next
    }
    val card = session.current
    val scroll = rememberScrollState()
    LaunchedEffect(session.index) { scroll.scrollTo(0) }
    Column(Modifier.chessSessionWidth().statusBarsPadding().verticalScroll(scroll)
        .padding(horizontal = ChessMeSpacing.page).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(ChessMeSpacing.gap)) {
        ChessMeScreenHeader(if (recallOnly) "Lesson review" else "Daily practice", onBack) {
            if (card != null) Text("${session.index + 1} / ${session.cards.size}", style = ChessMeTypography.monoSmall, color = colors.accent)
        }
        if (card == null) {
            Text(if (session.cards.isEmpty()) "No reviews due" else "Practice complete",
                style = ChessMeTypography.headlineLarge, color = colors.primaryText)
            if (session.cards.isNotEmpty()) Text("${session.clean} independent · ${session.cards.size - session.clean} with help or a retry",
                style = ChessMeTypography.bodyMedium, color = colors.secondaryText)
            session.cards.lastOrNull { it.topic.startsWith("t") }?.let { lesson ->
                ChessMePrimaryButton("Study the lesson", { onOpenLesson(lesson.topic) })
            }
            if (journalRepo.getFirstDueRepertoireId() != null) ChessMeSecondaryButton("Review openings", onOpenRepertoireDue)
            ChessMeSecondaryButton("Back to lessons", onBack)
        } else {
            Text(card.label, style = ChessMeTypography.titleMedium, color = colors.primaryText)
            PracticeBoard(session, preferences, feedback, ::save)
            if (session.solved) {
                ChessMePrimaryButton(if (session.index == session.cards.lastIndex) "Finish practice" else "Next exercise", {
                    save(session.copy(index = session.index + 1, ply = 0, help = 0, solved = false, error = ""))
                })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PracticeBoard(s: StudySession, prefs: AppPreferences, feedback: BoardFeedbackController,
                           onChange: (StudySession) -> Unit) {
    val colors = LocalChessMePalette.current
    val card = s.current ?: return
    val d = card.drill
    var replay by remember(card.id, s.solved) { mutableIntStateOf(-1) }
    val ply = if (replay >= 0) replay else s.ply
    val board = remember(card, ply) { s.copy(ply = ply).board() }
    val side = remember(card) { Position.fromFen(d.fen).getOrThrow().sideToMove }
    val last = d.solutionUci.getOrNull(ply - 1)?.let {
        s.copy(ply = ply - 1).board().findLegalUciMove(it)
    }
    val hint = if (s.help == 2 && !s.solved) board.findLegalUciMove(d.solutionUci[s.ply]) else null
    Text(when {
        replay >= 0 -> "Replay · $ply / ${s.ply}"
        s.solved -> if (s.help == 0) "Solved independently" else "Solved with help or a retry"
        side == Color.WHITE -> "White to move"
        else -> "Black to move"
    }, style = ChessMeTypography.bodySmall, color = colors.accent,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    if (!s.solved) Text(d.prompt, style = ChessMeTypography.bodyMedium, color = colors.primaryText)
    ChessBoard(position = board, flipped = side == Color.BLACK, interactive = !s.solved,
        allowedSide = side, pieceSet = prefs.pieceSet, hatchedDarkSquares = prefs.hatchedDarkSquares,
        coordinatesMode = prefs.coordinatesMode, moveConfirmation = prefs.moveConfirmation,
        lastMove = last?.let { it.from to it.to } ?: card.setup?.takeIf { it.length >= 4 }?.let {
            val from = Square.fromAlgebraic(it.take(2))
            val to = Square.fromAlgebraic(it.substring(2, 4))
            if (from != null && to != null) from to to else null
        },
        arrows = hint?.let { listOf(BoardArrow(it.from.index, it.to.index, ArrowKind.CANDIDATE)) }.orEmpty(),
        onMoveAttempt = { move ->
            val next = s.play(move)
            feedback.play(if (next.error.isNotEmpty()) BoardSoundEvent.ERROR else BoardSoundEvent.MOVE, prefs.soundEnabled, prefs.hapticsEnabled)
            onChange(next)
        })
    if (s.solved) {
        Text(d.successBody, style = ChessMeTypography.bodyMedium, color = colors.primaryText)
        val san = remember(card) {
            var pos = Position.fromFen(d.fen).getOrThrow()
            d.solutionUci.map {
                val move = requireNotNull(pos.findLegalUciMove(it))
                SanCodec.toSan(pos, move).also { pos = pos.makeMove(move) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            san.forEachIndexed { index, move ->
                AlgebraicMoveKeycap(move, highlighted = index == ply - 1)
            }
        }
        if (replay >= 0 && replay < s.ply) {
            ChessMeBoardActions(
                primary = { ChessMeSecondaryButton("Play ${san[replay]}", { replay++ }, it) },
                secondary = { ChessMeTextButton("Start line again", { replay = 0 }, it) }
            )
        } else {
            ChessMeTextButton("Replay", { replay = 0 })
        }
    } else {
        val feedbackText = when {
            hint != null -> "${SanCodec.toSan(board, hint)} · ${hint.from} to ${hint.to}" +
                (hint.promotion?.let { ", promote to ${it.name.lowercase()}" } ?: "")
            s.error.isNotBlank() -> s.error
            s.help > 0 -> d.explanation.ifBlank { "Check the opponent’s forcing replies." }
            else -> ""
        }
        if (feedbackText.isNotEmpty()) Text(feedbackText, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = ChessMeTypography.bodyMedium, color = colors.primaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (s.help < 2) ChessMeTextButton(
                if (s.help == 0) "Hint" else "Show move",
                { onChange(s.copy(help = s.help + 1, error = "")) }
            )
            if (s.ply > 0 || s.help > 0) {
                ChessMeTextButton("Retry", { onChange(s.copy(ply = 0, error = "", help = 1)) })
            }
        }
    }
}
