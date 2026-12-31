package com.example.scrabble.ui

import com.example.scrabble.game.ScrabbleEngine
import androidx.compose.runtime.DisposableEffect
import android.view.WindowManager
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.scrabble.game.GameState
import com.example.scrabble.game.MoveResult
import com.example.scrabble.game.TurnPhase
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun ScrabbleApp(viewModel: GameViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = rememberScrabbleHaptics(state.settings.hapticsEnabled)
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val activity = LocalContext.current as? Activity

    val keepScreenOn = !state.isLoadingDictionary &&
        state.dictionaryError == null &&
        state.game.phase == TurnPhase.PLAYING

    DisposableEffect(activity, keepScreenOn) {
        val window = activity?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val boardTransform = remember { BoardTransformState() }
    val dragController = remember(boardTransform) { DragController(boardTransform) }
    val boardLiftPx = with(density) { 54.dp.toPx() }
    val floatingHalfPx = with(density) { 24.dp.toPx() }
    val edgePanMarginPx = with(density) { 38.dp.toPx() }

    val overlayOpen = state.showSettingsMenu ||
        state.showMoveLog ||
        state.showGameHistory ||
        state.showTileDistribution ||
        state.definitionDialog != null ||
        state.pendingBlankPosition != null ||
        state.showSwapSheet ||
        state.showPassConfirm ||
        state.showNewGameConfirm ||
        state.showExitConfirm

    val scrimAlpha by animateFloatAsState(
        targetValue = if (overlayOpen) 0.48f else 0f,
        animationSpec = motion.fastEffectsSpec(),
        label = "overlayScrim"
    )

    // Back dismisses open overlays first, otherwise asks for confirmation before exiting
    BackHandler(enabled = true) {
        when {
            state.showExitConfirm -> viewModel.requestExitDialog(false)
            state.pendingBlankPosition != null -> viewModel.dismissBlankPicker()
            state.showSwapSheet -> viewModel.closeSwapSheet()
            state.showPassConfirm -> viewModel.requestPassDialog(false)
            state.showNewGameConfirm -> viewModel.requestNewGameDialog(false)
            state.showTileDistribution -> viewModel.closeTileDistribution()
            state.showMoveLog -> viewModel.closeMoveLog()
            state.showGameHistory -> viewModel.closeGameHistory()
            state.definitionDialog != null -> viewModel.dismissDefinitionDialog()
            state.showSettingsMenu -> viewModel.closeSettingsMenu()
            else -> viewModel.requestExitDialog(true)
        }
    }

    // Smoothly interpolate board auto-zoom, double-tap zoom, and post-drop zoom-out
    LaunchedEffect(boardTransform.isAnimating) {
        while (boardTransform.isAnimating) {
            boardTransform.stepAnimation(fraction = 0.22f)
            if (dragController.isDragging) {
                dragController.refreshHover()
                viewModel.updateHoverPreview(
                    tile = dragController.activeTile,
                    origin = dragController.origin,
                    hoveredCell = dragController.hoveredBoardCell
                )
            }
            delay(16L)
        }
    }

    // Auto-pan gently when dragging a tile near the edge of a zoomed board
    LaunchedEffect(dragController.isDragging) {
        while (dragController.isDragging) {
            if (!boardTransform.isAnimating && boardTransform.scale > 1.05f && dragController.isOverBoard) {
                val bounds = boardTransform.safeViewportBounds
                val pt = dragController.visualCenterInRoot
                var dx = 0f
                var dy = 0f
                val step = 10f
                if (pt.x - bounds.left < edgePanMarginPx) dx = step
                else if (bounds.right - pt.x < edgePanMarginPx) dx = -step
                if (pt.y - bounds.top < edgePanMarginPx) dy = step
                else if (bounds.bottom - pt.y < edgePanMarginPx) dy = -step

                if (dx != 0f || dy != 0f) {
                    boardTransform.panBy(dx, dy)
                    dragController.refreshHover()
                    viewModel.updateHoverPreview(
                        tile = dragController.activeTile,
                        origin = dragController.origin,
                        hoveredCell = dragController.hoveredBoardCell
                    )
                }
            }
            delay(16L)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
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
                        onRetry = viewModel::initialize
                    )
                    else -> {
                        AnimatedContent(
                            targetState = state.game.phase,
                            transitionSpec = {
                                (fadeIn(motion.defaultEffectsSpec()) +
                                    scaleIn(motion.defaultSpatialSpec(), initialScale = 0.96f)) togetherWith
                                    (fadeOut(motion.fastEffectsSpec()) +
                                        scaleOut(motion.fastSpatialSpec(), targetScale = 1.02f))
                            },
                            label = "phaseTransition"
                        ) { phase ->
                            when (phase) {
                                TurnPhase.SETUP -> SetupScreen(
                                    onOpenSettings = {
                                        haptics.tap()
                                        viewModel.openSettingsMenu()
                                    },
                                    onStart = { p1, p2 ->
                                        haptics.success()
                                        boardTransform.resetImmediate()
                                        viewModel.startNewGame(p1, p2)
                                    }
                                )
                                TurnPhase.PASS_PHONE -> PassPhoneScreen(
                                    game = state.game,
                                    onReveal = {
                                        haptics.tap()
                                        boardTransform.resetImmediate()
                                        viewModel.revealTurn()
                                    },
                                    onOpenSettings = {
                                        haptics.tap()
                                        viewModel.openSettingsMenu()
                                    }
                                )
                                TurnPhase.PLAYING -> PlayingScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    dragController = dragController,
                                    boardLiftPx = boardLiftPx,
                                    haptics = haptics
                                )
                                TurnPhase.GAME_OVER -> GameOverScreen(
                                    game = state.game,
                                    onOpenSettings = {
                                        haptics.tap()
                                        viewModel.openSettingsMenu()
                                    },
                                    onRematch = {
                                        haptics.success()
                                        boardTransform.resetImmediate()
                                        viewModel.rematch()
                                    },
                                    onPlayAgain = {
                                        haptics.tap()
                                        boardTransform.resetImmediate()
                                        viewModel.returnToSetup()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Simple dim scrim behind menus and dialogs (no blur)
        if (scrimAlpha > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        when {
                            state.showExitConfirm -> viewModel.requestExitDialog(false)
                            state.pendingBlankPosition != null -> viewModel.dismissBlankPicker()
                            state.showSwapSheet -> viewModel.closeSwapSheet()
                            state.showPassConfirm -> viewModel.requestPassDialog(false)
                            state.showNewGameConfirm -> viewModel.requestNewGameDialog(false)
                            state.showTileDistribution -> viewModel.closeTileDistribution()
                            state.showMoveLog -> viewModel.closeMoveLog()
                            state.showGameHistory -> viewModel.closeGameHistory()
                            state.definitionDialog != null -> viewModel.dismissDefinitionDialog()
                            state.showSettingsMenu -> viewModel.closeSettingsMenu()
                        }
                    }
            )
        }

        // Floating dragged tile rendered exactly centered at visualCenterInRoot (above finger on board)
        val draggingTile = dragController.activeTile
        if (draggingTile != null) {
            val visualCenter = dragController.visualCenterInRoot
            val overrideLetter = (dragController.origin as? DragOrigin.FromBoard)?.assignedLetter
            FloatingDraggedTile(
                tile = draggingTile,
                displayLetterOverride = overrideLetter,
                modifier = Modifier.offset {
                    IntOffset(
                        x = (visualCenter.x - floatingHalfPx).roundToInt(),
                        y = (visualCenter.y - floatingHalfPx).roundToInt()
                    )
                }
            )
        }

        AnimatedVisibility(
            visible = state.showSettingsMenu && !state.showMoveLog && !state.showGameHistory,
            enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.92f),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            SettingsMenuCard(
                settings = state.settings,
                wordCount = state.wordCount,
                canChangeWordList = state.game.phase == TurnPhase.SETUP,
                canShowMoveLog = state.game.phase == TurnPhase.PLAYING || state.game.phase == TurnPhase.PASS_PHONE,
                canStartNewGame = state.game.phase != TurnPhase.SETUP,
                onSelectWordList = { option ->
                    haptics.tap()
                    viewModel.selectWordList(option)
                },
                onSelectBoardColorStyle = { style ->
                    haptics.tap()
                    viewModel.setBoardColorStyle(style)
                },
                onToggleHaptics = { enabled ->
                    viewModel.setHapticsEnabled(enabled)
                    if (enabled) haptics.tap()
                },
                onToggleDynamicColor = { enabled ->
                    haptics.tap()
                    viewModel.setDynamicColor(enabled)
                },
                onOpenMoveLog = {
                    haptics.tap()
                    viewModel.openMoveLog()
                },
                onOpenGameHistory = {
                    haptics.tap()
                    viewModel.openGameHistory()
                },
                onNewGame = {
                    haptics.tap()
                    viewModel.requestNewGameDialog(true)
                },
                onDismiss = {
                    haptics.tap()
                    viewModel.closeSettingsMenu()
                }
            )
        }

        AnimatedVisibility(
            visible = state.showMoveLog,
            enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.92f),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            MoveLogCard(
                entries = state.game.moveLog,
                onDismiss = viewModel::closeMoveLog
            )
        }

        AnimatedVisibility(
            visible = state.showGameHistory,
            enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.92f),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            GameHistoryCard(
                records = state.gameHistory,
                onClearHistory = {
                    haptics.tap()
                    viewModel.clearGameHistory()
                },
                onDismiss = viewModel::closeGameHistory
            )
        }

        AnimatedVisibility(
            visible = state.showTileDistribution,
            enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.92f),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            TileDistributionCard(
                unseenTiles = state.game.bag + state.game.opponentPlayer.rack,
                bagCount = state.game.tilesRemaining,
                opponentRackCount = state.game.opponentPlayer.rack.size,
                onDismiss = viewModel::closeTileDistribution
            )
        }

        AnimatedVisibility(
            visible = state.definitionDialog != null,
            enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.92f),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            state.definitionDialog?.let { defState ->
                WordDefinitionCard(
                    state = defState,
                    onDismiss = viewModel::dismissDefinitionDialog
                )
            }
        }

        AnimatedVisibility(
            visible = state.pendingBlankPosition != null,
            enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.92f),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            BlankLetterPickerCard(
                onSelect = { letter ->
                    haptics.place()
                    viewModel.assignBlankLetter(letter)
                },
                onDismiss = viewModel::dismissBlankPicker
            )
        }

        AnimatedVisibility(
            visible = state.showPassConfirm,
            enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.92f),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            PassConfirmCard(
                endsGameOnPass = state.game.consecutiveScorelessTurns + 1 >=
                    ScrabbleEngine.MAX_CONSECUTIVE_SCORELESS_TURNS,
                onConfirm = {
                    haptics.tap()
                    viewModel.passTurn()
                },
                onDismiss = { viewModel.requestPassDialog(false) }
            )
        }

        AnimatedVisibility(
            visible = state.showNewGameConfirm,
            enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.92f),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            NewGameConfirmCard(
                onConfirm = {
                    haptics.tap()
                    boardTransform.resetImmediate()
                    viewModel.returnToSetup()
                },
                onDismiss = { viewModel.requestNewGameDialog(false) }
            )
        }

        AnimatedVisibility(
            visible = state.showExitConfirm,
            enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.92f),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            ExitConfirmCard(
                hasActiveGame = state.game.phase == TurnPhase.PLAYING || state.game.phase == TurnPhase.PASS_PHONE,
                onConfirm = {
                    viewModel.requestExitDialog(false)
                    activity?.finish()
                },
                onDismiss = { viewModel.requestExitDialog(false) }
            )
        }

        AnimatedVisibility(
            visible = state.showSwapSheet,
            enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(),
            exit = slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            SwapTilesCard(
                rack = state.game.activePlayer.rack,
                selectedIds = state.swapSelectionIds,
                tilesInBag = state.game.tilesRemaining,
                onToggleTile = { id ->
                    haptics.tick()
                    viewModel.toggleSwapTile(id)
                },
                onConfirm = {
                    if (viewModel.confirmSwap()) {
                        haptics.success()
                    } else {
                        haptics.error()
                    }
                },
                onDismiss = viewModel::closeSwapSheet
            )
        }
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
            text = "Scrabble You",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(24.dp))
        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth(0.65f))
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
    onOpenSettings: () -> Unit,
    onStart: (String, String) -> Unit
) {
    var player1 by remember { mutableStateOf("Player 1") }
    var player2 by remember { mutableStateOf("Player 2") }

    Box(modifier = Modifier.fillMaxSize()) {
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        ) {
            Icon(imageVector = ScrabbleIcons.Menu, contentDescription = "Menu")
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Scrabble You",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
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
}

@Composable
private fun PassPhoneScreen(
    game: GameState,
    onReveal: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val motion = MaterialTheme.motionScheme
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
                text = "${game.tilesRemaining} left",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = onOpenSettings) {
                Icon(imageVector = ScrabbleIcons.Menu, contentDescription = "Menu")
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
                                AnimatedContent(
                                    targetState = player.score,
                                    transitionSpec = {
                                        (slideInVertically(motion.fastSpatialSpec()) { it / 2 } + fadeIn()) togetherWith
                                            (slideOutVertically(motion.fastSpatialSpec()) { -it / 2 } + fadeOut())
                                    },
                                    label = "passPhoneScore"
                                ) { score ->
                                    Text(
                                        text = score.toString(),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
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
                        text = "Start turn",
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
    viewModel: GameViewModel,
    dragController: DragController,
    boardLiftPx: Float,
    haptics: ScrabbleHaptics
) {
    val game = state.game
    val motion = MaterialTheme.motionScheme
    val placedIds = remember(state.draftPlacements) {
        state.draftPlacements.map { it.tile.id }.toSet()
    }

    // While dragging, only show valid live score previews — errors appear only after the drop.
    val isDragging = dragController.isDragging
    val bannerPreview: MoveResult? = if (isDragging) {
        (state.hoverPreview as? MoveResult.Valid) ?: (state.movePreview as? MoveResult.Valid)
    } else {
        state.movePreview
    }
    val bannerError: String? = if (isDragging) null else state.errorBannerMessage

    val onDragMove: (androidx.compose.ui.geometry.Offset) -> Unit = { rootPos ->
        val (cellChanged, slotChanged) = dragController.updatePointer(rootPos)
        if (cellChanged != null || slotChanged != null) {
            haptics.tick()
        }
        viewModel.updateHoverPreview(
            tile = dragController.activeTile,
            origin = dragController.origin,
            hoveredCell = dragController.hoveredBoardCell
        )
    }

    val onDragEnd: () -> Unit = {
        dragController.refreshHover()
        val tile = dragController.activeTile
        val origin = dragController.origin
        if (tile != null && origin != null) {
            val handled = viewModel.handleDrop(
                tile = tile,
                origin = origin,
                hoveredBoardCell = dragController.hoveredBoardCell,
                isOverRack = dragController.isOverRack,
                hoveredRackSlot = dragController.hoveredRackSlot
            )
            if (handled) haptics.place()
        }
        dragController.clear()
    }

    val onDragCancel: () -> Unit = {
        viewModel.updateHoverPreview(null, null, null)
        dragController.clear()
    }

    val boardTransform = dragController.boardTransform
    val bgColor = MaterialTheme.colorScheme.background
    val density = LocalDensity.current

    val defaultTopChromePx = with(density) { 60.dp.roundToPx() }
    val defaultBottomChromePx = with(density) { 142.dp.roundToPx() }
    var topChromePx by remember { mutableStateOf(defaultTopChromePx) }
    var bottomChromePx by remember { mutableStateOf(defaultBottomChromePx) }

    val topChromeDp = with(density) { topChromePx.toDp() }
    val bottomChromeDp = with(density) { bottomChromePx.toDp() }

    LaunchedEffect(topChromePx, bottomChromePx) {
        boardTransform.topChromePx = topChromePx.toFloat()
        boardTransform.bottomChromePx = bottomChromePx.toFloat()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        // Base layer: full-screen zoomable board flowing behind the floating header & bottom controls
        ScrabbleBoard(
            committedBoard = game.board,
            draftPlacements = state.draftPlacements,
            lastTurnPositions = game.lastTurnSummary?.placedPositions.orEmpty(),
            boardColorStyle = state.settings.boardColorStyle,
            dragController = dragController,
            hasSelectedRackTile = state.selectedRackTileId != null,
            topChromePadding = topChromeDp,
            bottomChromePadding = bottomChromeDp,
            onCellClick = { pos ->
                if (pos in game.board && state.selectedRackTileId == null) {
                    haptics.tap()
                    viewModel.inspectCommittedTile(pos)
                } else {
                    val before = state.draftPlacements.size
                    viewModel.onBoardCellClick(pos)
                    if (before != state.draftPlacements.size || state.selectedRackTileId != null) {
                        haptics.place()
                    }
                }
            },
            onStartBoardDrag = { tile, pos, assignedLetter, rootPos ->
                haptics.tap()
                dragController.start(
                    tile = tile,
                    origin = DragOrigin.FromBoard(pos, assignedLetter),
                    rootPos = rootPos,
                    boardLiftPx = boardLiftPx
                )
                viewModel.updateHoverPreview(tile, dragController.origin, dragController.hoveredBoardCell)
            },
            onDragMove = onDragMove,
            onDragEnd = onDragEnd,
            onDragCancel = onDragCancel,
            modifier = Modifier.zIndex(0f)
        )

        // Smooth top background gradient fade directly under the floating score header when zoomed
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(topChromeDp + 34.dp)
                .zIndex(1f)
                .graphicsLayer { alpha = boardTransform.topOverflowFadeAlpha() }
                .background(
                    Brush.verticalGradient(
                        0f to bgColor,
                        0.64f to bgColor.copy(alpha = 0.94f),
                        1f to Color.Transparent
                    )
                )
        )

        // Smooth bottom background gradient fade directly under the floating rack & action bar when zoomed
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(bottomChromeDp + 34.dp)
                .zIndex(1f)
                .graphicsLayer { alpha = boardTransform.bottomOverflowFadeAlpha() }
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.32f to bgColor.copy(alpha = 0.94f),
                        1f to bgColor
                    )
                )
        )

        // Floating top scoreboard header with 6.dp active-turn indicator dot
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(2f)
                .onSizeChanged { topChromePx = it.height }
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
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
                        AnimatedContent(
                            targetState = player.score,
                            transitionSpec = {
                                (slideInVertically(motion.fastSpatialSpec()) { it / 2 } + fadeIn()) togetherWith
                                    (slideOutVertically(motion.fastSpatialSpec()) { -it / 2 } + fadeOut())
                            },
                            label = "headerScore"
                        ) { score ->
                            Text(
                                text = score.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Surface(
                onClick = {
                    haptics.tap()
                    viewModel.openTileDistribution()
                },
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
                onClick = {
                    haptics.tap()
                    viewModel.openSettingsMenu()
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = ScrabbleIcons.Menu,
                    contentDescription = "Menu",
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Reset chip layered strictly above the top fade and just beneath the floating score header
        AnimatedVisibility(
            visible = boardTransform.scale > 1.05f && !dragController.isDragging,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = topChromeDp + 8.dp, end = 12.dp)
                .zIndex(3f)
        ) {
            Surface(
                onClick = { boardTransform.reset() },
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shape = RoundedCornerShape(999.dp),
                shadowElevation = 6.dp
            ) {
                Text(
                    text = "%.1f× · Reset".format(boardTransform.scale),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Floating feedback pill — only appears right above the rack when a valid score or error is active
        TurnFeedbackBanner(
            activePreview = bannerPreview,
            errorBannerMessage = bannerError,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomChromeDp + 8.dp, start = 16.dp, end = 16.dp)
                .zIndex(3f)
        )

        // Floating bottom rack & action bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(2f)
                .onSizeChanged { bottomChromePx = it.height }
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TileRack(
                rack = game.activePlayer.rack,
                placedIds = placedIds,
                selectedTileId = state.selectedRackTileId,
                dragController = dragController,
                onTileClick = { tile ->
                    haptics.tap()
                    viewModel.onRackTileClick(tile)
                },
                onStartRackDrag = { tile, index, rootPos ->
                    haptics.tap()
                    dragController.start(
                        tile = tile,
                        origin = DragOrigin.FromRack(index),
                        rootPos = rootPos,
                        boardLiftPx = boardLiftPx
                    )
                },
                onDragMove = onDragMove,
                onDragEnd = onDragEnd,
                onShuffle = {
                    haptics.tap()
                    viewModel.shuffleRack()
                },
                onRecall = {
                    haptics.place()
                    viewModel.recallAllDraft()
                }
            )

            TurnActionBar(
                activePreview = state.movePreview,
                canSwap = game.canSwap,
                hasDraft = state.draftPlacements.isNotEmpty(),
                onPass = {
                    haptics.tap()
                    viewModel.requestPassDialog(true)
                },
                onSwap = {
                    haptics.tap()
                    viewModel.openSwapSheet()
                },
                onRecall = {
                    haptics.place()
                    viewModel.recallAllDraft()
                },
                onPlay = {
                    if (viewModel.playDraftMove()) {
                        haptics.success()
                    } else {
                        haptics.error()
                    }
                }
            )
        }
    }
}

@Composable
private fun GameOverScreen(
    game: GameState,
    onOpenSettings: () -> Unit,
    onRematch: () -> Unit,
    onPlayAgain: () -> Unit
) {
    val breakdown = game.endGameBreakdown
    val headline = when {
        breakdown == null -> "Game Over"
        breakdown.winnerIndices.size == 2 -> "It's a tie!"
        else -> "${game.players[breakdown.winnerIndices.first()].name} wins!"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        ) {
            Icon(imageVector = ScrabbleIcons.Menu, contentDescription = "Menu")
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
                onClick = onRematch,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = "Rematch",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onPlayAgain,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "New game",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
