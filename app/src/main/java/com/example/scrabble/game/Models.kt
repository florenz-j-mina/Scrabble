package com.example.scrabble.game

enum class PremiumType {
    NONE,
    DL,
    TL,
    DW,
    TW,
    CENTER
}

data class Position(val row: Int, val col: Int) {
    fun isInBounds(): Boolean = row in 0 until BoardLayout.SIZE && col in 0 until BoardLayout.SIZE
}

data class Tile(
    val id: Int,
    val letter: Char?,
    val points: Int
) {
    val isBlank: Boolean get() = letter == null
}

data class PlacedTile(
    val position: Position,
    val tile: Tile,
    val assignedLetter: Char? = null
) {
    val effectiveLetter: Char?
        get() = tile.letter ?: assignedLetter?.uppercaseChar()
}

data class FormedWord(
    val word: String,
    val positions: List<Position>,
    val score: Int
)

data class PlayerState(
    val name: String,
    val rack: List<Tile>,
    val score: Int = 0
)

enum class TurnPhase {
    SETUP,
    PASS_PHONE,
    PLAYING,
    GAME_OVER
}

data class LastTurnSummary(
    val playerName: String,
    val description: String,
    val pointsEarned: Int,
    val placedPositions: Set<Position> = emptySet()
)

data class BestWordRecord(
    val playerName: String,
    val word: String,
    val score: Int
)

data class EndGameBreakdown(
    val reason: String,
    val rackAdjustments: List<Int>,
    val winnerIndices: List<Int>
)

data class MoveLogEntry(
    val turnNumber: Int,
    val playerName: String,
    val action: String,
    val pointsEarned: Int,
    val isBingo: Boolean = false
)

data class GameState(
    val board: Map<Position, PlacedTile> = emptyMap(),
    val bag: List<Tile> = emptyList(),
    val players: List<PlayerState>,
    val activePlayerIndex: Int = 0,
    val phase: TurnPhase = TurnPhase.PASS_PHONE,
    val consecutiveScorelessTurns: Int = 0,
    val lastTurnSummary: LastTurnSummary? = null,
    val bestWord: BestWordRecord? = null,
    val endGameBreakdown: EndGameBreakdown? = null,
    val moveLog: List<MoveLogEntry> = emptyList()
) {
    val activePlayer: PlayerState get() = players[activePlayerIndex]
    val opponentIndex: Int get() = 1 - activePlayerIndex
    val opponentPlayer: PlayerState get() = players[opponentIndex]
    val tilesRemaining: Int get() = bag.size
    val canSwap: Boolean get() = bag.size >= ScrabbleEngine.RACK_SIZE
    val isFirstMove: Boolean get() = board.isEmpty()
}

sealed interface MoveResult {
    data class Valid(
        val words: List<FormedWord>,
        val totalScore: Int,
        val isBingo: Boolean
    ) : MoveResult

    data class Invalid(val reason: String) : MoveResult
}
