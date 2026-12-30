package com.ax.edit.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Toc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import com.ax.edit.engine.LargeDocument
import com.ax.edit.engine.SyntaxHighlighter
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxConfirmDialog
import com.ax.edit.ui.components.AxEmptyState
import com.ax.edit.ui.components.AxTextInputDialog
import com.ax.edit.ui.components.LargeFileEditorView
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.LocalAxColors
import com.ax.edit.ui.theme.LocalAxMotion
import com.ax.edit.ui.theme.editorFontFamilyByName
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun EditorScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
    onOpenPreview: () -> Unit,
    onOpenSnippets: () -> Unit,
    onOpenCommandPalette: () -> Unit = {},
) {
    val s = LocalAxStrings.current
    val extra = LocalAxColors.current
    val motion = LocalAxMotion.current
    val border = extra.border
    val haptics = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val tabs by vm.tabs.collectAsState()
    val activeTabId by vm.activeTabId.collectAsState()
    val settings by vm.settings.collectAsState()
    val undoRev by vm.undoRevision.collectAsState()
    val syncVersion by vm.editorSyncVersion.collectAsState()
    val largeDocRevisions by vm.largeDocRevisions.collectAsState()
    val pendingLargeWarning by vm.pendingLargeFileWarning.collectAsState()
    val perfSnapshot by vm.performanceSnapshot.collectAsState()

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
    var showGoToLine by remember { mutableStateOf(false) }
    var showOutline by remember { mutableStateOf(false) }
    var showNewTabDialog by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var pendingCloseTab by remember { mutableStateOf<EditorTab?>(null) }
    var largeJumpLineRequest by remember { mutableStateOf<Int?>(null) }
    var keyboardShown by remember { mutableStateOf(true) }

    val focusRequester = remember { FocusRequester() }

    BackHandler(enabled = showFindBar) {
        showFindBar = false
    }

    val canUndo = remember(tab?.id, undoRev) { tab?.let { vm.canUndo(it.id) } ?: false }
    val canRedo = remember(tab?.id, undoRev) { tab?.let { vm.canRedo(it.id) } ?: false }

    val findMatches = remember(tab?.content, findQuery, findCase, findWord, findRegex, showFindBar) {
        if (tab == null || !showFindBar || findQuery.isEmpty()) emptyList()
        else EditorOperations.findAllMatches(tab.content, findQuery, findCase, findWord, findRegex)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("editor_screen"),
    ) {
        // Editor Top Bar (uncluttered so filename is always readable on narrow phones)
        Surface(color = MaterialTheme.colorScheme.background) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                    Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                        Text(
                            text = tab?.fileName ?: s.editor,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (tab != null) {
                            Text(
                                text = if (tab.isDirty) "● ${s.unsaved}" else s.saved,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (tab.isDirty) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (tab != null) {
                        IconButton(
                            onClick = { vm.saveActiveTab() },
                            modifier = Modifier.testTag("editor_save"),
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = s.save)
                        }
                        IconButton(
                            onClick = {
                                if (tab.isDirty && tab.path != null) vm.saveActiveTab()
                                vm.preparePreviewForActiveTabOrProject()
                                onOpenPreview()
                            },
                            modifier = Modifier.testTag("editor_preview_btn"),
                        ) {
                            Icon(Icons.Outlined.Public, contentDescription = s.preview)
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
                            DropdownMenuItem(text = { Text(s.commandPalette) }, onClick = { showOverflow = false; onOpenCommandPalette() })
                            DropdownMenuItem(text = { Text(s.newFile) }, onClick = { showOverflow = false; showNewTabDialog = true })
                            if (tab != null) {
                                DropdownMenuItem(text = { Text(s.outline) }, onClick = { showOverflow = false; showOutline = true })
                                DropdownMenuItem(text = { Text(s.saveAs) }, onClick = { showOverflow = false; showSaveAsDialog = true })
                                DropdownMenuItem(text = { Text("Copy") }, onClick = { showOverflow = false; vm.copySelectionOrLine() })
                                DropdownMenuItem(text = { Text("Cut") }, onClick = { showOverflow = false; vm.cutSelectionOrLine() })
                                DropdownMenuItem(text = { Text("Paste") }, onClick = { showOverflow = false; vm.pasteFromClipboard() })
                                DropdownMenuItem(text = { Text("Select All") }, onClick = {
                                    showOverflow = false
                                    vm.selectAllActiveTab()
                                    focusRequester.requestFocus()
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
                    val tabBg by animateColorAsState(
                        targetValue = if (isActive) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface,
                        animationSpec = tween(motion.shortMs),
                        label = "tab_bg",
                    )
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .background(tabBg)
                            .clickable { vm.selectTab(t.id) },
                    ) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.Center)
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
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 160.dp),
                            )
                            IconButton(
                                onClick = {
                                    if (t.isDirty) pendingCloseTab = t else vm.closeTab(t.id)
                                },
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = s.close, modifier = Modifier.size(15.dp))
                            }
                        }
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(MaterialTheme.colorScheme.onBackground),
                            )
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
        } else if (tab.isLargeFile) {
            val largeDoc = vm.getLargeDocument(tab.id)
            val rev = largeDocRevisions[tab.id] ?: 0L
            if (largeDoc != null) {
                LargeFileEditorView(
                    doc = largeDoc,
                    docRevision = rev,
                    language = tab.activeLanguage,
                    settings = settings,
                    jumpToLineRequest = largeJumpLineRequest,
                    onJumpConsumed = { largeJumpLineRequest = null },
                    onMutated = { vm.notifyLargeDocMutated(tab.id) },
                    onSave = { vm.saveActiveTab() },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AxEmptyState(
                        icon = Icons.Outlined.Code,
                        message = "File besar perlu dibuka ulang dari File Manager setelah sesi dipulihkan.",
                        actionLabel = if (tab.path != null) "Buka Ulang" else s.close,
                        onAction = {
                            val p = tab.path
                            val n = tab.fileName
                            val src = tab.source
                            val pid = tab.projectId
                            vm.closeTab(tab.id)
                            if (p != null) vm.openFileInTab(p, n, src, pid)
                        },
                    )
                }
            }
        } else {
            val isManual = tab.manualLanguage != null
            val modeLabel = if (isManual) "MANUAL" else "AUTO"

            // Compact Language & Quick Edit Strip (always consistent with bottom status bar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(start = 10.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showLangMenu = true }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                            .testTag("language_selector_btn"),
                    ) {
                        Text(
                            text = "${tab.activeLanguage.displayName} ▾",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AxBadge(
                            text = if (isManual) {
                                s.manualSelect
                            } else {
                                "AUTO • ${if (s.code == "en") tab.detectionConfidence.label else tab.detectionConfidence.labelId}"
                            },
                        )
                    }
                    DropdownMenu(expanded = showLangMenu, onDismissRequest = { showLangMenu = false }) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = s.autoDetect,
                                    fontWeight = if (!isManual) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            onClick = { showLangMenu = false; vm.setManualLanguage(tab.id, null) },
                        )
                        CodeLanguage.entries.forEach { lang ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = lang.displayName,
                                        fontWeight = if (isManual && tab.manualLanguage == lang) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = { showLangMenu = false; vm.setManualLanguage(tab.id, lang) },
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { vm.undo(tab.id) },
                    enabled = canUndo,
                    modifier = Modifier.testTag("editor_undo"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = s.undo, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { vm.redo(tab.id) },
                    enabled = canRedo,
                    modifier = Modifier.testTag("editor_redo"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = s.redo, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { showOutline = true },
                    modifier = Modifier.testTag("editor_outline_btn"),
                ) {
                    Icon(Icons.Outlined.Toc, contentDescription = s.outline, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { showFindBar = !showFindBar },
                    modifier = Modifier.testTag("editor_find_toggle"),
                ) {
                    Icon(Icons.Outlined.FindReplace, contentDescription = s.find, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = onOpenCommandPalette,
                    modifier = Modifier.testTag("editor_palette_btn"),
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = s.commandPalette, modifier = Modifier.size(19.dp))
                }
            }
            HorizontalDivider(color = border)

            // Responsive Find & Replace Panel
            AnimatedVisibility(
                visible = showFindBar,
                enter = expandVertically(tween(motion.shortMs)) + fadeIn(tween(motion.shortMs)),
                exit = shrinkVertically(tween(motion.shortMs)) + fadeOut(tween(motion.shortMs)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        IconButton(onClick = {
                            if (findMatches.isNotEmpty()) {
                                findCursorIdx = (findCursorIdx - 1 + findMatches.size) % findMatches.size
                                val r = findMatches[findCursorIdx]
                                vm.setCursorSelection(tab.id, r.first, r.last + 1, fromExternal = true)
                            }
                        }) { Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous") }
                        IconButton(onClick = {
                            if (findMatches.isNotEmpty()) {
                                findCursorIdx = (findCursorIdx + 1) % findMatches.size
                                val r = findMatches[findCursorIdx]
                                vm.setCursorSelection(tab.id, r.first, r.last + 1, fromExternal = true)
                            }
                        }) { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next") }
                        IconButton(onClick = { showFindBar = false }) {
                            Icon(Icons.Outlined.Close, contentDescription = s.close, modifier = Modifier.size(18.dp))
                        }
                    }
                    OutlinedTextField(
                        value = replaceQuery,
                        onValueChange = { replaceQuery = it },
                        placeholder = { Text(s.replace, style = MaterialTheme.typography.labelMedium) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SmallTogglePill(s.caseSensitive, findCase) { findCase = !findCase }
                        SmallTogglePill(s.wholeWord, findWord) { findWord = !findWord }
                        SmallTogglePill(s.useRegex, findRegex) { findRegex = !findRegex }
                        SmallTogglePill(s.replaceAll, false) {
                            val (replaced, count) = EditorOperations.replaceAll(
                                tab.content, findQuery, replaceQuery, findCase, findWord, findRegex,
                            )
                            if (count > 0) {
                                vm.onEditorTextChanged(tab.id, replaced, 0, 0, pushUndo = true, fromExternal = true)
                                vm.toast("$count replaced")
                            } else {
                                vm.toast(s.noResults)
                            }
                        }
                    }
                }
            }

            // Large / Adaptive Highlight Warning
            if (tab.content.length > perfSnapshot.highlightCharBudget) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (tab.content.length > SyntaxHighlighter.MAX_HIGHLIGHT_CHARS) s.largeFileWarning
                        else "Mode Hemat Memori: syntax highlight sementara dibatasi (${perfSnapshot.highlightCharBudget / 1000}K char).",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            // Local TextFieldValue state preserves IME composition for Gboard/virtual keyboards
            var localTfv by remember(tab.id) {
                mutableStateOf(
                    TextFieldValue(
                        text = tab.content,
                        selection = TextRange(
                            tab.cursorIndex.coerceIn(0, tab.content.length),
                            tab.selectionEnd.coerceIn(0, tab.content.length),
                        ),
                    )
                )
            }

            // Sync ONLY on external actions (undo/redo/insert/format/goToLine/selectAll/findJump/rename)
            LaunchedEffect(tab.id, syncVersion) {
                val desiredStart = tab.cursorIndex.coerceIn(0, tab.content.length)
                val desiredEnd = tab.selectionEnd.coerceIn(0, tab.content.length)
                if (localTfv.text != tab.content ||
                    localTfv.selection.start != desiredStart ||
                    localTfv.selection.end != desiredEnd
                ) {
                    localTfv = TextFieldValue(
                        text = tab.content,
                        selection = TextRange(desiredStart, desiredEnd),
                        composition = null,
                    )
                }
            }

            val currentText = localTfv.text
            val currentCursor = localTfv.selection.end.coerceIn(0, currentText.length)

            val stats = remember(currentText, currentCursor) {
                EditorOperations.computeStats(currentText, currentCursor)
            }
            val matchBrackets = remember(currentText, currentCursor) {
                if (currentText.length <= SyntaxHighlighter.MAX_HIGHLIGHT_CHARS) {
                    EditorOperations.findMatchingBracket(currentText, currentCursor)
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

            // Cache base syntax highlighting separately from cursor/bracket overlays for zero jank
            val cachedBaseHighlight = remember(
                tab.id,
                currentText,
                tab.activeLanguage,
                extra.syntax,
                settings.syntaxHighlightEnabled,
                settings.showWhitespaces,
            ) {
                val displayStr = if (settings.showWhitespaces) {
                    buildString(currentText.length) {
                        for (c in currentText) {
                            when (c) {
                                ' ' -> append('·')
                                '\t' -> append('→')
                                else -> append(c)
                            }
                        }
                    }
                } else currentText
                SyntaxHighlighter.highlight(
                    text = displayStr,
                    language = tab.activeLanguage,
                    palette = extra.syntax,
                    enabled = settings.syntaxHighlightEnabled && displayStr.length <= perfSnapshot.highlightCharBudget,
                )
            }

            val activeFindQuery = if (showFindBar) findQuery else ""
            val visualTransformation = remember(
                cachedBaseHighlight,
                currentText,
                activeFindQuery,
                findCase,
                matchBrackets,
                extra.syntax,
            ) {
                VisualTransformation { _ ->
                    val transformed = if (activeFindQuery.isEmpty() && matchBrackets == null) {
                        cachedBaseHighlight
                    } else {
                        buildAnnotatedString {
                            append(cachedBaseHighlight)
                            if (activeFindQuery.isNotEmpty() && currentText.length <= SyntaxHighlighter.MAX_HIGHLIGHT_CHARS) {
                                val opts = if (findCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
                                val matches = try {
                                    Regex(Regex.escape(activeFindQuery), opts).findAll(currentText).take(200)
                                } catch (_: Exception) {
                                    emptySequence()
                                }
                                matches.forEach { m ->
                                    addStyle(
                                        SpanStyle(background = extra.syntax.searchMatchBg, fontWeight = FontWeight.Bold),
                                        m.range.first,
                                        m.range.last + 1,
                                    )
                                }
                            }
                            matchBrackets?.let { (a, b) ->
                                if (a in cachedBaseHighlight.text.indices) {
                                    addStyle(
                                        SpanStyle(background = extra.syntax.bracketMatchBg, fontWeight = FontWeight.Bold),
                                        a,
                                        a + 1,
                                    )
                                }
                                if (b in cachedBaseHighlight.text.indices) {
                                    addStyle(
                                        SpanStyle(background = extra.syntax.bracketMatchBg, fontWeight = FontWeight.Bold),
                                        b,
                                        b + 1,
                                    )
                                }
                            }
                        }
                    }
                    TransformedText(transformed, OffsetMapping.Identity)
                }
            }

            val vScroll = rememberScrollState(initial = tab.scrollY)
            val hScroll = rememberScrollState(initial = tab.scrollX)
            LaunchedEffect(tab.id, vScroll, hScroll) {
                snapshotFlow { vScroll.value to hScroll.value }
                    .distinctUntilChanged()
                    .collect { (sy, sx) ->
                        vm.updateTabScroll(tab.id, sy, sx)
                    }
            }
            var textLayoutResult by remember(tab.id) { mutableStateOf<TextLayoutResult?>(null) }
            val density = LocalDensity.current

            // Compute gutter line positions synchronized with actual TextLayoutResult (handles word wrap!)
            val logicalLineMetrics = remember(currentText, textLayoutResult) {
                val layout = textLayoutResult
                val rawLines = currentText.split('\n')
                if (layout == null) {
                    rawLines.indices.map { idx -> (idx + 1) to null }
                } else {
                    var offset = 0
                    rawLines.mapIndexed { idx, line ->
                        val safeOffset = offset.coerceIn(0, layout.layoutInput.text.length)
                        val visualStart = layout.getLineForOffset(safeOffset)
                        val endOffset = (offset + line.length).coerceIn(0, layout.layoutInput.text.length)
                        val visualEnd = layout.getLineForOffset(endOffset)
                        val heightPx = (layout.getLineBottom(visualEnd) - layout.getLineTop(visualStart)).coerceAtLeast(1f)
                        offset += line.length + 1
                        (idx + 1) to heightPx
                    }
                }
            }

            // Main Code Surface: Line Numbers + Editor + Optional Minimap
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    val viewportWidth = maxWidth
                    val viewportHeight = maxHeight
                    val gutterWidth = if (settings.lineNumbersEnabled) {
                        val digits = stats.lines.toString().length.coerceAtLeast(2)
                        (digits * 9 + 18 + if (settings.showLineEndings) 10 else 0).dp
                    } else 0.dp
                    val minCodeWidth = (viewportWidth - gutterWidth - 1.dp).coerceAtLeast(120.dp)
                    val viewportHeightPx = with(density) { viewportHeight.toPx() }
                    val viewportCodeWidthPx = with(density) { minCodeWidth.toPx() }
                    val padPx = with(density) { 10.dp.toPx() }

                    // Auto-scroll to keep cursor visible whenever cursor moves or keyboard shrinks viewport
                    LaunchedEffect(currentCursor, textLayoutResult, viewportHeightPx, viewportCodeWidthPx) {
                        val layout = textLayoutResult ?: return@LaunchedEffect
                        val safeOff = currentCursor.coerceIn(0, layout.layoutInput.text.length)
                        val rect = layout.getCursorRect(safeOff)
                        val marginY = with(density) { 36.dp.toPx() }
                        val cursorTop = rect.top + padPx
                        val cursorBottom = rect.bottom + padPx
                        val targetY = when {
                            cursorBottom + marginY > vScroll.value + viewportHeightPx ->
                                (cursorBottom + marginY - viewportHeightPx).toInt().coerceIn(0, vScroll.maxValue)
                            cursorTop - marginY < vScroll.value ->
                                (cursorTop - marginY).toInt().coerceIn(0, vScroll.maxValue)
                            else -> vScroll.value
                        }
                        if (targetY != vScroll.value) {
                            vScroll.scrollTo(targetY)
                        }
                        if (!settings.wordWrapEnabled) {
                            val marginX = with(density) { 32.dp.toPx() }
                            val cursorLeft = rect.left + padPx
                            val cursorRight = rect.right + padPx
                            val targetX = when {
                                cursorRight + marginX > hScroll.value + viewportCodeWidthPx ->
                                    (cursorRight + marginX - viewportCodeWidthPx).toInt().coerceIn(0, hScroll.maxValue)
                                cursorLeft - marginX < hScroll.value ->
                                    (cursorLeft - marginX).toInt().coerceIn(0, hScroll.maxValue)
                                else -> hScroll.value
                            }
                            if (targetX != hScroll.value) {
                                hScroll.scrollTo(targetX)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(vScroll),
                    ) {
                        if (settings.lineNumbersEnabled) {
                            Column(
                                modifier = Modifier
                                    .width(gutterWidth)
                                    .heightIn(min = viewportHeight)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.End,
                            ) {
                                logicalLineMetrics.forEach { (lineNum, heightPx) ->
                                    val isCurrent = lineNum == stats.cursorLine
                                    val heightMod = if (heightPx != null) {
                                        Modifier.height(with(density) { heightPx.toDp() })
                                    } else {
                                        Modifier
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(heightMod)
                                            .then(
                                                if (isCurrent) Modifier.background(extra.syntax.currentLineBg)
                                                else Modifier
                                            ),
                                        contentAlignment = Alignment.TopEnd,
                                    ) {
                                        Text(
                                            text = if (settings.showLineEndings) "${lineNum}↵" else "$lineNum",
                                            fontFamily = codeFont,
                                            fontSize = (settings.fontSizeSp - 1).coerceAtLeast(9).sp,
                                            lineHeight = lineHeightSp,
                                            color = if (isCurrent) MaterialTheme.colorScheme.onBackground else extra.syntax.gutterText,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .heightIn(min = viewportHeight)
                                    .background(border),
                            )
                        }

                        // Touch-anywhere editor container: guarantees BasicTextField covers full visible area
                        val tapInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = viewportHeight)
                                .clickable(
                                    interactionSource = tapInteraction,
                                    indication = null,
                                ) {
                                    focusRequester.requestFocus()
                                    keyboardController?.show()
                                }
                                .then(if (!settings.wordWrapEnabled) Modifier.horizontalScroll(hScroll) else Modifier)
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            if (currentText.isEmpty()) {
                                Text(
                                    text = s.emptyEditorHint,
                                    style = codeTextStyle.copy(color = extra.syntax.comment),
                                )
                            }
                            BasicTextField(
                                value = localTfv,
                                onValueChange = { nextVal ->
                                    val isComposing = nextVal.composition != null
                                    if (nextVal.text == localTfv.text) {
                                        localTfv = nextVal
                                        vm.setCursorSelection(tab.id, nextVal.selection.start, nextVal.selection.end)
                                    } else {
                                        val (processedText, selRange) = vm.onEditorTextChanged(
                                            tabId = tab.id,
                                            newTextRaw = nextVal.text,
                                            newCursorRaw = nextVal.selection.start,
                                            newSelEnd = nextVal.selection.end,
                                            isComposing = isComposing,
                                        )
                                        localTfv = if (processedText != nextVal.text) {
                                            TextFieldValue(
                                                text = processedText,
                                                selection = TextRange(selRange.first, selRange.last),
                                                composition = null,
                                            )
                                        } else {
                                            nextVal
                                        }
                                    }
                                },
                                textStyle = codeTextStyle,
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
                                visualTransformation = visualTransformation,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.None,
                                    autoCorrectEnabled = false,
                                    keyboardType = KeyboardType.Text,
                                ),
                                onTextLayout = { result -> textLayoutResult = result },
                                modifier = Modifier
                                    .widthIn(min = (minCodeWidth - 20.dp).coerceAtLeast(100.dp))
                                    .then(if (settings.wordWrapEnabled) Modifier.fillMaxWidth() else Modifier)
                                    .heightIn(min = (viewportHeight - 20.dp).coerceAtLeast(120.dp))
                                    .focusRequester(focusRequester)
                                    .testTag("editor_text_field"),
                            )
                        }
                    }
                }

                // Optional Minimalist Monochrome Minimap
                if (settings.showMinimap) {
                    val lineList = remember(currentText) { currentText.lines() }
                    val fg = extra.syntax.variable
                    val bg = MaterialTheme.colorScheme.surface
                    val curColor = MaterialTheme.colorScheme.onBackground
                    Canvas(
                        modifier = Modifier
                            .width(38.dp)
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

            // Scrollable Coding Toolbar (navigation keys + language snippets + symbols)
            HorizontalDivider(color = border)
            val keys = remember(tab.activeLanguage) { EditorOperations.codingToolbarKeys(tab.activeLanguage) }
            val navKeys = remember { setOf("←", "→", "↑", "↓", "Home", "End") }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        if (keyboardShown) {
                            keyboardController?.hide()
                            keyboardShown = false
                        } else {
                            focusRequester.requestFocus()
                            keyboardController?.show()
                            keyboardShown = true
                        }
                    },
                    modifier = Modifier.testTag("toolbar_keyboard_toggle"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardHide,
                        contentDescription = if (keyboardShown) "Sembunyikan keyboard" else "Tampilkan keyboard",
                        modifier = Modifier.size(18.dp),
                    )
                }
                keys.forEach { key ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .widthIn(min = 38.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, border, RoundedCornerShape(6.dp))
                            .clickable {
                                if (settings.hapticFeedback) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (key in navKeys) {
                                    vm.moveCursorOnActiveTab(key)
                                } else {
                                    vm.insertAtCursor(key)
                                }
                                scope.launch { focusRequester.requestFocus() }
                            }
                            .padding(horizontal = 10.dp),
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

            // Status Bar (100% synced with Header Language!)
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
                StatusMeta("${tab.activeLanguage.displayName} ($modeLabel)")
                StatusMeta("${stats.lines} L")
                StatusMeta("${stats.words} W")
                StatusMeta("${stats.characters} C")
                StatusMeta(tab.encoding)
                StatusMeta(stats.lineEnding)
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
        val maxLine = if (tab.isLargeFile) tab.largeLineCount.coerceAtLeast(1) else tab.content.lines().size
        AxTextInputDialog(
            title = s.goToLine,
            label = "1 - $maxLine",
            initialValue = "1",
            confirmText = s.confirm,
            cancelText = s.cancel,
            onConfirm = { str ->
                showGoToLine = false
                str.toIntOrNull()?.let { targetLine ->
                    if (tab.isLargeFile) {
                        largeJumpLineRequest = targetLine
                    } else {
                        vm.goToLine(targetLine)
                        focusRequester.requestFocus()
                    }
                }
            },
            onDismiss = { showGoToLine = false },
        )
    }

    if (showOutline && tab != null) {
        val outlineItems = remember(tab.content, tab.activeLanguage) {
            EditorOperations.computeOutline(tab.content, tab.activeLanguage)
        }
        AlertDialog(
            onDismissRequest = { showOutline = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("${s.outline} — ${tab.activeLanguage.displayName}") },
            text = {
                if (outlineItems.isEmpty()) {
                    Text(
                        "Tidak ada simbol/heading terdeteksi di dokumen ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        outlineItems.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        showOutline = false
                                        vm.goToLine(item.line)
                                        focusRequester.requestFocus()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AxBadge(text = item.kind)
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "L${item.line}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOutline = false }) { Text(s.close) }
            },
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

    pendingLargeWarning?.let { pending ->
        AlertDialog(
            onDismissRequest = { vm.dismissLargeFileWarning() },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Mode File Besar") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(pending.fileName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Ukuran: ${LargeDocument.formatBytes(pending.inspection.byteSize)} • " +
                            "Estimasi baris: ~${pending.inspection.estimatedLines}\n" +
                            "Alasan: ${pending.inspection.reason}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    pending.inspection.memoryWarning?.let { warn ->
                        Text(
                            warn,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.confirmOpenLargeFile(pending) },
                    modifier = Modifier.testTag("confirm_large_file_open"),
                ) {
                    Text("Buka Mode File Besar")
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissLargeFileWarning() }) {
                    Text(s.cancel)
                }
            },
        )
    }
}

@Composable
private fun SmallTogglePill(label: String, active: Boolean, onClick: () -> Unit) {
    val border = LocalAxColors.current.border
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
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
