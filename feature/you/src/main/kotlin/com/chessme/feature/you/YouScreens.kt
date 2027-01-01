package com.chessme.feature.you

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chessme.core.chess.Color as ChessColor
import com.chessme.core.chess.PieceType
import com.chessme.core.chess.Position
import com.chessme.core.database.AppPreferences
import com.chessme.core.database.AppThemeId
import com.chessme.core.database.BoardPaletteId
import com.chessme.core.database.ContentDatabaseRepository
import com.chessme.core.database.CoordinatesMode
import com.chessme.core.database.DuotoneSwatch
import com.chessme.core.database.PieceSetId
import com.chessme.core.database.SoundPackId
import com.chessme.core.database.UserJournalRepository
import com.chessme.core.database.UserPreferencesRepository
import com.chessme.core.designsystem.media.BoardFeedbackController
import com.chessme.core.designsystem.board.ChessBoard
import com.chessme.core.designsystem.board.ChessPieceVectorRenderer.drawableResFor
import com.chessme.core.designsystem.components.ChessMeIconButton
import com.chessme.core.designsystem.components.ChessMePrimaryButton
import com.chessme.core.designsystem.components.ChessMeSegmentedControl
import com.chessme.core.designsystem.components.HairlineCard
import com.chessme.core.designsystem.components.HairlineDivider
import com.chessme.core.designsystem.theme.ChessMeRadii
import com.chessme.core.designsystem.theme.ChessMeTypography
import com.chessme.core.designsystem.theme.LocalChessMePalette
import com.chessme.core.designsystem.theme.boardColorsFor
import com.chessme.core.designsystem.theme.buildChessMePalette
import kotlinx.coroutines.launch

/**
 * Matches Stitch "You & Appearance Studio" pixel-for-pixel:
 * Profile header + JSON Backup, unified 3-column hairline stats, 4-Pillar Skill Radar,
 * all 5 Full-App Themes (with Pop Duotone swatches), 8 Board Palettes, 5 Exact Piece Sets, and Settings.
 */
@Composable
fun YouProfileScreen(
    contentRepo: ContentDatabaseRepository,
    journalRepo: UserJournalRepository,
    prefsRepo: UserPreferencesRepository,
    feedback: BoardFeedbackController,
    preferences: AppPreferences,
    revision: Long,
    onOpenPieceStudio: () -> Unit
) {
    val palette = LocalChessMePalette.current
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val allLessons = remember { contentRepo.getAllLessons() }
    val stats = remember(revision) { journalRepo.getUserStats(allLessons) }

    var showRestoreDialog by remember { mutableStateOf(false) }
    var restoreJson by remember { mutableStateOf("") }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var backupBanner by remember { mutableStateOf<String?>(null) }
    val resolver = LocalContext.current.contentResolver
    var showExport by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var selectedBackup by remember { mutableStateOf<Uri?>(null) }
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) {
                    requireNotNull(resolver.openOutputStream(uri, "wt")).buffered().use {
                        journalRepo.writeBackup(it, preferences, allLessons)
                    }
                }
                backupBanner = "Backup saved"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                backupBanner = "Could not save the backup. Check available space or choose another folder."
            } finally {
                busy = false
            }
        }
    }
    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedBackup = uri
            restoreJson = ""
            restoreError = null
            showRestoreDialog = true
        }
    }
    var showRenameDialog by remember { mutableStateOf(false) }
    var draftName by remember(preferences.profileName) { mutableStateOf(preferences.profileName) }

    val weakestPillar = remember(stats) {
        val pairs = listOf(
            "Openings" to stats.openingsMasteryPct,
            "Tactics" to stats.tacticsMasteryPct,
            "Middlegame" to stats.middlegameMasteryPct,
            "Endgames" to stats.endgameMasteryPct
        )
        pairs.minBy { it.second }.first
    }

    val previewPosition = remember {
        Position.fromFen("r1bqkbnr/1ppp1ppp/p1n5/4p3/B3P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 4").getOrDefault(Position.INITIAL)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // Profile Header (tappable to rename local profile)
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(ChessMeRadii.control)
                    .clickable(role = Role.Button) {
                        draftName = preferences.profileName
                        showRenameDialog = true
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(ChessMeRadii.control)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        preferences.profileName.firstOrNull()?.uppercase() ?: "A",
                        style = ChessMeTypography.headlineMedium,
                        color = palette.onAccent
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            preferences.profileName,
                            style = ChessMeTypography.headlineMedium,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit profile name",
                            tint = palette.mutedText,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text("Offline chess journal", style = ChessMeTypography.bodySmall, color = palette.secondaryText)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                ChessMeIconButton(
                    icon = Icons.Outlined.Download,
                    contentDescription = "Export JSON backup",
                    onClick = {
                        if (!busy) showExport = true
                    }
                )
                ChessMeIconButton(
                    icon = Icons.Outlined.Upload,
                    contentDescription = "Restore JSON backup",
                    onClick = {
                        if (!busy) {
                            selectedBackup = null
                            restoreJson = ""
                            restoreError = null
                            showRestoreDialog = true
                        }
                    }
                )
            }
        }

        if (busy) Text("Updating backup…", color = palette.accent)
        else if (backupBanner != null) {
            Text(
                backupBanner!!,
                style = ChessMeTypography.bodySmall,
                color = palette.accent,
                modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }
            )
        }

        HairlineDivider()
        Spacer(modifier = Modifier.height(14.dp))

        stats.placementEstimate?.let { estimate ->
            Text("Placement · $estimate  /  Tier ${stats.recommendedTier}", style = ChessMeTypography.bodyMedium,
                color = palette.secondaryText, modifier = Modifier.padding(bottom = 10.dp))
        }
        HairlineCard(modifier = Modifier.padding(bottom = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatColumn(
                    label = "Local Elo",
                    value = "${stats.localPlayElo}",
                    delta = if (stats.eloDeltaMonth != 0) "${if (stats.eloDeltaMonth > 0) "+" else ""}${stats.eloDeltaMonth} overall" else "Rated offline",
                    modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.width(1.dp).height(44.dp).background(palette.hairline))
                StatColumn(
                    label = "Puzzles",
                    value = "${stats.puzzleRating}",
                    delta = "${stats.bestPuzzleStreak} best",
                    modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.width(1.dp).height(44.dp).background(palette.hairline))
                StatColumn(
                    label = "Streak",
                    value = "${stats.dailyStreakDays}d",
                    delta = "${stats.totalXp} XP",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4-Pillar Skill Radar card
        HairlineCard(modifier = Modifier.padding(bottom = 14.dp)) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("4-pillar skill radar", style = ChessMeTypography.sectionTitle, color = palette.primaryText)
                    Text("Coach insight", style = ChessMeTypography.bodySmall, color = palette.accent)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SkillRadarChart(
                        openings = stats.openingsMasteryPct / 100f,
                        tactics = stats.tacticsMasteryPct / 100f,
                        middlegame = stats.middlegameMasteryPct / 100f,
                        endgames = stats.endgameMasteryPct / 100f,
                        modifier = Modifier.size(104.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RadarMetricRow("Openings", stats.openingsMasteryPct, highlight = false)
                        RadarMetricRow("Tactics", stats.tacticsMasteryPct, highlight = true)
                        RadarMetricRow("Middlegame", stats.middlegameMasteryPct, highlight = false)
                        RadarMetricRow("Endgames", stats.endgameMasteryPct, highlight = false)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Your least practiced area is $weakestPillar. Choose a lesson there for your next session.",
                    style = ChessMeTypography.bodySmall,
                    color = palette.secondaryText
                )
            }
        }

        // Appearance Studio Card — ALL 5 Full-App Themes + 8 Board Palettes + 5 Exact Piece Sets
        HairlineCard(modifier = Modifier.padding(bottom = 14.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Appearance studio", style = ChessMeTypography.sectionTitle, color = palette.primaryText)
                    Box(modifier = Modifier.size(64.dp)) {
                        ChessBoard(
                            position = previewPosition,
                            interactive = false,
                            pieceSet = preferences.pieceSet,
                            hatchedDarkSquares = preferences.hatchedDarkSquares,
                            coordinatesMode = com.chessme.core.database.CoordinatesMode.OFF
                        )
                    }
                }

                // Row 1 of Themes (3 calm reading-first tiles: Paper & Sage, Warm Sepia, Obsidian)
                val paperPal = remember { buildChessMePalette(AppPreferences(appTheme = AppThemeId.PAPER_SAGE)) }
                val sepiaPal = remember { buildChessMePalette(AppPreferences(appTheme = AppThemeId.WARM_SEPIA)) }
                val obsidianPal = remember { buildChessMePalette(AppPreferences(appTheme = AppThemeId.OBSIDIAN_AMBER)) }
                val forestPal = remember { buildChessMePalette(AppPreferences(appTheme = AppThemeId.FOREST_CHAMPAGNE)) }
                val popPal = remember(preferences.duotoneSwatch) {
                    buildChessMePalette(AppPreferences(appTheme = AppThemeId.POP_DUOTONE, duotoneSwatch = preferences.duotoneSwatch))
                }
                val glacierPal = remember { buildChessMePalette(AppPreferences(appTheme = AppThemeId.MIDNIGHT_GLACIER)) }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeTile(
                        title = "Paper & Sage",
                        bg = paperPal.pageBackground,
                        fg = paperPal.primaryText,
                        dots = listOf(paperPal.accent, paperPal.board.lightSquare),
                        selected = preferences.appTheme == AppThemeId.PAPER_SAGE,
                        modifier = Modifier.weight(1f)
                    ) { scope.launch { prefsRepo.update { it.copy(appTheme = AppThemeId.PAPER_SAGE) } } }

                    ThemeTile(
                        title = "Warm Sepia",
                        bg = sepiaPal.pageBackground,
                        fg = sepiaPal.primaryText,
                        dots = listOf(sepiaPal.accent, sepiaPal.board.darkSquare),
                        selected = preferences.appTheme == AppThemeId.WARM_SEPIA,
                        modifier = Modifier.weight(1f)
                    ) { scope.launch { prefsRepo.update { it.copy(appTheme = AppThemeId.WARM_SEPIA) } } }

                    ThemeTile(
                        title = "Obsidian",
                        bg = obsidianPal.pageBackground,
                        fg = obsidianPal.primaryText,
                        dots = listOf(obsidianPal.accent, obsidianPal.board.darkSquare),
                        selected = preferences.appTheme == AppThemeId.OBSIDIAN_AMBER,
                        modifier = Modifier.weight(1f)
                    ) { scope.launch { prefsRepo.update { it.copy(appTheme = AppThemeId.OBSIDIAN_AMBER) } } }
                }

                // Row 2 of Themes (Forest, Pop Duotone with 4 accessible swatch dots, Midnight Glacier)
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeTile(
                        title = "Forest",
                        bg = forestPal.pageBackground,
                        fg = forestPal.primaryText,
                        dots = listOf(forestPal.accent, forestPal.board.darkSquare),
                        selected = preferences.appTheme == AppThemeId.FOREST_CHAMPAGNE,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) { scope.launch { prefsRepo.update { it.copy(appTheme = AppThemeId.FOREST_CHAMPAGNE) } } }

                    val popSelected = preferences.appTheme == AppThemeId.POP_DUOTONE
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(ChessMeRadii.control)
                            .background(popPal.pageBackground)
                            .border(
                                width = if (popSelected) 1.5.dp else 1.dp,
                                color = if (popSelected) palette.accent else palette.hairline,
                                shape = ChessMeRadii.control
                            )
                            .clickable(role = Role.Button) {
                                scope.launch {
                                    prefsRepo.update {
                                        it.copy(appTheme = AppThemeId.POP_DUOTONE, hatchedDarkSquares = true)
                                    }
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DuotoneSwatch.entries.forEach { swatch ->
                                val swatchColor = buildChessMePalette(
                                    AppPreferences(appTheme = AppThemeId.POP_DUOTONE, duotoneSwatch = swatch)
                                ).accent
                                val isCurrentSwatch = popSelected && preferences.duotoneSwatch == swatch
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                        .clip(CircleShape)
                                        .semantics { contentDescription = "Pop Duotone ${swatch.displayName}" }
                                        .clickable(role = Role.Button) {
                                            scope.launch {
                                                prefsRepo.update {
                                                    it.copy(
                                                        appTheme = AppThemeId.POP_DUOTONE,
                                                        duotoneSwatch = swatch,
                                                        hatchedDarkSquares = true
                                                    )
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                            .then(
                                                if (isCurrentSwatch) Modifier.border(2.dp, popPal.primaryText, CircleShape)
                                                else Modifier
                                            )
                                    )
                                }
                            }
                        }
                        Text(
                            "Pop Duotone",
                            style = ChessMeTypography.bodySmall,
                            color = popPal.primaryText,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    ThemeTile(
                        title = "Glacier",
                        bg = glacierPal.pageBackground,
                        fg = glacierPal.primaryText,
                        dots = listOf(glacierPal.accent, glacierPal.board.darkSquare),
                        selected = preferences.appTheme == AppThemeId.MIDNIGHT_GLACIER,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) { scope.launch { prefsRepo.update { it.copy(appTheme = AppThemeId.MIDNIGHT_GLACIER) } } }
                }

                // All 8 Board Palette Swatches with 40dp+ hit targets & semantics
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Board palette", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                        Text(
                            preferences.effectiveBoardPalette().displayName,
                            style = ChessMeTypography.monoSmall,
                            color = palette.mutedText
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(BoardPaletteId.entries) { bp ->
                            val bc = boardColorsFor(bp)
                            val active = preferences.effectiveBoardPalette() == bp
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .semantics { contentDescription = "${bp.displayName} board palette" }
                                    .clickable(role = Role.Button) {
                                        scope.launch {
                                            prefsRepo.update { it.copy(boardPalette = bp, syncBoardWithTheme = false) }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(bc.darkSquare)
                                        .border(
                                            width = if (active) 2.5.dp else 1.dp,
                                            color = if (active) palette.accent else palette.hairline,
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }
                }

                // Piece Style quick selector + "5 sets ->" link into Piece Studio
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Piece style", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                    Box(
                        modifier = Modifier
                            .sizeIn(minHeight = 36.dp)
                            .clip(ChessMeRadii.tag)
                            .clickable(role = Role.Button, onClick = onOpenPieceStudio)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "5 sets →",
                            style = ChessMeTypography.monoSmall,
                            color = palette.accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PieceSetId.CBURNETT, PieceSetId.POP_STICKER, PieceSetId.KOSAL, PieceSetId.MERIDA).forEach { set ->
                        val active = preferences.pieceSet == set
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(ChessMeRadii.control)
                                .background(if (active) palette.accentSoft else palette.raisedSurface)
                                .border(1.dp, if (active) palette.accent else palette.hairline, ChessMeRadii.control)
                                .clickable {
                                    scope.launch { prefsRepo.update { it.copy(pieceSet = set) } }
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Image(
                                painter = painterResource(drawableResFor(set, ChessColor.WHITE, PieceType.KNIGHT)),
                                contentDescription = set.displayName,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = if (set == PieceSetId.POP_STICKER) "Sticker" else set.displayName,
                                style = ChessMeTypography.bodySmall,
                                color = if (active) palette.accent else palette.primaryText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                HairlineDivider()
                TogglePrefRow(
                    title = "Sync board with theme",
                    checked = preferences.syncBoardWithTheme,
                    onCheckedChange = { v -> scope.launch { prefsRepo.update { it.copy(syncBoardWithTheme = v) } } }
                )
            }
        }

        // Board & Audio Preferences Ledger
        HairlineCard(modifier = Modifier.padding(bottom = 18.dp)) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                TogglePrefRow(
                    title = "Hatched dark squares",
                    checked = preferences.hatchedDarkSquares,
                    onCheckedChange = { v -> scope.launch { prefsRepo.update { it.copy(hatchedDarkSquares = v) } } }
                )
                HairlineDivider()
                TogglePrefRow(
                    title = "Board sound effects",
                    checked = preferences.soundEnabled,
                    onCheckedChange = { v -> scope.launch { prefsRepo.update { it.copy(soundEnabled = v) } } }
                )
                if (preferences.soundEnabled) {
                    Column(
                        modifier = Modifier.padding(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Board sound", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                            Text("Tap to preview", style = ChessMeTypography.monoSmall, color = palette.mutedText)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SoundPackId.entries.forEach { pack ->
                                val active = preferences.soundPack == pack
                                val shortLabel = when (pack) {
                                    SoundPackId.CLASSIC_WOOD -> "Wood"
                                    SoundPackId.TOURNAMENT_MARBLE -> "Stone"
                                    SoundPackId.MODERN_CLUB -> "Crisp"
                                    SoundPackId.SOFT_FELT -> "Felt"
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(ChessMeRadii.control)
                                        .background(if (active) palette.accentSoft else palette.raisedSurface)
                                        .border(1.dp, if (active) palette.accent else palette.hairline, ChessMeRadii.control)
                                        .clickable(role = Role.Button) {
                                            feedback.previewPack(pack, preferences.hapticsEnabled)
                                            scope.launch { prefsRepo.update { it.copy(soundPack = pack) } }
                                        }
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = shortLabel,
                                        style = ChessMeTypography.labelMedium,
                                        color = if (active) palette.accent else palette.primaryText,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${preferences.soundPack.displayName} · ${preferences.soundPack.subtitle}",
                            style = ChessMeTypography.bodySmall,
                            color = palette.secondaryText
                        )
                    }
                }
                HairlineDivider()
                TogglePrefRow(
                    title = "Tactile haptics",
                    checked = preferences.hapticsEnabled,
                    onCheckedChange = { v -> scope.launch { prefsRepo.update { it.copy(hapticsEnabled = v) } } }
                )
                HairlineDivider()
                TogglePrefRow(
                    title = "Coach voice (offline TTS)",
                    checked = preferences.ttsEnabled,
                    onCheckedChange = { v -> scope.launch { prefsRepo.update { it.copy(ttsEnabled = v) } } }
                )
                HairlineDivider()
                TogglePrefRow(
                    title = "Move confirmation",
                    checked = preferences.moveConfirmation,
                    onCheckedChange = { v -> scope.launch { prefsRepo.update { it.copy(moveConfirmation = v) } } }
                )
                HairlineDivider()
                Column(modifier = Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Coordinates", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                    ChessMeSegmentedControl(
                        options = CoordinatesMode.entries.map { it.displayName },
                        selectedIndex = preferences.coordinatesMode.ordinal,
                        onSelected = { idx ->
                            scope.launch { prefsRepo.update { it.copy(coordinatesMode = CoordinatesMode.entries[idx]) } }
                        }
                    )
                }
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Profile name", style = ChessMeTypography.headlineMedium) },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { if (it.length <= 24) draftName = it },
                    placeholder = { Text("Your name on saved games & PGNs") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val cleaned = draftName.trim()
                    if (cleaned.isNotEmpty()) {
                        scope.launch { prefsRepo.update { it.copy(profileName = cleaned) } }
                    }
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showExport) {
        AlertDialog(
            onDismissRequest = { showExport = false },
            title = { Text("Back up your journal") },
            text = {
                Column {
                    Text("Save games, settings, repertoire and training progress. Choose a private location for your file.")
                    TextButton(onClick = {
                        showExport = false
                        scope.launch {
                            busy = true
                            try {
                                val text = withContext(Dispatchers.IO) { journalRepo.exportBackupJson(preferences, allLessons) }
                                if (text.length > 200_000) {
                                    backupBanner = "This journal is too large to copy. Save it as a file."
                                } else {
                                    clipboard.setText(AnnotatedString(text))
                                    backupBanner = "Backup copied to clipboard"
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                backupBanner = "Could not copy this backup. Try saving a file."
                            } finally {
                                busy = false
                            }
                        }
                    }) { Text("Copy JSON to clipboard") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showExport = false
                    createDocument.launch("ChessMe-${java.time.LocalDate.now()}.json")
                }) { Text("Save file") }
            },
            dismissButton = { TextButton(onClick = { showExport = false }) { Text("Cancel") } }
        )
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { if (!busy) showRestoreDialog = false },
            title = { Text("Restore a backup") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Adds saved games and updates matching training records, repertoire, ratings and preferences. Back up this journal first if you want to keep a copy.")
                    TextButton(enabled = !busy, onClick = {
                        openDocument.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    }) { Text(if (selectedBackup == null) "Choose file" else "Choose another file") }
                    if (selectedBackup == null) {
                        OutlinedTextField(
                            value = restoreJson,
                            onValueChange = { restoreJson = it; restoreError = null },
                            enabled = !busy,
                            placeholder = { Text("Or paste your JSON backup") },
                            minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(selectedBackup?.lastPathSegment?.substringAfterLast('/') ?: "File selected")
                    }
                    restoreError?.let { Text(it, color = palette.negative, style = ChessMeTypography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && (selectedBackup != null || restoreJson.isNotBlank()), onClick = {
                    val file = selectedBackup
                    busy = true
                    scope.launch {
                        try {
                            val payload = withContext(Dispatchers.IO) {
                                if (file == null) journalRepo.parseBackup(restoreJson)
                                else requireNotNull(resolver.openInputStream(file)).buffered().use(journalRepo::readBackup)
                            }
                            val updated = withContext(NonCancellable + Dispatchers.IO) {
                                val imported = journalRepo.restoreBackup(payload)
                                runCatching { prefsRepo.update { imported } }.isSuccess
                            }
                            backupBanner = if (updated) "Backup restored"
                                else "Journal restored. Settings could not be saved. Check storage and retry."
                            restoreJson = ""
                            selectedBackup = null
                            showRestoreDialog = false
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            restoreError = "Could not restore this backup. Check the file or paste the complete JSON."
                        } finally {
                            busy = false
                        }
                    }
                }) { Text(if (busy) "Restoring…" else "Restore") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { showRestoreDialog = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Dedicated "Piece styles" Studio matching our 2 Stitch Piece Studio screens:
 * Live full-width 8x8 showcase board + all 5 exact open-source Vector Drawable piece sets
 * (CBurnett Classic, Pop Sticker, Kosal, Merida, Alpha) + all 8 board swatches + Hatched dark squares toggle!
 */
@Composable
fun PieceStudioScreen(
    prefsRepo: UserPreferencesRepository,
    preferences: AppPreferences,
    onBack: () -> Unit
) {
    val palette = LocalChessMePalette.current
    val scope = rememberCoroutineScope()

    var draftSet by remember(preferences.pieceSet) { mutableStateOf(preferences.pieceSet) }
    var draftHatched by remember(preferences.hatchedDarkSquares) { mutableStateOf(preferences.hatchedDarkSquares) }
    var draftBoardPalette by remember(preferences.boardPalette, preferences.syncBoardWithTheme, preferences.appTheme, preferences.duotoneSwatch) {
        mutableStateOf(preferences.effectiveBoardPalette())
    }
    var boardPaletteTouched by remember { mutableStateOf(false) }

    val previewPrefs = remember(preferences, draftBoardPalette, boardPaletteTouched) {
        if (boardPaletteTouched) preferences.copy(boardPalette = draftBoardPalette, syncBoardWithTheme = false)
        else preferences
    }
    val previewPalette = remember(previewPrefs) { buildChessMePalette(previewPrefs) }

    val showcasePos = remember(draftSet) {
        val fen = if (draftSet == PieceSetId.CBURNETT) {
            "rnbqkb1r/ppp2ppp/5n2/3pp3/4PP2/2N5/PPPP2PP/R1BQKBNR w KQkq - 0 4" // Vienna Gambit
        } else {
            "r1bqkbnr/1ppp1ppp/p1n5/4p3/B3P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 4" // Ruy Lopez
        }
        Position.fromFen(fen).getOrDefault(Position.INITIAL)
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
                Text("Piece styles", style = ChessMeTypography.headlineMedium, color = palette.primaryText)
            }
            Text("${PieceSetId.entries.size} sets", style = ChessMeTypography.monoSmall, color = palette.mutedText)
        }

        // Full-width live 8x8 preview board using draft palette + piece set + hatched toggle
        androidx.compose.runtime.CompositionLocalProvider(LocalChessMePalette provides previewPalette) {
            ChessBoard(
                position = showcasePos,
                interactive = false,
                pieceSet = draftSet,
                hatchedDarkSquares = draftHatched,
                coordinatesMode = preferences.coordinatesMode
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${draftSet.displayName} · ${draftSet.subtitle}", style = ChessMeTypography.bodySmall, color = palette.secondaryText)
            Text(
                if (draftSet == PieceSetId.CBURNETT) "4. fxe5" else "4. Ba4",
                style = ChessMeTypography.monoSmall,
                color = palette.accent
            )
        }

        // All 5 Exact Vector Piece Sets row
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Piece set", style = ChessMeTypography.sectionTitle, color = palette.primaryText)
            Text("${draftSet.displayName} active", style = ChessMeTypography.bodySmall, color = palette.accent)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PieceSetId.entries.forEach { set ->
                val active = draftSet == set
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ChessMeRadii.control)
                        .background(if (active) palette.accentSoft else palette.cardSurface)
                        .border(
                            width = if (active) 1.5.dp else 1.dp,
                            color = if (active) palette.accent else palette.hairline,
                            shape = ChessMeRadii.control
                        )
                        .clickable(role = Role.Button) {
                            draftSet = set
                            if (set == PieceSetId.POP_STICKER) draftHatched = true
                        }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Image(
                        painter = painterResource(
                            drawableResFor(
                                set,
                                if (set == PieceSetId.POP_STICKER) ChessColor.BLACK else ChessColor.WHITE,
                                PieceType.KNIGHT
                            )
                        ),
                        contentDescription = set.displayName,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = if (set == PieceSetId.POP_STICKER) "Sticker" else set.displayName,
                        style = ChessMeTypography.bodySmall,
                        color = if (active) palette.accent else palette.primaryText,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // All 8 Board Palettes (draft-until-Apply) + Hatched toggle + Apply CTA card
        HairlineCard(modifier = Modifier.padding(bottom = 18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Board palette", style = ChessMeTypography.labelMedium, color = palette.primaryText)
                        Text(draftBoardPalette.displayName, style = ChessMeTypography.monoSmall, color = palette.mutedText)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(BoardPaletteId.entries) { bp ->
                            val active = draftBoardPalette == bp
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .semantics { contentDescription = "${bp.displayName} board palette" }
                                    .clickable(role = Role.Button) {
                                        draftBoardPalette = bp
                                        boardPaletteTouched = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(boardColorsFor(bp).darkSquare)
                                        .border(if (active) 2.5.dp else 1.dp, if (active) palette.accent else palette.hairline, CircleShape)
                                )
                            }
                        }
                    }
                }
                HairlineDivider()
                TogglePrefRow(
                    title = "Hatched dark squares",
                    checked = draftHatched,
                    onCheckedChange = { draftHatched = it }
                )
                ChessMePrimaryButton(
                    text = "Apply piece style",
                    onClick = {
                        scope.launch {
                            prefsRepo.update {
                                it.copy(
                                    pieceSet = draftSet,
                                    hatchedDarkSquares = draftHatched,
                                    boardPalette = if (boardPaletteTouched) draftBoardPalette else it.boardPalette,
                                    syncBoardWithTheme = if (boardPaletteTouched) false else it.syncBoardWithTheme
                                )
                            }
                            onBack()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String, delta: String, modifier: Modifier = Modifier) {
    val palette = LocalChessMePalette.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = ChessMeTypography.bodySmall, color = palette.secondaryText)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, style = ChessMeTypography.clockLarge, color = palette.primaryText)
        Text(delta, style = ChessMeTypography.monoSmall, color = palette.mutedText, maxLines = 1)
    }
}

@Composable
private fun RadarMetricRow(label: String, pct: Int, highlight: Boolean) {
    val palette = LocalChessMePalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = ChessMeTypography.bodySmall, color = palette.secondaryText)
        Text("$pct%", style = ChessMeTypography.monoSmall, color = if (highlight) palette.accent else palette.primaryText)
    }
}

@Composable
private fun SkillRadarChart(
    openings: Float,
    tactics: Float,
    middlegame: Float,
    endgames: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalChessMePalette.current
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.44f

        // Concentric diamond guides
        for (ring in listOf(0.35f, 0.7f, 1f)) {
            val rr = r * ring
            val diamond = Path().apply {
                moveTo(cx, cy - rr)
                lineTo(cx + rr, cy)
                lineTo(cx, cy + rr)
                lineTo(cx - rr, cy)
                close()
            }
            drawPath(diamond, color = palette.hairline, style = Stroke(width = 1.5f))
        }
        drawLine(palette.hairline, Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = 1f)
        drawLine(palette.hairline, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = 1f)

        // Data polygon (Top=Openings, Right=Tactics, Bottom=Middlegame, Left=Endgames)
        val pTop = Offset(cx, cy - r * openings.coerceIn(0.1f, 1f))
        val pRight = Offset(cx + r * tactics.coerceIn(0.1f, 1f), cy)
        val pBottom = Offset(cx, cy + r * middlegame.coerceIn(0.1f, 1f))
        val pLeft = Offset(cx - r * endgames.coerceIn(0.1f, 1f), cy)

        val poly = Path().apply {
            moveTo(pTop.x, pTop.y)
            lineTo(pRight.x, pRight.y)
            lineTo(pBottom.x, pBottom.y)
            lineTo(pLeft.x, pLeft.y)
            close()
        }
        drawPath(poly, color = palette.accent.copy(alpha = 0.18f))
        drawPath(poly, color = palette.accent, style = Stroke(width = 2.5f))
        listOf(pTop, pRight, pBottom, pLeft).forEach { pt ->
            drawCircle(color = palette.accent, radius = 4f, center = pt)
        }
    }
}

@Composable
private fun ThemeTile(
    title: String,
    bg: Color,
    fg: Color,
    dots: List<Color>,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalChessMePalette.current
    Column(
        modifier = modifier
            .clip(ChessMeRadii.control)
            .background(bg)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.accent else palette.hairline,
                shape = ChessMeRadii.control
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            dots.forEach { d ->
                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(d))
            }
        }
        Text(title, style = ChessMeTypography.bodySmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TogglePrefRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalChessMePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = ChessMeTypography.labelMedium, color = palette.primaryText)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent
            )
        )
    }
}
