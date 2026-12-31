package com.example.scrabble.game

object MoveValidator {
    fun validateAndScore(
        board: Map<Position, PlacedTile>,
        draftPlacements: List<PlacedTile>,
        dictionary: Dictionary
    ): MoveResult {
        if (draftPlacements.isEmpty()) {
            return MoveResult.Invalid("Place at least one tile on the board")
        }

        val draftMap = LinkedHashMap<Position, PlacedTile>(draftPlacements.size)
        for (placement in draftPlacements) {
            if (!placement.position.isInBounds()) {
                return MoveResult.Invalid("Tile is outside the board")
            }
            if (placement.position in board) {
                return MoveResult.Invalid("Cannot place on an occupied square")
            }
            if (placement.position in draftMap) {
                return MoveResult.Invalid("Two tiles cannot share the same square")
            }
            val letter = placement.effectiveLetter
            if (letter == null || letter !in 'A'..'Z') {
                return MoveResult.Invalid("Choose a letter for every blank tile")
            }
            draftMap[placement.position] = placement
        }

        val rows = draftPlacements.map { it.position.row }.toSet()
        val cols = draftPlacements.map { it.position.col }.toSet()
        val isSingleTile = draftPlacements.size == 1
        val isHorizontal = rows.size == 1
        val isVertical = cols.size == 1

        if (!isHorizontal && !isVertical) {
            return MoveResult.Invalid("Tiles must be in a single row or column")
        }

        val combined = board + draftMap

        if (!isSingleTile) {
            if (isHorizontal) {
                val row = rows.first()
                val minCol = cols.min()
                val maxCol = cols.max()
                for (col in minCol..maxCol) {
                    if (Position(row, col) !in combined) {
                        return MoveResult.Invalid("Tiles cannot have gaps between them")
                    }
                }
            } else {
                val col = cols.first()
                val minRow = rows.min()
                val maxRow = rows.max()
                for (row in minRow..maxRow) {
                    if (Position(row, col) !in combined) {
                        return MoveResult.Invalid("Tiles cannot have gaps between them")
                    }
                }
            }
        }

        if (board.isEmpty()) {
            if (BoardLayout.CENTER !in draftMap) {
                return MoveResult.Invalid("First word must cover the center star")
            }
        } else {
            val touchesExisting = draftMap.keys.any { pos ->
                hasAdjacentExisting(pos, board)
            }
            if (!touchesExisting) {
                return MoveResult.Invalid("Connect your tiles to an existing word")
            }
        }

        val wordPositionsList = extractWordPositions(
            draftPositions = draftPlacements.map { it.position },
            combined = combined,
            isHorizontal = isHorizontal,
            isSingleTile = isSingleTile
        )

        if (wordPositionsList.isEmpty()) {
            return MoveResult.Invalid("Words must be at least 2 letters long")
        }

        val newlyPlacedPositions = draftMap.keys
        val invalidWords = mutableListOf<String>()
        val formedWords = mutableListOf<FormedWord>()

        for (positions in wordPositionsList) {
            val text = buildString(positions.size) {
                for (pos in positions) {
                    append(combined.getValue(pos).effectiveLetter)
                }
            }
            if (!dictionary.isValid(text)) {
                invalidWords.add(text)
            }
            val wordScore = ScoreCalculator.scoreWord(positions, combined, newlyPlacedPositions)
            formedWords.add(FormedWord(word = text, positions = positions, score = wordScore))
        }

        if (invalidWords.isNotEmpty()) {
            val label = if (invalidWords.size == 1) {
                "Not in word list: ${invalidWords.first()}"
            } else {
                "Not in word list: ${invalidWords.joinToString(", ")}"
            }
            return MoveResult.Invalid(label)
        }

        val isBingo = draftPlacements.size == ScrabbleEngine.RACK_SIZE
        val totalScore = formedWords.sumOf { it.score } + if (isBingo) ScoreCalculator.BINGO_BONUS else 0

        return MoveResult.Valid(
            words = formedWords,
            totalScore = totalScore,
            isBingo = isBingo
        )
    }

    private fun hasAdjacentExisting(pos: Position, board: Map<Position, PlacedTile>): Boolean {
        val neighbors = arrayOf(
            Position(pos.row - 1, pos.col),
            Position(pos.row + 1, pos.col),
            Position(pos.row, pos.col - 1),
            Position(pos.row, pos.col + 1)
        )
        return neighbors.any { it in board }
    }

    private fun extractWordPositions(
        draftPositions: List<Position>,
        combined: Map<Position, PlacedTile>,
        isHorizontal: Boolean,
        isSingleTile: Boolean
    ): List<List<Position>> {
        val result = mutableListOf<List<Position>>()

        if (isSingleTile) {
            val pos = draftPositions.first()
            val horizontal = collectLine(pos, dRow = 0, dCol = 1, combined = combined)
            if (horizontal.size >= 2) result.add(horizontal)
            val vertical = collectLine(pos, dRow = 1, dCol = 0, combined = combined)
            if (vertical.size >= 2) result.add(vertical)
            return result
        }

        val mainDRow = if (isHorizontal) 0 else 1
        val mainDCol = if (isHorizontal) 1 else 0
        val mainWord = collectLine(draftPositions.first(), mainDRow, mainDCol, combined)
        if (mainWord.size >= 2) result.add(mainWord)

        val crossDRow = if (isHorizontal) 1 else 0
        val crossDCol = if (isHorizontal) 0 else 1
        for (pos in draftPositions) {
            val cross = collectLine(pos, crossDRow, crossDCol, combined)
            if (cross.size >= 2) result.add(cross)
        }

        return result
    }

    private fun collectLine(
        start: Position,
        dRow: Int,
        dCol: Int,
        combined: Map<Position, PlacedTile>
    ): List<Position> {
        var r = start.row
        var c = start.col
        while (Position(r - dRow, c - dCol) in combined) {
            r -= dRow
            c -= dCol
        }
        val line = mutableListOf<Position>()
        while (Position(r, c) in combined) {
            line.add(Position(r, c))
            r += dRow
            c += dCol
        }
        return line
    }
}
