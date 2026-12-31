package com.example.scrabble.ui

import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scrabble.game.MoveResult
import com.example.scrabble.game.Tile

private val CenteredTileLineStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both
)

private val NoFontPadding = PlatformTextStyle(includeFontPadding = false)

@Composable
fun TurnFeedbackBanner(
    activePreview: MoveResult?,
    errorBannerMessage: String?,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme

    val valid = activePreview as? MoveResult.Valid
    val errorText = errorBannerMessage ?: (activePreview as? MoveResult.Invalid)?.reason
    val hasContent = valid != null || !errorText.isNullOrBlank()

    AnimatedVisibility(
        visible = hasContent,
        enter = fadeIn(motion.fastEffectsSpec()) +
            slideInVertically(motion.fastSpatialSpec()) { it / 2 } +
            scaleIn(motion.fastSpatialSpec(), initialScale = 0.94f),
        exit = fadeOut(motion.fastEffectsSpec()) +
            slideOutVertically(motion.fastSpatialSpec()) { it / 2 } +
            scaleOut(motion.fastSpatialSpec(), targetScale = 0.94f),
        modifier = modifier
    ) {
        when {
            valid != null -> {
                Surface(
                    color = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                    shape = RoundedCornerShape(999.dp),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val wordsLabel = valid.words.joinToString(" · ") { it.word }
                        val bingoLabel = if (valid.isBingo) " · BINGO" else ""
                        Text(
                            text = "$wordsLabel$bingoLabel",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        AnimatedContent(
                            targetState = valid.totalScore,
                            transitionSpec = {
                                (slideInVertically(motion.fastSpatialSpec()) { it / 2 } + fadeIn()) togetherWith
                                    (slideOutVertically(motion.fastSpatialSpec()) { -it / 2 } + fadeOut())
                            },
                            label = "liveScorePill"
                        ) { score ->
                            Text(
                                text = "+$score",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = scheme.primary
                            )
                        }
                    }
                }
            }
            !errorText.isNullOrBlank() -> {
                Surface(
                    color = scheme.errorContainer,
                    contentColor = scheme.onErrorContainer,
                    shape = RoundedCornerShape(999.dp),
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TileRack(
    rack: List<Tile>,
    placedIds: Set<Int>,
    selectedTileId: Int?,
    dragController: DragController,
    onTileClick: (Tile) -> Unit,
    onStartRackDrag: (Tile, Int, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onShuffle: () -> Unit,
    onRecall: () -> Unit
) {
    val activeDragId = dragController.activeTile?.id
    val isRackReorder = dragController.origin is DragOrigin.FromRack && dragController.isOverRack
    val hoveredSlot = dragController.hoveredRackSlot
    val slotCount = rack.size.coerceAtLeast(1)
    dragController.rackSlotCount = slotCount

    val visualIndexByTileId = remember(rack, activeDragId, isRackReorder, hoveredSlot) {
        val map = HashMap<Int, Int>(rack.size)
        if (isRackReorder && activeDragId != null && hoveredSlot != null) {
            val others = rack.filterNot { it.id == activeDragId }
            val safeTarget = hoveredSlot.coerceIn(0, others.size)
            val reordered = others.toMutableList().apply {
                rack.find { it.id == activeDragId }?.let { add(safeTarget, it) }
            }
            reordered.forEachIndexed { idx, tile -> map[tile.id] = idx }
        } else {
            rack.forEachIndexed { idx, tile -> map[tile.id] = idx }
        }
        map
    }

    val latestOnTileClick by rememberUpdatedState(onTileClick)
    val latestOnStartRackDrag by rememberUpdatedState(onStartRackDrag)
    val latestOnDragMove by rememberUpdatedState(onDragMove)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                dragController.rackBoundsInRoot = coords.boundsInRoot()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .onGloballyPositioned { coords ->
                        dragController.rackTileAreaBoundsInRoot = coords.boundsInRoot()
                    }
            ) {
                val gap = 6.dp
                val totalGap = gap * (slotCount - 1).coerceAtLeast(0)
                val slotWidth = (maxWidth - totalGap) / slotCount

                rack.forEachIndexed { originalIndex, tile ->
                    key(tile.id) {
                        val visualSlot = visualIndexByTileId[tile.id] ?: originalIndex
                        val targetX = (slotWidth + gap) * visualSlot
                        val animatedX by animateDpAsState(
                            targetValue = targetX,
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                            label = "rackTileX"
                        )
                        val isPlaced = tile.id in placedIds
                        val isBeingDragged = tile.id == activeDragId
                        val isSelected = tile.id == selectedTileId
                        var tileOriginInRoot by remember { mutableStateOf(Offset.Zero) }

                        RackTileChip(
                            tile = tile,
                            isPlaced = isPlaced,
                            isBeingDragged = isBeingDragged,
                            isSelected = isSelected,
                            modifier = Modifier
                                .width(slotWidth)
                                .height(50.dp)
                                .align(Alignment.CenterStart)
                                .offset(x = animatedX)
                                .onGloballyPositioned { coords ->
                                    tileOriginInRoot = coords.positionInRoot()
                                }
                                .pointerInput(tile.id, isPlaced, originalIndex) {
                                    if (isPlaced) return@pointerInput
                                    val touchSlop = viewConfiguration.touchSlop
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        var dragging = false
                                        var totalMove = 0f

                                        do {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            val delta = change.positionChange()
                                            totalMove += delta.getDistance()

                                            if (!dragging && totalMove > touchSlop) {
                                                dragging = true
                                                latestOnStartRackDrag(
                                                    tile,
                                                    originalIndex,
                                                    tileOriginInRoot + change.position
                                                )
                                            }
                                            if (dragging) {
                                                change.consume()
                                                latestOnDragMove(tileOriginInRoot + change.position)
                                            }
                                        } while (event.changes.any { it.pressed })

                                        if (dragging) {
                                            latestOnDragEnd()
                                        } else if (totalMove <= touchSlop) {
                                            latestOnTileClick(tile)
                                        }
                                    }
                                }
                        )
                    }
                }
            }

            FilledTonalIconButton(
                onClick = if (placedIds.isNotEmpty()) onRecall else onShuffle,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (placedIds.isNotEmpty()) ScrabbleIcons.Recall else ScrabbleIcons.Shuffle,
                    contentDescription = if (placedIds.isNotEmpty()) "Recall tiles" else "Shuffle rack",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun RackTileChip(
    tile: Tile,
    isPlaced: Boolean,
    isBeingDragged: Boolean,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isEmptySlot = isPlaced || isBeingDragged

    val lift by animateDpAsState(
        targetValue = if (isSelected && !isEmptySlot) (-7).dp else 0.dp,
        animationSpec = motion.fastSpatialSpec(),
        label = "tileLift"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isEmptySlot -> scheme.surfaceContainer.copy(alpha = 0.75f)
            isSelected -> scheme.primary
            else -> scheme.surfaceBright
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "tileBg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            isEmptySlot -> Color.Transparent
            isSelected -> scheme.onPrimary
            else -> scheme.onSurface
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "tileFg"
    )

    Surface(
        color = bgColor,
        contentColor = fgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = when {
                isEmptySlot -> scheme.outlineVariant.copy(alpha = 0.58f)
                isSelected -> scheme.onPrimary.copy(alpha = 0.35f)
                else -> scheme.outlineVariant
            }
        ),
        shadowElevation = if (isSelected) 6.dp else if (isEmptySlot) 0.dp else 2.dp,
        modifier = modifier.offset(y = lift)
    ) {
        if (!isEmptySlot) {
            Box(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = tile.letter?.toString() ?: "★",
                    style = TextStyle(
                        color = fgColor,
                        fontSize = 20.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        platformStyle = NoFontPadding,
                        lineHeightStyle = CenteredTileLineStyle
                    ),
                    modifier = Modifier.align(Alignment.Center)
                )
                if (!tile.isBlank) {
                    Text(
                        text = tile.points.toString(),
                        style = TextStyle(
                            color = fgColor.copy(alpha = 0.72f),
                            fontSize = 9.sp,
                            lineHeight = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = NoFontPadding,
                            lineHeightStyle = CenteredTileLineStyle
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 3.dp, bottom = 2.5.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingDraggedTile(
    tile: Tile,
    displayLetterOverride: Char?,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.primary.copy(alpha = 0.94f),
        contentColor = scheme.onPrimary,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, scheme.onPrimary.copy(alpha = 0.45f)),
        shadowElevation = 14.dp,
        modifier = modifier.size(48.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Text(
                text = (tile.letter ?: displayLetterOverride ?: '★').toString(),
                style = TextStyle(
                    color = scheme.onPrimary,
                    fontSize = 22.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    platformStyle = NoFontPadding,
                    lineHeightStyle = CenteredTileLineStyle
                ),
                modifier = Modifier.align(Alignment.Center)
            )
            if (!tile.isBlank) {
                Text(
                    text = tile.points.toString(),
                    style = TextStyle(
                        color = scheme.onPrimary.copy(alpha = 0.8f),
                        fontSize = 9.5.sp,
                        lineHeight = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = NoFontPadding,
                        lineHeightStyle = CenteredTileLineStyle
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 4.dp, bottom = 2.5.dp)
                )
            }
        }
    }
}

@Composable
fun TurnActionBar(
    activePreview: MoveResult?,
    canSwap: Boolean,
    hasDraft: Boolean,
    onPass: () -> Unit,
    onSwap: () -> Unit,
    onRecall: () -> Unit,
    onPlay: () -> Unit
) {
    val validScore = (activePreview as? MoveResult.Valid)?.totalScore
    val motion = MaterialTheme.motionScheme

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = if (hasDraft) onRecall else onPass,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(if (hasDraft) "Clear" else "Pass")
        }

        OutlinedButton(
            onClick = onSwap,
            enabled = canSwap,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = ScrabbleIcons.Swap,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text("Swap")
        }

        Button(
            onClick = onPlay,
            enabled = validScore != null,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
        ) {
            AnimatedContent(
                targetState = validScore,
                transitionSpec = {
                    (slideInVertically(motion.fastSpatialSpec()) { it / 2 } + fadeIn()) togetherWith
                        (slideOutVertically(motion.fastSpatialSpec()) { -it / 2 } + fadeOut())
                },
                label = "playButtonScore"
            ) { score ->
                Text(
                    text = if (score != null) "Play  +$score" else "Play",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
