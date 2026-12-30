package com.ax.edit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ax.edit.data.AxSettings
import com.ax.edit.data.CodeLanguage
import com.ax.edit.engine.LargeDocument
import com.ax.edit.engine.LargeSearchResult
import com.ax.edit.engine.SyntaxHighlighter
import com.ax.edit.ui.theme.LocalAxColors
import com.ax.edit.ui.theme.editorFontFamilyByName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Virtualized LazyColumn editor backed by [LargeDocument] chunked storage.
 * Renders only visible lines (+ LazyColumn prefetch) and slices ultra-long minified lines
 * into safe [LargeDocument.MAX_SEGMENT_CHARS] windows so 100k+ lines and 50MB+ files
 * stay fluid without OOM or UI freezes.
 */
@Composable
fun LargeFileEditorView(
    doc: LargeDocument,
    docRevision: Long,
    language: CodeLanguage,
    settings: AxSettings,
    jumpToLineRequest: Int?,
    onJumpConsumed: () -> Unit,
    onMutated: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalAxColors.current
    val border = extra.border
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    var selectedLine by remember(doc) { mutableIntStateOf(0) }
    var segmentStart by remember(doc, selectedLine) { mutableIntStateOf(0) }
    var editBuffer by remember(doc, selectedLine, segmentStart, docRevision) {
        mutableStateOf(doc.getLineWindow(selectedLine, segmentStart, LargeDocument.MAX_SEGMENT_CHARS))
    }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchHits by remember(doc) { mutableStateOf<List<LargeSearchResult>>(emptyList()) }
    var searchHitIdx by remember { mutableIntStateOf(0) }
    var isSearching by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    val editFocus = remember { FocusRequester() }
    val codeFont = remember(settings.fontFamily) { editorFontFamilyByName(settings.fontFamily) }
    val lineStyle = remember(codeFont, settings.fontSizeSp, settings.lineSpacingMultiplier, extra.syntax.plain) {
        TextStyle(
            fontFamily = codeFont,
            fontSize = settings.fontSizeSp.sp,
            lineHeight = (settings.fontSizeSp * settings.lineSpacingMultiplier).sp,
            color = extra.syntax.plain,
        )
    }

    val totalLines = remember(docRevision, doc.lineCount) { doc.lineCount }
    val gutterWidth = remember(totalLines) {
        val digits = totalLines.toString().length.coerceAtLeast(3)
        (digits * 9 + 16).dp.coerceAtMost(84.dp)
    }

    LaunchedEffect(jumpToLineRequest) {
        val target = jumpToLineRequest ?: return@LaunchedEffect
        val idx = (target - 1).coerceIn(0, (doc.lineCount - 1).coerceAtLeast(0))
        selectedLine = idx
        segmentStart = 0
        listState.scrollToItem(idx)
        onJumpConsumed()
    }

    val fullSelectedLen = remember(selectedLine, docRevision) { doc.getLine(selectedLine).length }
    val isSegmented = fullSelectedLen > LargeDocument.MAX_SEGMENT_CHARS

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("large_file_editor"),
    ) {
        // Large File Mode Status Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AxBadge(text = if (doc.isTruncated) "LARGE • TERBATAS" else "LARGE FILE MODE")
            Text(
                text = "${LargeDocument.formatBytes(doc.byteSize)} • $totalLines baris • ${doc.chunkCount} chunk",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { showSearch = !showSearch },
                modifier = Modifier.testTag("large_search_toggle"),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = "Search", modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = {
                    val line = doc.undo()
                    if (line != null) {
                        selectedLine = line
                        segmentStart = 0
                        onMutated()
                        scope.launch { listState.scrollToItem(line) }
                    }
                },
                enabled = doc.history.canUndo,
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = {
                    val line = doc.redo()
                    if (line != null) {
                        selectedLine = line
                        segmentStart = 0
                        onMutated()
                        scope.launch { listState.scrollToItem(line) }
                    }
                },
                enabled = doc.history.canRedo,
            ) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onSave) {
                Icon(Icons.Outlined.Save, contentDescription = "Safe Save", modifier = Modifier.size(18.dp))
            }
        }

        doc.truncationNotice?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }

        // Document-wide Cancellable Search Bar
        if (showSearch) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari di seluruh file besar...", style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        searchJob?.cancel()
                        searchJob = scope.launch {
                            isSearching = true
                            val hits = withContext(Dispatchers.Default) {
                                doc.search(searchQuery, caseSensitive = false, maxHits = 300)
                            }
                            searchHits = hits
                            searchHitIdx = 0
                            isSearching = false
                            hits.firstOrNull()?.let { first ->
                                selectedLine = first.lineIndex
                                segmentStart = (first.column - 120).coerceAtLeast(0)
                                listState.scrollToItem(first.lineIndex)
                            }
                        }
                    },
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = "Run search")
                }
                if (searchHits.isNotEmpty()) {
                    Text("${searchHitIdx + 1}/${searchHits.size}", style = MaterialTheme.typography.labelSmall)
                    IconButton(onClick = {
                        searchHitIdx = (searchHitIdx + 1) % searchHits.size
                        val hit = searchHits[searchHitIdx]
                        selectedLine = hit.lineIndex
                        segmentStart = (hit.column - 120).coerceAtLeast(0)
                        scope.launch { listState.scrollToItem(hit.lineIndex) }
                    }) {
                        Icon(Icons.Outlined.ChevronRight, contentDescription = "Next hit")
                    }
                } else if (isSearching) {
                    Text("...", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = {
                    searchJob?.cancel()
                    showSearch = false
                }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close search")
                }
            }
            HorizontalDivider(color = border)
        }

        // Virtualized Line Viewer — renders ONLY visible rows!
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
        ) {
            items(
                count = totalLines,
                key = { it },
            ) { idx ->
                val isSelected = idx == selectedLine
                val rawLine = remember(idx, docRevision) { doc.getLine(idx) }
                val previewText = remember(rawLine, settings.syntaxHighlightEnabled, extra.syntax, language) {
                    val clipped = if (rawLine.length > 600) rawLine.substring(0, 600) + " … (+${rawLine.length - 600} char)" else rawLine
                    if (settings.syntaxHighlightEnabled && clipped.length <= 600) {
                        SyntaxHighlighter.highlight(clipped, language, extra.syntax, enabled = true)
                    } else null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSelected) extra.syntax.currentLineBg else MaterialTheme.colorScheme.background)
                        .clickable {
                            selectedLine = idx
                            segmentStart = 0
                            scope.launch {
                                runCatching { editFocus.requestFocus() }
                                keyboard?.show()
                            }
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    if (settings.lineNumbersEnabled) {
                        Box(
                            modifier = Modifier
                                .width(gutterWidth)
                                .padding(end = 8.dp),
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = lineStyle.copy(
                                    fontSize = (settings.fontSizeSp - 1).coerceAtLeast(9).sp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onBackground else extra.syntax.gutterText,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                    if (previewText != null) {
                        Text(
                            text = previewText,
                            style = lineStyle,
                            maxLines = if (settings.wordWrapEnabled) 6 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 10.dp),
                        )
                    } else {
                        val clipped = if (rawLine.length > 600) rawLine.substring(0, 600) + " …" else rawLine
                        Text(
                            text = clipped,
                            style = lineStyle,
                            maxLines = if (settings.wordWrapEnabled) 6 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 10.dp),
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = border)

        // Focused Single-Line / Minified-Segment Editor (zero full-file copy on keystroke!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Edit Baris ${selectedLine + 1}" +
                        if (isSegmented) " • Segmen ${segmentStart}–${(segmentStart + editBuffer.length).coerceAtMost(fullSelectedLen)} / $fullSelectedLen" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isSegmented) {
                    IconButton(
                        onClick = { segmentStart = (segmentStart - LargeDocument.MAX_SEGMENT_CHARS / 2).coerceAtLeast(0) },
                        enabled = segmentStart > 0,
                    ) {
                        Icon(Icons.Outlined.ChevronLeft, contentDescription = "Prev segment", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            segmentStart = (segmentStart + LargeDocument.MAX_SEGMENT_CHARS / 2)
                                .coerceAtMost((fullSelectedLen - 1).coerceAtLeast(0))
                        },
                        enabled = segmentStart + LargeDocument.MAX_SEGMENT_CHARS < fullSelectedLen,
                    ) {
                        Icon(Icons.Outlined.ChevronRight, contentDescription = "Next segment", modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(onClick = {
                    doc.insertLineAfter(selectedLine, "")
                    selectedLine += 1
                    segmentStart = 0
                    onMutated()
                    scope.launch { listState.scrollToItem(selectedLine) }
                }) {
                    Icon(Icons.Outlined.Add, contentDescription = "Insert line below", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = {
                    doc.deleteLine(selectedLine)
                    selectedLine = selectedLine.coerceAtMost((doc.lineCount - 1).coerceAtLeast(0))
                    segmentStart = 0
                    onMutated()
                }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete line", modifier = Modifier.size(18.dp))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .border(1.dp, border, RoundedCornerShape(8.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 10.dp),
            ) {
                BasicTextField(
                    value = editBuffer,
                    onValueChange = { next ->
                        val prevLen = editBuffer.length
                        editBuffer = next
                        val changed = if (isSegmented) {
                            doc.replaceLineWindow(selectedLine, segmentStart, prevLen, next)
                        } else {
                            doc.setLine(selectedLine, next)
                        }
                        if (changed) onMutated()
                    },
                    textStyle = lineStyle,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Text,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(editFocus)
                        .testTag("large_line_editor_input"),
                )
            }
        }
    }
}
