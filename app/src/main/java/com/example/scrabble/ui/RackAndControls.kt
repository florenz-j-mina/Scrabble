package com.example.scrabble.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scrabble.game.MoveResult
import com.example.scrabble.game.Tile

@Composable
fun TurnFeedbackBanner(
    movePreview: MoveResult?,
    hasDraft: Boolean,
    hasSelectedTile: Boolean,
    isFirstMove: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val (text, containerColor, contentColor) = when {
        movePreview is MoveResult.Valid -> {
            val words = movePreview.words.joinToString(" · ") { "${it.word} (${it.score})" }
            val bingo = if (movePreview.isBingo) " +50 Bingo!" else ""
            Triple("$words$bingo", scheme.secondaryContainer, scheme.onSecondaryContainer)
        }
        movePreview is MoveResult.Invalid -> {
            Triple(movePreview.reason, scheme.errorContainer, scheme.onErrorContainer)
        }
        hasDraft -> {
            Triple("Checking placement…", scheme.surfaceContainerHigh, scheme.onSurfaceVariant)
        }
        hasSelectedTile -> {
            Triple("Tap an empty square on the board", scheme.primaryContainer, scheme.onPrimaryContainer)
        }
        isFirstMove -> {
            Triple("Tap a tile, then start on the center ★", scheme.surfaceContainer, scheme.onSurfaceVariant)
        }
        else -> {
            Triple("Tap a tile to place it on the board", scheme.surfaceContainer, scheme.onSurfaceVariant)
        }
    }

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@Composable
fun TileRack(
    rack: List<Tile>,
    placedIds: Set<Int>,
    selectedTileId: Int?,
    onTileClick: (Tile) -> Unit,
    onShuffle: () -> Unit,
    onRecall: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            rack.forEach { tile ->
                val isPlaced = tile.id in placedIds
                val isSelected = tile.id == selectedTileId
                RackTileChip(
                    tile = tile,
                    isPlaced = isPlaced,
                    isSelected = isSelected,
                    onClick = { onTileClick(tile) },
                    modifier = Modifier.weight(1f)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalIconButton(
                    onClick = if (placedIds.isNotEmpty()) onRecall else onShuffle,
                    modifier = Modifier.size(38.dp)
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
}

@Composable
private fun RackTileChip(
    tile: Tile,
    isPlaced: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme

    val lift by animateDpAsState(
        targetValue = if (isSelected) (-7).dp else 0.dp,
        animationSpec = motion.fastSpatialSpec(),
        label = "tileLift"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isPlaced -> scheme.surfaceContainerLowest.copy(alpha = 0.45f)
            isSelected -> scheme.primary
            else -> scheme.surfaceBright
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "tileBg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            isPlaced -> scheme.onSurfaceVariant.copy(alpha = 0.35f)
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
                isSelected -> scheme.onPrimary.copy(alpha = 0.35f)
                isPlaced -> scheme.outlineVariant.copy(alpha = 0.3f)
                else -> scheme.outlineVariant
            }
        ),
        shadowElevation = if (isSelected) 6.dp else if (isPlaced) 0.dp else 2.dp,
        modifier = modifier
            .offset(y = lift)
            .aspectRatio(0.86f)
            .clickable(enabled = !isPlaced, onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Text(
                text = tile.letter?.toString() ?: "★",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
            if (!tile.isBlank && !isPlaced) {
                Text(
                    text = tile.points.toString(),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = fgColor.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 3.dp, bottom = 2.dp)
                )
            }
        }
    }
}

@Composable
fun TurnActionBar(
    movePreview: MoveResult?,
    canSwap: Boolean,
    hasDraft: Boolean,
    onPass: () -> Unit,
    onSwap: () -> Unit,
    onRecall: () -> Unit,
    onPlay: () -> Unit
) {
    val validScore = (movePreview as? MoveResult.Valid)?.totalScore
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasDraft) {
            OutlinedButton(
                onClick = onRecall,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text("Clear")
            }
        } else {
            OutlinedButton(
                onClick = onPass,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text("Pass")
            }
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
            Text(
                text = if (validScore != null) "Play  +$validScore" else "Play",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
