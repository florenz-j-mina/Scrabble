package com.example.scrabble.game

import kotlin.random.Random

object ScrabbleEngine {
    const val RACK_SIZE = 7
    const val MAX_CONSECUTIVE_SCORELESS_TURNS = 6

    fun newGame(
        player1Name: String = "Player 1",
        player2Name: String = "Player 2",
        random: Random = Random.Default,
        startInPassPhone: Boolean = true
    ): GameState {
        val bag = TileBag.standard(random).toMutableList()
        val rack1 = drawTiles(bag, RACK_SIZE)
        val rack2 = drawTiles(bag, RACK_SIZE)

        val p1 = PlayerState(name = player1Name.trim().ifEmpty { "Player 1" }, rack = rack1)
        val p2 = PlayerState(name = player2Name.trim().ifEmpty { "Player 2" }, rack = rack2)

        return GameState(
            board = emptyMap(),
            bag = bag,
            players = listOf(p1, p2),
            activePlayerIndex = 0,
            phase = if (startInPassPhone) TurnPhase.PASS_PHONE else TurnPhase.PLAYING
        )
    }

    fun previewMove(
        state: GameState,
        draftPlacements: List<PlacedTile>,
        dictionary: Dictionary
    ): MoveResult = MoveValidator.validateAndScore(state.board, draftPlacements, dictionary)

    fun playMove(
        state: GameState,
        draftPlacements: List<PlacedTile>,
        dictionary: Dictionary
    ): Pair<GameState, MoveResult> {
        if (state.phase == TurnPhase.GAME_OVER) {
            return state to MoveResult.Invalid("Game is already over")
        }

        val active = state.activePlayer
        val rackIds = active.rack.map { it.id }.toSet()
        if (draftPlacements.any { it.tile.id !in rackIds }) {
            return state to MoveResult.Invalid("Tile is not in active player's rack")
        }

        val result = MoveValidator.validateAndScore(state.board, draftPlacements, dictionary)
        if (result !is MoveResult.Valid) {
            return state to result
        }

        val usedIds = draftPlacements.map { it.tile.id }.toSet()
        val remainingRack = active.rack.filterNot { it.id in usedIds }
        val mutableBag = state.bag.toMutableList()
        val drawn = drawTiles(mutableBag, RACK_SIZE - remainingRack.size)
        val newRack = remainingRack + drawn

        val updatedBoard = state.board + draftPlacements.associateBy { it.position }
        val updatedActive = active.copy(
            rack = newRack,
            score = active.score + result.totalScore
        )

        val updatedPlayers = state.players.toMutableList().apply {
            set(state.activePlayerIndex, updatedActive)
        }

        val primaryWords = result.words.joinToString(", ") { it.word }
        val bingoSuffix = if (result.isBingo) " (Bingo +50!)" else ""
        val summary = LastTurnSummary(
            playerName = active.name,
            description = "played $primaryWords$bingoSuffix",
            pointsEarned = result.totalScore,
            placedPositions = draftPlacements.map { it.position }.toSet()
        )

        val logEntry = MoveLogEntry(
            turnNumber = state.moveLog.size + 1,
            playerName = active.name,
            action = primaryWords,
            pointsEarned = result.totalScore,
            isBingo = result.isBingo
        )

        val highestNewWord = result.words.maxByOrNull { it.score }
        val newBestWord = if (
            highestNewWord != null &&
            (state.bestWord == null || highestNewWord.score > state.bestWord.score)
        ) {
            BestWordRecord(active.name, highestNewWord.word, highestNewWord.score)
        } else {
            state.bestWord
        }

        val baseNextState = state.copy(
            board = updatedBoard,
            bag = mutableBag,
            players = updatedPlayers,
            consecutiveScorelessTurns = 0,
            lastTurnSummary = summary,
            bestWord = newBestWord,
            moveLog = state.moveLog + logEntry
        )

        val finalState = if (newRack.isEmpty() && mutableBag.isEmpty()) {
            finalizeGameOut(baseNextState, state.activePlayerIndex)
        } else {
            baseNextState.copy(
                activePlayerIndex = state.opponentIndex,
                phase = TurnPhase.PASS_PHONE
            )
        }

        return finalState to result
    }

    fun passTurn(state: GameState): GameState {
        if (state.phase == TurnPhase.GAME_OVER) return state
        val active = state.activePlayer
        val nextScoreless = state.consecutiveScorelessTurns + 1
        val summary = LastTurnSummary(
            playerName = active.name,
            description = "passed",
            pointsEarned = 0
        )

        val logEntry = MoveLogEntry(
            turnNumber = state.moveLog.size + 1,
            playerName = active.name,
            action = "Passed",
            pointsEarned = 0
        )
        val baseNext = state.copy(
            consecutiveScorelessTurns = nextScoreless,
            lastTurnSummary = summary,
            moveLog = state.moveLog + logEntry
        )

        return if (nextScoreless >= MAX_CONSECUTIVE_SCORELESS_TURNS) {
            finalizeScorelessEnd(baseNext)
        } else {
            baseNext.copy(
                activePlayerIndex = state.opponentIndex,
                phase = TurnPhase.PASS_PHONE
            )
        }
    }

    fun swapTiles(
        state: GameState,
        tileIdsToSwap: Set<Int>,
        random: Random = Random.Default
    ): Result<GameState> {
        if (state.phase == TurnPhase.GAME_OVER) {
            return Result.failure(IllegalStateException("Game is already over"))
        }
        if (tileIdsToSwap.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one tile to swap"))
        }
        if (!state.canSwap) {
            return Result.failure(IllegalStateException("Need at least 7 tiles in the bag to swap"))
        }

        val active = state.activePlayer
        val toReturn = active.rack.filter { it.id in tileIdsToSwap }
        if (toReturn.size != tileIdsToSwap.size) {
            return Result.failure(IllegalArgumentException("Selected tiles are not in your rack"))
        }

        val kept = active.rack.filterNot { it.id in tileIdsToSwap }
        val mutableBag = state.bag.toMutableList()
        // Draw replacements BEFORE returning swapped tiles so you never draw back the exact tiles swapped.
        val drawn = drawTiles(mutableBag, toReturn.size)
        mutableBag.addAll(toReturn)
        mutableBag.shuffle(random)

        val updatedActive = active.copy(rack = kept + drawn)
        val updatedPlayers = state.players.toMutableList().apply {
            set(state.activePlayerIndex, updatedActive)
        }
        val nextScoreless = state.consecutiveScorelessTurns + 1
        val countLabel = if (toReturn.size == 1) "1 tile" else "${toReturn.size} tiles"
        val summary = LastTurnSummary(
            playerName = active.name,
            description = "swapped $countLabel",
            pointsEarned = 0
        )

        val logEntry = MoveLogEntry(
            turnNumber = state.moveLog.size + 1,
            playerName = active.name,
            action = "Swapped $countLabel",
            pointsEarned = 0
        )
        val baseNext = state.copy(
            bag = mutableBag,
            players = updatedPlayers,
            consecutiveScorelessTurns = nextScoreless,
            lastTurnSummary = summary,
            moveLog = state.moveLog + logEntry
        )

        val finalState = if (nextScoreless >= MAX_CONSECUTIVE_SCORELESS_TURNS) {
            finalizeScorelessEnd(baseNext)
        } else {
            baseNext.copy(
                activePlayerIndex = state.opponentIndex,
                phase = TurnPhase.PASS_PHONE
            )
        }

        return Result.success(finalState)
    }

    private fun finalizeGameOut(state: GameState, wentOutIndex: Int): GameState {
        val otherIndex = 1 - wentOutIndex
        val opponentRackPoints = state.players[otherIndex].rack.sumOf { it.points }

        val adjustments = MutableList(2) { 0 }
        adjustments[wentOutIndex] = +opponentRackPoints
        adjustments[otherIndex] = -opponentRackPoints

        val adjustedPlayers = state.players.mapIndexed { index, player ->
            player.copy(score = player.score + adjustments[index])
        }

        return state.copy(
            players = adjustedPlayers,
            phase = TurnPhase.GAME_OVER,
            endGameBreakdown = EndGameBreakdown(
                reason = "${state.players[wentOutIndex].name} played their last tile",
                rackAdjustments = adjustments,
                winnerIndices = findWinners(adjustedPlayers)
            )
        )
    }

    private fun finalizeScorelessEnd(state: GameState): GameState {
        val adjustments = state.players.map { player -> -player.rack.sumOf { it.points } }
        val adjustedPlayers = state.players.mapIndexed { index, player ->
            player.copy(score = player.score + adjustments[index])
        }

        return state.copy(
            players = adjustedPlayers,
            phase = TurnPhase.GAME_OVER,
            endGameBreakdown = EndGameBreakdown(
                reason = "6 consecutive scoreless turns",
                rackAdjustments = adjustments,
                winnerIndices = findWinners(adjustedPlayers)
            )
        )
    }

    private fun findWinners(players: List<PlayerState>): List<Int> {
        val topScore = players.maxOf { it.score }
        return players.mapIndexedNotNull { index, player ->
            if (player.score == topScore) index else null
        }
    }

    private fun drawTiles(bag: MutableList<Tile>, count: Int): List<Tile> {
        val actual = minOf(count, bag.size)
        if (actual <= 0) return emptyList()
        val drawn = bag.subList(0, actual).toList()
        bag.subList(0, actual).clear()
        return drawn
    }
}
