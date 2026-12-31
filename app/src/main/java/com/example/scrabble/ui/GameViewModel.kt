package com.example.scrabble.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.scrabble.data.AssetDictionaryLoader
import com.example.scrabble.game.Dictionary
import com.example.scrabble.game.GameState
import com.example.scrabble.game.MoveResult
import com.example.scrabble.game.PlacedTile
import com.example.scrabble.game.Position
import com.example.scrabble.game.ScrabbleEngine
import com.example.scrabble.game.Tile
import com.example.scrabble.game.TurnPhase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScrabbleUiState(
    val isLoadingDictionary: Boolean = true,
    val dictionaryError: String? = null,
    val wordCount: Int = 0,
    val game: GameState = ScrabbleEngine.newGame().copy(phase = TurnPhase.SETUP),
    val draftPlacements: List<PlacedTile> = emptyList(),
    val selectedRackTileId: Int? = null,
    val pendingBlankPosition: Position? = null,
    val pendingBlankTile: Tile? = null,
    val movePreview: MoveResult? = null,
    val showSwapSheet: Boolean = false,
    val swapSelectionIds: Set<Int> = emptySet(),
    val showNewGameConfirm: Boolean = false,
    val snackMessage: String? = null
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private var dictionary: Dictionary? = null

    private val _uiState = MutableStateFlow(ScrabbleUiState())
    val uiState: StateFlow<ScrabbleUiState> = _uiState.asStateFlow()

    init {
        loadDictionary()
    }

    fun loadDictionary() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDictionary = true, dictionaryError = null) }
            runCatching {
                AssetDictionaryLoader.load(getApplication())
            }.onSuccess { loaded ->
                dictionary = loaded
                _uiState.update {
                    it.copy(
                        isLoadingDictionary = false,
                        wordCount = loaded.wordCount
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingDictionary = false,
                        dictionaryError = err.message ?: "Could not load enable1.txt from assets"
                    )
                }
            }
        }
    }

    fun startNewGame(player1Name: String, player2Name: String) {
        val game = ScrabbleEngine.newGame(
            player1Name = player1Name,
            player2Name = player2Name,
            startInPassPhone = false
        )
        _uiState.update {
            it.copy(
                game = game,
                draftPlacements = emptyList(),
                selectedRackTileId = null,
                pendingBlankPosition = null,
                pendingBlankTile = null,
                movePreview = null,
                showSwapSheet = false,
                swapSelectionIds = emptySet(),
                showNewGameConfirm = false
            )
        }
    }

    fun revealTurn() {
        _uiState.update {
            it.copy(
                game = it.game.copy(phase = TurnPhase.PLAYING),
                draftPlacements = emptyList(),
                selectedRackTileId = null,
                movePreview = null
            )
        }
    }

    fun onRackTileClick(tile: Tile) {
        _uiState.update { current ->
            val placedIds = current.draftPlacements.map { it.tile.id }.toSet()
            if (tile.id in placedIds) return@update current
            val nextSelected = if (current.selectedRackTileId == tile.id) null else tile.id
            current.copy(selectedRackTileId = nextSelected)
        }
    }

    fun onBoardCellClick(position: Position) {
        val state = _uiState.value
        if (state.game.phase != TurnPhase.PLAYING) return
        if (position in state.game.board) return

        val existingDraft = state.draftPlacements.find { it.position == position }
        val selectedTile = state.selectedRackTileId?.let { id ->
            state.game.activePlayer.rack.find { it.id == id }
        }

        if (existingDraft != null) {
            // Recall the tapped draft tile; if a different rack tile is selected, replace it directly.
            val withoutExisting = state.draftPlacements.filterNot { it.position == position }
            if (selectedTile != null && selectedTile.id != existingDraft.tile.id) {
                if (selectedTile.isBlank) {
                    _uiState.update {
                        it.copy(
                            draftPlacements = withoutExisting,
                            pendingBlankPosition = position,
                            pendingBlankTile = selectedTile,
                            selectedRackTileId = null,
                            movePreview = computePreview(it.game, withoutExisting)
                        )
                    }
                } else {
                    val updatedDraft = withoutExisting + PlacedTile(position, selectedTile)
                    _uiState.update {
                        it.copy(
                            draftPlacements = updatedDraft,
                            selectedRackTileId = null,
                            movePreview = computePreview(it.game, updatedDraft)
                        )
                    }
                }
            } else {
                _uiState.update {
                    it.copy(
                        draftPlacements = withoutExisting,
                        selectedRackTileId = existingDraft.tile.id,
                        movePreview = computePreview(it.game, withoutExisting)
                    )
                }
            }
            return
        }

        if (selectedTile == null) return
        if (state.draftPlacements.any { it.tile.id == selectedTile.id }) return

        if (selectedTile.isBlank) {
            _uiState.update {
                it.copy(
                    pendingBlankPosition = position,
                    pendingBlankTile = selectedTile,
                    selectedRackTileId = null
                )
            }
        } else {
            val updatedDraft = state.draftPlacements + PlacedTile(position, selectedTile)
            _uiState.update {
                it.copy(
                    draftPlacements = updatedDraft,
                    selectedRackTileId = null,
                    movePreview = computePreview(it.game, updatedDraft)
                )
            }
        }
    }

    fun assignBlankLetter(letter: Char) {
        val state = _uiState.value
        val pos = state.pendingBlankPosition ?: return
        val tile = state.pendingBlankTile ?: return
        val updatedDraft = state.draftPlacements + PlacedTile(pos, tile, assignedLetter = letter.uppercaseChar())
        _uiState.update {
            it.copy(
                draftPlacements = updatedDraft,
                pendingBlankPosition = null,
                pendingBlankTile = null,
                movePreview = computePreview(it.game, updatedDraft)
            )
        }
    }

    fun dismissBlankPicker() {
        _uiState.update { it.copy(pendingBlankPosition = null, pendingBlankTile = null) }
    }

    fun recallAllDraft() {
        _uiState.update {
            it.copy(
                draftPlacements = emptyList(),
                selectedRackTileId = null,
                movePreview = null
            )
        }
    }

    fun shuffleRack() {
        _uiState.update { current ->
            val game = current.game
            val active = game.activePlayer
            val shuffled = active.copy(rack = active.rack.shuffled())
            val players = game.players.toMutableList().apply { set(game.activePlayerIndex, shuffled) }
            current.copy(game = game.copy(players = players))
        }
    }

    fun playDraftMove() {
        val dict = dictionary ?: return
        val state = _uiState.value
        val (nextGame, result) = ScrabbleEngine.playMove(state.game, state.draftPlacements, dict)
        if (result is MoveResult.Valid) {
            _uiState.update {
                it.copy(
                    game = nextGame,
                    draftPlacements = emptyList(),
                    selectedRackTileId = null,
                    movePreview = null
                )
            }
        } else if (result is MoveResult.Invalid) {
            _uiState.update { it.copy(movePreview = result, snackMessage = result.reason) }
        }
    }

    fun passTurn() {
        _uiState.update { current ->
            current.copy(
                game = ScrabbleEngine.passTurn(current.game),
                draftPlacements = emptyList(),
                selectedRackTileId = null,
                movePreview = null,
                showSwapSheet = false,
                swapSelectionIds = emptySet()
            )
        }
    }

    fun openSwapSheet() {
        val state = _uiState.value
        if (!state.game.canSwap) {
            _uiState.update { it.copy(snackMessage = "Need at least 7 tiles in the bag to swap") }
            return
        }
        _uiState.update {
            it.copy(
                draftPlacements = emptyList(),
                selectedRackTileId = null,
                movePreview = null,
                showSwapSheet = true,
                swapSelectionIds = emptySet()
            )
        }
    }

    fun closeSwapSheet() {
        _uiState.update { it.copy(showSwapSheet = false, swapSelectionIds = emptySet()) }
    }

    fun toggleSwapTile(tileId: Int) {
        _uiState.update { current ->
            val next = current.swapSelectionIds.toMutableSet().apply {
                if (!add(tileId)) remove(tileId)
            }
            current.copy(swapSelectionIds = next)
        }
    }

    fun confirmSwap() {
        val state = _uiState.value
        ScrabbleEngine.swapTiles(state.game, state.swapSelectionIds)
            .onSuccess { nextGame ->
                _uiState.update {
                    it.copy(
                        game = nextGame,
                        draftPlacements = emptyList(),
                        selectedRackTileId = null,
                        movePreview = null,
                        showSwapSheet = false,
                        swapSelectionIds = emptySet()
                    )
                }
            }
            .onFailure { err ->
                _uiState.update { it.copy(snackMessage = err.message ?: "Unable to swap tiles") }
            }
    }

    fun requestNewGameDialog(show: Boolean) {
        _uiState.update { it.copy(showNewGameConfirm = show) }
    }

    fun returnToSetup() {
        _uiState.update {
            it.copy(
                game = it.game.copy(phase = TurnPhase.SETUP),
                draftPlacements = emptyList(),
                selectedRackTileId = null,
                movePreview = null,
                showNewGameConfirm = false
            )
        }
    }

    fun clearSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    private fun computePreview(game: GameState, draft: List<PlacedTile>): MoveResult? {
        if (draft.isEmpty()) return null
        val dict = dictionary ?: return null
        return ScrabbleEngine.previewMove(game, draft, dict)
    }
}
