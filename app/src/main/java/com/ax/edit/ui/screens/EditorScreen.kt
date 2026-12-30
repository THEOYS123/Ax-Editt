package com.ax.edit.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ax.edit.data.CodeLanguage
import com.ax.edit.data.EditorTab
import com.ax.edit.engine.EditorOperations
import com.ax.edit.engine.SyntaxHighlighter
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxConfirmDialog
import com.ax.edit.ui.components.AxEmptyState
import com.ax.edit.ui.components.AxTextInputDialog
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.LocalAxColors
import com.ax.edit.ui.theme.editorFontFamilyByName

@Composable
fun EditorScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
    onOpenPreview: () -> Unit,
    onOpenSnippets: () -> Unit,
) {
    val s = LocalAxStrings.current
    val extra = LocalAxColors.current
    val border = extra.border
    val haptics = LocalHapticFeedback.current

    val tabs by vm.tabs.collectAsState()
    val activeTabId by vm.activeTabId.collectAsState()
    val settings by vm.settings.collectAsState()
    val undoRev by vm.undoRevision.collectAsState()

    val tab: EditorTab? = remember(tabs, activeTabId) {
        tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()
    }

    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var findCase by remember { mutableStateOf(false) }
    var findWord by remember { mutableStateOf(false) }
    var findRegex by remember { mutableStateOf(false) }
    var findCursorIdx by remember { mutableIntStateOf(0) }

    var showLangMenu by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var showEncodingMenu by remember { mutableStateOf(false) }
    var showTabMenu by remember { mutableStateOf(false) }
    var showGoToLine by remember { mutableStateOf(false) }
    var showNewTabDialog by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var pendingCloseTab by remember { mutableStateOf<EditorTab?>(null) }

    val canUndo = remember(tab?.id, undoRev) { tab?.let { vm.canUndo(it.id) } ?: false }
    val canRedo = remember(tab?.id, undoRev) { tab?.let { vm.canRedo(it.id) } ?: false }

    val findMatches = remember(tab?.content, findQuery, findCase, findWord, findRegex) {
        if (tab == null || !showFindBar || findQuery.isEmpty()) emptyList()
        else EditorOperations.findAllMatches(tab.content, findQuery, findCase, findWord, findRegex)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .testTag("editor_screen"),
    ) {
        // Editor Top Bar
        Surface(color = MaterialTheme.colorScheme.background) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tab?.fileName ?: s.editor,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (tab != null) {
                            Text(
                                text = if (tab.isDirty) "● ${s.unsaved}" else s.saved,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (tab.isDirty) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (tab != null) {
                        IconButton(
                            onClick = { vm.undo(tab.id) },
                            enabled = canUndo,
                            modifier = Modifier.testTag("editor_undo"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = s.undo)
                        }
                        IconButton(
                            onClick = { vm.redo(tab.id) },
                            enabled = canRedo,
                            modifier = Modifier.testTag("editor_redo"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = s.redo)
                        }
                        IconButton(
                            onClick = { showFindBar = !showFindBar },
                            modifier = Modifier.testTag("editor_find_toggle"),
                        ) {
                            Icon(Icons.Outlined.FindReplace, contentDescription = s.find)
                        }
                        IconButton(
                            onClick = { vm.saveActiveTab() },
                            modifier = Modifier.testTag("editor_save"),
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = s.save)
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflow = true },
                            modifier = Modifier.testTag("editor_menu"),
                        ) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                            DropdownMenuItem(text = { Text(s.newFile) }, onClick = { showOverflow = false; showNewTabDialog = true })
                            if (tab != null) {
                                DropdownMenuItem(text = { Text(s.saveAs) }, onClick = { showOverflow = false; showSaveAsDialog = true })
                                DropdownMenuItem(text = { Text(s.preview) }, leadingIcon = { Icon(Icons.Outlined.Public, null) }, onClick = {
                                    showOverflow = false
                                    if (tab.isDirty) vm.saveActiveTab()
                                    vm.preparePreviewForActiveTabOrProject()
                                    onOpenPreview()
                                })
                                DropdownMenuItem(text = { Text(s.goToLine) }, onClick = { showOverflow = false; showGoToLine = true })
                                DropdownMenuItem(text = { Text(s.formatDoc) }, onClick = {
                                    showOverflow = false
                                    vm.applyTransformOnActiveTab { t ->
                                        EditorOperations.formatDocument(t.content, t.activeLanguage, settings.tabSize) to 0
                                    }
                                })
                                DropdownMenuItem(text = { Text("Duplicate Line") }, onClick = {
                                    showOverflow = false
                                    vm.applyTransformOnActiveTab { t -> EditorOperations.duplicateCurrentLine(t.content, t.cursorIndex) }
                                })
                                DropdownMenuItem(text = { Text("Delete Line") }, onClick = {
                                    showOverflow = false
                                    vm.applyTransformOnActiveTab { t -> EditorOperations.deleteCurrentLine(t.content, t.cursorIndex) }
                                })
                                DropdownMenuItem(text = { Text("Move Line Up") }, onClick = {
                                    showOverflow = false
                                    vm.applyTransformOnActiveTab { t -> EditorOperations.moveCurrentLine(t.content, t.cursorIndex, up = true) }
                                })
                                DropdownMenuItem(text = { Text("Move Line Down") }, onClick = {
                                    showOverflow = false
                                    vm.applyTransformOnActiveTab { t -> EditorOperations.moveCurrentLine(t.content, t.cursorIndex, up = false) }
                                })
                                DropdownMenuItem(text = { Text("Comment / Uncomment") }, onClick = {
                                    showOverflow = false
                                    vm.applyTransformOnActiveTab { t -> EditorOperations.toggleCommentLine(t.content, t.cursorIndex, t.activeLanguage) }
                                })
                                DropdownMenuItem(text = { Text("Select All") }, onClick = {
                                    showOverflow = false
                                    vm.onEditorTextChanged(tab.id, tab.content, 0, tab.content.length, pushUndo = false)
                                })
                                DropdownMenuItem(text = { Text(s.snippets) }, onClick = { showOverflow = false; onOpenSnippets() })
                                DropdownMenuItem(text = { Text("Encoding: ${tab.encoding}") }, onClick = { showOverflow = false; showEncodingMenu = true })
                                DropdownMenuItem(text = { Text("${s.wordWrap}: ${if (settings.wordWrapEnabled) "ON" else "OFF"}") }, onClick = {
                                    showOverflow = false
                                    vm.updateSettings { it.copy(wordWrapEnabled = !it.wordWrapEnabled) }
                                })
                                DropdownMenuItem(text = { Text("${s.showWhitespaces}: ${if (settings.showWhitespaces) "ON" else "OFF"}") }, onClick = {
                                    showOverflow = false
                                    vm.updateSettings { it.copy(showWhitespaces = !it.showWhitespaces) }
                                })
                                DropdownMenuItem(text = { Text("${s.showLineEndings}: ${if (settings.showLineEndings) "ON" else "OFF"}") }, onClick = {
                                    showOverflow = false
                                    vm.updateSettings { it.copy(showLineEndings = !it.showLineEndings) }
                                })
                                DropdownMenuItem(text = { Text("${s.minimap}: ${if (settings.showMinimap) "ON" else "OFF"}") }, onClick = {
                                    showOverflow = false
                                    vm.updateSettings { it.copy(showMinimap = !it.showMinimap) }
                                })
                                DropdownMenuItem(text = { Text(s.share) }, onClick = {
                                    showOverflow = false
                                    vm.shareFileOrText(tab.fileName, tab.content, tab.path, tab.source)
                                })
                                DropdownMenuItem(text = { Text(s.closeOthers) }, onClick = { showOverflow = false; vm.closeOtherTabs(tab.id) })
                                DropdownMenuItem(text = { Text(s.closeAll) }, onClick = { showOverflow = false; vm.closeAllTabs() })
                            }
                        }
                        DropdownMenu(expanded = showEncodingMenu, onDismissRequest = { showEncodingMenu = false }) {
                            listOf("UTF-8", "ISO-8859-1", "US-ASCII", "UTF-16").forEach { enc ->
                                DropdownMenuItem(
                                    text = { Text(enc) },
                                    onClick = {
                                        showEncodingMenu = false
                                        tab?.let { vm.setTabEncoding(it.id, enc) }
                                    },
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = border)
            }
        }

        // Scrollable Multi-Tab Bar
        if (tabs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { t ->
                    val isActive = t.id == tab?.id
                    Row(
                        modifier = Modifier
                            .height(44.dp)
                            .background(if (isActive) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface)
                            .clickable { vm.selectTab(t.id) }
                            .padding(start = 12.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (t.isDirty) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onBackground),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = t.fileName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color = if (isActive) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        IconButton(
                            onClick = {
                                if (t.isDirty) pendingCloseTab = t else vm.closeTab(t.id)
                            },
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = s.close, modifier = Modifier.size(14.dp))
                        }
                    }
                    Box(modifier = Modifier.width(1.dp).height(24.dp).background(border))
                }
                IconButton(onClick = { showNewTabDialog = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = s.newFile, modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = border)
        }

        if (tab == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                AxEmptyState(
                    icon = Icons.Outlined.Code,
                    message = s.emptyEditorHint,
                    actionLabel = s.newFile,
                    onAction = { showNewTabDialog = true },
                )
            }
        } else {
            // Auto Language Detection Strip + Manual Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "${s.detectedLanguage}: ${tab.activeLanguage.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val confLabel = if (tab.manualLanguage != null) {
                        s.manualSelect
                    } else {
                        if (s.code == "en") tab.detectionConfidence.label else tab.detectionConfidence.labelId
                    }
                    AxBadge(confLabel)
                }
                Box {
                    Text(
                        text = if (tab.manualLanguage == null) "AUTO ▾" else "${tab.activeLanguage.displayName} ▾",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { showLangMenu = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("language_selector_btn"),
                    )
                    DropdownMenu(expanded = showLangMenu, onDismissRequest = { showLangMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(s.autoDetect) },
                            onClick = { showLangMenu = false; vm.setManualLanguage(tab.id, null) },
                        )
                        CodeLanguage.entries.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text(lang.displayName) },
                                onClick = { showLangMenu = false; vm.setManualLanguage(tab.id, lang) },
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = border)

            // Find & Replace Panel
            AnimatedVisibility(visible = showFindBar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = findQuery,
                            onValueChange = { findQuery = it; findCursorIdx = 0 },
                            placeholder = { Text(s.find, style = MaterialTheme.typography.labelMedium) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (findMatches.isEmpty()) "0" else "${(findCursorIdx % findMatches.size) + 1}/${findMatches.size}",
                            style = MaterialTheme.typography.labelSmall,
                        )
                        IconButton(onClick = {
                            if (findMatches.isNotEmpty()) {
                                findCursorIdx = (findCursorIdx - 1 + findMatches.size) % findMatches.size
                                val r = findMatches[findCursorIdx]
                                vm.onEditorTextChanged(tab.id, tab.content, r.first, r.last + 1, pushUndo = false)
                            }
                        }) { Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous") }
                        IconButton(onClick = {
                            if (findMatches.isNotEmpty()) {
                                findCursorIdx = (findCursorIdx + 1) % findMatches.size
                                val r = findMatches[findCursorIdx]
                                vm.onEditorTextChanged(tab.id, tab.content, r.first, r.last + 1, pushUndo = false)
                            }
                        }) { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = replaceQuery,
                            onValueChange = { replaceQuery = it },
                            placeholder = { Text(s.replace, style = MaterialTheme.typography.labelMedium) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        SmallTogglePill(s.caseSensitive, findCase) { findCase = !findCase }
                        SmallTogglePill(s.wholeWord, findWord) { findWord = !findWord }
                        SmallTogglePill(s.useRegex, findRegex) { findRegex = !findRegex }
                        SmallTogglePill(s.replaceAll, false) {
                            val (replaced, count) = EditorOperations.replaceAll(
                                tab.content, findQuery, replaceQuery, findCase, findWord, findRegex,
                            )
                            if (count > 0) {
                                vm.onEditorTextChanged(tab.id, replaced, 0, 0, pushUndo = true)
                                vm.toast("$count replaced")
                            }
                        }
                    }
                }
            }

            // Large Document Warning
            if (tab.content.length > SyntaxHighlighter.MAX_HIGHLIGHT_CHARS) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(s.largeFileWarning, style = MaterialTheme.typography.labelSmall)
                }
            }

            // Main Code Surface: Line Numbers + Editor + Optional Minimap
            val stats = remember(tab.content, tab.cursorIndex) {
                EditorOperations.computeStats(tab.content, tab.cursorIndex)
            }
            val matchBrackets = remember(tab.content, tab.cursorIndex) {
                if (tab.content.length <= SyntaxHighlighter.MAX_HIGHLIGHT_CHARS) {
                    EditorOperations.findMatchingBracket(tab.content, tab.cursorIndex)
                } else null
            }

            val codeFont = remember(settings.fontFamily) { editorFontFamilyByName(settings.fontFamily) }
            val lineHeightSp = (settings.fontSizeSp * settings.lineSpacingMultiplier).sp
            val codeTextStyle = TextStyle(
                fontFamily = codeFont,
                fontSize = settings.fontSizeSp.sp,
                lineHeight = lineHeightSp,
                color = extra.syntax.plain,
            )

            val visualTransformation = remember(
                tab.activeLanguage,
                extra.syntax,
                settings.syntaxHighlightEnabled,
                settings.showWhitespaces,
                findQuery,
                findCase,
                matchBrackets,
            ) {
                VisualTransformation { text ->
                    val raw = text.text
                    val displayStr = if (settings.showWhitespaces) {
                        buildString(raw.length) {
                            for (c in raw) {
                                when (c) {
                                    ' ' -> append('·')
                                    '\t' -> append('→')
                                    else -> append(c)
                                }
                            }
                        }
                    } else raw
                    val highlighted: AnnotatedString = SyntaxHighlighter.highlight(
                        text = displayStr,
                        language = tab.activeLanguage,
                        palette = extra.syntax,
                        enabled = settings.syntaxHighlightEnabled,
                        searchQuery = if (showFindBar) findQuery else "",
                        searchCaseSensitive = findCase,
                        matchingBracketIndices = matchBrackets,
                    )
                    TransformedText(highlighted, OffsetMapping.Identity)
                }
            }

            val fieldValue = remember(tab.id, tab.content, tab.cursorIndex, tab.selectionEnd) {
                TextFieldValue(
                    text = tab.content,
                    selection = TextRange(
                        tab.cursorIndex.coerceIn(0, tab.content.length),
                        tab.selectionEnd.coerceIn(0, tab.content.length),
                    ),
                )
            }

            val vScroll = rememberScrollState()
            val hScroll = rememberScrollState()

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                // Vertically synchronized line numbers + code canvas
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(vScroll),
                ) {
                    if (settings.lineNumbersEnabled) {
                        val lines = remember(tab.content) { tab.content.lines() }
                        Column(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.End,
                        ) {
                            lines.forEachIndexed { idx, _ ->
                                val isCurrent = (idx + 1) == stats.cursorLine
                                Box(
                                    modifier = Modifier
                                        .then(
                                            if (isCurrent) Modifier.background(extra.syntax.currentLineBg)
                                            else Modifier
                                        ),
                                ) {
                                    Text(
                                        text = if (settings.showLineEndings) "${idx + 1}↵" else "${idx + 1}",
                                        fontFamily = codeFont,
                                        fontSize = (settings.fontSizeSp - 1).coerceAtLeast(9).sp,
                                        lineHeight = lineHeightSp,
                                        color = if (isCurrent) MaterialTheme.colorScheme.onBackground else extra.syntax.gutterText,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(border))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .then(if (!settings.wordWrapEnabled) Modifier.horizontalScroll(hScroll) else Modifier)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        if (tab.content.isEmpty()) {
                            Text(
                                text = s.emptyEditorHint,
                                style = codeTextStyle.copy(color = extra.syntax.comment),
                            )
                        }
                        BasicTextField(
                            value = fieldValue,
                            onValueChange = { nextVal ->
                                vm.onEditorTextChanged(
                                    tabId = tab.id,
                                    newTextRaw = nextVal.text,
                                    newCursorRaw = nextVal.selection.start,
                                    newSelEnd = nextVal.selection.end,
                                )
                            },
                            textStyle = codeTextStyle,
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
                            visualTransformation = visualTransformation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_text_field"),
                        )
                    }
                }

                // Optional Minimalist Monochrome Minimap
                if (settings.showMinimap) {
                    val lineList = remember(tab.content) { tab.content.lines() }
                    val fg = extra.syntax.variable
                    val bg = MaterialTheme.colorScheme.surface
                    val curColor = MaterialTheme.colorScheme.onBackground
                    Canvas(
                        modifier = Modifier
                            .width(42.dp)
                            .fillMaxHeight()
                            .background(bg)
                            .border(1.dp, border),
                    ) {
                        val maxLines = lineList.size.coerceAtLeast(1)
                        val step = (size.height / maxLines.coerceAtLeast(60)).coerceAtLeast(2f)
                        lineList.take(260).forEachIndexed { idx, line ->
                            val y = idx * step
                            if (y > size.height) return@forEachIndexed
                            val w = (line.length.coerceAtMost(60) / 60f) * (size.width - 8f)
                            if (idx + 1 == stats.cursorLine) {
                                drawRect(curColor.copy(alpha = 0.25f), Offset(0f, y), Size(size.width, step + 1f))
                            }
                            if (w > 1f) {
                                drawRect(fg.copy(alpha = 0.55f), Offset(4f, y), Size(w, (step * 0.65f).coerceAtLeast(1.2f)))
                            }
                        }
                    }
                }
            }

            // Scrollable Coding Toolbar above keyboard
            HorizontalDivider(color = border)
            val keys = remember(tab.activeLanguage) { EditorOperations.codingToolbarKeys(tab.activeLanguage) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                keys.forEach { key ->
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, border, RoundedCornerShape(6.dp))
                            .clickable {
                                if (settings.hapticFeedback) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                vm.insertAtCursor(key)
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = key,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            // Status Bar
            HorizontalDivider(color = border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusMeta("Ln ${stats.cursorLine}, Col ${stats.cursorColumn}")
                StatusMeta("${stats.lines} L")
                StatusMeta("${stats.words} W")
                StatusMeta("${stats.characters} C")
                StatusMeta(tab.encoding)
                StatusMeta(stats.lineEnding)
                StatusMeta(tab.extension.uppercase().ifBlank { "TXT" })
                StatusMeta(if (tab.isDirty) s.unsaved else s.saved)
            }
        }
    }

    if (showNewTabDialog) {
        AxTextInputDialog(
            title = s.newFile,
            label = "index.html / style.css / main.kt",
            initialValue = "untitled.html",
            confirmText = s.create,
            cancelText = s.cancel,
            onConfirm = { name ->
                showNewTabDialog = false
                vm.createNewScratchTab(name)
            },
            onDismiss = { showNewTabDialog = false },
        )
    }

    if (showSaveAsDialog && tab != null) {
        AxTextInputDialog(
            title = s.saveAs,
            label = tab.fileName,
            initialValue = tab.fileName,
            confirmText = s.save,
            cancelText = s.cancel,
            onConfirm = { name ->
                showSaveAsDialog = false
                vm.saveTabAsInternal(name)
            },
            onDismiss = { showSaveAsDialog = false },
        )
    }

    if (showGoToLine && tab != null) {
        AxTextInputDialog(
            title = s.goToLine,
            label = "1 - ${tab.content.lines().size}",
            initialValue = "1",
            confirmText = s.confirm,
            cancelText = s.cancel,
            onConfirm = { str ->
                showGoToLine = false
                str.toIntOrNull()?.let { vm.goToLine(it) }
            },
            onDismiss = { showGoToLine = false },
        )
    }

    pendingCloseTab?.let { target ->
        AxConfirmDialog(
            title = s.unsavedChangesTitle,
            message = "${target.fileName}\n${s.unsavedChangesMsg}",
            confirmText = s.discard,
            cancelText = s.cancel,
            onConfirm = {
                pendingCloseTab = null
                vm.closeTab(target.id)
            },
            onDismiss = { pendingCloseTab = null },
        )
    }
}

@Composable
private fun SmallTogglePill(label: String, active: Boolean, onClick: () -> Unit) {
    val border = LocalAxColors.current.border
    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun StatusMeta(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}
