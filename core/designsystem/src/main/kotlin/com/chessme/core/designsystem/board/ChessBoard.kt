package com.chessme.core.designsystem.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.chessme.core.chess.Color as ChessColor
import com.chessme.core.chess.Move
import com.chessme.core.chess.Piece
import com.chessme.core.chess.Position
import com.chessme.core.chess.SanCodec
import com.chessme.core.chess.Square
import com.chessme.core.coach.ArrowKind
import com.chessme.core.coach.BoardArrow
import com.chessme.core.coach.MoveClassification
import com.chessme.core.database.CoordinatesMode
import com.chessme.core.database.PieceSetId
import com.chessme.core.designsystem.board.ChessPieceVectorRenderer.drawPiecePainter
import com.chessme.core.designsystem.board.ChessPieceVectorRenderer.drawableResFor
import com.chessme.core.designsystem.board.ChessPieceVectorRenderer.rememberPiecePainters
import com.chessme.core.designsystem.theme.ChessMeRadii
import com.chessme.core.designsystem.theme.ChessMeTypography
import com.chessme.core.designsystem.theme.LocalChessMePalette
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class SquareBadge(
    val square: Square,
    val classification: MoveClassification
)

enum class SquareHighlightKind {
    KEY_SQUARE,
    WEAK_TARGET,
    THREAT,
    STRATEGIC_ZONE
}

data class SquareHighlight(
    val square: Square,
    val kind: SquareHighlightKind
)

/**
 * Interactive 120Hz Jetpack Compose chess board:
 * - Both Tap-to-move and Drag-and-drop with lifted floating piece
 * - Smooth 180ms piece slide transitions
 * - Legal move dots & capture corner rings
 * - Multi-colored tactical arrows (single non-overlapping closed path) & move-classification square badges
 * - Promotion picker overlay (180° rotated for Black in Tabletop mode) & optional SAN Move Confirmation
 * - Inside, Outside, or Off board coordinates with density-scaled typography
 * - 180-degree Tabletop Pass-and-Play dual piece orientation
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChessBoard(
    position: Position,
    modifier: Modifier = Modifier,
    flipped: Boolean = false,
    interactive: Boolean = true,
    tabletopRotateBlack: Boolean = false,
    pieceSet: PieceSetId = PieceSetId.CBURNETT,
    hatchedDarkSquares: Boolean = false,
    coordinatesMode: CoordinatesMode = CoordinatesMode.INSIDE,
    lastMove: Pair<Square, Square>? = null,
    arrows: List<BoardArrow> = emptyList(),
    squareHighlights: List<SquareHighlight> = emptyList(),
    squareBadge: SquareBadge? = null,
    allowedSide: ChessColor? = null,
    moveConfirmation: Boolean = false,
    onMoveAttempt: (Move) -> Unit = {},
    onSquareTapped: ((Square) -> Unit)? = null
) {
    val palette = LocalChessMePalette.current
    val boardColors = palette.board
    val piecePainters = rememberPiecePainters(pieceSet)
    val density = LocalDensity.current

    val currentOnMoveAttempt by rememberUpdatedState(onMoveAttempt)
    val currentOnSquareTapped by rememberUpdatedState(onSquareTapped)

    var selectedSquare by remember(position) { mutableStateOf<Square?>(null) }
    var draggingSquare by remember(position) { mutableStateOf<Square?>(null) }
    var dragFingerOffset by remember { mutableStateOf(Offset.Zero) }
    var pendingPromotionMoves by remember(position) { mutableStateOf<List<Move>>(emptyList()) }
    var pendingConfirmMove by remember(position) { mutableStateOf<Move?>(null) }

    val legalMoves = remember(position) { position.legalMoves() }
    val activeSource = draggingSquare ?: selectedSquare
    val legalTargets = remember(activeSource, legalMoves) {
        if (activeSource == null) emptyMap()
        else legalMoves.filter { it.from == activeSource }.groupBy { it.to }
    }

    // Subtle 180ms slide animation on last move
    val moveAnim = remember { Animatable(1f) }
    LaunchedEffect(lastMove, position.zobristHash) {
        if (lastMove != null) {
            moveAnim.snapTo(0f)
            moveAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 180, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))
            )
        }
    }

    fun dispatchCandidateMoves(candidates: List<Move>) {
        if (candidates.isEmpty()) return
        if (candidates.size > 1 && candidates.any { it.promotion != null }) {
            pendingPromotionMoves = candidates
            selectedSquare = null
            return
        }
        val move = candidates.first()
        if (moveConfirmation) {
            pendingConfirmMove = move
        } else {
            selectedSquare = null
            currentOnMoveAttempt(move)
        }
    }

    fun canControl(piece: Piece?): Boolean {
        if (!interactive || piece == null) return false
        if (piece.color != position.sideToMove) return false
        if (allowedSide != null && piece.color != allowedSide) return false
        return true
    }

    fun tapSquare(tapped: Square) {
        val tapCb = currentOnSquareTapped
        if (tapCb != null) {
            tapCb(tapped)
            return
        }
        if (!interactive) return
        pendingPromotionMoves = emptyList()
        pendingConfirmMove = null

        val curSel = selectedSquare
        if (curSel != null) {
            val matching = legalMoves.filter { it.from == curSel && it.to == tapped }
            if (matching.isNotEmpty()) {
                dispatchCandidateMoves(matching)
                return
            }
        }
        val piece = position.pieceAt(tapped)
        selectedSquare = if (canControl(piece) && tapped != curSel) tapped else null
    }

    fun labelColor(square: Square): Int {
        val background = if (square.isLight) boardColors.lightSquare else boardColors.darkSquare
        return (if (background.luminance() > .179f) Color.Black else Color.White).toArgb()
    }

    val coordPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            typeface = android.graphics.Typeface.MONOSPACE
            isFakeBoldText = true
        }
    }

    val badgePaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }

    val isOutsideCoords = coordinatesMode == CoordinatesMode.OUTSIDE
    val gutterWidth = 16.dp

    val boardGrid: @Composable (Modifier) -> Unit = { gridModifier ->
        BoxWithConstraints(
            modifier = gridModifier
                .aspectRatio(1f)
                .clip(ChessMeRadii.control)
                .border(1.dp, palette.hairline, ChessMeRadii.control)
                .semantics { contentDescription = "Chess board, ${position.sideToMove.name.lowercase()} to move" }
        ) {
            val boardPx = with(density) { maxWidth.toPx() }
            val sqSize = boardPx / 8f
            val currentSqSize by rememberUpdatedState(sqSize)

            fun offsetToSquare(offset: Offset): Square? {
                val s = currentSqSize
                if (s <= 0f) return null
                val col = (offset.x / s).toInt()
                val row = (offset.y / s).toInt()
                if (col !in 0..7 || row !in 0..7) return null
                val file = if (flipped) 7 - col else col
                val rank = if (flipped) row else 7 - row
                return Square.of(file, rank)
            }

            fun squareToTopLeft(sq: Square): Offset {
                val col = if (flipped) 7 - sq.file else sq.file
                val row = if (flipped) sq.rank else 7 - sq.rank
                return Offset(col * sqSize, row * sqSize)
            }

            val checkKingSq = remember(position) {
                if (position.isInCheck()) position.kingSquare(position.sideToMove) else null
            }

            val coordMinPx = with(density) { 10.dp.toPx() }
            val coordMaxPx = with(density) { 13.dp.toPx() }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(position, flipped, interactive, allowedSide, moveConfirmation, boardPx) {
                        detectTapGestures { offset ->
                            val tapped = offsetToSquare(offset) ?: return@detectTapGestures
                            tapSquare(tapped)
                        }
                    }
                    .pointerInput(position, flipped, interactive, allowedSide, moveConfirmation, boardPx) {
                        if (!interactive || currentOnSquareTapped != null) return@pointerInput
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val startSq = offsetToSquare(startOffset) ?: return@detectDragGestures
                                if (canControl(position.pieceAt(startSq))) {
                                    draggingSquare = startSq
                                    selectedSquare = startSq
                                    dragFingerOffset = startOffset
                                }
                            },
                            onDrag = { change, _ ->
                                if (draggingSquare != null) {
                                    change.consume()
                                    dragFingerOffset = change.position
                                }
                            },
                            onDragEnd = {
                                val from = draggingSquare
                                draggingSquare = null
                                if (from != null) {
                                    val target = offsetToSquare(dragFingerOffset)
                                    if (target != null && target != from) {
                                        val matching = legalMoves.filter { it.from == from && it.to == target }
                                        if (matching.isNotEmpty()) {
                                            dispatchCandidateMoves(matching)
                                        }
                                    }
                                }
                            },
                            onDragCancel = {
                                draggingSquare = null
                            }
                        )
                    }
            ) {
                // 1. Draw 64 squares + last move & selection highlights
                for (rank in 0..7) {
                    for (file in 0..7) {
                        val sq = Square.of(file, rank)
                        val tl = squareToTopLeft(sq)
                        val isLast = lastMove != null && (lastMove.first == sq || lastMove.second == sq)
                        val sqColor = when {
                            isLast && sq.isLight -> boardColors.lastMoveLight
                            isLast -> boardColors.lastMoveDark
                            sq.isLight -> boardColors.lightSquare
                            else -> boardColors.darkSquare
                        }
                        drawRect(color = sqColor, topLeft = tl, size = Size(sqSize, sqSize))

                        // Optional diagonal-hatched texture on dark squares (Pop Duotone / Pop Sticker style)
                        if (hatchedDarkSquares && !sq.isLight) {
                            val stripeColor = Color.Black.copy(alpha = 0.11f)
                            val step = (sqSize / 5.5f).coerceAtLeast(6f)
                            var d = -sqSize
                            while (d < sqSize * 2f) {
                                val x1 = (tl.x + d).coerceIn(tl.x, tl.x + sqSize)
                                val y1 = tl.y + (x1 - (tl.x + d))
                                val y2 = (tl.y + sqSize)
                                val x2 = (tl.x + d + sqSize).coerceIn(tl.x, tl.x + sqSize)
                                val y2Adj = tl.y + (x2 - (tl.x + d))
                                if (y1 in tl.y..(tl.y + sqSize) && y2Adj in tl.y..y2) {
                                    drawLine(
                                        color = stripeColor,
                                        start = Offset(x1, y1),
                                        end = Offset(x2, y2Adj),
                                        strokeWidth = (sqSize * 0.045f).coerceAtLeast(1.5f)
                                    )
                                }
                                d += step
                            }
                        }

                        if (selectedSquare == sq) {
                            drawRect(color = boardColors.selectedSquare, topLeft = tl, size = Size(sqSize, sqSize))
                        }
                        val customHighlight = squareHighlights.firstOrNull { it.square == sq }
                        if (customHighlight != null) {
                            val hColor = when (customHighlight.kind) {
                                SquareHighlightKind.KEY_SQUARE -> Color(0xFF2A9D6F)
                                SquareHighlightKind.WEAK_TARGET -> Color(0xFFD64545)
                                SquareHighlightKind.THREAT -> Color(0xFFE5982B)
                                SquareHighlightKind.STRATEGIC_ZONE -> Color(0xFF3B82F6)
                            }
                            drawRect(
                                color = hColor.copy(alpha = 0.34f),
                                topLeft = tl,
                                size = Size(sqSize, sqSize)
                            )
                            val inset = (sqSize * 0.045f).coerceAtLeast(1.5f)
                            drawRect(
                                color = hColor.copy(alpha = 0.78f),
                                topLeft = Offset(tl.x + inset / 2f, tl.y + inset / 2f),
                                size = Size(sqSize - inset, sqSize - inset),
                                style = Stroke(width = inset)
                            )
                        }
                        if (checkKingSq == sq) {
                            val center = Offset(tl.x + sqSize / 2f, tl.y + sqSize / 2f)
                            // 5-stop eased radial highlight for smooth optical falloff
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.00f to boardColors.checkHighlight.copy(alpha = 0.85f),
                                    0.35f to boardColors.checkHighlight.copy(alpha = 0.56f),
                                    0.65f to boardColors.checkHighlight.copy(alpha = 0.22f),
                                    0.85f to boardColors.checkHighlight.copy(alpha = 0.05f),
                                    1.00f to Color.Transparent,
                                    center = center,
                                    radius = sqSize * 0.62f
                                ),
                                center = center,
                                radius = sqSize * 0.62f
                            )
                        }
                    }
                }

                // 2. Coordinates (Inside edge squares)
                if (coordinatesMode == CoordinatesMode.INSIDE) {
                    coordPaint.textSize = (sqSize * 0.235f).coerceIn(coordMinPx, coordMaxPx)
                    for (row in 0..7) {
                        val rank = if (flipped) row else 7 - row
                        val sq = Square.of(if (flipped) 7 else 0, rank)
                        coordPaint.color = labelColor(sq)
                        drawContext.canvas.nativeCanvas.drawText(
                            "${rank + 1}",
                            sqSize * 0.08f,
                            row * sqSize + coordPaint.textSize + sqSize * 0.04f,
                            coordPaint
                        )
                    }
                    for (col in 0..7) {
                        val file = if (flipped) 7 - col else col
                        val sq = Square.of(file, if (flipped) 7 else 0)
                        coordPaint.color = labelColor(sq)
                        val label = "${'a' + file}"
                        val tw = coordPaint.measureText(label)
                        drawContext.canvas.nativeCanvas.drawText(
                            label,
                            (col + 1) * sqSize - tw - sqSize * 0.08f,
                            boardPx - sqSize * 0.08f,
                            coordPaint
                        )
                    }
                }

                // 3. Legal move indicators
                for ((targetSq, _) in legalTargets) {
                    val tl = squareToTopLeft(targetSq)
                    val center = Offset(tl.x + sqSize / 2f, tl.y + sqSize / 2f)
                    val hasPiece = position.pieceAt(targetSq) != null
                    if (hasPiece) {
                        drawCircle(
                            color = boardColors.legalDot,
                            radius = sqSize * 0.44f,
                            center = center,
                            style = Stroke(width = sqSize * 0.09f)
                        )
                    } else {
                        drawCircle(
                            color = boardColors.legalDot,
                            radius = sqSize * 0.16f,
                            center = center
                        )
                    }
                }

                // 4. Pieces (with smooth 180ms slide on last move, hiding currently dragged square)
                for (idx in 0 until 64) {
                    val sq = Square(idx)
                    if (sq == draggingSquare) continue
                    val piece = position.pieceAt(sq) ?: continue
                    val targetTl = squareToTopLeft(sq)
                    val tl = if (lastMove != null && lastMove.second == sq && moveAnim.value < 1f) {
                        val fromTl = squareToTopLeft(lastMove.first)
                        Offset(
                            x = fromTl.x + (targetTl.x - fromTl.x) * moveAnim.value,
                            y = fromTl.y + (targetTl.y - fromTl.y) * moveAnim.value
                        )
                    } else {
                        targetTl
                    }
                    val painter = piecePainters[piece] ?: continue
                    drawPiecePainter(
                        painter = painter,
                        topLeft = if (coordinatesMode == CoordinatesMode.INSIDE) tl + Offset(sqSize * .067f, sqSize * .067f) else tl,
                        squareSize = if (coordinatesMode == CoordinatesMode.INSIDE) sqSize * .866f else sqSize,
                        rotated180 = tabletopRotateBlack && piece.color == ChessColor.BLACK
                    )
                }

                // 5. Tactical arrows (single closed path — zero overlap seam)
                for (arrow in arrows) {
                    val fromCenter = squareToTopLeft(arrow.from) + Offset(sqSize / 2f, sqSize / 2f)
                    val toCenter = squareToTopLeft(arrow.to) + Offset(sqSize / 2f, sqSize / 2f)
                    val arrowColor = when (arrow.kind) {
                        ArrowKind.BEST_MOVE -> palette.moveQuality.bestBg.copy(alpha = 0.84f)
                        ArrowKind.FORK_TARGET, ArrowKind.THREAT -> palette.moveQuality.blunderBg.copy(alpha = 0.84f)
                        ArrowKind.PIN_RAY -> palette.moveQuality.greatBg.copy(alpha = 0.84f)
                        ArrowKind.CANDIDATE -> palette.moveQuality.mistakeBg.copy(alpha = 0.86f)
                    }
                    drawBoardArrow(fromCenter, toCenter, sqSize, arrowColor)
                }

                // 6. Move-classification square badge
                if (squareBadge != null && squareBadge.classification.symbol.isNotEmpty() && squareBadge.classification != MoveClassification.BOOK) {
                    val (bg, fg) = palette.moveQuality.colorsFor(squareBadge.classification)
                    val tl = squareToTopLeft(squareBadge.square)
                    val badgeRadius = sqSize * 0.21f
                    val badgeCenter = Offset(
                        x = (tl.x + sqSize - badgeRadius * 0.72f).coerceIn(badgeRadius, boardPx - badgeRadius),
                        y = (tl.y + badgeRadius * 0.72f).coerceIn(badgeRadius, boardPx - badgeRadius)
                    )
                    drawCircle(color = bg, radius = badgeRadius, center = badgeCenter)
                    drawCircle(color = Color.White.copy(alpha = 0.85f), radius = badgeRadius, center = badgeCenter, style = Stroke(width = 2f))
                    badgePaint.color = fg.toArgb()
                    badgePaint.textSize = badgeRadius * 1.15f
                    val yOffset = (badgePaint.descent() + badgePaint.ascent()) / 2f
                    drawContext.canvas.nativeCanvas.drawText(
                        squareBadge.classification.symbol,
                        badgeCenter.x,
                        badgeCenter.y - yOffset,
                        badgePaint
                    )
                }

                // 7. Lifted floating dragged piece
                val dragSq = draggingSquare
                if (dragSq != null) {
                    val dragPiece = position.pieceAt(dragSq)
                    if (dragPiece != null) {
                        val liftedSize = sqSize * 1.18f
                        val liftedTopLeft = Offset(
                            x = dragFingerOffset.x - liftedSize / 2f,
                            y = dragFingerOffset.y - liftedSize * 0.82f
                        )
                        val dragPainter = piecePainters[dragPiece]
                        if (dragPainter != null) {
                            drawPiecePainter(
                                painter = dragPainter,
                                topLeft = liftedTopLeft,
                                squareSize = liftedSize,
                                rotated180 = tabletopRotateBlack && dragPiece.color == ChessColor.BLACK
                            )
                        }
                    }
                }
            }

            // Semantics-only hit areas use the same selection, promotion and confirmation logic as touch.
            if ((interactive || onSquareTapped != null || maxWidth >= 240.dp) &&
                pendingPromotionMoves.isEmpty() && pendingConfirmMove == null) {
                Column(Modifier.fillMaxSize()) {
                    repeat(8) { row ->
                        Row(Modifier.fillMaxWidth().weight(1f)) {
                            repeat(8) { col ->
                                val sq = Square.of(if (flipped) 7 - col else col, if (flipped) row else 7 - row)
                                val piece = position.pieceAt(sq)
                                val description = buildString {
                                    append(sq.toAlgebraic())
                                    if (piece == null) append(", empty") else {
                                        append(", ${piece.color.name.lowercase()} ${piece.type.name.lowercase()}")
                                    }
                                    if (sq == checkKingSq) append(", in check")
                                    if (legalTargets.containsKey(sq)) append(", legal destination")
                                    if (lastMove?.second == sq) append(", last move")
                                    if (squareHighlights.any { it.square == sq }) append(", highlighted")
                                }
                                Box(Modifier.weight(1f).fillMaxHeight().semantics {
                                    contentDescription = description
                                    selected = sq == selectedSquare
                                    if (interactive || onSquareTapped != null) onClick(label = "Choose ${sq.toAlgebraic()}") {
                                        tapSquare(sq)
                                        true
                                    }
                                })
                            }
                        }
                    }
                }
            }

            // Promotion chooser overlay (rotates 180° for Black in Tabletop mode)
            if (pendingPromotionMoves.isNotEmpty()) {
                val rotatePromotion = tabletopRotateBlack && position.sideToMove == ChessColor.BLACK
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(onClickLabel = "Cancel promotion") { pendingPromotionMoves = emptyList() },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = ChessMeRadii.card,
                        color = palette.cardSurface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.graphicsLayer {
                            rotationZ = if (rotatePromotion) 180f else 0f
                        }
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .border(1.dp, palette.hairline, ChessMeRadii.card)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (m in pendingPromotionMoves) {
                                val pt = m.promotion ?: continue
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(ChessMeRadii.control)
                                        .background(palette.raisedSurface)
                                        .border(1.dp, palette.hairline, ChessMeRadii.control)
                                        .clickable(role = Role.Button) {
                                            pendingPromotionMoves = emptyList()
                                            dispatchCandidateMoves(listOf(m))
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(drawableResFor(pieceSet, position.sideToMove, pt)),
                                        contentDescription = "Promote to ${pt.name.lowercase()}",
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional SAN Move Confirmation overlay strip with comfortable touch targets
            val confirm = pendingConfirmMove
            if (confirm != null) {
                val sanLabel = remember(position, confirm) { SanCodec.toSan(position, confirm) }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp)
                        .clip(ChessMeRadii.control)
                        .background(palette.cardSurface)
                        .border(1.dp, palette.hairline, ChessMeRadii.control)
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Play $sanLabel?",
                        style = ChessMeTypography.monoMedium,
                        color = palette.primaryText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(ChessMeRadii.tag)
                                .clickable(role = Role.Button) { pendingConfirmMove = null }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Cancel",
                                style = ChessMeTypography.labelMedium,
                                color = palette.secondaryText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(ChessMeRadii.tag)
                                .background(palette.accentSoft)
                                .clickable(role = Role.Button) {
                                    val m = confirm
                                    pendingConfirmMove = null
                                    selectedSquare = null
                                    currentOnMoveAttempt(m)
                                }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Confirm",
                                style = ChessMeTypography.labelMedium,
                                color = palette.accent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }

    if (!isOutsideCoords) {
        boardGrid(modifier.fillMaxWidth())
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val gridSize = (maxWidth - gutterWidth).coerceAtLeast(120.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .width(gutterWidth)
                            .height(gridSize),
                        verticalArrangement = Arrangement.SpaceAround,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        for (row in 0..7) {
                            val rank = if (flipped) row else 7 - row
                            Text(
                                text = "${rank + 1}",
                                style = ChessMeTypography.monoSmall,
                                color = palette.mutedText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    boardGrid(Modifier.width(gridSize))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = gutterWidth, top = 2.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                for (col in 0..7) {
                    val file = if (flipped) 7 - col else col
                    Text(
                        text = "${'a' + file}",
                        style = ChessMeTypography.monoSmall,
                        color = palette.mutedText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Draws a single closed polygon arrow (shaft + triangular head) so translucent arrows
 * never double-composite at the neck.
 */
private fun DrawScope.drawBoardArrow(
    start: Offset,
    end: Offset,
    sqSize: Float,
    color: Color
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
    if (dist < 4f) return

    val angle = atan2(dy.toDouble(), dx.toDouble()).toFloat()
    val cosA = cos(angle)
    val sinA = sin(angle)
    val perpX = -sinA
    val perpY = cosA

    val headLength = sqSize * 0.36f
    val headHalfW = sqSize * 0.17f
    val shaftHalfW = sqSize * 0.07f

    val tailStart = Offset(
        x = start.x + cosA * sqSize * 0.16f,
        y = start.y + sinA * sqSize * 0.16f
    )
    val tip = Offset(
        x = end.x - cosA * sqSize * 0.08f,
        y = end.y - sinA * sqSize * 0.08f
    )
    val neck = Offset(
        x = tip.x - cosA * headLength,
        y = tip.y - sinA * headLength
    )

    val path = Path().apply {
        moveTo(tailStart.x + perpX * shaftHalfW, tailStart.y + perpY * shaftHalfW)
        lineTo(neck.x + perpX * shaftHalfW, neck.y + perpY * shaftHalfW)
        lineTo(neck.x + perpX * headHalfW, neck.y + perpY * headHalfW)
        lineTo(tip.x, tip.y)
        lineTo(neck.x - perpX * headHalfW, neck.y - perpY * headHalfW)
        lineTo(neck.x - perpX * shaftHalfW, neck.y - perpY * shaftHalfW)
        lineTo(tailStart.x - perpX * shaftHalfW, tailStart.y - perpY * shaftHalfW)
        close()
    }
    drawPath(path, color = color)
}
