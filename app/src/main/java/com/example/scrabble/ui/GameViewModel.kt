package com.example.scrabble.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.scrabble.data.AppSettings
import com.example.scrabble.data.AssetDictionaryLoader
import com.example.scrabble.data.BoardColorStyle
import com.example.scrabble.data.GameStorage
import com.example.scrabble.data.GameHistoryRecord
import com.example.scrabble.data.GameHistoryStore
import com.example.scrabble.data.OfflineDefinitions
import com.example.scrabble.data.SavedGameData
import com.example.scrabble.data.SettingsStore
import com.example.scrabble.data.WordListOption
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

data class InspectedTile(
    val letter: Char,
    val points: Int,
    val isBlank: Boolean
)

data class InspectedWord(
    val word: String,
    val tiles: List<InspectedTile>,
    val definitions: List<String> = emptyList()
) {
    val totalPoints: Int get() = tiles.sumOf { it.points }
}

data class WordDefinitionState(
    val isLoading: Boolean = true,
    val words: List<InspectedWord> = emptyList()
)

data class ScrabbleUiState(
    val isLoadingDictionary: Boolean = true,
    val dictionaryError: String? = null,
    val settings: AppSettings = AppSettings(),
    val wordCount: Int = 0,
    val game: GameState = ScrabbleEngine.newGame().copy(phase = TurnPhase.SETUP),
    val draftPlacements: List<PlacedTile> = emptyList(),
    val selectedRackTileId: Int? = null,
    val pendingBlankPosition: Position? = null,
    val pendingBlankTile: Tile? = null,
    val movePreview: MoveResult? = null,
    val hoverPreview: MoveResult? = null,
    val gameHistory: List<GameHistoryRecord> = emptyList(),
    val showMoveLog: Boolean = false,
    val showGameHistory: Boolean = false,
    val showTileDistribution: Boolean = false,
    val definitionDialog: WordDefinitionState? = null,
    val showSettingsMenu: Boolean = false,
    val showSwapSheet: Boolean = false,
    val swapSelectionIds: Set<Int> = emptySet(),
    val showPassConfirm: Boolean = false,
    val showNewGameConfirm: Boolean = false,
    val showExitConfirm: Boolean = false,
    val errorBannerMessage: String? = null
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private var dictionary: Dictionary? = null

    private val _uiState = MutableStateFlow(ScrabbleUiState())
    val uiState: StateFlow<ScrabbleUiState> = _uiState.asStateFlow()

    init {
        initialize()
    }

    fun initialize() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDictionary = true, dictionaryError = null) }
            val app = getApplication<Application>()
            val settings = SettingsStore.load(app)
            val savedGame = GameStorage.load(app)
            val history = GameHistoryStore.load(app)

            runCatching {
                AssetDictionaryLoader.load(app, settings.wordList)
            }.onSuccess { loaded ->
                dictionary = loaded
                val restoredGame = savedGame?.game?.takeIf { it.phase != TurnPhase.SETUP }
                val restoredDraft = if (restoredGame != null) savedGame.draftPlacements else emptyList()
                val restoredPreview = if (restoredGame != null && restoredDraft.isNotEmpty()) {
                    ScrabbleEngine.previewMove(restoredGame, restoredDraft, loaded)
                } else {
                    null
                }
                _uiState.update {
                    it.copy(
                        isLoadingDictionary = false,
                        settings = settings,
                        gameHistory = history,
                        wordCount = loaded.wordCount,
                        game = restoredGame ?: it.game,
                        draftPlacements = restoredDraft,
                        movePreview = restoredPreview
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingDictionary = false,
                        settings = settings,
                        dictionaryError = err.message ?: "Could not load ${settings.wordList.assetFile}"
                    )
                }
            }
        }
    }

    fun selectWordList(option: WordListOption) {
        val current = _uiState.value
        if (current.game.phase != TurnPhase.SETUP) return
        if (current.settings.wordList == option) return

        viewModelScope.launch {
            val app = getApplication<Application>()
            val updatedSettings = _uiState.value.settings.copy(wordList = option)
            runCatching {
                AssetDictionaryLoader.load(app, option)
            }.onSuccess { loaded ->
                dictionary = loaded
                SettingsStore.save(app, updatedSettings)
                _uiState.update {
                    it.copy(
                        settings = updatedSettings,
                        wordCount = loaded.wordCount
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorBannerMessage = err.message ?: "Could not load ${option.label}")
                }
            }
        }
    }

    fun inspectCommittedTile(position: Position) {
        val state = _uiState.value
        if (state.game.phase != TurnPhase.PLAYING) return
        if (state.selectedRackTileId != null) return
        val board = state.game.board
        if (position !in board) return

        val extracted = mutableListOf<InspectedWord>()
        extractCommittedLine(board, position, dRow = 0, dCol = 1)?.let { extracted.add(it) }
        extractCommittedLine(board, position, dRow = 1, dCol = 0)?.let { extracted.add(it) }
        if (extracted.isEmpty()) return

        _uiState.update {
            it.copy(definitionDialog = WordDefinitionState(isLoading = true, words = extracted))
        }

        viewModelScope.launch {
            val app = getApplication<Application>()
            val resolved = extracted.map { entry ->
                entry.copy(definitions = OfflineDefinitions.lookup(app, entry.word))
            }
            _uiState.update { current ->
                // Ignore stale lookup if the user closed the dialog or tapped another tile
                if (current.definitionDialog?.words == extracted) {
                    current.copy(definitionDialog = WordDefinitionState(isLoading = false, words = resolved))
                } else {
                    current
                }
            }
        }
    }

    fun dismissDefinitionDialog() {
        _uiState.update { it.copy(definitionDialog = null) }
    }

    private fun extractCommittedLine(
        board: Map<Position, PlacedTile>,
        start: Position,
        dRow: Int,
        dCol: Int
    ): InspectedWord? {
        var r = start.row
        var c = start.col
        while (Position(r - dRow, c - dCol) in board) {
            r -= dRow
            c -= dCol
        }
        val placedTiles = mutableListOf<PlacedTile>()
        while (true) {
            val placed = board[Position(r, c)] ?: break
            placedTiles.add(placed)
            r += dRow
            c += dCol
        }
        if (placedTiles.size < 2) return null

        val items = placedTiles.map { placed ->
            InspectedTile(
                letter = placed.effectiveLetter ?: '?',
                points = placed.tile.points,
                isBlank = placed.tile.isBlank
            )
        }
        val word = buildString(items.size) {
            items.forEach { append(it.letter) }
        }
        return InspectedWord(word = word, tiles = items)
    }

    fun setBoardColorStyle(style: BoardColorStyle) {
        val updated = _uiState.value.settings.copy(boardColorStyle = style)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch { SettingsStore.save(getApplication(), updated) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        val updated = _uiState.value.settings.copy(hapticsEnabled = enabled)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch { SettingsStore.save(getApplication(), updated) }
    }

    fun setDynamicColor(enabled: Boolean) {
        val updated = _uiState.value.settings.copy(dynamicColor = enabled)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch { SettingsStore.save(getApplication(), updated) }
    }

    fun openSettingsMenu() {
        _uiState.update { it.copy(showSettingsMenu = true) }
    }

    fun closeSettingsMenu() {
        _uiState.update { it.copy(showSettingsMenu = false, showMoveLog = false, showGameHistory = false, showTileDistribution = false) }
    }

    fun requestPassDialog(show: Boolean) {
        _uiState.update { it.copy(showPassConfirm = show) }
    }

    fun requestExitDialog(show: Boolean) {
        _uiState.update { it.copy(showExitConfirm = show) }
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
                hoverPreview = null,
                definitionDialog = null,
                showSettingsMenu = false,
                showMoveLog = false,
                showGameHistory = false,
                showTileDistribution = false,
                showSwapSheet = false,
                swapSelectionIds = emptySet(),
                showPassConfirm = false,
                showNewGameConfirm = false,
                showExitConfirm = false,
                errorBannerMessage = null
            )
        }
        persistGame()
    }

    fun revealTurn() {
        _uiState.update {
            it.copy(
                game = it.game.copy(phase = TurnPhase.PLAYING),
                draftPlacements = emptyList(),
                selectedRackTileId = null,
                movePreview = null,
                hoverPreview = null,
                definitionDialog = null,
                errorBannerMessage = null
            )
        }
        persistGame()
    }

    fun onRackTileClick(tile: Tile) {
        _uiState.update { current ->
            val placedIds = current.draftPlacements.map { it.tile.id }.toSet()
            if (tile.id in placedIds) return@update current
            val nextSelected = if (current.selectedRackTileId == tile.id) null else tile.id
            current.copy(selectedRackTileId = nextSelected, errorBannerMessage = null)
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
            val withoutExisting = state.draftPlacements.filterNot { it.position == position }
            if (selectedTile != null && selectedTile.id != existingDraft.tile.id) {
                if (selectedTile.isBlank) {
                    _uiState.update {
                        it.copy(
                            draftPlacements = withoutExisting,
                            pendingBlankPosition = position,
                            pendingBlankTile = selectedTile,
                            selectedRackTileId = null,
                            movePreview = computePreview(it.game, withoutExisting),
                            errorBannerMessage = null
                        )
                    }
                    persistGame()
                } else {
                    val updatedDraft = withoutExisting + PlacedTile(position, selectedTile)
                    _uiState.update {
                        it.copy(
                            draftPlacements = updatedDraft,
                            selectedRackTileId = null,
                            movePreview = computePreview(it.game, updatedDraft),
                            errorBannerMessage = null
                        )
                    }
                    persistGame()
                }
            } else {
                _uiState.update {
                    it.copy(
                        draftPlacements = withoutExisting,
                        selectedRackTileId = existingDraft.tile.id,
                        movePreview = computePreview(it.game, withoutExisting),
                        errorBannerMessage = null
                    )
                }
                persistGame()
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
                    selectedRackTileId = null,
                    errorBannerMessage = null
                )
            }
        } else {
            val updatedDraft = state.draftPlacements + PlacedTile(position, selectedTile)
            _uiState.update {
                it.copy(
                    draftPlacements = updatedDraft,
                    selectedRackTileId = null,
                    movePreview = computePreview(it.game, updatedDraft),
                    errorBannerMessage = null
                )
            }
            persistGame()
        }
    }

    fun updateHoverPreview(tile: Tile?, origin: DragOrigin?, hoveredCell: Position?) {
        val state = _uiState.value
        val dict = dictionary
        if (tile == null || origin == null || hoveredCell == null || dict == null) {
            if (state.hoverPreview != null) {
                _uiState.update { it.copy(hoverPreview = null) }
            }
            return
        }
        if (hoveredCell in state.game.board) {
            if (state.hoverPreview != null) {
                _uiState.update { it.copy(hoverPreview = null) }
            }
            return
        }

        val assigned = when (origin) {
            is DragOrigin.FromBoard -> origin.assignedLetter
            is DragOrigin.FromRack -> null
        }
        if (tile.isBlank && assigned == null) {
            if (state.hoverPreview != null) {
                _uiState.update { it.copy(hoverPreview = null) }
            }
            return
        }

        val existingAtTarget = state.draftPlacements.find { it.position == hoveredCell }
        val transientDraft = when (origin) {
            is DragOrigin.FromRack -> {
                val base = if (existingAtTarget != null) {
                    state.draftPlacements.filterNot { it.position == hoveredCell }
                } else {
                    state.draftPlacements
                }
                base + PlacedTile(hoveredCell, tile, assigned)
            }
            is DragOrigin.FromBoard -> {
                if (hoveredCell == origin.position) {
                    state.draftPlacements
                } else {
                    state.draftPlacements.mapNotNull { placed ->
                        when (placed.position) {
                            origin.position -> PlacedTile(hoveredCell, tile, origin.assignedLetter)
                            hoveredCell -> PlacedTile(origin.position, placed.tile, placed.assignedLetter)
                            else -> placed
                        }
                    }
                }
            }
        }

        val preview = ScrabbleEngine.previewMove(state.game, transientDraft, dict)
        _uiState.update { it.copy(hoverPreview = preview as? MoveResult.Valid) }
    }

    fun handleDrop(
        tile: Tile,
        origin: DragOrigin,
        hoveredBoardCell: Position?,
        isOverRack: Boolean,
        hoveredRackSlot: Int?
    ): Boolean {
        val state = _uiState.value
        _uiState.update { it.copy(hoverPreview = null, errorBannerMessage = null) }

        if (state.game.phase != TurnPhase.PLAYING) return false

        if (isOverRack) {
            return when (origin) {
                is DragOrigin.FromRack -> {
                    val targetSlot = hoveredRackSlot ?: return false
                    reorderRack(tile.id, targetSlot)
                    true
                }
                is DragOrigin.FromBoard -> {
                    val updatedDraft = state.draftPlacements.filterNot { it.position == origin.position }
                    val updatedGame = if (hoveredRackSlot != null) {
                        reorderRackInGame(state.game, tile.id, hoveredRackSlot)
                    } else {
                        state.game
                    }
                    _uiState.update {
                        it.copy(
                            game = updatedGame,
                            draftPlacements = updatedDraft,
                            selectedRackTileId = null,
                            movePreview = computePreview(updatedGame, updatedDraft)
                        )
                    }
                    persistGame()
                    true
                }
            }
        }

        val targetCell = hoveredBoardCell ?: return false
        if (targetCell in state.game.board) return false

        return when (origin) {
            is DragOrigin.FromRack -> {
                val baseDraft = state.draftPlacements.filterNot { it.position == targetCell }
                if (tile.isBlank) {
                    _uiState.update {
                        it.copy(
                            draftPlacements = baseDraft,
                            pendingBlankPosition = targetCell,
                            pendingBlankTile = tile,
                            selectedRackTileId = null,
                            movePreview = computePreview(it.game, baseDraft)
                        )
                    }
                    persistGame()
                    true
                } else {
                    val updatedDraft = baseDraft + PlacedTile(targetCell, tile)
                    _uiState.update {
                        it.copy(
                            draftPlacements = updatedDraft,
                            selectedRackTileId = null,
                            movePreview = computePreview(it.game, updatedDraft)
                        )
                    }
                    persistGame()
                    true
                }
            }
            is DragOrigin.FromBoard -> {
                if (targetCell == origin.position) return false
                val targetExisting = state.draftPlacements.find { it.position == targetCell }
                val updatedDraft = state.draftPlacements.mapNotNull { placed ->
                    when (placed.position) {
                        origin.position -> PlacedTile(targetCell, tile, origin.assignedLetter)
                        targetCell -> targetExisting?.let {
                            PlacedTile(origin.position, it.tile, it.assignedLetter)
                        }
                        else -> placed
                    }
                }
                _uiState.update {
                    it.copy(
                        draftPlacements = updatedDraft,
                        selectedRackTileId = null,
                        movePreview = computePreview(it.game, updatedDraft)
                    )
                }
                persistGame()
                true
            }
        }
    }

    fun reorderRack(tileId: Int, targetIndex: Int) {
        _uiState.update { current ->
            current.copy(game = reorderRackInGame(current.game, tileId, targetIndex))
        }
        persistGame()
    }

    private fun reorderRackInGame(game: GameState, tileId: Int, targetIndex: Int): GameState {
        val active = game.activePlayer
        val mutableRack = active.rack.toMutableList()
        val fromIndex = mutableRack.indexOfFirst { it.id == tileId }
        if (fromIndex == -1) return game
        val safeTarget = targetIndex.coerceIn(0, mutableRack.lastIndex)
        if (fromIndex == safeTarget) return game
        val item = mutableRack.removeAt(fromIndex)
        mutableRack.add(safeTarget, item)
        val players = game.players.toMutableList().apply {
            set(game.activePlayerIndex, active.copy(rack = mutableRack))
        }
        return game.copy(players = players)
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
        persistGame()
    }

    fun dismissBlankPicker() {
        _uiState.update { it.copy(pendingBlankPosition = null, pendingBlankTile = null) }
    }

    fun recallAllDraft() {
        _uiState.update {
            it.copy(
                draftPlacements = emptyList(),
                selectedRackTileId = null,
                movePreview = null,
                hoverPreview = null,
                errorBannerMessage = null
            )
        }
        persistGame()
    }

    fun shuffleRack() {
        _uiState.update { current ->
            val game = current.game
            val active = game.activePlayer
            val shuffled = active.copy(rack = active.rack.shuffled())
            val players = game.players.toMutableList().apply { set(game.activePlayerIndex, shuffled) }
            current.copy(game = game.copy(players = players))
        }
        persistGame()
    }

    fun playDraftMove(): Boolean {
        val dict = dictionary ?: return false
        val state = _uiState.value
        val (nextGame, result) = ScrabbleEngine.playMove(state.game, state.draftPlacements, dict)
        return if (result is MoveResult.Valid) {
            _uiState.update {
                it.copy(
                    game = nextGame,
                    draftPlacements = emptyList(),
                    selectedRackTileId = null,
                    movePreview = null,
                    hoverPreview = null,
                    definitionDialog = null,
                    errorBannerMessage = null
                )
            }
            persistGame()
            recordGameIfOver(nextGame)
            true
        } else {
            val reason = (result as? MoveResult.Invalid)?.reason
            _uiState.update { it.copy(movePreview = result, errorBannerMessage = reason) }
            false
        }
    }

    fun passTurn() {
        val nextGame = ScrabbleEngine.passTurn(_uiState.value.game)
        _uiState.update { current ->
            current.copy(
                game = nextGame,
                draftPlacements = emptyList(),
                selectedRackTileId = null,
                movePreview = null,
                hoverPreview = null,
                definitionDialog = null,
                showSwapSheet = false,
                swapSelectionIds = emptySet(),
                showPassConfirm = false,
                errorBannerMessage = null
            )
        }
        persistGame()
        recordGameIfOver(nextGame)
    }

    fun openSwapSheet() {
        val state = _uiState.value
        if (!state.game.canSwap) {
            _uiState.update { it.copy(errorBannerMessage = "Need at least 7 tiles in the bag to swap") }
            return
        }
        _uiState.update {
            it.copy(
                draftPlacements = emptyList(),
                selectedRackTileId = null,
                movePreview = null,
                hoverPreview = null,
                definitionDialog = null,
                showSwapSheet = true,
                swapSelectionIds = emptySet(),
                errorBannerMessage = null
            )
        }
        persistGame()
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

    fun confirmSwap(): Boolean {
        val state = _uiState.value
        var succeeded = false
        ScrabbleEngine.swapTiles(state.game, state.swapSelectionIds)
            .onSuccess { nextGame ->
                succeeded = true
                _uiState.update {
                    it.copy(
                        game = nextGame,
                        draftPlacements = emptyList(),
                        selectedRackTileId = null,
                        movePreview = null,
                        hoverPreview = null,
                        definitionDialog = null,
                        showSwapSheet = false,
                        swapSelectionIds = emptySet(),
                        errorBannerMessage = null
                    )
                }
                persistGame()
                recordGameIfOver(nextGame)
            }
            .onFailure { err ->
                _uiState.update { it.copy(errorBannerMessage = err.message ?: "Unable to swap tiles") }
            }
        return succeeded
    }

    fun requestNewGameDialog(show: Boolean) {
        _uiState.update { it.copy(showSettingsMenu = false, showMoveLog = false, showGameHistory = false, showTileDistribution = false, showNewGameConfirm = show) }
    }

    fun returnToSetup() {
        _uiState.update {
            it.copy(
                game = it.game.copy(phase = TurnPhase.SETUP),
                draftPlacements = emptyList(),
                selectedRackTileId = null,
                movePreview = null,
                hoverPreview = null,
                definitionDialog = null,
                showSettingsMenu = false,
                showMoveLog = false,
                showGameHistory = false,
                showTileDistribution = false,
                showPassConfirm = false,
                showNewGameConfirm = false,
                errorBannerMessage = null
            )
        }
        viewModelScope.launch { GameStorage.clear(getApplication()) }
    }

    fun openMoveLog() {
        _uiState.update { it.copy(showMoveLog = true) }
    }

    fun closeMoveLog() {
        _uiState.update { it.copy(showMoveLog = false) }
    }

    fun openGameHistory() {
        _uiState.update { it.copy(showGameHistory = true) }
    }

    fun closeGameHistory() {
        _uiState.update { it.copy(showGameHistory = false) }
    }

    fun clearGameHistory() {
        _uiState.update { it.copy(gameHistory = emptyList()) }
        viewModelScope.launch { GameHistoryStore.clear(getApplication()) }
    }

    fun openTileDistribution() {
        _uiState.update { it.copy(showTileDistribution = true) }
    }

    fun closeTileDistribution() {
        _uiState.update { it.copy(showTileDistribution = false) }
    }

    fun rematch() {
        val currentPlayers = _uiState.value.game.players
        val nextFirst = currentPlayers.getOrNull(1)?.name ?: "Player 1"
        val nextSecond = currentPlayers.getOrNull(0)?.name ?: "Player 2"
        startNewGame(player1Name = nextFirst, player2Name = nextSecond)
    }

    private fun recordGameIfOver(game: GameState) {
        if (game.phase != TurnPhase.GAME_OVER) return
        val p1 = game.players[0]
        val p2 = game.players[1]
        val winners = game.endGameBreakdown?.winnerIndices.orEmpty()
        val winnerLabel = when {
            winners.size == 1 -> "${game.players[winners.first()].name} won"
            else -> "Tie"
        }
        val now = System.currentTimeMillis()
        val entry = GameHistoryRecord(
            id = now,
            timestampMillis = now,
            player1Name = p1.name,
            player1Score = p1.score,
            player2Name = p2.name,
            player2Score = p2.score,
            winnerLabel = winnerLabel,
            bestWord = game.bestWord?.word,
            bestWordScore = game.bestWord?.score,
            bestWordPlayer = game.bestWord?.playerName
        )
        viewModelScope.launch {
            val updated = GameHistoryStore.add(getApplication(), entry)
            _uiState.update { it.copy(gameHistory = updated) }
        }
    }

    private fun persistGame() {
        val snapshot = _uiState.value
        if (snapshot.game.phase == TurnPhase.SETUP) return
        val data = SavedGameData(game = snapshot.game, draftPlacements = snapshot.draftPlacements)
        viewModelScope.launch { GameStorage.save(getApplication(), data) }
    }

    private fun computePreview(game: GameState, draft: List<PlacedTile>): MoveResult? {
        if (draft.isEmpty()) return null
        val dict = dictionary ?: return null
        return ScrabbleEngine.previewMove(game, draft, dict)
    }
}
