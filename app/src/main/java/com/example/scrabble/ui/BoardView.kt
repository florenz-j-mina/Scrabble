package com.example.scrabble.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import com.example.scrabble.game.BoardLayout
import com.example.scrabble.game.PlacedTile
import com.example.scrabble.game.Position
import com.example.scrabble.game.PremiumType
import com.example.scrabble.game.Tile

@Composable
fun ScrabbleBoard(
    committedBoard: Map<Position, PlacedTile>,
    draftPlacements: List<PlacedTile>,
    lastTurnPositions: Set<Position>,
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
    val gridInnerPadding = 2.dp
    val gridInnerPaddingPx = with(density) { gridInnerPadding.toPx() }
    val framePadding = 8.dp
    val frameShape = RoundedCornerShape(18.dp)
    val innerClipShape = RoundedCornerShape(8.dp)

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
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, frameShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), frameShape)
            .padding(framePadding)
    ) {
        val gridWidthDp = maxWidth
        val gap = 1.5.dp
        val cellTextSize = (gridWidthDp.value / 28f).coerceIn(10f, 15f).sp
        val pointTextSize = (gridWidthDp.value / 58f).coerceIn(5.5f, 8f).sp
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

            // Floating zoom reset chip when zoomed in
            AnimatedVisibility(
                visible = transform.scale > 1.05f,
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
    val scheme = MaterialTheme.colorScheme
    val darkTheme = isSystemInDarkTheme()
    val motion = MaterialTheme.motionScheme
    val shape = RoundedCornerShape(3.5.dp)

    val activeTile = draft ?: committed
    val isDraft = draft != null

    // Expressive spring pop when a tile lands on the board
    var placedAnimReady by remember(activeTile?.tile?.id) { mutableStateOf(activeTile == null) }
    LaunchedEffect(activeTile?.tile?.id) {
        if (activeTile != null) placedAnimReady = true
    }
    val tileScale by animateFloatAsState(
        targetValue = when {
            isHoveredDropTarget -> 1.08f
            activeTile != null && placedAnimReady -> 1f
            activeTile != null -> 0.72f
            else -> 1f
        },
        animationSpec = motion.fastSpatialSpec(),
        label = "cellTileScale"
    )

    // Muted premium squares so placed tiles clearly stand out above them
    val emptyBg: Color = when (premium) {
        PremiumType.TW -> scheme.errorContainer.copy(alpha = if (darkTheme) 0.28f else 0.42f)
        PremiumType.DW, PremiumType.CENTER -> scheme.tertiaryContainer.copy(alpha = if (darkTheme) 0.30f else 0.45f)
        PremiumType.TL -> scheme.primaryContainer.copy(alpha = if (darkTheme) 0.28f else 0.42f)
        PremiumType.DL -> scheme.secondaryContainer.copy(alpha = if (darkTheme) 0.30f else 0.45f)
        PremiumType.NONE -> if (darkTheme) scheme.surfaceContainerLow else scheme.surfaceContainerLowest.copy(alpha = 0.72f)
    }

    // High-contrast tactile tile colors
    val committedTileBg = if (darkTheme) {
        lerp(Color(0xFFECE4D5), scheme.primaryContainer, 0.08f)
    } else {
        lerp(Color(0xFFFFFCF5), scheme.primaryContainer, 0.06f)
    }
    val committedTileFg = Color(0xFF1A1714)

    val bgColor: Color = when {
        isDraft -> scheme.primary
        committed != null -> committedTileBg
        else -> emptyBg
    }

    val borderColor: Color = when {
        isHoveredDropTarget -> scheme.primary
        isDraft -> scheme.onPrimary.copy(alpha = 0.35f)
        isLastTurn && committed != null -> scheme.tertiary
        committed != null -> Color(0xFF5D564B).copy(alpha = if (darkTheme) 0.55f else 0.40f)
        highlightEmpty -> scheme.primary.copy(alpha = 0.22f)
        else -> Color.Transparent
    }

    val borderWidth = when {
        isHoveredDropTarget -> 2.dp
        isLastTurn && committed != null -> 1.8.dp
        committed != null || isDraft -> 1.dp
        else -> 0.5.dp
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = tileScale
                scaleY = tileScale
            }
            .clip(shape)
            .background(bgColor)
            .border(borderWidth, borderColor, shape),
        contentAlignment = Alignment.Center
    ) {
        if (activeTile != null) {
            val contentColor = if (isDraft) scheme.onPrimary else committedTileFg
            val isBlank = activeTile.tile.isBlank
            Text(
                text = activeTile.effectiveLetter?.toString() ?: "?",
                color = contentColor,
                fontSize = letterFontSize,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = if (isBlank) FontStyle.Italic else FontStyle.Normal
            )
            if (!isBlank) {
                Text(
                    text = activeTile.tile.points.toString(),
                    color = contentColor.copy(alpha = 0.72f),
                    fontSize = pointFontSize,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 1.dp, bottom = 0.5.dp)
                )
            }
        } else {
            val (label, labelColor) = when (premium) {
                PremiumType.TW -> "TW" to scheme.onErrorContainer.copy(alpha = 0.62f)
                PremiumType.DW -> "DW" to scheme.onTertiaryContainer.copy(alpha = 0.65f)
                PremiumType.CENTER -> "★" to scheme.onTertiaryContainer.copy(alpha = 0.72f)
                PremiumType.TL -> "TL" to scheme.onPrimaryContainer.copy(alpha = 0.65f)
                PremiumType.DL -> "DL" to scheme.onSecondaryContainer.copy(alpha = 0.65f)
                PremiumType.NONE -> "" to Color.Transparent
            }
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    color = labelColor,
                    fontSize = bonusFontSize,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
