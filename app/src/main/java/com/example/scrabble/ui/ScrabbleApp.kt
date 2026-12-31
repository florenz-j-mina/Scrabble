package com.example.scrabble.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.scrabble.game.GameState
import com.example.scrabble.game.TurnPhase

@Composable
fun ScrabbleApp(viewModel: GameViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackMessage) {
        val message = state.snackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackMessage()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.isLoadingDictionary -> LoadingScreen()
                state.dictionaryError != null -> ErrorScreen(
                    message = state.dictionaryError!!,
                    onRetry = viewModel::loadDictionary
                )
                else -> {
                    AnimatedContent(
                        targetState = state.game.phase,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "phaseTransition"
                    ) { phase ->
                        when (phase) {
                            TurnPhase.SETUP -> SetupScreen(
                                wordCount = state.wordCount,
                                onStart = viewModel::startNewGame
                            )
                            TurnPhase.PASS_PHONE -> PassPhoneScreen(
                                game = state.game,
                                onReveal = viewModel::revealTurn,
                                onNewGame = { viewModel.requestNewGameDialog(true) }
                            )
                            TurnPhase.PLAYING -> PlayingScreen(
                                state = state,
                                viewModel = viewModel
                            )
                            TurnPhase.GAME_OVER -> GameOverScreen(
                                game = state.game,
                                onPlayAgain = viewModel::returnToSetup
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.pendingBlankPosition != null) {
        BlankLetterPickerDialog(
            onSelect = viewModel::assignBlankLetter,
            onDismiss = viewModel::dismissBlankPicker
        )
    }

    if (state.showSwapSheet) {
        SwapTilesSheet(
            rack = state.game.activePlayer.rack,
            selectedIds = state.swapSelectionIds,
            tilesInBag = state.game.tilesRemaining,
            onToggleTile = viewModel::toggleSwapTile,
            onConfirm = viewModel::confirmSwap,
            onDismiss = viewModel::closeSwapSheet
        )
    }

    if (state.showNewGameConfirm) {
        NewGameConfirmDialog(
            onConfirm = viewModel::returnToSetup,
            onDismiss = { viewModel.requestNewGameDialog(false) }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoadingScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Scrabble",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Loading ENABLE dictionary…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))
        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth(0.7f))
    }
}

@Composable
private fun ErrorScreen(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Dictionary unavailable",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onRetry) {
            Text("Retry")
        }
    }
}

@Composable
private fun SetupScreen(
    wordCount: Int,
    onStart: (String, String) -> Unit
) {
    var player1 by remember { mutableStateOf("Player 1") }
    var player2 by remember { mutableStateOf("Player 2") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Scrabble",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Pass & Play · %,d words".format(wordCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(32.dp))

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = player1,
                    onValueChange = { player1 = it.take(18) },
                    label = { Text("Player 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = player2,
                    onValueChange = { player2 = it.take(18) },
                    label = { Text("Player 2") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = { onStart(player1, player2) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = "Start game",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun PassPhoneScreen(
    game: GameState,
    onReveal: () -> Unit,
    onNewGame: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${game.tilesRemaining} tiles left",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = onNewGame) {
                Icon(
                    imageVector = ScrabbleIcons.Restart,
                    contentDescription = "New game"
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Pass the phone to",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = game.activePlayer.name,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )

                game.lastTurnSummary?.let { summary ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = MaterialTheme.shapes.large
                    ) {
                        val pts = if (summary.pointsEarned > 0) " (+${summary.pointsEarned})" else ""
                        Text(
                            text = "${summary.playerName} ${summary.description}$pts",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    game.players.forEachIndexed { idx, player ->
                        val isNext = idx == game.activePlayerIndex
                        Surface(
                            color = if (isNext) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = player.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = player.score.toString(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onReveal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = "Tap to start turn",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PlayingScreen(
    state: ScrabbleUiState,
    viewModel: GameViewModel
) {
    val game = state.game
    val placedIds = remember(state.draftPlacements) {
        state.draftPlacements.map { it.tile.id }.toSet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Scoreboard strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            game.players.forEachIndexed { index, player ->
                val active = index == game.activePlayerIndex
                Surface(
                    color = if (active) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = player.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = player.score.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.large
            ) {
                Text(
                    text = "${game.tilesRemaining}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                )
            }

            IconButton(
                onClick = { viewModel.requestNewGameDialog(true) },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = ScrabbleIcons.Restart,
                    contentDescription = "New game",
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Board centered vertically with generous space
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            ScrabbleBoard(
                committedBoard = game.board,
                draftPlacements = state.draftPlacements,
                lastTurnPositions = game.lastTurnSummary?.placedPositions.orEmpty(),
                hasSelectedRackTile = state.selectedRackTileId != null,
                onCellClick = viewModel::onBoardCellClick
            )
        }

        // Live validation / scoring feedback
        TurnFeedbackBanner(
            movePreview = state.movePreview,
            hasDraft = state.draftPlacements.isNotEmpty(),
            hasSelectedTile = state.selectedRackTileId != null,
            isFirstMove = game.isFirstMove
        )

        // Player rack
        TileRack(
            rack = game.activePlayer.rack,
            placedIds = placedIds,
            selectedTileId = state.selectedRackTileId,
            onTileClick = viewModel::onRackTileClick,
            onShuffle = viewModel::shuffleRack,
            onRecall = viewModel::recallAllDraft
        )

        // Turn actions
        TurnActionBar(
            movePreview = state.movePreview,
            canSwap = game.canSwap,
            hasDraft = state.draftPlacements.isNotEmpty(),
            onPass = viewModel::passTurn,
            onSwap = viewModel::openSwapSheet,
            onRecall = viewModel::recallAllDraft,
            onPlay = viewModel::playDraftMove
        )
    }
}

@Composable
private fun GameOverScreen(
    game: GameState,
    onPlayAgain: () -> Unit
) {
    val breakdown = game.endGameBreakdown
    val headline = when {
        breakdown == null -> "Game Over"
        breakdown.winnerIndices.size == 2 -> "It's a tie!"
        else -> "${game.players[breakdown.winnerIndices.first()].name} wins!"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Game over",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = headline,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        breakdown?.let {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = it.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                game.players.forEachIndexed { index, player ->
                    val isWinner = breakdown?.winnerIndices?.contains(index) == true
                    val adjustment = breakdown?.rackAdjustments?.getOrNull(index) ?: 0
                    val adjText = when {
                        adjustment > 0 -> "+$adjustment rack bonus"
                        adjustment < 0 -> "$adjustment remaining tiles"
                        else -> "0 rack adjustment"
                    }
                    Surface(
                        color = if (isWinner) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = player.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = adjText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = player.score.toString(),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                game.bestWord?.let { best ->
                    Text(
                        text = "Highest word: ${best.word} (${best.score} pts by ${best.playerName})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onPlayAgain,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(
                text = "Play again",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
