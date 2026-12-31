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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scrabble.data.BoardColorStyle
import com.example.scrabble.game.BoardLayout
import com.example.scrabble.game.PlacedTile
import com.example.scrabble.game.Position
import com.example.scrabble.game.PremiumType
import com.example.scrabble.game.Tile

private val CenteredLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both
)

private val TightPlatformStyle = PlatformTextStyle(includeFontPadding = false)

private data class BoardPalette(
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
    val placedBg = if (darkTheme) {
        lerp(scheme.onSurface, scheme.surfaceBright, 0.24f)
    } else {
        scheme.surfaceContainerLowest
    }
    val placedFg = if (darkTheme) {
        scheme.surfaceContainerLowest
    } else {
        scheme.onSurface
    }

    return when (style) {
        BoardColorStyle.MATERIAL_3 -> if (darkTheme) {
            val sink = scheme.surfaceContainerLowest
            BoardPalette(
                normalCell = scheme.surfaceContainerLow,
                twCell = lerp(scheme.errorContainer, sink, 0.26f),
                twLabel = scheme.onErrorContainer.copy(alpha = 0.72f),
                dwCell = lerp(scheme.tertiaryContainer, sink, 0.26f),
                dwLabel = scheme.onTertiaryContainer.copy(alpha = 0.72f),
                tlCell = lerp(scheme.primaryContainer, sink, 0.26f),
                tlLabel = scheme.onPrimaryContainer.copy(alpha = 0.72f),
                dlCell = lerp(scheme.secondaryContainer, sink, 0.26f),
                dlLabel = scheme.onSecondaryContainer.copy(alpha = 0.72f),
                placedTileBg = placedBg,
                placedTileFg = placedFg,
                draftTileBg = scheme.primary,
                draftTileFg = scheme.onPrimary,
                lastTurnAccent = scheme.tertiary
            )
        } else {
            val shade = scheme.onSurface
            BoardPalette(
                normalCell = lerp(scheme.surfaceContainerHigh, scheme.surfaceContainer, 0.45f),
                twCell = lerp(scheme.errorContainer, shade, 0.12f),
                twLabel = scheme.onErrorContainer.copy(alpha = 0.78f),
                dwCell = lerp(scheme.tertiaryContainer, shade, 0.12f),
                dwLabel = scheme.onTertiaryContainer.copy(alpha = 0.78f),
                tlCell = lerp(scheme.primaryContainer, shade, 0.12f),
                tlLabel = scheme.onPrimaryContainer.copy(alpha = 0.78f),
                dlCell = lerp(scheme.secondaryContainer, shade, 0.12f),
                dlLabel = scheme.onSecondaryContainer.copy(alpha = 0.78f),
                placedTileBg = placedBg,
                placedTileFg = placedFg,
                draftTileBg = scheme.primary,
                draftTileFg = scheme.onPrimary,
                lastTurnAccent = scheme.tertiary
            )
        }

        BoardColorStyle.CLASSIC -> if (darkTheme) {
            val base = scheme.surfaceContainerLowest
            BoardPalette(
                normalCell = lerp(base, Color(0xFF354B3E), 0.34f),
                twCell = lerp(base, Color(0xFFA94744), 0.38f),
                twLabel = lerp(scheme.onSurface, Color(0xFFFFC8C4), 0.45f).copy(alpha = 0.72f),
                dwCell = lerp(base, Color(0xFFB66C74), 0.34f),
                dwLabel = lerp(scheme.onSurface, Color(0xFFFFD8DB), 0.45f).copy(alpha = 0.72f),
                tlCell = lerp(base, Color(0xFF326A90), 0.38f),
                tlLabel = lerp(scheme.onSurface, Color(0xFFC2E3FA), 0.45f).copy(alpha = 0.72f),
                dlCell = lerp(base, Color(0xFF5E8FA9), 0.34f),
                dlLabel = lerp(scheme.onSurface, Color(0xFFD5EEFC), 0.45f).copy(alpha = 0.72f),
                placedTileBg = placedBg,
                placedTileFg = placedFg,
                draftTileBg = scheme.primary,
                draftTileFg = scheme.onPrimary,
                lastTurnAccent = scheme.tertiary
            )
        } else {
            val base = scheme.surfaceContainer
            BoardPalette(
                normalCell = lerp(base, Color(0xFF5D806B), 0.28f),
                twCell = lerp(base, Color(0xFFC95A56), 0.44f),
                twLabel = lerp(scheme.onSurface, Color(0xFF7D2421), 0.65f).copy(alpha = 0.78f),
                dwCell = lerp(base, Color(0xFFDC8C93), 0.44f),
                dwLabel = lerp(scheme.onSurface, Color(0xFF7A363D), 0.65f).copy(alpha = 0.78f),
                tlCell = lerp(base, Color(0xFF3E7CA6), 0.44f),
                tlLabel = lerp(scheme.onSurface, Color(0xFF1A4A6B), 0.65f).copy(alpha = 0.78f),
                dlCell = lerp(base, Color(0xFF7CB0C9), 0.44f),
                dlLabel = lerp(scheme.onSurface, Color(0xFF28556C), 0.65f).copy(alpha = 0.78f),
                placedTileBg = placedBg,
                placedTileFg = placedFg,
                draftTileBg = scheme.primary,
                draftTileFg = scheme.onPrimary,
                lastTurnAccent = scheme.tertiary
            )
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

    val gridInnerPadding = 2.dp
    val gridInnerPaddingPx = with(density) { gridInnerPadding.toPx() }
    val sideFadeColor = scheme.background.copy(alpha = 0.62f)
    val sideFadeThicknessPx = with(density) { 20.dp.toPx() }
    val verticalFadeColor = scheme.background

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

    val pointAlphaProvider = remember(transform) {
        {
            val t = ((transform.scale - 1.2f) / 0.35f).coerceIn(0f, 1f)
            t * 0.54f
        }
    }

    // Full-height viewport between the score header and bottom banner/rack:
    // clips horizontally at screen edges (with 4.dp inset) while letting the zoomed
    // board overflow smoothly vertically beneath the header and above the rack.
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp)
            .onGloballyPositioned { coords ->
                transform.visibleBoundsInRoot = coords.boundsInRoot()
            }
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val viewportOrigin = transform.visibleBoundsInRoot.topLeft
                    val downRoot = viewportOrigin + down.position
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
                            val viewportCentroid = event.calculateCentroid()
                            val rootCentroid = viewportOrigin + viewportCentroid
                            val localInGridCentroid = Offset(
                                x = rootCentroid.x - transform.gridBoundsInRoot.left,
                                y = rootCentroid.y - transform.gridBoundsInRoot.top
                            )
                            if (zoom != 1f || pan != Offset.Zero) {
                                transform.zoomAround(localInGridCentroid, zoom, pan)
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
                                        viewportOrigin + change.position
                                    )
                                } else if (transform.scale > 1.01f) {
                                    isPanning = true
                                }
                            }

                            if (isDraggingDraft) {
                                change.consume()
                                latestOnDragMove(viewportOrigin + change.position)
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
                                val localInGridTap = Offset(
                                    x = downRoot.x - transform.gridBoundsInRoot.left,
                                    y = downRoot.y - transform.gridBoundsInRoot.top
                                )
                                transform.toggleDoubleTapZoom(localInGridTap)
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
                // Clip strictly on left/right so vertical zoom overflow flows smoothly into the empty space
                clipRect(
                    left = 0f,
                    top = -10_000f,
                    right = size.width,
                    bottom = size.height + 10_000f
                ) {
                    this@drawWithContent.drawContent()
                }
                // Faint horizontal edge fades when panned horizontally while zoomed
                val s = transform.scale
                val gridW = transform.gridBoundsInRoot.width
                val visibleW = size.width
                if (s > 1.05f && gridW > 0f) {
                    val maxX = ((gridW * s - visibleW) / 2f).coerceAtLeast(0f)
                    val f = sideFadeThicknessPx
                    if (maxX > 2f && transform.offsetX < maxX - 2f) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(sideFadeColor, Color.Transparent),
                                startX = 0f,
                                endX = f
                            ),
                            topLeft = Offset.Zero,
                            size = Size(f, size.height)
                        )
                    }
                    if (maxX > 2f && transform.offsetX > -maxX + 2f) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, sideFadeColor),
                                startX = size.width - f,
                                endX = size.width
                            ),
                            topLeft = Offset(size.width - f, 0f),
                            size = Size(f, size.height)
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Unclipped square 15x15 grid centered in the play area
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .onGloballyPositioned { coords ->
                    transform.gridBoundsInRoot = coords.boundsInRoot()
                    transform.gridPaddingPx = gridInnerPaddingPx
                }
        ) {
            val gridWidthDp = maxWidth
            val gap = 2.5.dp
            val cellTextSize = (gridWidthDp.value / 27.5f).coerceIn(10f, 15.5f).sp
            val pointTextSize = (gridWidthDp.value / 68f).coerceIn(5f, 7f).sp
            val bonusTextSize = (gridWidthDp.value / 50f).coerceIn(6f, 8.5f).sp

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
                                pointAlphaProvider = pointAlphaProvider,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // Smooth top background-colored gradient fade over overflowing board edges
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(42.dp)
                .graphicsLayer { alpha = transform.topOverflowFadeAlpha() }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(verticalFadeColor, verticalFadeColor.copy(alpha = 0f))
                    )
                )
        )

        // Smooth bottom background-colored gradient fade over overflowing board edges
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(42.dp)
                .graphicsLayer { alpha = transform.bottomOverflowFadeAlpha() }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(verticalFadeColor.copy(alpha = 0f), verticalFadeColor)
                    )
                )
        )

        AnimatedVisibility(
            visible = transform.scale > 1.05f && !dragController.isDragging,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp, end = 6.dp)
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

@Composable
private fun BoardCell(
    premium: PremiumType,
    palette: BoardPalette,
    committed: PlacedTile?,
    draft: PlacedTile?,
    isLastTurn: Boolean,
    isHoveredDropTarget: Boolean,
    highlightEmpty: Boolean,
    letterFontSize: TextUnit,
    pointFontSize: TextUnit,
    bonusFontSize: TextUnit,
    pointAlphaProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val activeTile = draft ?: committed
    val isDraft = draft != null

    val emptyShape = RoundedCornerShape(2.5.dp)
    val tileShape = RoundedCornerShape(5.dp)
    val shape = if (activeTile != null) tileShape else emptyShape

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
        committed != null -> 2.5.dp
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
            Text(
                text = activeTile.effectiveLetter?.toString() ?: "?",
                style = TextStyle(
                    color = contentColor,
                    fontSize = letterFontSize,
                    lineHeight = letterFontSize,
                    fontWeight = FontWeight.Bold,
                    fontStyle = if (isBlank) FontStyle.Italic else FontStyle.Normal,
                    textAlign = TextAlign.Center,
                    platformStyle = TightPlatformStyle,
                    lineHeightStyle = CenteredLineHeightStyle
                )
            )
            if (isBlank) {
                // Subtle corner dot helps distinguish blank tiles alongside italics at any zoom level
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.5.dp, end = 2.5.dp)
                        .size(3.5.dp)
                        .background(
                            color = contentColor.copy(alpha = 0.52f),
                            shape = CircleShape
                        )
                )
            } else {
                Text(
                    text = activeTile.tile.points.toString(),
                    style = TextStyle(
                        color = contentColor,
                        fontSize = pointFontSize,
                        lineHeight = pointFontSize,
                        fontWeight = FontWeight.Medium,
                        platformStyle = TightPlatformStyle,
                        lineHeightStyle = CenteredLineHeightStyle
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 1.5.dp, bottom = 1.dp)
                        .graphicsLayer {
                            alpha = pointAlphaProvider()
                        }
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
                    style = TextStyle(
                        color = labelColor,
                        fontSize = bonusFontSize,
                        lineHeight = bonusFontSize,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        platformStyle = TightPlatformStyle,
                        lineHeightStyle = CenteredLineHeightStyle
                    )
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
