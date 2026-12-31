package com.example.scrabble.game

object ScoreCalculator {
    const val BINGO_BONUS = 50

    fun scoreWord(
        positions: List<Position>,
        combinedBoard: Map<Position, PlacedTile>,
        newlyPlacedPositions: Set<Position>
    ): Int {
        var letterSum = 0
        var wordMultiplier = 1

        for (pos in positions) {
            val placed = combinedBoard[pos] ?: continue
            var letterScore = placed.tile.points

            if (pos in newlyPlacedPositions) {
                when (BoardLayout.premiumAt(pos)) {
                    PremiumType.DL -> letterScore *= 2
                    PremiumType.TL -> letterScore *= 3
                    PremiumType.DW, PremiumType.CENTER -> wordMultiplier *= 2
                    PremiumType.TW -> wordMultiplier *= 3
                    PremiumType.NONE -> Unit
                }
            }

            letterSum += letterScore
        }

        return letterSum * wordMultiplier
    }
}
