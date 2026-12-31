package com.example.scrabble.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.example.scrabble.game.BoardLayout
import com.example.scrabble.game.Position
import com.example.scrabble.game.Tile

sealed interface DragOrigin {
    data class FromRack(val rackIndex: Int) : DragOrigin
    data class FromBoard(val position: Position, val assignedLetter: Char?) : DragOrigin
}

@Stable
class BoardTransformState {
    var scale by mutableFloatStateOf(1f)
        private set
    var offsetX by mutableFloatStateOf(0f)
        private set
    var offsetY by mutableFloatStateOf(0f)
        private set

    var gridBoundsInRoot by mutableStateOf(Rect.Zero)
    var gridPaddingPx by mutableFloatStateOf(0f)

    fun reset() {
        scale = 1f
        offsetX = 0f
        offsetY = 0f
    }

    fun update(newScale: Float, newOffsetX: Float, newOffsetY: Float) {
        val clampedScale = newScale.coerceIn(1f, 2.8f)
        val width = gridBoundsInRoot.width
        val height = gridBoundsInRoot.height
        if (clampedScale <= 1.01f || width <= 0f || height <= 0f) {
            scale = 1f
            offsetX = 0f
            offsetY = 0f
            return
        }
        val maxX = width * (clampedScale - 1f) / 2f
        val maxY = height * (clampedScale - 1f) / 2f
        scale = clampedScale
        offsetX = newOffsetX.coerceIn(-maxX, maxX)
        offsetY = newOffsetY.coerceIn(-maxY, maxY)
    }

    fun panBy(dx: Float, dy: Float) {
        if (scale <= 1.01f) return
        update(scale, offsetX + dx, offsetY + dy)
    }

    fun zoomAround(localCentroid: Offset, zoomFactor: Float, pan: Offset) {
        val width = gridBoundsInRoot.width
        val height = gridBoundsInRoot.height
        if (width <= 0f || height <= 0f) return

        val oldScale = scale
        val newScale = (oldScale * zoomFactor).coerceIn(1f, 2.8f)
        val ratio = newScale / oldScale
        val cOffX = localCentroid.x - width / 2f
        val cOffY = localCentroid.y - height / 2f
        val nextX = cOffX - (cOffX - offsetX) * ratio + pan.x
        val nextY = cOffY - (cOffY - offsetY) * ratio + pan.y
        update(newScale, nextX, nextY)
    }

    fun toggleDoubleTapZoom(localTap: Offset) {
        if (scale > 1.05f) {
            reset()
        } else {
            zoomAround(localTap, zoomFactor = 2.15f, pan = Offset.Zero)
        }
    }

    fun rootToCell(rootPos: Offset): Position? {
        val bounds = gridBoundsInRoot
        if (bounds.isEmpty) return null
        // Allow slightly generous check inside board bounds
        if (!bounds.contains(rootPos)) return null

        val w = bounds.width
        val h = bounds.height
        val localX = (rootPos.x - bounds.center.x - offsetX) / scale + w / 2f
        val localY = (rootPos.y - bounds.center.y - offsetY) / scale + h / 2f
        val innerW = w - 2f * gridPaddingPx
        val innerH = h - 2f * gridPaddingPx
        if (innerW <= 0f || innerH <= 0f) return null

        val col = ((localX - gridPaddingPx) / (innerW / BoardLayout.SIZE)).toInt()
        val row = ((localY - gridPaddingPx) / (innerH / BoardLayout.SIZE)).toInt()
        if (row !in 0 until BoardLayout.SIZE || col !in 0 until BoardLayout.SIZE) return null
        return Position(row, col)
    }
}

@Stable
class DragController(
    val boardTransform: BoardTransformState
) {
    var activeTile by mutableStateOf<Tile?>(null)
        private set
    var origin by mutableStateOf<DragOrigin?>(null)
        private set
    var pointerInRoot by mutableStateOf(Offset.Zero)
        private set
    var liftOffsetY by mutableFloatStateOf(0f)
        private set
    var hoveredBoardCell by mutableStateOf<Position?>(null)
        private set
    var hoveredRackSlot by mutableStateOf<Int?>(null)
        private set
    var isOverRack by mutableStateOf(false)
        private set

    var rackBoundsInRoot by mutableStateOf(Rect.Zero)
    var rackTileAreaBoundsInRoot by mutableStateOf(Rect.Zero)
    var rackSlotCount by mutableStateOf(7)

    val isDragging: Boolean get() = activeTile != null

    val visualCenterInRoot: Offset
        get() = if (isOverBoard) {
            Offset(pointerInRoot.x, pointerInRoot.y - liftOffsetY)
        } else {
            pointerInRoot
        }

    val isOverBoard: Boolean
        get() = activeTile != null && boardTransform.gridBoundsInRoot.contains(pointerInRoot)

    fun start(
        tile: Tile,
        origin: DragOrigin,
        rootPos: Offset,
        boardLiftPx: Float
    ) {
        this.activeTile = tile
        this.origin = origin
        this.liftOffsetY = boardLiftPx
        updatePointer(rootPos)
    }

    fun updatePointer(rootPos: Offset): Pair<Position?, Int?> {
        val prevCell = hoveredBoardCell
        val prevSlot = hoveredRackSlot
        pointerInRoot = rootPos

        val expandedRack = if (rackBoundsInRoot.isEmpty) {
            Rect.Zero
        } else {
            Rect(
                left = rackBoundsInRoot.left - 24f,
                top = rackBoundsInRoot.top - 42f,
                right = rackBoundsInRoot.right + 24f,
                bottom = rackBoundsInRoot.bottom + 48f
            )
        }

        val overRack = expandedRack.contains(rootPos)
        isOverRack = overRack

        if (overRack && rackSlotCount > 0 && rackTileAreaBoundsInRoot.width > 0f) {
            val relX = (rootPos.x - rackTileAreaBoundsInRoot.left) / rackTileAreaBoundsInRoot.width
            hoveredRackSlot = (relX * rackSlotCount).toInt().coerceIn(0, rackSlotCount - 1)
            hoveredBoardCell = null
        } else {
            hoveredRackSlot = null
            val targetPoint = Offset(rootPos.x, rootPos.y - liftOffsetY)
            hoveredBoardCell = boardTransform.rootToCell(targetPoint)
        }

        val cellChanged = if (hoveredBoardCell != prevCell) hoveredBoardCell else null
        val slotChanged = if (hoveredRackSlot != prevSlot) hoveredRackSlot else null
        return cellChanged to slotChanged
    }

    fun refreshHover() {
        if (isDragging) updatePointer(pointerInRoot)
    }

    fun clear() {
        activeTile = null
        origin = null
        pointerInRoot = Offset.Zero
        hoveredBoardCell = null
        hoveredRackSlot = null
        isOverRack = false
    }
}
