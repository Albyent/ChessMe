package com.chessme.core.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chessme.core.chess.Color as ChessColor
import com.chessme.core.chess.PieceType
import com.chessme.core.coach.MoveClassification
import com.chessme.core.database.PieceSetId
import com.chessme.core.designsystem.board.ChessPieceVectorRenderer.drawableResFor
import com.chessme.core.designsystem.theme.ChessMeRadii
import com.chessme.core.designsystem.theme.ChessMeSpacing
import com.chessme.core.designsystem.theme.ChessMeTypography
import com.chessme.core.designsystem.theme.LocalChessMePalette

@Composable
fun Modifier.chessSessionWidth(): Modifier {
    val window = LocalWindowInfo.current.containerSize
    val maxWidth = if (window.width > window.height && window.height > 0) {
        with(LocalDensity.current) { window.height.toDp() }.coerceAtLeast(280.dp)
    } else 560.dp
    return wrapContentWidth().widthIn(max = maxWidth).fillMaxSize()
}

/**
 * Unslop signature component: compact 4dp-radius algebraic move keycap styled like a physical scorebook entry.
 */
@Composable
fun AlgebraicMoveKeycap(
    notation: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentBorder: Color? = null,
    onClick: (() -> Unit)? = null
) {
    val palette = LocalChessMePalette.current
    val bg = if (highlighted) palette.accentSoft else palette.raisedSurface
    val border = accentBorder ?: if (highlighted) palette.accent.copy(alpha = 0.55f) else palette.hairline
    val fg = if (highlighted) palette.accent else palette.primaryText

    val touchTarget = if (onClick == null) Modifier else Modifier
        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        .clip(ChessMeRadii.control)
        .clickable(role = Role.Button, onClick = onClick)
    Box(modifier.then(touchTarget), contentAlignment = Alignment.Center) {
        Text(
            text = notation,
            style = ChessMeTypography.monoMedium,
            color = fg,
            modifier = Modifier
                .clip(ChessMeRadii.keycap)
                .background(bg)
                .border(1.dp, border, ChessMeRadii.keycap)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun HairlineCard(
    modifier: Modifier = Modifier,
    accentBorder: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalChessMePalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ChessMeRadii.card)
            .background(palette.cardSurface)
            .border(1.dp, accentBorder ?: palette.hairline, ChessMeRadii.card)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        content = content
    )
}

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    val palette = LocalChessMePalette.current
    HorizontalDivider(modifier = modifier, thickness = 1.dp, color = palette.hairline)
}

@Composable
fun ChessMeIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    tint: Color? = null
) {
    val palette = LocalChessMePalette.current
    val iconTint = tint ?: if (selected) palette.accent else palette.primaryText

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(ChessMeRadii.control)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(ChessMeRadii.control)
                .background(if (selected) palette.accentSoft else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription, tint = iconTint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun ChessMeScreenHeader(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val palette = LocalChessMePalette.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChessMeSpacing.gap)
    ) {
        ChessMeIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack)
        Text(
            title,
            style = ChessMeTypography.headlineMedium,
            color = palette.primaryText,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        actions()
    }
}

@Composable
fun ChessMeTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val palette = LocalChessMePalette.current
    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(ChessMeRadii.control)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, style = ChessMeTypography.labelMedium,
            color = if (enabled) palette.accent else palette.mutedText
        )
    }
}

@Composable
fun ChessMeBoardActions(
    primary: @Composable (Modifier) -> Unit,
    secondary: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 248.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(ChessMeSpacing.gap)) {
                primary(Modifier.fillMaxWidth())
                secondary(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(ChessMeSpacing.gap)) {
                secondary(Modifier.weight(1f))
                primary(Modifier.weight(1.5f))
            }
        }
    }
}

@Composable
fun ChessMePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val palette = LocalChessMePalette.current
    val bg = if (enabled) palette.primaryButtonBg else palette.raisedSurface
    val fg = if (enabled) palette.primaryButtonFg else palette.mutedText
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = ChessMeRadii.cta,
        color = bg,
        contentColor = fg
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = ChessMeTypography.titleMedium,
                color = fg,
                softWrap = true
            )
        }
    }
}

@Composable
fun ChessMeSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    selected: Boolean = false,
    enabled: Boolean = true
) {
    val palette = LocalChessMePalette.current
    val bg = when {
        !enabled -> palette.raisedSurface
        selected -> palette.accentSoft
        else -> palette.cardSurface
    }
    val border = when {
        !enabled -> palette.hairline
        selected -> palette.accent.copy(alpha = 0.6f)
        else -> palette.hairline
    }
    val fg = when {
        !enabled -> palette.mutedText
        selected -> palette.accent
        else -> palette.primaryText
    }

    CompositionLocalProvider(LocalContentColor provides fg) {
        Row(
            modifier = modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(ChessMeRadii.control)
                .background(bg)
                .border(1.dp, border, ChessMeRadii.control)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (!enabled) palette.mutedText else if (selected) palette.accent else palette.secondaryText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = ChessMeTypography.labelMedium,
                color = fg,
                softWrap = true
            )
        }
    }
}

@Composable
fun ChessMeSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChessMePalette.current
    Row(
        modifier = modifier
            .fillMaxWidth().selectableGroup()
            .clip(ChessMeRadii.cta)
            .background(palette.raisedSurface)
            .border(1.dp, palette.hairline, ChessMeRadii.cta)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val active = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(ChessMeRadii.tag)
                    .background(if (active) palette.cardSurface else Color.Transparent)
                    .then(
                        if (active) Modifier.border(1.dp, palette.hairline, ChessMeRadii.tag)
                        else Modifier
                    )
                    .selectable(selected = active, role = Role.Tab) { onSelected(idx) }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = ChessMeTypography.labelMedium,
                    color = if (active) palette.primaryText else palette.secondaryText,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun WinDrawLossBar(
    whitePct: Int,
    drawPct: Int,
    blackPct: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalChessMePalette.current
    val total = (whitePct + drawPct + blackPct).coerceAtLeast(1).toFloat()
    val whiteBarColor = if (palette.isDark) palette.primaryText.copy(alpha = 0.85f) else palette.primaryText.copy(alpha = 0.14f)
    val blackBarColor = if (palette.isDark) palette.pageBackground.copy(alpha = 0.88f) else palette.primaryText.copy(alpha = 0.82f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(palette.raisedSurface)
            .border(0.5.dp, palette.hairline, RoundedCornerShape(3.dp))
    ) {
        if (whitePct > 0) {
            Box(
                modifier = Modifier
                    .weight(whitePct / total)
                    .fillMaxHeight()
                    .background(whiteBarColor)
            )
        }
        if (drawPct > 0) {
            Box(
                modifier = Modifier
                    .weight(drawPct / total)
                    .fillMaxHeight()
                    .background(palette.mutedText.copy(alpha = 0.55f))
            )
        }
        if (blackPct > 0) {
            Box(
                modifier = Modifier
                    .weight(blackPct / total)
                    .fillMaxHeight()
                    .background(blackBarColor)
            )
        }
    }
}

@Composable
fun MoveClassificationLabel(
    classification: MoveClassification,
    modifier: Modifier = Modifier
) {
    val palette = LocalChessMePalette.current
    val (bg, _) = palette.moveQuality.colorsFor(classification)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(bg)
        )
        Text(
            text = if (classification.symbol.isNotEmpty() && classification != MoveClassification.BOOK) {
                "${classification.symbol} ${classification.label}"
            } else {
                classification.label
            },
            style = ChessMeTypography.labelMedium,
            color = if (classification.isMistakeOrWorse) palette.negative else palette.accent
        )
    }
}

@Composable
fun PieceCrestBadge(
    pieceType: PieceType,
    selected: Boolean,
    modifier: Modifier = Modifier,
    pieceSet: PieceSetId = PieceSetId.CBURNETT
) {
    val palette = LocalChessMePalette.current
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(ChessMeRadii.control)
            .background(if (selected) palette.accent else palette.raisedSurface)
            .border(1.dp, if (selected) palette.accent else palette.hairline, ChessMeRadii.control),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(
                drawableResFor(
                    pieceSet = pieceSet,
                    color = if (selected) ChessColor.WHITE else ChessColor.BLACK,
                    type = pieceType
                )
            ),
            contentDescription = pieceType.name,
            modifier = Modifier.size(26.dp)
        )
    }
}

enum class ChessMeTab(val label: String, val icon: ImageVector) {
    LEARN("Learn", Icons.Outlined.AutoStories),
    OPENINGS("Openings", Icons.AutoMirrored.Outlined.MenuBook),
    PLAY("Play", Icons.Outlined.SportsEsports),
    ANALYZE("Analyze", Icons.Outlined.BarChart),
    YOU("You", Icons.Outlined.Person)
}

@Composable
fun ChessMeBottomBar(
    currentTab: ChessMeTab,
    onTabSelected: (ChessMeTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChessMePalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.cardSurface)
            .navigationBarsPadding()
    ) {
        HairlineDivider()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val scrollable = maxWidth < 304.dp * LocalDensity.current.fontScale
            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup()
                    .then(if (scrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChessMeTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    val bringIntoView = remember { BringIntoViewRequester() }
                    LaunchedEffect(scrollable, selected) {
                        if (scrollable && selected) bringIntoView.bringIntoView()
                    }
                    val weight = when (tab) {
                        ChessMeTab.OPENINGS -> 1.25f
                        ChessMeTab.ANALYZE -> 1.15f
                        else -> 1f
                    }
                    val tabWidth = if (scrollable) Modifier.widthIn(min = 64.dp) else Modifier.weight(weight)
                    val foreground = if (selected) palette.accent else palette.mutedText
                    Column(
                        modifier = tabWidth.bringIntoViewRequester(bringIntoView)
                            .heightIn(min = 56.dp)
                            .selectable(selected = selected, role = Role.Tab) { onTabSelected(tab) }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                    ) {
                        Box(
                            modifier = Modifier.size(width = 36.dp, height = 24.dp)
                                .clip(ChessMeRadii.control)
                                .background(if (selected) palette.accentSoft else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tab.icon, contentDescription = null, tint = foreground, modifier = Modifier.size(18.dp))
                        }
                        Text(tab.label, style = ChessMeTypography.bodySmall, color = foreground)
                    }
                }
            }
        }
    }
}
