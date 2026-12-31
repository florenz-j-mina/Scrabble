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
import kotlin.math.abs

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

    private var targetScale by mutableFloatStateOf(1f)
    private var targetOffsetX by mutableFloatStateOf(0f)
    private var targetOffsetY by mutableFloatStateOf(0f)
    var isAnimating by mutableStateOf(false)
        private set

    // Unscaled square 15x15 grid bounds (used for exact inverse cell math)
    var gridBoundsInRoot by mutableStateOf(Rect.Zero)
    // Full-screen PlayingScreen bounds (board renders edge-to-edge vertically behind floating chrome)
    var visibleBoundsInRoot by mutableStateOf(Rect.Zero)
    var topChromePx by mutableFloatStateOf(0f)
    var bottomChromePx by mutableFloatStateOf(0f)
    var gridPaddingPx by mutableFloatStateOf(0f)

    val activeViewportBounds: Rect
        get() = if (!visibleBoundsInRoot.isEmpty) visibleBoundsInRoot else gridBoundsInRoot

    // Open play region between the floating top score header and bottom rack/action bar
    val safeViewportBounds: Rect
        get() {
            val v = activeViewportBounds
            if (v.isEmpty) return v
            val safeTop = (v.top + topChromePx).coerceAtMost(v.bottom)
            val safeBottom = (v.bottom - bottomChromePx).coerceAtLeast(safeTop)
            return Rect(left = v.left, top = safeTop, right = v.right, bottom = safeBottom)
        }

    private var savedBeforeAutoZoomScale = 1f
    private var savedBeforeAutoZoomOffsetX = 0f
    private var savedBeforeAutoZoomOffsetY = 0f
    var isAutoZoomedByDrag by mutableStateOf(false)
        private set

    fun topOverflowFadeAlpha(): Float {
        if (scale <= 1.02f || gridBoundsInRoot.isEmpty || safeViewportBounds.isEmpty) return 0f
        val scaledTop = gridBoundsInRoot.center.y + offsetY - (gridBoundsInRoot.height * scale / 2f)
        val overlap = safeViewportBounds.top - scaledTop
        return ((overlap + 12f) / 40f).coerceIn(0f, 1f)
    }

    fun bottomOverflowFadeAlpha(): Float {
        if (scale <= 1.02f || gridBoundsInRoot.isEmpty || safeViewportBounds.isEmpty) return 0f
        val scaledBottom = gridBoundsInRoot.center.y + offsetY + (gridBoundsInRoot.height * scale / 2f)
        val overlap = scaledBottom - safeViewportBounds.bottom
        return ((overlap + 12f) / 40f).coerceIn(0f, 1f)
    }

    fun capturePreDragTransform() {
        savedBeforeAutoZoomScale = targetScale
        savedBeforeAutoZoomOffsetX = targetOffsetX
        savedBeforeAutoZoomOffsetY = targetOffsetY
        isAutoZoomedByDrag = false
    }

    fun triggerAutoZoomAt(rootPoint: Offset) {
        if (isAutoZoomedByDrag) return
        if (targetScale >= AUTO_ZOOM_THRESHOLD) return
        val bounds = gridBoundsInRoot
        if (bounds.isEmpty) return

        val local = Offset(rootPoint.x - bounds.left, rootPoint.y - bounds.top)
        isAutoZoomedByDrag = true
        animateZoomAround(local, targetNewScale = AUTO_ZOOM_SCALE)
    }

    fun restorePreDragTransformIfAutoZoomed() {
        if (!isAutoZoomedByDrag) return
        isAutoZoomedByDrag = false
        animateTo(
            newScale = savedBeforeAutoZoomScale,
            newOffsetX = savedBeforeAutoZoomOffsetX,
            newOffsetY = savedBeforeAutoZoomOffsetY
        )
    }

    fun reset() {
        isAutoZoomedByDrag = false
        animateTo(1f, 0f, 0f)
    }

    fun resetImmediate() {
        isAutoZoomedByDrag = false
        scale = 1f
        offsetX = 0f
        offsetY = 0f
        targetScale = 1f
        targetOffsetX = 0f
        targetOffsetY = 0f
        isAnimating = false
    }

    fun updateImmediate(newScale: Float, newOffsetX: Float, newOffsetY: Float) {
        val (s, ox, oy) = clamp(newScale, newOffsetX, newOffsetY)
        scale = s
        offsetX = ox
        offsetY = oy
        targetScale = s
        targetOffsetX = ox
        targetOffsetY = oy
        isAnimating = false
    }

    fun animateTo(newScale: Float, newOffsetX: Float, newOffsetY: Float) {
        val (s, ox, oy) = clamp(newScale, newOffsetX, newOffsetY)
        targetScale = s
        targetOffsetX = ox
        targetOffsetY = oy
        isAnimating = true
    }

    fun stepAnimation(fraction: Float = 0.22f): Boolean {
        if (!isAnimating) return false
        val ds = targetScale - scale
        val dx = targetOffsetX - offsetX
        val dy = targetOffsetY - offsetY
        if (abs(ds) < 0.004f && abs(dx) < 0.5f && abs(dy) < 0.5f) {
            scale = targetScale
            offsetX = targetOffsetX
            offsetY = targetOffsetY
            isAnimating = false
            return true
        }
        scale += ds * fraction
        offsetX += dx * fraction
        offsetY += dy * fraction
        return true
    }

    fun panBy(dx: Float, dy: Float) {
        if (scale <= 1.01f) return
        updateImmediate(scale, offsetX + dx, offsetY + dy)
    }

    fun zoomAround(localInGridCentroid: Offset, zoomFactor: Float, pan: Offset) {
        val width = gridBoundsInRoot.width
        val height = gridBoundsInRoot.height
        if (width <= 0f || height <= 0f) return

        val oldScale = scale
        val newScale = (oldScale * zoomFactor).coerceIn(1f, MAX_SCALE)
        val ratio = newScale / oldScale
        val cOffX = localInGridCentroid.x - width / 2f
        val cOffY = localInGridCentroid.y - height / 2f
        val nextX = cOffX - (cOffX - offsetX) * ratio + pan.x
        val nextY = cOffY - (cOffY - offsetY) * ratio + pan.y
        updateImmediate(newScale, nextX, nextY)
    }

    private fun animateZoomAround(localInGridCentroid: Offset, targetNewScale: Float) {
        val width = gridBoundsInRoot.width
        val height = gridBoundsInRoot.height
        if (width <= 0f || height <= 0f) return

        val oldScale = scale
        val newScale = targetNewScale.coerceIn(1f, MAX_SCALE)
        val ratio = newScale / oldScale
        val cOffX = localInGridCentroid.x - width / 2f
        val cOffY = localInGridCentroid.y - height / 2f
        val nextX = cOffX - (cOffX - offsetX) * ratio
        val nextY = cOffY - (cOffY - offsetY) * ratio
        animateTo(newScale, nextX, nextY)
    }

    fun toggleDoubleTapZoom(localInGridTap: Offset) {
        isAutoZoomedByDrag = false
        if (scale > 1.05f) {
            animateTo(1f, 0f, 0f)
        } else {
            animateZoomAround(localInGridTap, targetNewScale = DOUBLE_TAP_SCALE)
        }
    }

    fun rootToCell(rootPos: Offset): Position? {
        val bounds = gridBoundsInRoot
        val safe = safeViewportBounds
        if (bounds.isEmpty || !safe.contains(rootPos)) return null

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

    private fun clamp(newScale: Float, newOffsetX: Float, newOffsetY: Float): Triple<Float, Float, Float> {
        val clampedScale = newScale.coerceIn(1f, MAX_SCALE)
        val width = gridBoundsInRoot.width
        val height = gridBoundsInRoot.height
        if (clampedScale <= 1.01f || width <= 0f || height <= 0f) {
            return Triple(1f, 0f, 0f)
        }
        val visibleW = if (activeViewportBounds.width > 0f) activeViewportBounds.width else width
        val safeH = if (safeViewportBounds.height > 0f) safeViewportBounds.height else height
        val maxX = ((width * clampedScale - visibleW) / 2f).coerceAtLeast(0f)
        val maxY = ((height * clampedScale - safeH) / 2f).coerceAtLeast(0f)
        return Triple(
            clampedScale,
            newOffsetX.coerceIn(-maxX, maxX),
            newOffsetY.coerceIn(-maxY, maxY)
        )
    }

    companion object {
        const val MAX_SCALE = 2.8f
        const val DOUBLE_TAP_SCALE = 2.15f
        const val AUTO_ZOOM_THRESHOLD = 1.55f
        const val AUTO_ZOOM_SCALE = 1.7f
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
    var boardLiftOffsetY by mutableFloatStateOf(0f)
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
        get() = if (isOverRack) {
            pointerInRoot
        } else {
            Offset(pointerInRoot.x, pointerInRoot.y - boardLiftOffsetY)
        }

    val isOverBoard: Boolean
        get() {
            if (activeTile == null) return false
            val target = Offset(pointerInRoot.x, pointerInRoot.y - boardLiftOffsetY)
            return boardTransform.safeViewportBounds.contains(target)
        }

    fun start(
        tile: Tile,
        origin: DragOrigin,
        rootPos: Offset,
        boardLiftPx: Float
    ) {
        boardTransform.capturePreDragTransform()
        this.activeTile = tile
        this.origin = origin
        this.boardLiftOffsetY = boardLiftPx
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
            boardTransform.restorePreDragTransformIfAutoZoomed()
        } else {
            hoveredRackSlot = null
            val targetPoint = Offset(rootPos.x, rootPos.y - boardLiftOffsetY)
            if (boardTransform.safeViewportBounds.contains(targetPoint)) {
                boardTransform.triggerAutoZoomAt(targetPoint)
            }
            hoveredBoardCell = boardTransform.rootToCell(targetPoint)
        }

        val cellChanged = if (hoveredBoardCell != prevCell) hoveredBoardCell else null
        val slotChanged = if (hoveredRackSlot != prevSlot) hoveredRackSlot else null
        return cellChanged to slotChanged
    }

    fun refreshHover() {
        if (!isDragging || isOverRack) return
        val targetPoint = Offset(pointerInRoot.x, pointerInRoot.y - boardLiftOffsetY)
        hoveredBoardCell = boardTransform.rootToCell(targetPoint)
    }

    fun clear() {
        boardTransform.restorePreDragTransformIfAutoZoomed()
        activeTile = null
        origin = null
        pointerInRoot = Offset.Zero
        hoveredBoardCell = null
        hoveredRackSlot = null
        isOverRack = false
    }
}
