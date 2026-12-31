package com.example.scrabble.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scrabble.data.BoardColorStyle
import com.example.scrabble.game.BoardLayout
import com.example.scrabble.game.PlacedTile
import com.example.scrabble.game.Position
import com.example.scrabble.game.PremiumType
import com.example.scrabble.game.Tile

private data class BoardPalette(
    val boardBg: Color,
    val normalCell: Color,
    val twCell: Color,
    val twLabel: Color,
    val dwCell: Color,
    val dwLabel: Color,
    val tlCell: Color,
    val tlLabel: Color,
    val dlCell: Color,
    val dlLabel: Color,
    val placedTileBg: Color,
    val placedTileFg: Color,
    val draftTileBg: Color,
    val draftTileFg: Color,
    val lastTurnAccent: Color
)

private fun resolveBoardPalette(
    style: BoardColorStyle,
    scheme: ColorScheme,
    darkTheme: Boolean
): BoardPalette {
    // High-contrast, borderless placed tile surface tuned for both light and dark themes
    val placedBg = if (darkTheme) {
        lerp(scheme.surfaceBright, scheme.onSurface, 0.14f)
    } else {
        scheme.surfaceContainerLowest
    }

    return when (style) {
        BoardColorStyle.MATERIAL_3 -> BoardPalette(
            boardBg = scheme.surfaceContainerHighest,
            normalCell = scheme.surfaceContainerLow,
            twCell = scheme.errorContainer,
            twLabel = scheme.onErrorContainer.copy(alpha = 0.85f),
            dwCell = scheme.tertiaryContainer,
            dwLabel = scheme.onTertiaryContainer.copy(alpha = 0.85f),
            tlCell = scheme.primaryContainer,
            tlLabel = scheme.onPrimaryContainer.copy(alpha = 0.85f),
            dlCell = scheme.secondaryContainer,
            dlLabel = scheme.onSecondaryContainer.copy(alpha = 0.85f),
            placedTileBg = placedBg,
            placedTileFg = scheme.onSurface,
            draftTileBg = scheme.primary,
            draftTileFg = scheme.onPrimary,
            lastTurnAccent = scheme.tertiary
        )

        BoardColorStyle.CLASSIC -> {
            // Toned-down minimalist official Scrabble hues softly blended with the active theme
            val base = scheme.surfaceContainerLow
            if (darkTheme) {
                BoardPalette(
                    boardBg = lerp(scheme.surfaceContainerHighest, Color(0xFF23322A), 0.24f),
                    normalCell = lerp(base, Color(0xFF395244), 0.30f),
                    twCell = lerp(base, Color(0xFFB8524F), 0.36f),
                    twLabel = lerp(scheme.onSurface, Color(0xFFFFC8C4), 0.50f).copy(alpha = 0.86f),
                    dwCell = lerp(base, Color(0xFFCC8288), 0.30f),
                    dwLabel = lerp(scheme.onSurface, Color(0xFFFFD8DB), 0.50f).copy(alpha = 0.86f),
                    tlCell = lerp(base, Color(0xFF36739C), 0.36f),
                    tlLabel = lerp(scheme.onSurface, Color(0xFFC2E3FA), 0.50f).copy(alpha = 0.86f),
                    dlCell = lerp(base, Color(0xFF6DA1BD), 0.30f),
                    dlLabel = lerp(scheme.onSurface, Color(0xFFD5EEFC), 0.50f).copy(alpha = 0.86f),
                    placedTileBg = placedBg,
                    placedTileFg = scheme.onSurface,
                    draftTileBg = scheme.primary,
                    draftTileFg = scheme.onPrimary,
                    lastTurnAccent = scheme.tertiary
                )
            } else {
                BoardPalette(
                    boardBg = lerp(scheme.surfaceContainerHighest, Color(0xFF425B4C), 0.14f),
                    normalCell = lerp(base, Color(0xFF5D806B), 0.24f),
                    twCell = lerp(base, Color(0xFFC95A56), 0.38f),
                    twLabel = lerp(scheme.onSurface, Color(0xFF7D2421), 0.65f).copy(alpha = 0.86f),
                    dwCell = lerp(base, Color(0xFFDC949A), 0.42f),
                    dwLabel = lerp(scheme.onSurface, Color(0xFF7A363D), 0.65f).copy(alpha = 0.86f),
                    tlCell = lerp(base, Color(0xFF3E7CA6), 0.38f),
                    tlLabel = lerp(scheme.onSurface, Color(0xFF1A4A6B), 0.65f).copy(alpha = 0.86f),
                    dlCell = lerp(base, Color(0xFF83B4CC), 0.42f),
                    dlLabel = lerp(scheme.onSurface, Color(0xFF28556C), 0.65f).copy(alpha = 0.86f),
                    placedTileBg = placedBg,
                    placedTileFg = scheme.onSurface,
                    draftTileBg = scheme.primary,
                    draftTileFg = scheme.onPrimary,
                    lastTurnAccent = scheme.tertiary
                )
            }
        }
    }
}

@Composable
fun ScrabbleBoard(
    committedBoard: Map<Position, PlacedTile>,
    draftPlacements: List<PlacedTile>,
    lastTurnPositions: Set<Position>,
    boardColorStyle: BoardColorStyle,
    dragController: DragController,
    hasSelectedRackTile: Boolean,
    onCellClick: (Position) -> Unit,
    onStartBoardDrag: (Tile, Position, Char?, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draftMap = remember(draftPlacements) { draftPlacements.associateBy { it.position } }
    val transform = dragController.boardTransform
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val darkTheme = isSystemInDarkTheme()
    val palette = remember(boardColorStyle, scheme, darkTheme) {
        resolveBoardPalette(boardColorStyle, scheme, darkTheme)
    }

    val gridInnerPadding = 3.dp
    val gridInnerPaddingPx = with(density) { gridInnerPadding.toPx() }
    val framePadding = 8.dp
    val frameShape = RoundedCornerShape(18.dp)
    val innerClipShape = RoundedCornerShape(8.dp)
    val fadeColor = palette.boardBg.copy(alpha = 0.58f)
    val fadeThicknessPx = with(density) { 20.dp.toPx() }

    val latestDraftMap by rememberUpdatedState(draftMap)
    val latestHasSelected by rememberUpdatedState(hasSelectedRackTile)
    val latestOnCellClick by rememberUpdatedState(onCellClick)
    val latestOnStartBoardDrag by rememberUpdatedState(onStartBoardDrag)
    val latestOnDragMove by rememberUpdatedState(onDragMove)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    var lastTapTime by remember { mutableLongStateOf(0L) }
    var lastTapCell by remember { mutableStateOf<Position?>(null) }

    val draggingBoardOriginPos = (dragController.origin as? DragOrigin.FromBoard)?.position

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(palette.boardBg, frameShape)
            .padding(framePadding)
    ) {
        val gridWidthDp = maxWidth
        // Slightly larger gap so adjacent pieces clearly read as separate tiles
        val gap = 2.5.dp
        val cellTextSize = (gridWidthDp.value / 28.5f).coerceIn(9.5f, 14.5f).sp
        val pointTextSize = (gridWidthDp.value / 70f).coerceIn(4.8f, 6.8f).sp
        val bonusTextSize = (gridWidthDp.value / 50f).coerceIn(6f, 8.5f).sp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(innerClipShape)
                .onGloballyPositioned { coords ->
                    transform.gridBoundsInRoot = coords.boundsInRoot()
                    transform.gridPaddingPx = gridInnerPaddingPx
                }
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downRoot = transform.gridBoundsInRoot.topLeft + down.position
                        val downCell = transform.rootToCell(downRoot)
                        val draftAtDown = downCell?.let { latestDraftMap[it] }

                        var totalMove = 0f
                        var isMultiTouch = false
                        var isDraggingDraft = false
                        var isPanning = false

                        do {
                            val event = awaitPointerEvent()
                            val pressedChanges = event.changes.filter { it.pressed }
                            if (pressedChanges.size >= 2) {
                                if (!isMultiTouch) {
                                    isMultiTouch = true
                                    if (isDraggingDraft) {
                                        isDraggingDraft = false
                                        latestOnDragCancel()
                                    }
                                }
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val centroid = event.calculateCentroid()
                                if (zoom != 1f || pan != Offset.Zero) {
                                    transform.zoomAround(centroid, zoom, pan)
                                }
                                pressedChanges.forEach { it.consume() }
                            } else if (pressedChanges.size == 1 && !isMultiTouch) {
                                val change = pressedChanges.first()
                                val delta = change.positionChange()
                                totalMove += delta.getDistance()

                                if (!isDraggingDraft && !isPanning && totalMove > touchSlop) {
                                    if (draftAtDown != null && downCell != null) {
                                        isDraggingDraft = true
                                        latestOnStartBoardDrag(
                                            draftAtDown.tile,
                                            downCell,
                                            draftAtDown.assignedLetter,
                                            transform.gridBoundsInRoot.topLeft + change.position
                                        )
                                    } else if (transform.scale > 1.01f) {
                                        isPanning = true
                                    }
                                }

                                if (isDraggingDraft) {
                                    change.consume()
                                    latestOnDragMove(transform.gridBoundsInRoot.topLeft + change.position)
                                } else if (isPanning) {
                                    change.consume()
                                    transform.panBy(delta.x, delta.y)
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        when {
                            isDraggingDraft -> latestOnDragEnd()
                            !isMultiTouch && !isPanning && totalMove <= touchSlop && downCell != null -> {
                                val now = System.currentTimeMillis()
                                val canDoubleTapZoom =
                                    !latestHasSelected && latestDraftMap[downCell] == null
                                if (
                                    canDoubleTapZoom &&
                                    lastTapCell == downCell &&
                                    now - lastTapTime <= doubleTapTimeout
                                ) {
                                    transform.toggleDoubleTapZoom(down.position)
                                    lastTapTime = 0L
                                    lastTapCell = null
                                } else {
                                    lastTapTime = now
                                    lastTapCell = downCell
                                    latestOnCellClick(downCell)
                                }
                            }
                        }
                    }
                }
                .drawWithContent {
                    drawContent()
                    // Faint edge fades indicating more board extends past each scrolled edge (no blur)
                    val s = transform.scale
                    if (s > 1.05f) {
                        val maxX = size.width * (s - 1f) / 2f
                        val maxY = size.height * (s - 1f) / 2f
                        val f = fadeThicknessPx
                        if (transform.offsetX < maxX - 2f) {
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(fadeColor, Color.Transparent),
                                    startX = 0f,
                                    endX = f
                                ),
                                topLeft = Offset.Zero,
                                size = Size(f, size.height)
                            )
                        }
                        if (transform.offsetX > -maxX + 2f) {
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, fadeColor),
                                    startX = size.width - f,
                                    endX = size.width
                                ),
                                topLeft = Offset(size.width - f, 0f),
                                size = Size(f, size.height)
                            )
                        }
                        if (transform.offsetY < maxY - 2f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(fadeColor, Color.Transparent),
                                    startY = 0f,
                                    endY = f
                                ),
                                topLeft = Offset.Zero,
                                size = Size(size.width, f)
                            )
                        }
                        if (transform.offsetY > -maxY + 2f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, fadeColor),
                                    startY = size.height - f,
                                    endY = size.height
                                ),
                                topLeft = Offset(0f, size.height - f),
                                size = Size(size.width, f)
                            )
                        }
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin.Center
                        scaleX = transform.scale
                        scaleY = transform.scale
                        translationX = transform.offsetX
                        translationY = transform.offsetY
                    }
                    .padding(gridInnerPadding),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                for (row in 0 until BoardLayout.SIZE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        for (col in 0 until BoardLayout.SIZE) {
                            val pos = Position(row, col)
                            val committed = committedBoard[pos]
                            val draft = draftMap[pos]
                            val isDraggedSource = pos == draggingBoardOriginPos
                            val isHoveredDropTarget = dragController.isDragging &&
                                dragController.hoveredBoardCell == pos &&
                                committed == null
                            val isLastTurn = pos in lastTurnPositions
                            val premium = BoardLayout.premiumAt(pos)

                            BoardCell(
                                premium = premium,
                                palette = palette,
                                committed = committed,
                                draft = if (isDraggedSource) null else draft,
                                isLastTurn = isLastTurn,
                                isHoveredDropTarget = isHoveredDropTarget,
                                highlightEmpty = hasSelectedRackTile && committed == null && draft == null,
                                letterFontSize = cellTextSize,
                                pointFontSize = pointTextSize,
                                bonusFontSize = bonusTextSize,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = transform.scale > 1.05f && !dragController.isDragging,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Surface(
                    onClick = { transform.reset() },
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shape = RoundedCornerShape(999.dp),
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = "%.1f× · Reset".format(transform.scale),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BoardCell(
    premium: PremiumType,
    palette: BoardPalette,
    committed: PlacedTile?,
    draft: PlacedTile?,
    isLastTurn: Boolean,
    isHoveredDropTarget: Boolean,
    highlightEmpty: Boolean,
    letterFontSize: androidx.compose.ui.unit.TextUnit,
    pointFontSize: androidx.compose.ui.unit.TextUnit,
    bonusFontSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier
) {
    val activeTile = draft ?: committed
    val isDraft = draft != null

    // Slightly rounder corners on placed tiles than empty board squares
    val emptyShape = RoundedCornerShape(2.5.dp)
    val tileShape = RoundedCornerShape(5.dp)
    val shape = if (activeTile != null) tileShape else emptyShape

    // Strictly bounded spring pop on placement (DampingRatioNoBouncy keeps tiles inside cell bounds)
    var placedAnimReady by remember(activeTile?.tile?.id) { mutableStateOf(activeTile == null) }
    LaunchedEffect(activeTile?.tile?.id) {
        if (activeTile != null) placedAnimReady = true
    }
    val tileScale by animateFloatAsState(
        targetValue = when {
            activeTile != null && placedAnimReady -> 1f
            activeTile != null -> 0.84f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "cellTileScale"
    )

    val bgColor: Color = when {
        isDraft -> palette.draftTileBg
        committed != null -> palette.placedTileBg
        else -> when (premium) {
            PremiumType.TW -> palette.twCell
            PremiumType.DW, PremiumType.CENTER -> palette.dwCell
            PremiumType.TL -> palette.tlCell
            PremiumType.DL -> palette.dlCell
            PremiumType.NONE -> palette.normalCell
        }
    }

    // No dark border on placed tiles — accent border only on last-played word's tiles (or active drop highlight)
    val borderColor: Color = when {
        isHoveredDropTarget -> palette.draftTileBg
        isLastTurn && committed != null -> palette.lastTurnAccent
        highlightEmpty -> palette.draftTileBg.copy(alpha = 0.24f)
        else -> Color.Transparent
    }

    val borderWidth = when {
        isHoveredDropTarget -> 2.dp
        isLastTurn && committed != null -> 1.5.dp
        highlightEmpty -> 0.75.dp
        else -> 0.dp
    }

    val tileElevation = when {
        isDraft -> 3.dp
        committed != null -> 2.dp
        else -> 0.dp
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                val safeScale = tileScale.coerceAtMost(1f)
                scaleX = safeScale
                scaleY = safeScale
            }
            .then(
                if (tileElevation > 0.dp) {
                    Modifier.shadow(elevation = tileElevation, shape = shape, clip = false)
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(bgColor)
            .then(
                if (borderWidth > 0.dp) {
                    Modifier.border(borderWidth, borderColor, shape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (activeTile != null) {
            val contentColor = if (isDraft) palette.draftTileFg else palette.placedTileFg
            val isBlank = activeTile.tile.isBlank
            // Subtle nudge up and left for cleaner word scanning and breathing room for point value
            Text(
                text = activeTile.effectiveLetter?.toString() ?: "?",
                color = contentColor,
                fontSize = letterFontSize,
                fontWeight = FontWeight.Bold,
                fontStyle = if (isBlank) FontStyle.Italic else FontStyle.Normal,
                modifier = Modifier.padding(end = 2.dp, bottom = 1.5.dp)
            )
            if (!isBlank) {
                Text(
                    text = activeTile.tile.points.toString(),
                    color = contentColor.copy(alpha = 0.48f),
                    fontSize = pointFontSize,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 1.5.dp, bottom = 0.5.dp)
                )
            }
        } else {
            val (label, labelColor) = when (premium) {
                PremiumType.TW -> "TW" to palette.twLabel
                PremiumType.DW -> "DW" to palette.dwLabel
                PremiumType.CENTER -> "★" to palette.dwLabel
                PremiumType.TL -> "TL" to palette.tlLabel
                PremiumType.DL -> "DL" to palette.dlLabel
                PremiumType.NONE -> "" to Color.Transparent
            }
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    color = labelColor,
                    fontSize = bonusTextSize,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (isHoveredDropTarget) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.draftTileBg.copy(alpha = 0.22f))
            )
        }
    }
}
