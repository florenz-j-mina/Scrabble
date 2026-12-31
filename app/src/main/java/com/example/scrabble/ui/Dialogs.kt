package com.example.scrabble.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.sp
import com.example.scrabble.data.AppSettings
import com.example.scrabble.data.BoardColorStyle
import com.example.scrabble.data.RemoteDictionaryEntry
import com.example.scrabble.data.WordListOption
import com.example.scrabble.data.WordListSource
import com.example.scrabble.game.Tile

@Composable
fun SettingsMenuCard(
    settings: AppSettings,
    wordCount: Int,
    canChangeWordList: Boolean,
    isUpdatingWordList: Boolean,
    wordListStatus: String?,
    canStartNewGame: Boolean,
    onSelectWordList: (WordListOption) -> Unit,
    onOpenBrowse: () -> Unit,
    onUpdateWordList: () -> Unit,
    onSelectBoardColorStyle: (BoardColorStyle) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onNewGame: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeCustom = settings.customWordList
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 6.dp,
        shadowElevation = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Word list",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (canChangeWordList) "%,d words".format(wordCount) else "Locked during game",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    OutlinedButton(
                        onClick = onUpdateWordList,
                        enabled = canChangeWordList && !isUpdatingWordList,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        if (isUpdatingWordList) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                        }
                        Text(
                            text = if (isUpdatingWordList) "Updating" else "Update",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                // Bundled one-tap options + Browse…
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WordListOption.entries.forEach { option ->
                        val isSelected = activeCustom == null && settings.wordList == option
                        CompactChoicePill(
                            label = option.label,
                            selected = isSelected,
                            enabled = canChangeWordList && !isUpdatingWordList,
                            onClick = { onSelectWordList(option) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    CompactChoicePill(
                        label = "Browse…",
                        selected = activeCustom != null,
                        enabled = canChangeWordList && !isUpdatingWordList,
                        onClick = onOpenBrowse,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Show active downloaded or local custom word list name when selected
                if (activeCustom != null) {
                    val alpha = if (canChangeWordList) 1f else 0.6f
                    val tag = when (activeCustom.source) {
                        WordListSource.REMOTE -> activeCustom.language ?: "Downloaded"
                        WordListSource.LOCAL -> "Local file"
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = alpha * 0.65f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = alpha),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeCustom.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$tag · ${activeCustom.fileName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = alpha * 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.size(6.dp))
                            Icon(
                                imageVector = ScrabbleIcons.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (!wordListStatus.isNullOrBlank()) {
                    Text(
                        text = wordListStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Board colors",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BoardColorStyle.entries.forEach { style ->
                        SettingsChoiceRow(
                            label = style.label,
                            selected = settings.boardColorStyle == style,
                            enabled = true,
                            onClick = { onSelectBoardColorStyle(style) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            SettingsToggleRow(
                label = "Haptics",
                checked = settings.hapticsEnabled,
                onCheckedChange = onToggleHaptics
            )
            SettingsToggleRow(
                label = "Dynamic color",
                checked = settings.dynamicColor,
                onCheckedChange = onToggleDynamicColor
            )

            if (canStartNewGame) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                OutlinedButton(
                    onClick = onNewGame,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = ScrabbleIcons.Restart,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("New game")
                }
            }
        }
    }
}

private val PINNED_ENGLISH_PATHS = listOf(
    "english/csw24.txt",
    "english/nwl2023.txt",
    "english/ospd5.txt",
    "english/words-with-friends.txt"
)

@Composable
fun WordListBrowserCard(
    entries: List<RemoteDictionaryEntry>,
    savedPaths: Set<String>,
    isLoadingCatalog: Boolean,
    catalogError: String?,
    downloadingEntryPath: String?,
    browserError: String?,
    activeRelativePath: String?,
    isImportingLocal: Boolean,
    onRetryCatalog: () -> Unit,
    onSelectEntry: (RemoteDictionaryEntry) -> Unit,
    onImportLocalFile: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var englishOnly by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()

    val filtered = remember(entries, searchQuery, englishOnly) {
        val q = searchQuery.trim().lowercase()
        val matches = entries.filter { entry ->
            if (englishOnly && !entry.isEnglish) return@filter false
            if (q.isEmpty()) return@filter true
            entry.name.lowercase().contains(q) ||
                entry.fileName.lowercase().contains(q) ||
                entry.language.lowercase().contains(q)
        }
        if (englishOnly) {
            matches.sortedBy { entry ->
                val pinIndex = PINNED_ENGLISH_PATHS.indexOf(entry.relativePath)
                if (pinIndex >= 0) pinIndex else Int.MAX_VALUE
            }
        } else {
            matches
        }
    }

    val isBusy = downloadingEntryPath != null || isImportingLocal
    val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val bottomFadeAlpha by animateFloatAsState(
        targetValue = if (listState.canScrollForward) 1f else 0f,
        label = "browserBottomFade"
    )

    Surface(
        color = cardBg,
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 6.dp,
        shadowElevation = 20.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 24.dp)
            .heightIn(max = 580.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Browse word lists",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onDismiss,
                    enabled = !isBusy
                ) {
                    Text("Close")
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search dictionaries…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = englishOnly,
                    onClick = { englishOnly = true },
                    label = { Text("English") }
                )
                FilterChip(
                    selected = !englishOnly,
                    onClick = { englishOnly = false },
                    label = { Text("All languages") }
                )
            }

            if (!browserError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = browserError,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 160.dp, max = 300.dp)
            ) {
                when {
                    isLoadingCatalog -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.5.dp)
                            Text(
                                text = "Loading catalog…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    catalogError != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = catalogError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(onClick = onRetryCatalog) {
                                Text("Retry")
                            }
                        }
                    }
                    filtered.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching dictionaries",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawWithContent {
                                    drawContent()
                                    if (bottomFadeAlpha > 0.01f) {
                                        val fadeHeight = 28.dp.toPx()
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    cardBg.copy(alpha = bottomFadeAlpha)
                                                ),
                                                startY = size.height - fadeHeight,
                                                endY = size.height
                                            ),
                                            topLeft = Offset(0f, size.height - fadeHeight),
                                            size = Size(size.width, fadeHeight)
                                        )
                                    }
                                }
                        ) {
                            items(
                                items = filtered,
                                key = { it.relativePath }
                            ) { entry ->
                                val isActive = activeRelativePath == entry.relativePath
                                val isDownloading = downloadingEntryPath == entry.relativePath
                                val isDownloaded = entry.relativePath in savedPaths
                                val isBundled = WordListOption.fromRelativePath(entry.relativePath) != null
                                val meta = if (englishOnly) {
                                    "${entry.fileName} · %,d words".format(entry.wordCount)
                                } else {
                                    "${entry.language} · ${entry.fileName} · %,d words".format(entry.wordCount)
                                }
                                Surface(
                                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !isBusy) { onSelectEntry(entry) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isActive) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.size(8.dp))
                                        when {
                                            isDownloading -> CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            isActive -> Icon(
                                                imageVector = ScrabbleIcons.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            isDownloaded -> Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = "Saved",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            isBundled -> Text(
                                                text = "Bundled",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                            )
                                            else -> Icon(
                                                imageVector = ScrabbleIcons.Download,
                                                contentDescription = "Download",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            OutlinedButton(
                onClick = onImportLocalFile,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isImportingLocal) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                }
                Text(if (isImportingLocal) "Importing…" else "Import local .txt file")
            }
        }
    }
}

@Composable
private fun CompactChoicePill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.55f
    Surface(
        color = if (selected) scheme.primaryContainer.copy(alpha = alpha)
        else scheme.surfaceContainer.copy(alpha = alpha),
        contentColor = if (selected) scheme.onPrimaryContainer.copy(alpha = alpha)
        else scheme.onSurface.copy(alpha = alpha),
        shape = RoundedCornerShape(14.dp),
        border = if (selected) BorderStroke(1.25.dp, scheme.primary.copy(alpha = alpha * 0.65f)) else null,
        modifier = modifier.clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsChoiceRow(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val contentAlpha = if (enabled) 1f else 0.55f
    Surface(
        color = if (selected) scheme.primaryContainer.copy(alpha = contentAlpha)
        else scheme.surfaceContainer.copy(alpha = contentAlpha),
        contentColor = if (selected) scheme.onPrimaryContainer.copy(alpha = contentAlpha)
        else scheme.onSurface.copy(alpha = contentAlpha),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    imageVector = ScrabbleIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlankLetterPickerCard(
    onSelect: (Char) -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 6.dp,
        shadowElevation = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Blank tile letter",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                for (letter in 'A'..'Z') {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .size(40.dp)
                            .clickable { onSelect(letter) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = letter.toString(),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
fun SwapTilesCard(
    rack: List<Tile>,
    selectedIds: Set<Int>,
    tilesInBag: Int,
    onToggleTile: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 6.dp,
        shadowElevation = 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Swap tiles",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$tilesInBag in bag",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rack.forEach { tile ->
                    val selected = tile.id in selectedIds
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceBright,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.85f)
                            .clickable { onToggleTile(tile.id) }
                    ) {
                        Box {
                            Text(
                                text = tile.letter?.toString() ?: "★",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.Center)
                            )
                            if (!tile.isBlank) {
                                Text(
                                    text = tile.points.toString(),
                                    fontSize = 9.sp,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 3.dp, bottom = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = onConfirm,
                    enabled = selectedIds.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (selectedIds.isEmpty()) "Swap" else "Swap ${selectedIds.size}")
                }
            }
        }
    }
}

@Composable
fun NewGameConfirmCard(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 6.dp,
        shadowElevation = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Start a new game?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Current board and scores will be cleared.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.size(6.dp))
                Button(onClick = onConfirm) {
                    Text("New game")
                }
            }
        }
    }
}

@Composable
fun ExitConfirmCard(
    hasActiveGame: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 6.dp,
        shadowElevation = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Exit Scrabble?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (hasActiveGame) "Your game is saved automatically." else "Close the app?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Stay")
                }
                Spacer(modifier = Modifier.size(6.dp))
                Button(onClick = onConfirm) {
                    Text("Exit")
                }
            }
        }
    }
}

@Composable
fun PassConfirmCard(
    endsGameOnPass: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 6.dp,
        shadowElevation = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Pass turn?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (endsGameOnPass) {
                    "Passing now will end the game."
                } else {
                    "You'll score 0 points this turn."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.size(6.dp))
                Button(onClick = onConfirm) {
                    Text("Pass")
                }
            }
        }
    }
}
