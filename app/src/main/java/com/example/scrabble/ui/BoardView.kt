package com.example.scrabble.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scrabble.game.BoardLayout
import com.example.scrabble.game.PlacedTile
import com.example.scrabble.game.Position
import com.example.scrabble.game.PremiumType

@Composable
fun ScrabbleBoard(
    committedBoard: Map<Position, PlacedTile>,
    draftPlacements: List<PlacedTile>,
    lastTurnPositions: Set<Position>,
    hasSelectedRackTile: Boolean,
    onCellClick: (Position) -> Unit,
    modifier: Modifier = Modifier
) {
    val draftMap = remember(draftPlacements) {
        draftPlacements.associateBy { it.position }
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 2.8f)
                    scale = newScale
                    if (newScale <= 1.01f) {
                        offsetX = 0f
                        offsetY = 0f
                    } else {
                        val maxX = size.width * (newScale - 1f) / 2f
                        val maxY = size.height * (newScale - 1f) / 2f
                        offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                        offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                    }
                }
            }
    ) {
        val boardSizeDp = maxWidth
        val gap = 1.5.dp
        val cellTextSize = (boardSizeDp.value / 29f).coerceIn(9f, 14f).sp
        val pointTextSize = (boardSizeDp.value / 56f).coerceIn(5.5f, 8f).sp
        val bonusTextSize = (boardSizeDp.value / 48f).coerceIn(6.5f, 9f).sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                },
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
                        val isLastTurn = pos in lastTurnPositions
                        val premium = BoardLayout.premiumAt(pos)

                        BoardCell(
                            premium = premium,
                            committed = committed,
                            draft = draft,
                            isLastTurn = isLastTurn,
                            highlightEmpty = hasSelectedRackTile && committed == null && draft == null,
                            letterFontSize = cellTextSize,
                            pointFontSize = pointTextSize,
                            bonusFontSize = bonusTextSize,
                            onClick = { onCellClick(pos) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        )
                    }
                }
            }
        }

        if (scale > 1.05f) {
            AssistChip(
                onClick = {
                    scale = 1f
                    offsetX = 0f
                    offsetY = 0f
                },
                label = { Text("Reset zoom") },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            )
        }
    }
}

@Composable
private fun BoardCell(
    premium: PremiumType,
    committed: PlacedTile?,
    draft: PlacedTile?,
    isLastTurn: Boolean,
    highlightEmpty: Boolean,
    letterFontSize: androidx.compose.ui.unit.TextUnit,
    pointFontSize: androidx.compose.ui.unit.TextUnit,
    bonusFontSize: androidx.compose.ui.unit.TextUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(3.dp)

    val activeTile = draft ?: committed
    val isDraft = draft != null

    val bgColor: Color = when {
        isDraft -> scheme.primary
        committed != null -> scheme.surfaceBright
        else -> when (premium) {
            PremiumType.TW -> scheme.errorContainer
            PremiumType.DW, PremiumType.CENTER -> scheme.tertiaryContainer
            PremiumType.TL -> scheme.primaryContainer
            PremiumType.DL -> scheme.secondaryContainer
            PremiumType.NONE -> scheme.surfaceContainerLow
        }
    }

    val borderColor: Color = when {
        isDraft -> scheme.onPrimary.copy(alpha = 0.25f)
        isLastTurn && committed != null -> scheme.tertiary
        highlightEmpty -> scheme.primary.copy(alpha = 0.28f)
        committed != null -> scheme.outlineVariant
        else -> Color.Transparent
    }

    val borderWidth = if (isLastTurn && committed != null) 1.5.dp else 0.75.dp

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(borderWidth, borderColor, shape)
            .clickable(enabled = committed == null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (activeTile != null) {
            val contentColor = if (isDraft) scheme.onPrimary else scheme.onSurface
            val isBlank = activeTile.tile.isBlank
            Text(
                text = activeTile.effectiveLetter?.toString() ?: "?",
                color = contentColor,
                fontSize = letterFontSize,
                fontWeight = FontWeight.Bold,
                fontStyle = if (isBlank) FontStyle.Italic else FontStyle.Normal
            )
            if (!isBlank) {
                Text(
                    text = activeTile.tile.points.toString(),
                    color = contentColor.copy(alpha = 0.78f),
                    fontSize = pointFontSize,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 1.dp, bottom = 0.5.dp)
                )
            }
        } else {
            val (label, labelColor) = when (premium) {
                PremiumType.TW -> "TW" to scheme.onErrorContainer
                PremiumType.DW -> "DW" to scheme.onTertiaryContainer
                PremiumType.CENTER -> "★" to scheme.onTertiaryContainer
                PremiumType.TL -> "TL" to scheme.onPrimaryContainer
                PremiumType.DL -> "DL" to scheme.onSecondaryContainer
                PremiumType.NONE -> "" to Color.Transparent
            }
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    color = labelColor.copy(alpha = 0.85f),
                    fontSize = bonusFontSize,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
