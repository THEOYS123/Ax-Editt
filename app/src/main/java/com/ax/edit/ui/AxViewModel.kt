package com.ax.edit.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ax.edit.data.CodeLanguage
import com.ax.edit.data.DetectionConfidence
import com.ax.edit.data.EditorTab
import com.ax.edit.data.FavoriteFolder
import com.ax.edit.data.FileBrowserEntry
import com.ax.edit.data.FileRecord
import com.ax.edit.data.FileSortMode
import com.ax.edit.data.FileSource
import com.ax.edit.data.GlobalSearchMatch
import com.ax.edit.data.LivePreviewMode
import com.ax.edit.data.PreviewServerState
import com.ax.edit.data.ProjectRecord
import com.ax.edit.data.ProjectTemplate
import com.ax.edit.data.SnippetItem
import com.ax.edit.data.AxSettings
import com.ax.edit.data.WorkspaceRepository
import com.ax.edit.engine.EditorOperations
import com.ax.edit.engine.FileInspection
import com.ax.edit.engine.LanguageDetector
import com.ax.edit.engine.LargeDocument
import com.ax.edit.engine.PerformanceController
import com.ax.edit.engine.PerformanceSnapshot
import com.ax.edit.engine.TextSnapshot
import com.ax.edit.engine.UndoRedoStack
import android.provider.DocumentsContract
import com.ax.edit.server.FilesystemPreviewResolver
import com.ax.edit.server.LocalhostServer
import com.ax.edit.server.PreviewPathUtils
import com.ax.edit.server.SafTreePreviewResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

sealed class AppStartGate {
    data object Loading : AppStartGate()
    data object ShowWelcome : AppStartGate()
    data object Ready : AppStartGate()
}

data class PendingLargeOpen(
    val path: String,
    val fileName: String,
    val source: FileSource,
    val projectId: String? = null,
    val jumpLine: Int? = null,
    val inspection: FileInspection,
)

data class ProjectStats(
    val fileCount: Int,
    val folderCount: Int,
    val totalBytes: Long,
    val topExtensions: List<Pair<String, Int>>,
)

data class FileBrowserState(
    val currentPath: String,
    val source: FileSource,
    val treeRootUri: String? = null,
    val breadcrumbs: List<Pair<String, String>> = emptyList(),
    val entries: List<FileBrowserEntry> = emptyList(),
    val searchQuery: String = "",
    val extensionFilter: String = "ALL",
    val sortMode: FileSortMode = FileSortMode.NAME,
    val selectedPaths: Set<String> = emptySet(),
    val isMultiSelect: Boolean = false,
)

class AxViewModel(application: Application) : AndroidViewModel(application) {

    val repo = WorkspaceRepository(application)
    val prefs = com.ax.edit.data.PreferencesStore(application)
    val performance = PerformanceController(application)
    private val server = LocalhostServer()

    private val _startGate = MutableStateFlow<AppStartGate>(AppStartGate.ShowWelcome)
    val startGate: StateFlow<AppStartGate> = _startGate.asStateFlow()

    private val _settings = MutableStateFlow(AxSettings())
    val settings: StateFlow<AxSettings> = _settings.asStateFlow()

    private val _recents = MutableStateFlow<List<FileRecord>>(emptyList())
    val recents: StateFlow<List<FileRecord>> = _recents.asStateFlow()

    private val _projects = MutableStateFlow<List<ProjectRecord>>(emptyList())
    val projects: StateFlow<List<ProjectRecord>> = _projects.asStateFlow()

    private val _snippets = MutableStateFlow<List<SnippetItem>>(emptyList())
    val snippets: StateFlow<List<SnippetItem>> = _snippets.asStateFlow()

    private val _favoriteFolders = MutableStateFlow<List<FavoriteFolder>>(emptyList())
    val favoriteFolders: StateFlow<List<FavoriteFolder>> = _favoriteFolders.asStateFlow()

    private val _tabs = MutableStateFlow<List<EditorTab>>(emptyList())
    val tabs: StateFlow<List<EditorTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow<String?>(null)
    val activeTabId: StateFlow<String?> = _activeTabId.asStateFlow()

    private val _lastSaveStatus = MutableStateFlow("Siap")
    val lastSaveStatus: StateFlow<String> = _lastSaveStatus.asStateFlow()

    private val _serverState = MutableStateFlow<PreviewServerState>(PreviewServerState.Stopped)
    val serverState: StateFlow<PreviewServerState> = _serverState.asStateFlow()

    private val _previewReloadSignal = MutableStateFlow(0L)
    val previewReloadSignal: StateFlow<Long> = _previewReloadSignal.asStateFlow()

    private val _previewHtmlFiles = MutableStateFlow<List<String>>(emptyList())
    val previewHtmlFiles: StateFlow<List<String>> = _previewHtmlFiles.asStateFlow()

    private val _previewProjectRoot = MutableStateFlow<String?>(null)
    val previewProjectRoot: StateFlow<String?> = _previewProjectRoot.asStateFlow()

    private val _previewSource = MutableStateFlow(FileSource.INTERNAL)
    val previewSource: StateFlow<FileSource> = _previewSource.asStateFlow()

    private val _previewRootName = MutableStateFlow("")
    val previewRootName: StateFlow<String> = _previewRootName.asStateFlow()

    private val previewRequestSeq = AtomicInteger(0)

    private val _fileBrowser = MutableStateFlow(
        FileBrowserState(
            currentPath = repo.workspaceRoot.absolutePath,
            source = FileSource.INTERNAL,
            breadcrumbs = listOf("Workspace" to repo.workspaceRoot.absolutePath),
        )
    )
    val fileBrowser: StateFlow<FileBrowserState> = _fileBrowser.asStateFlow()

    private val _globalSearchResults = MutableStateFlow<List<GlobalSearchMatch>>(emptyList())
    val globalSearchResults: StateFlow<List<GlobalSearchMatch>> = _globalSearchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _pendingNavRoute = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val pendingNavRoute: SharedFlow<String> = _pendingNavRoute.asSharedFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _undoRevision = MutableStateFlow(0)
    val undoRevision: StateFlow<Int> = _undoRevision.asStateFlow()

    /** Incremented only when tab text or cursor changes externally (undo/redo/insert/find/goToLine/format). */
    private val _editorSyncVersion = MutableStateFlow(0L)
    val editorSyncVersion: StateFlow<Long> = _editorSyncVersion.asStateFlow()

    val performanceSnapshot: StateFlow<PerformanceSnapshot> = performance.snapshot

    private val _largeDocRevisions = MutableStateFlow<Map<String, Long>>(emptyMap())
    val largeDocRevisions: StateFlow<Map<String, Long>> = _largeDocRevisions.asStateFlow()

    private val _pendingLargeFileWarning = MutableStateFlow<PendingLargeOpen?>(null)
    val pendingLargeFileWarning: StateFlow<PendingLargeOpen?> = _pendingLargeFileWarning.asStateFlow()

    private val largeDocs = mutableMapOf<String, LargeDocument>()
    private val undoStacks = mutableMapOf<String, UndoRedoStack>()
    private var autosaveJob: Job? = null
    private var draftJob: Job? = null
    private var previewDebounceJob: Job? = null
    private var welcomeCompletedOnce = false

    val activeTab: EditorTab?
        get() {
            val id = _activeTabId.value ?: return _tabs.value.firstOrNull()
            return _tabs.value.firstOrNull { it.id == id } ?: _tabs.value.firstOrNull()
        }

    init {
        viewModelScope.launch {
            // Collect live settings
            launch {
                prefs.settingsFlow.collect { s ->
                    _settings.value = s
                }
            }
            // Load persisted settings without suppressing Welcome screen on fresh launches
            val initial = prefs.settingsFlow.first()
            _settings.value = initial
            _startGate.value = if (!welcomeCompletedOnce) {
                AppStartGate.ShowWelcome
            } else {
                AppStartGate.Ready
            }

            // Load persisted workspace data off main thread
            withContext(Dispatchers.IO) {
                val rec = repo.loadRecents()
                val proj = repo.loadProjects()
                val snip = repo.loadSnippets()
                val favs = repo.loadFavoriteFolders()
                val entries = repo.listInternalEntries(repo.workspaceRoot)
                _recents.value = rec
                _projects.value = proj
                _snippets.value = snip
                _favoriteFolders.value = favs
                _fileBrowser.update { it.copy(entries = entries) }

                if (initial.restorePreviousSession) {
                    val (restoredTabs, activeId) = repo.loadSessionTabs()
                    if (restoredTabs.isNotEmpty()) {
                        val enriched = restoredTabs.map { t ->
                            val det = LanguageDetector.detect(t.fileName, t.content)
                            t.copy(
                                detectedLanguage = det.language,
                                detectionConfidence = det.confidence,
                            )
                        }
                        _tabs.value = enriched
                        _activeTabId.value = activeId ?: enriched.first().id
                        _editorSyncVersion.update { it + 1 }
                    }
                }
                if (_previewProjectRoot.value == null && proj.isNotEmpty()) {
                    _previewProjectRoot.value = proj.first().rootPath
                    _previewHtmlFiles.value = repo.listHtmlFiles(File(proj.first().rootPath))
                }
            }
        }
    }

    fun onWelcomeFinished() {
        if (welcomeCompletedOnce) return
        welcomeCompletedOnce = true
        _startGate.value = AppStartGate.Ready
    }

    fun updateSettings(transform: (AxSettings) -> AxSettings) {
        viewModelScope.launch {
            prefs.update(transform)
            refreshPerformanceTelemetry()
        }
    }

    fun toast(msg: String) {
        _messages.tryEmit(msg)
    }

    fun getLargeDocument(tabId: String): LargeDocument? = largeDocs[tabId]

    fun notifyLargeDocMutated(tabId: String) {
        val doc = largeDocs[tabId] ?: return
        _largeDocRevisions.update { it + (tabId to doc.revision) }
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    it.copy(
                        largeByteSize = doc.byteSize,
                        largeLineCount = doc.lineCount,
                        largeIsDirty = doc.isDirty,
                    )
                } else it
            }
        }
    }

    fun dismissLargeFileWarning() {
        _pendingLargeFileWarning.value = null
    }

    fun confirmOpenLargeFile(pending: PendingLargeOpen) {
        _pendingLargeFileWarning.value = null
        openAsLargeTab(
            path = pending.path,
            fileName = pending.fileName,
            source = pending.source,
            projectId = pending.projectId,
        )
    }

    fun refreshPerformanceTelemetry() {
        val hasLarge = _tabs.value.any { it.isLargeFile }
        performance.refresh(
            autoHighPerfEnabled = _settings.value.autoHighPerformanceEnabled,
            largeFileActive = hasLarge,
            openTabs = _tabs.value.size,
        )
    }

    fun updateTabScroll(tabId: String, scrollY: Int, scrollX: Int) {
        _tabs.update { list ->
            list.map {
                if (it.id == tabId && (it.scrollY != scrollY || it.scrollX != scrollX)) {
                    it.copy(scrollY = scrollY, scrollX = scrollX)
                } else it
            }
        }
    }

    fun computeProjectStats(project: ProjectRecord): ProjectStats {
        if (project.source != FileSource.INTERNAL) {
            return ProjectStats(project.fileCount, 0, 0L, emptyList())
        }
        val root = File(project.rootPath)
        if (!root.exists() || !root.isDirectory) {
            return ProjectStats(0, 0, 0L, emptyList())
        }
        var files = 0
        var folders = 0
        var bytes = 0L
        val extCounts = mutableMapOf<String, Int>()
        root.walkTopDown().forEach { f ->
            if (f == root) return@forEach
            if (f.isDirectory) {
                folders++
            } else {
                files++
                bytes += f.length()
                val ext = f.extension.lowercase().ifBlank { "other" }
                extCounts[ext] = (extCounts[ext] ?: 0) + 1
            }
        }
        val top = extCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value }
        return ProjectStats(files, folders, bytes, top)
    }

    // ---- Tabs & Editor ----
    fun createNewScratchTab(fileName: String = "untitled.html", initialContent: String = "") {
        val det = LanguageDetector.detect(fileName, initialContent)
        val tab = EditorTab(
            fileName = fileName,
            path = null,
            source = FileSource.INTERNAL,
            content = initialContent,
            savedContent = "",
            encoding = _settings.value.defaultEncoding,
            detectedLanguage = det.language,
            detectionConfidence = det.confidence,
        )
        _tabs.update { it + tab }
        _activeTabId.value = tab.id
        undoStacks[tab.id] = UndoRedoStack()
        persistSessionAsync()
        _pendingNavRoute.tryEmit("editor")
    }

    fun createNewFileInWorkspace(fileName: String, initialContent: String = "", parentDir: File = repo.scratchRoot) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = repo.createNewInternalFile(fileName, parentDir, initialContent)
            addOrUpdateRecent(
                FileRecord(
                    name = file.name,
                    path = file.absolutePath,
                    source = FileSource.INTERNAL,
                    sizeBytes = file.length(),
                    lastModified = file.lastModified(),
                    encoding = _settings.value.defaultEncoding,
                )
            )
            refreshFileBrowser()
            withContext(Dispatchers.Main) {
                openFileInTab(file.absolutePath, file.name, FileSource.INTERNAL, null)
            }
        }
    }

    fun openFileInTab(path: String, fileName: String, source: FileSource, projectId: String? = null, jumpLine: Int? = null) {
        val existing = _tabs.value.firstOrNull { it.path == path }
        if (existing != null) {
            _activeTabId.value = existing.id
            if (jumpLine != null) goToLine(jumpLine)
            _pendingNavRoute.tryEmit("editor")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val encoding = _settings.value.defaultEncoding
            val thresholdBytes = _settings.value.largeFileThresholdKb.toLong() * 1024L
            val inspection = if (source == FileSource.INTERNAL) {
                LargeDocument.inspectFile(File(path), encoding, thresholdBytes)
            } else {
                val uri = Uri.parse(path)
                val size = runCatching {
                    getApplication<Application>().contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
                }.getOrDefault(0L).coerceAtLeast(0L)
                LargeDocument.inspectStream(
                    byteSize = size,
                    streamProvider = { runCatching { getApplication<Application>().contentResolver.openInputStream(uri) }.getOrNull() },
                    encoding = encoding,
                    largeThresholdBytes = thresholdBytes,
                )
            }
            if (inspection.isVeryLargeFile || inspection.memoryWarning != null) {
                withContext(Dispatchers.Main) {
                    _pendingLargeFileWarning.value = PendingLargeOpen(
                        path = path,
                        fileName = fileName,
                        source = source,
                        projectId = projectId,
                        jumpLine = jumpLine,
                        inspection = inspection,
                    )
                }
                return@launch
            }
            if (inspection.isLargeFile) {
                openAsLargeTab(path, fileName, source, projectId)
                return@launch
            }

            val content = repo.readFileText(path, source, encoding).getOrElse { err ->
                toast("Gagal membuka file: ${err.message}")
                return@launch
            }
            val det = LanguageDetector.detect(fileName, content)
            val cursor = if (jumpLine != null) EditorOperations.lineStartOffset(content, jumpLine) else 0
            val tab = EditorTab(
                fileName = fileName,
                path = path,
                source = source,
                content = content,
                savedContent = content,
                encoding = encoding,
                cursorIndex = cursor,
                selectionEnd = cursor,
                detectedLanguage = det.language,
                detectionConfidence = det.confidence,
                lastSavedAt = System.currentTimeMillis(),
                projectId = projectId,
            )
            withContext(Dispatchers.Main) {
                _tabs.update { it + tab }
                _activeTabId.value = tab.id
                undoStacks[tab.id] = UndoRedoStack()
                _pendingNavRoute.tryEmit("editor")
                refreshPerformanceTelemetry()
            }
            addOrUpdateRecent(
                FileRecord(
                    name = fileName,
                    path = path,
                    source = source,
                    sizeBytes = content.toByteArray().size.toLong(),
                    lastModified = System.currentTimeMillis(),
                    encoding = encoding,
                    projectId = projectId,
                )
            )
            persistSessionAsync()
        }
    }

    private fun openAsLargeTab(
        path: String,
        fileName: String,
        source: FileSource,
        projectId: String? = null,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            performance.beginBackgroundTask()
            refreshPerformanceTelemetry()
            val encoding = _settings.value.defaultEncoding
            val docResult = try {
                if (source == FileSource.INTERNAL) {
                    LargeDocument.loadFromFile(File(path), encoding)
                } else {
                    val uri = Uri.parse(path)
                    val expected = runCatching {
                        getApplication<Application>().contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
                    }.getOrDefault(0L).coerceAtLeast(0L)
                    runCatching {
                        val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                            ?: error("Tidak dapat membuka file SAF")
                        stream.use { LargeDocument.loadFromStream(it, path, encoding, expectedBytes = expected) }
                    }
                }
            } finally {
                performance.endBackgroundTask()
            }
            val doc = docResult.getOrElse { err ->
                refreshPerformanceTelemetry()
                toast("Gagal membuka file besar: ${err.message}")
                return@launch
            }
            val sample = buildString {
                for (i in 0 until minOf(doc.lineCount, 40)) {
                    append(doc.getLine(i).take(300))
                    append('\n')
                }
            }
            val det = LanguageDetector.detect(fileName, sample)
            val tab = EditorTab(
                fileName = fileName,
                path = path,
                source = source,
                content = "",
                savedContent = "",
                encoding = encoding,
                detectedLanguage = det.language,
                detectionConfidence = det.confidence,
                lastSavedAt = System.currentTimeMillis(),
                projectId = projectId,
                isLargeFile = true,
                largeByteSize = doc.byteSize,
                largeLineCount = doc.lineCount,
                largeIsDirty = false,
            )
            withContext(Dispatchers.Main) {
                largeDocs[tab.id] = doc
                _largeDocRevisions.update { it + (tab.id to doc.revision) }
                _tabs.update { it + tab }
                _activeTabId.value = tab.id
                _pendingNavRoute.tryEmit("editor")
                refreshPerformanceTelemetry()
                if (doc.isTruncated && doc.truncationNotice != null) {
                    toast(doc.truncationNotice)
                } else {
                    toast("Mode File Besar aktif (${LargeDocument.formatBytes(doc.byteSize)}, ${doc.lineCount} baris)")
                }
            }
            addOrUpdateRecent(
                FileRecord(
                    name = fileName,
                    path = path,
                    source = source,
                    sizeBytes = doc.byteSize,
                    lastModified = System.currentTimeMillis(),
                    encoding = encoding,
                    projectId = projectId,
                )
            )
            persistSessionAsync()
        }
    }

    fun openSafDocument(uri: Uri) {
        repo.takePersistablePermission(uri, write = true)
        val name = repo.getDisplayNameForUri(uri)
        openFileInTab(uri.toString(), name, FileSource.SAF)
    }

    fun openSafFolder(uri: Uri) {
        repo.takePersistablePermission(uri, write = true)
        val treeUriStr = uri.toString()
        val name = repo.getDisplayNameForUri(uri).ifBlank { "External Folder" }
        _pendingNavRoute.tryEmit("files")
        viewModelScope.launch(Dispatchers.IO) {
            val entries = repo.listSafTreeEntries(treeUriStr)
            val htmls = runCatching {
                SafTreePreviewResolver(getApplication(), uri, name).listHtmlFiles()
            }.getOrDefault(emptyList())
            _fileBrowser.value = FileBrowserState(
                currentPath = treeUriStr,
                source = FileSource.SAF,
                treeRootUri = treeUriStr,
                breadcrumbs = listOf(name to treeUriStr),
                entries = entries,
            )
            if (htmls.isNotEmpty()) {
                _previewProjectRoot.value = treeUriStr
                _previewSource.value = FileSource.SAF
                _previewRootName.value = name
                _previewHtmlFiles.value = htmls
            }
        }
    }

    fun selectTab(tabId: String) {
        _activeTabId.value = tabId
        _undoRevision.update { it + 1 }
        persistSessionAsync()
    }

    fun closeTab(tabId: String) {
        val current = _tabs.value
        val idx = current.indexOfFirst { it.id == tabId }
        if (idx == -1) return
        val next = current.filterNot { it.id == tabId }
        undoStacks.remove(tabId)
        largeDocs.remove(tabId)
        _largeDocRevisions.update { it - tabId }
        repo.clearDraft(tabId)
        _tabs.value = next
        if (_activeTabId.value == tabId) {
            _activeTabId.value = next.getOrNull((idx - 1).coerceAtLeast(0))?.id
        }
        refreshPerformanceTelemetry()
        persistSessionAsync()
    }

    fun closeOtherTabs(keepTabId: String) {
        val keep = _tabs.value.firstOrNull { it.id == keepTabId } ?: return
        _tabs.value.filter { it.id != keepTabId }.forEach {
            undoStacks.remove(it.id)
            largeDocs.remove(it.id)
            repo.clearDraft(it.id)
        }
        _largeDocRevisions.update { map -> map.filterKeys { it == keepTabId } }
        _tabs.value = listOf(keep)
        _activeTabId.value = keep.id
        refreshPerformanceTelemetry()
        persistSessionAsync()
    }

    fun closeAllTabs() {
        _tabs.value.forEach { repo.clearDraft(it.id) }
        undoStacks.clear()
        largeDocs.clear()
        _largeDocRevisions.value = emptyMap()
        _tabs.value = emptyList()
        _activeTabId.value = null
        refreshPerformanceTelemetry()
        persistSessionAsync()
    }

    fun onEditorTextChanged(
        tabId: String,
        newTextRaw: String,
        newCursorRaw: Int,
        newSelEnd: Int,
        pushUndo: Boolean = true,
        isComposing: Boolean = false,
        fromExternal: Boolean = false,
    ): Pair<String, IntRange> {
        val tab = _tabs.value.firstOrNull { it.id == tabId }
            ?: return newTextRaw to (newCursorRaw..newSelEnd)
        val s = _settings.value
        val tabUnit = if (s.useSpacesForTab) " ".repeat(s.tabSize) else "\t"

        val shouldSmartType = !isComposing && !fromExternal &&
            newTextRaw != tab.content && newCursorRaw == newSelEnd
        val (processedText, processedCursor) = if (shouldSmartType) {
            EditorOperations.handleSmartTyping(
                oldText = tab.content,
                newText = newTextRaw,
                newCursor = newCursorRaw,
                autoBrackets = s.autoBracketsEnabled,
                autoIndent = s.autoIndentEnabled,
                tabUnit = tabUnit,
            )
        } else {
            newTextRaw to newCursorRaw
        }

        val safeCursor = processedCursor.coerceIn(0, processedText.length)
        val safeEnd = if (processedText != newTextRaw) safeCursor else newSelEnd.coerceIn(0, processedText.length)

        if (pushUndo && processedText != tab.content) {
            val stack = undoStacks.getOrPut(tabId) { UndoRedoStack() }
            stack.push(TextSnapshot(tab.content, tab.cursorIndex))
            _undoRevision.update { it + 1 }
        }

        // Only auto-detect from content when no strong file extension is present
        val hasWeakExt = tab.extension.isEmpty() || tab.extension in setOf("txt", "log", "conf")
        val reDetect = processedText != tab.content && tab.manualLanguage == null && hasWeakExt
        val det = if (reDetect) LanguageDetector.detect(tab.fileName, processedText) else null

        _tabs.update { list ->
            list.map {
                if (it.id != tabId) it
                else it.copy(
                    content = processedText,
                    cursorIndex = safeCursor,
                    selectionEnd = safeEnd,
                    detectedLanguage = det?.language ?: it.detectedLanguage,
                    detectionConfidence = det?.confidence ?: it.detectionConfidence,
                )
            }
        }

        if (fromExternal || processedText != newTextRaw) {
            _editorSyncVersion.update { it + 1 }
        }

        if (processedText != tab.content) {
            if (s.autosaveEnabled) scheduleAutosave(tabId)
            else scheduleDraftSave(tabId)

            if (s.previewMode == LivePreviewMode.AUTO && server.isRunning) {
                schedulePreviewReload()
            }
        }
        return processedText to (safeCursor..safeEnd)
    }

    fun setCursorSelection(tabId: String, start: Int, end: Int, fromExternal: Boolean = false) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val s = start.coerceIn(0, tab.content.length)
        val e = end.coerceIn(0, tab.content.length)
        if (tab.cursorIndex == s && tab.selectionEnd == e) return
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(cursorIndex = s, selectionEnd = e) else it }
        }
        if (fromExternal) _editorSyncVersion.update { it + 1 }
    }

    fun moveCursorOnActiveTab(direction: String) {
        val tab = activeTab ?: return
        val next = EditorOperations.moveCursor(tab.content, tab.selectionEnd, direction)
        setCursorSelection(tab.id, next, next, fromExternal = true)
    }

    private fun scheduleDraftSave(tabId: String) {
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            delay(400)
            val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return@launch
            if (tab.isDirty) {
                withContext(Dispatchers.IO) { repo.saveDraft(tabId, tab.content) }
                _lastSaveStatus.value = "Draft"
            }
        }
    }

    private fun scheduleAutosave(tabId: String) {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(1200)
            val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return@launch
            if (tab.path != null && tab.isDirty) {
                saveTabInternal(tab, silent = true)
            } else if (tab.isDirty) {
                withContext(Dispatchers.IO) { repo.saveDraft(tabId, tab.content) }
                _lastSaveStatus.value = "Draft"
            }
        }
    }

    fun flushPendingSaves() {
        val snapshotTabs = _tabs.value
        val active = _activeTabId.value
        autosaveJob?.cancel()
        draftJob?.cancel()
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveSessionTabs(snapshotTabs, active)
            snapshotTabs.forEach { tab ->
                if (tab.path != null && tab.isDirty && _settings.value.autosaveEnabled) {
                    repo.writeFileText(tab.path, tab.source, tab.content, tab.encoding)
                }
            }
        }
    }

    private fun schedulePreviewReload() {
        previewDebounceJob?.cancel()
        previewDebounceJob = viewModelScope.launch {
            delay(700)
            _previewReloadSignal.update { it + 1 }
        }
    }

    fun canUndo(tabId: String): Boolean = undoStacks[tabId]?.canUndo() == true
    fun canRedo(tabId: String): Boolean = undoStacks[tabId]?.canRedo() == true

    fun undo(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val prev = undoStacks[tabId]?.undo(TextSnapshot(tab.content, tab.cursorIndex)) ?: return
        _undoRevision.update { it + 1 }
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) it.copy(content = prev.text, cursorIndex = prev.cursor, selectionEnd = prev.cursor) else it
            }
        }
        _editorSyncVersion.update { it + 1 }
        if (_settings.value.autosaveEnabled) scheduleAutosave(tabId) else scheduleDraftSave(tabId)
    }

    fun redo(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val next = undoStacks[tabId]?.redo(TextSnapshot(tab.content, tab.cursorIndex)) ?: return
        _undoRevision.update { it + 1 }
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) it.copy(content = next.text, cursorIndex = next.cursor, selectionEnd = next.cursor) else it
            }
        }
        _editorSyncVersion.update { it + 1 }
        if (_settings.value.autosaveEnabled) scheduleAutosave(tabId) else scheduleDraftSave(tabId)
    }

    fun insertAtCursor(textToInsert: String) {
        val tab = activeTab ?: return
        val start = minOf(tab.cursorIndex, tab.selectionEnd).coerceIn(0, tab.content.length)
        val end = maxOf(tab.cursorIndex, tab.selectionEnd).coerceIn(start, tab.content.length)
        val actual = if (textToInsert == "Tab") {
            if (_settings.value.useSpacesForTab) " ".repeat(_settings.value.tabSize) else "\t"
        } else textToInsert
        val updated = tab.content.replaceRange(start, end, actual)
        val nextCursor = start + actual.length
        onEditorTextChanged(tab.id, updated, nextCursor, nextCursor, pushUndo = true, fromExternal = true)
    }

    fun copySelectionOrLine() {
        val tab = activeTab ?: return
        val start = minOf(tab.cursorIndex, tab.selectionEnd).coerceIn(0, tab.content.length)
        val end = maxOf(tab.cursorIndex, tab.selectionEnd).coerceIn(start, tab.content.length)
        val text = if (end > start) {
            tab.content.substring(start, end)
        } else {
            val ls = tab.content.lastIndexOf('\n', (start - 1).coerceAtLeast(0)).let { if (start == 0 || it == -1) 0 else it + 1 }
            val le = tab.content.indexOf('\n', start).let { if (it == -1) tab.content.length else it }
            tab.content.substring(ls, le)
        }
        if (text.isNotEmpty()) {
            copyText("Ax-Edit", text)
        }
    }

    fun cutSelectionOrLine() {
        val tab = activeTab ?: return
        val start = minOf(tab.cursorIndex, tab.selectionEnd).coerceIn(0, tab.content.length)
        val end = maxOf(tab.cursorIndex, tab.selectionEnd).coerceIn(start, tab.content.length)
        if (end > start) {
            val selected = tab.content.substring(start, end)
            val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Ax-Edit", selected))
            val updated = tab.content.removeRange(start, end)
            onEditorTextChanged(tab.id, updated, start, start, pushUndo = true, fromExternal = true)
            toast("Dipotong ke clipboard")
        } else if (tab.content.isNotEmpty()) {
            val ls = tab.content.lastIndexOf('\n', (start - 1).coerceAtLeast(0)).let { if (start == 0 || it == -1) 0 else it + 1 }
            val le = tab.content.indexOf('\n', start).let { if (it == -1) tab.content.length else it }
            val line = tab.content.substring(ls, le)
            val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Ax-Edit", line))
            val (updated, cur) = EditorOperations.deleteCurrentLine(tab.content, start)
            onEditorTextChanged(tab.id, updated, cur, cur, pushUndo = true, fromExternal = true)
            toast("Baris dipotong ke clipboard")
        }
    }

    fun pasteFromClipboard() {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        val text = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(getApplication()).toString()
        } else ""
        if (text.isNotEmpty()) {
            insertAtCursor(text)
        } else {
            toast("Clipboard kosong")
        }
    }

    fun selectAllActiveTab() {
        val tab = activeTab ?: return
        setCursorSelection(tab.id, 0, tab.content.length, fromExternal = true)
    }

    fun setManualLanguage(tabId: String, language: CodeLanguage?) {
        _tabs.update { list ->
            list.map {
                if (it.id != tabId) it
                else if (language == null) {
                    val det = LanguageDetector.detect(it.fileName, it.content)
                    it.copy(manualLanguage = null, detectedLanguage = det.language, detectionConfidence = det.confidence)
                } else {
                    it.copy(manualLanguage = language)
                }
            }
        }
        persistSessionAsync()
    }

    fun setTabEncoding(tabId: String, encoding: String) {
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(encoding = encoding) else it }
        }
        persistSessionAsync()
        toast("Encoding: $encoding")
    }

    fun goToLine(lineNumber: Int) {
        val tab = activeTab ?: return
        val offset = EditorOperations.lineStartOffset(tab.content, lineNumber)
        setCursorSelection(tab.id, offset, offset, fromExternal = true)
    }

    fun applyTransformOnActiveTab(transform: (EditorTab) -> Pair<String, Int>) {
        val tab = activeTab ?: return
        val (newText, newCursor) = transform(tab)
        if (newText != tab.content) {
            onEditorTextChanged(tab.id, newText, newCursor, newCursor, pushUndo = true, fromExternal = true)
        }
    }

    fun saveActiveTab() {
        val tab = activeTab ?: return
        if (tab.isLargeFile) {
            saveLargeDocument(tab.id)
            return
        }
        if (tab.path == null) {
            viewModelScope.launch(Dispatchers.IO) {
                val f = repo.createNewInternalFile(tab.fileName, repo.scratchRoot, tab.content)
                val det = LanguageDetector.detect(f.name, tab.content)
                withContext(Dispatchers.Main) {
                    _tabs.update { list ->
                        list.map {
                            if (it.id == tab.id) it.copy(
                                path = f.absolutePath,
                                source = FileSource.INTERNAL,
                                savedContent = it.content,
                                detectedLanguage = det.language,
                                detectionConfidence = det.confidence,
                                lastSavedAt = System.currentTimeMillis(),
                            ) else it
                        }
                    }
                    repo.clearDraft(tab.id)
                    _lastSaveStatus.value = "Tersimpan (${f.name})"
                    addOrUpdateRecent(
                        FileRecord(
                            name = f.name,
                            path = f.absolutePath,
                            source = FileSource.INTERNAL,
                            sizeBytes = f.length(),
                            lastModified = f.lastModified(),
                            encoding = tab.encoding,
                        )
                    )
                    refreshFileBrowser()
                    persistSessionAsync()
                    toast("Disimpan: ${f.name}")
                    if (_settings.value.previewMode == LivePreviewMode.ON_SAVE && server.isRunning) {
                        schedulePreviewReload()
                    }
                }
            }
            return
        }
        viewModelScope.launch { saveTabInternal(tab, silent = false) }
    }

    fun saveLargeDocument(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val doc = largeDocs[tabId] ?: return
        val path = tab.path ?: run {
            toast("Simpan As diperlukan untuk buffer tanpa file")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            performance.beginBackgroundTask()
            val res = try {
                if (tab.source == FileSource.INTERNAL) {
                    doc.saveToFileAtomically(File(path))
                } else {
                    doc.saveToSafUri(getApplication(), Uri.parse(path))
                }
            } finally {
                performance.endBackgroundTask()
            }
            withContext(Dispatchers.Main) {
                res.onSuccess { size ->
                    notifyLargeDocMutated(tabId)
                    _tabs.update { list ->
                        list.map {
                            if (it.id == tabId) it.copy(
                                largeByteSize = size,
                                largeIsDirty = false,
                                lastSavedAt = System.currentTimeMillis(),
                            ) else it
                        }
                    }
                    _lastSaveStatus.value = "Tersimpan (${tab.fileName})"
                    toast("Tersimpan aman: ${tab.fileName} (${LargeDocument.formatBytes(size)})")
                    addOrUpdateRecent(
                        FileRecord(
                            name = tab.fileName,
                            path = path,
                            source = tab.source,
                            sizeBytes = size,
                            lastModified = System.currentTimeMillis(),
                            encoding = tab.encoding,
                            projectId = tab.projectId,
                        )
                    )
                    refreshPerformanceTelemetry()
                    persistSessionAsync()
                }.onFailure { err ->
                    _lastSaveStatus.value = "Gagal simpan"
                    refreshPerformanceTelemetry()
                    toast("Gagal simpan aman: ${err.message}")
                }
            }
        }
    }

    fun saveTabAsInternal(fileName: String) {
        val tab = activeTab ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val file = repo.createNewInternalFile(fileName, repo.scratchRoot, tab.content)
            val det = LanguageDetector.detect(file.name, tab.content)
            withContext(Dispatchers.Main) {
                _tabs.update { list ->
                    list.map {
                        if (it.id == tab.id) it.copy(
                            fileName = file.name,
                            path = file.absolutePath,
                            source = FileSource.INTERNAL,
                            savedContent = it.content,
                            detectedLanguage = det.language,
                            detectionConfidence = det.confidence,
                            lastSavedAt = System.currentTimeMillis(),
                        ) else it
                    }
                }
                toast("Disimpan sebagai ${file.name}")
            }
            repo.clearDraft(tab.id)
            addOrUpdateRecent(
                FileRecord(name = file.name, path = file.absolutePath, source = FileSource.INTERNAL, sizeBytes = file.length(), lastModified = file.lastModified())
            )
            refreshFileBrowser()
            persistSessionAsync()
        }
    }

    private suspend fun saveTabInternal(tab: EditorTab, silent: Boolean) {
        val path = tab.path ?: return
        val res = withContext(Dispatchers.IO) {
            repo.writeFileText(path, tab.source, tab.content, tab.encoding)
        }
        res.onSuccess { size ->
            repo.clearDraft(tab.id)
            _tabs.update { list ->
                list.map {
                    if (it.id == tab.id) it.copy(savedContent = tab.content, lastSavedAt = System.currentTimeMillis()) else it
                }
            }
            _lastSaveStatus.value = "Tersimpan (${tab.fileName})"
            if (!silent) toast("Tersimpan: ${tab.fileName}")
            addOrUpdateRecent(
                FileRecord(
                    name = tab.fileName,
                    path = path,
                    source = tab.source,
                    sizeBytes = size,
                    lastModified = System.currentTimeMillis(),
                    encoding = tab.encoding,
                    projectId = tab.projectId,
                )
            )
            if (_settings.value.previewMode == LivePreviewMode.ON_SAVE && server.isRunning) {
                schedulePreviewReload()
            }
            persistSessionAsync()
        }.onFailure { e ->
            _lastSaveStatus.value = "Gagal simpan"
            toast("Gagal simpan: ${e.message}")
        }
    }

    private fun persistSessionAsync() {
        val snapshotTabs = _tabs.value.map { t ->
            if (t.isLargeFile) t.copy(content = "", savedContent = "") else t
        }
        val active = _activeTabId.value
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveSessionTabs(snapshotTabs, active)
        }
    }

    // ---- Recents / Favorites / Pins ----
    private fun addOrUpdateRecent(record: FileRecord) {
        val limit = _settings.value.recentFileLimit
        _recents.update { list ->
            val prev = list.firstOrNull { it.path == record.path }
            val merged = if (prev != null) {
                record.copy(id = prev.id, isFavorite = prev.isFavorite, isPinned = prev.isPinned)
            } else record
            val next = (listOf(merged) + list.filterNot { it.path == record.path }).take(limit)
            viewModelScope.launch(Dispatchers.IO) { repo.saveRecents(next) }
            next
        }
    }

    fun toggleFavorite(record: FileRecord) {
        _recents.update { list ->
            val next = list.map { if (it.path == record.path) it.copy(isFavorite = !it.isFavorite) else it }
            viewModelScope.launch(Dispatchers.IO) { repo.saveRecents(next) }
            next
        }
    }

    fun togglePin(record: FileRecord) {
        _recents.update { list ->
            val next = list.map { if (it.path == record.path) it.copy(isPinned = !it.isPinned) else it }
            viewModelScope.launch(Dispatchers.IO) { repo.saveRecents(next) }
            next
        }
    }

    fun renameFileRecord(record: FileRecord, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.renameEntry(record.path, record.source, newName).onSuccess { newPath ->
                val actualName = File(newPath).name.ifBlank { newName }
                _recents.update { list ->
                    val next = list.map {
                        if (it.path == record.path) it.copy(path = newPath, name = actualName, extension = actualName.substringAfterLast('.', "").lowercase()) else it
                    }
                    repo.saveRecents(next)
                    next
                }
                _tabs.update { list ->
                    list.map {
                        if (it.path == record.path) {
                            val det = LanguageDetector.detect(actualName, it.content)
                            it.copy(
                                path = newPath,
                                fileName = actualName,
                                detectedLanguage = det.language,
                                detectionConfidence = det.confidence,
                            )
                        } else it
                    }
                }
                persistSessionAsync()
                refreshFileBrowser()
                toast("Diubah ke $actualName")
            }.onFailure { toast("Gagal rename: ${it.message}") }
        }
    }

    fun duplicateFileRecord(record: FileRecord) {
        if (record.source != FileSource.INTERNAL) {
            toast("Duplikasi langsung hanya tersedia untuk file lokal")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            repo.duplicateInternalFile(record.path).onSuccess { copy ->
                addOrUpdateRecent(
                    FileRecord(name = copy.name, path = copy.absolutePath, source = FileSource.INTERNAL, sizeBytes = copy.length(), lastModified = copy.lastModified())
                )
                refreshFileBrowser()
                toast("Diduplikasi: ${copy.name}")
            }.onFailure { toast("Gagal duplikat: ${it.message}") }
        }
    }

    fun deleteFileRecord(record: FileRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteEntry(record.path, record.source)
            _recents.update { list ->
                val next = list.filterNot { it.path == record.path }
                repo.saveRecents(next)
                next
            }
            _tabs.update { list ->
                list.map { if (it.path == record.path) it.copy(path = null, savedContent = "") else it }
            }
            persistSessionAsync()
            refreshFileBrowser()
            toast("Dihapus: ${record.name}")
        }
    }

    fun clearRecentHistory() {
        _recents.value = emptyList()
        viewModelScope.launch(Dispatchers.IO) { repo.saveRecents(emptyList()) }
        toast("Riwayat dibersihkan")
    }

    // ---- Projects ----
    fun createProject(name: String, template: ProjectTemplate) {
        viewModelScope.launch(Dispatchers.IO) {
            val proj = repo.createProjectFromTemplate(name, template)
            _projects.value = repo.loadProjects()
            refreshFileBrowser()
            val entryFile = File(proj.rootPath, proj.mainFile)
            withContext(Dispatchers.Main) {
                _previewProjectRoot.value = proj.rootPath
                _previewHtmlFiles.value = repo.listHtmlFiles(File(proj.rootPath))
                if (entryFile.exists()) {
                    openFileInTab(entryFile.absolutePath, entryFile.name, FileSource.INTERNAL, proj.id)
                }
                toast("Proyek dibuat: ${proj.name}")
            }
        }
    }

    fun openProjectInExplorer(project: ProjectRecord) {
        if (project.source == FileSource.INTERNAL) {
            val dir = File(project.rootPath)
            _fileBrowser.value = FileBrowserState(
                currentPath = dir.absolutePath,
                source = FileSource.INTERNAL,
                breadcrumbs = listOf("Workspace" to repo.workspaceRoot.absolutePath, project.name to dir.absolutePath),
                entries = repo.listInternalEntries(dir),
            )
            _previewProjectRoot.value = project.rootPath
            _previewHtmlFiles.value = repo.listHtmlFiles(dir)
            _pendingNavRoute.tryEmit("files")
        }
    }

    fun deleteProject(project: ProjectRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            if (project.source == FileSource.INTERNAL) {
                File(project.rootPath).deleteRecursively()
            }
            val next = _projects.value.filterNot { it.id == project.id }
            repo.saveProjects(next)
            _projects.value = next
            val rootPrefix = if (project.source == FileSource.INTERNAL) {
                File(project.rootPath).absolutePath.trimEnd('/') + "/"
            } else null
            _tabs.update { list ->
                list.map { tab ->
                    val inProject = tab.projectId == project.id ||
                        (rootPrefix != null && tab.path != null && (tab.path == project.rootPath || tab.path.startsWith(rootPrefix)))
                    if (inProject) tab.copy(path = null, savedContent = "", projectId = null) else tab
                }
            }
            _recents.update { list ->
                val filtered = list.filterNot { rec ->
                    rec.projectId == project.id ||
                        (rootPrefix != null && (rec.path == project.rootPath || rec.path.startsWith(rootPrefix)))
                }
                repo.saveRecents(filtered)
                filtered
            }
            if (_previewProjectRoot.value == project.rootPath) {
                stopLocalServer()
                _previewProjectRoot.value = null
                _previewHtmlFiles.value = emptyList()
            }
            persistSessionAsync()
            refreshFileBrowser()
            toast("Proyek dihapus: ${project.name}")
        }
    }

    fun importZip(uri: Uri, name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.importZipProject(uri, name).onSuccess { proj ->
                _projects.value = repo.loadProjects()
                refreshFileBrowser()
                toast("ZIP diimpor: ${proj.name} (${proj.fileCount} file)")
            }.onFailure { toast("Gagal impor ZIP: ${it.message}") }
        }
    }

    fun exportProjectZip(dirPath: String, destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.exportZipToUri(File(dirPath), destUri).onSuccess { bytes ->
                toast("ZIP diekspor (${bytes / 1024} KB)")
            }.onFailure { toast("Gagal ekspor ZIP: ${it.message}") }
        }
    }

    // ---- File Manager ----
    fun refreshFileBrowser() {
        val state = _fileBrowser.value
        viewModelScope.launch(Dispatchers.IO) {
            val entries = when (state.source) {
                FileSource.INTERNAL -> repo.listInternalEntries(File(state.currentPath))
                FileSource.SAF -> repo.listSafTreeEntries(state.treeRootUri ?: state.currentPath, null)
            }
            _fileBrowser.update { it.copy(entries = entries) }
        }
    }

    fun navigateToFolder(entry: FileBrowserEntry) {
        if (!entry.isDirectory) {
            openFileInTab(entry.path, entry.name, entry.source)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val cur = _fileBrowser.value
            val entries = when (entry.source) {
                FileSource.INTERNAL -> repo.listInternalEntries(File(entry.path))
                FileSource.SAF -> {
                    val docId = android.provider.DocumentsContract.getDocumentId(Uri.parse(entry.path))
                    repo.listSafTreeEntries(cur.treeRootUri ?: entry.path, docId)
                }
            }
            _fileBrowser.update {
                it.copy(
                    currentPath = entry.path,
                    source = entry.source,
                    breadcrumbs = it.breadcrumbs + (entry.name to entry.path),
                    entries = entries,
                    selectedPaths = emptySet(),
                    isMultiSelect = false,
                )
            }
        }
    }

    fun navigateBreadcrumb(index: Int) {
        val cur = _fileBrowser.value
        val target = cur.breadcrumbs.getOrNull(index) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val entries = if (cur.source == FileSource.INTERNAL || index == 0 && cur.treeRootUri == null) {
                repo.listInternalEntries(File(target.second))
            } else {
                repo.listSafTreeEntries(cur.treeRootUri ?: target.second, null)
            }
            _fileBrowser.update {
                it.copy(
                    currentPath = target.second,
                    breadcrumbs = cur.breadcrumbs.take(index + 1),
                    entries = entries,
                    selectedPaths = emptySet(),
                    isMultiSelect = false,
                )
            }
        }
    }

    fun navigateToInternalRoot() {
        viewModelScope.launch(Dispatchers.IO) {
            val entries = repo.listInternalEntries(repo.workspaceRoot)
            _fileBrowser.value = FileBrowserState(
                currentPath = repo.workspaceRoot.absolutePath,
                source = FileSource.INTERNAL,
                breadcrumbs = listOf("Workspace" to repo.workspaceRoot.absolutePath),
                entries = entries,
            )
        }
    }

    fun updateBrowserFilter(search: String? = null, ext: String? = null, sort: FileSortMode? = null) {
        _fileBrowser.update {
            it.copy(
                searchQuery = search ?: it.searchQuery,
                extensionFilter = ext ?: it.extensionFilter,
                sortMode = sort ?: it.sortMode,
            )
        }
    }

    fun toggleBrowserSelection(path: String) {
        _fileBrowser.update {
            val next = if (path in it.selectedPaths) it.selectedPaths - path else it.selectedPaths + path
            it.copy(selectedPaths = next, isMultiSelect = next.isNotEmpty())
        }
    }

    fun clearBrowserSelection() {
        _fileBrowser.update { it.copy(selectedPaths = emptySet(), isMultiSelect = false) }
    }

    fun createFolderInCurrentDir(name: String) {
        val cur = _fileBrowser.value
        if (cur.source != FileSource.INTERNAL) {
            toast("Buat folder langsung di penyimpanan internal")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            repo.createInternalFolder(File(cur.currentPath), name)
            refreshFileBrowser()
            toast("Folder dibuat: $name")
        }
    }

    fun renameBrowserEntry(entry: FileBrowserEntry, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.renameEntry(entry.path, entry.source, newName)
                .onSuccess { newPath ->
                    val actualName = if (entry.source == FileSource.INTERNAL) {
                        File(newPath).name.ifBlank { newName.trim() }
                    } else {
                        newName.trim()
                    }
                    _recents.update { list ->
                        val next = list.map {
                            if (it.path == entry.path) it.copy(path = newPath, name = actualName, extension = actualName.substringAfterLast('.', "").lowercase()) else it
                        }
                        repo.saveRecents(next)
                        next
                    }
                    _tabs.update { list ->
                        list.map {
                            if (it.path == entry.path) {
                                val det = LanguageDetector.detect(actualName, it.content)
                                it.copy(
                                    path = newPath,
                                    fileName = actualName,
                                    detectedLanguage = det.language,
                                    detectionConfidence = det.confidence,
                                )
                            } else it
                        }
                    }
                    persistSessionAsync()
                    refreshFileBrowser()
                    toast("Diubah ke $actualName")
                }
                .onFailure { toast("Gagal: ${it.message}") }
        }
    }

    fun deleteBrowserEntry(entry: FileBrowserEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteEntry(entry.path, entry.source)
            _recents.update { list ->
                val next = list.filterNot { it.path == entry.path }
                repo.saveRecents(next)
                next
            }
            _tabs.update { list ->
                list.map { if (it.path == entry.path) it.copy(path = null, savedContent = "") else it }
            }
            persistSessionAsync()
            refreshFileBrowser()
            toast("Dihapus: ${entry.name}")
        }
    }

    fun deleteSelectedBrowserEntries() {
        val state = _fileBrowser.value
        val selected = state.selectedPaths.toList()
        val entries = state.entries.filter { it.path in selected }
        viewModelScope.launch(Dispatchers.IO) {
            entries.forEach { e ->
                repo.deleteEntry(e.path, e.source)
            }
            val removedPaths = entries.map { it.path }.toSet()
            _recents.update { list ->
                val next = list.filterNot { it.path in removedPaths }
                repo.saveRecents(next)
                next
            }
            _tabs.update { list ->
                list.map { if (it.path in removedPaths) it.copy(path = null, savedContent = "") else it }
            }
            persistSessionAsync()
            clearBrowserSelection()
            refreshFileBrowser()
            toast("${entries.size} item dihapus")
        }
    }

    fun duplicateBrowserEntry(entry: FileBrowserEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.duplicateInternalFile(entry.path)
                .onSuccess { copy ->
                    refreshFileBrowser()
                    toast("Diduplikasi: ${copy.name}")
                }
                .onFailure { toast("Gagal: ${it.message}") }
        }
    }

    fun copyOrMoveBrowserEntry(srcPath: String, destDirPath: String, move: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.copyOrMoveInternal(srcPath, File(destDirPath), move)
                .onSuccess { moved ->
                    if (move) {
                        _tabs.update { list ->
                            list.map { if (it.path == srcPath) it.copy(path = moved.absolutePath, fileName = moved.name) else it }
                        }
                        _recents.update { list ->
                            val next = list.map { if (it.path == srcPath) it.copy(path = moved.absolutePath, name = moved.name) else it }
                            repo.saveRecents(next)
                            next
                        }
                        persistSessionAsync()
                    }
                    refreshFileBrowser()
                    toast(if (move) "Dipindahkan" else "Disalin")
                }
                .onFailure { toast("Gagal: ${it.message}") }
        }
    }

    fun shareBrowserEntry(entry: FileBrowserEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            val text = repo.readFileText(entry.path, entry.source).getOrDefault("")
            withContext(Dispatchers.Main) {
                shareFileOrText(entry.name, text, entry.path, entry.source)
            }
        }
    }

    fun toggleFavoriteFolder(name: String, path: String, source: FileSource) {
        _favoriteFolders.update { list ->
            val exists = list.any { it.path == path }
            val next = if (exists) list.filterNot { it.path == path } else list + FavoriteFolder(name, path, source)
            viewModelScope.launch(Dispatchers.IO) { repo.saveFavoriteFolders(next) }
            next
        }
        toast("Folder favorit diperbarui")
    }

    // ---- Localhost Preview Server ----
    fun preparePreviewForActiveTabOrProject(
        projectRootOverride: String? = null,
        sourceOverride: FileSource? = null,
        entryOverride: String? = null,
    ) {
        val reqId = previewRequestSeq.incrementAndGet()
        val tab = activeTab
        val browserState = _fileBrowser.value
        viewModelScope.launch(Dispatchers.IO) {
            // Ensure dirty active file is written before serving preview
            if (projectRootOverride == null && entryOverride == null && tab != null && tab.path != null && tab.isDirty) {
                repo.writeFileText(tab.path, tab.source, tab.content, tab.encoding).onSuccess {
                    _tabs.update { list ->
                        list.map { if (it.id == tab.id) it.copy(savedContent = tab.content, lastSavedAt = System.currentTimeMillis()) else it }
                    }
                    repo.clearDraft(tab.id)
                }
            }
            if (reqId != previewRequestSeq.get()) return@launch

            // Support previewing unsaved scratch HTML tab directly
            if (projectRootOverride == null && entryOverride == null && tab != null && tab.path == null &&
                tab.activeLanguage == CodeLanguage.HTML && tab.content.isNotBlank()
            ) {
                val scratchDir = File(getApplication<Application>().cacheDir, "preview_scratch").apply { mkdirs() }
                val indexFile = File(scratchDir, "index.html")
                repo.atomicWriteFile(indexFile, tab.content, tab.encoding)
                if (reqId != previewRequestSeq.get()) return@launch
                startLocalServerInternal(
                    rootPath = scratchDir.absolutePath,
                    source = FileSource.INTERNAL,
                    requestedEntry = "index.html",
                    displayName = tab.fileName,
                    reqId = reqId,
                )
                return@launch
            }

            // Explicit override (e.g. from ProjectsScreen, PreviewScreen retry, or FileManager Preview HTML)
            if (projectRootOverride != null) {
                val src = sourceOverride ?: if (projectRootOverride.startsWith("content://")) FileSource.SAF else FileSource.INTERNAL
                val displayName = resolveRootDisplayName(projectRootOverride, src)
                startLocalServerInternal(
                    rootPath = projectRootOverride,
                    source = src,
                    requestedEntry = entryOverride.orEmpty(),
                    displayName = displayName,
                    reqId = reqId,
                )
                return@launch
            }

            // If active tab is a SAF HTML file and we have its SAF tree open, serve from the SAF tree root!
            val isActiveHtml = tab != null && (tab.extension.equals("html", true) || tab.extension.equals("htm", true))
            if (isActiveHtml && tab.source == FileSource.SAF && tab.path != null) {
                val treeRoot = browserState.treeRootUri ?: _previewProjectRoot.value?.takeIf { it.startsWith("content://") }
                if (treeRoot != null) {
                    val name = resolveRootDisplayName(treeRoot, FileSource.SAF)
                    val rel = resolveSafRelativeEntry(treeRoot, tab.path, tab.fileName, name)
                    startLocalServerInternal(
                        rootPath = treeRoot,
                        source = FileSource.SAF,
                        requestedEntry = rel,
                        displayName = name,
                        reqId = reqId,
                    )
                    return@launch
                }
                // Fallback: single SAF document cached into scratch dir so preview still works
                val scratchDir = File(getApplication<Application>().cacheDir, "preview_saf_single").apply { mkdirs() }
                val safeName = tab.fileName.ifBlank { "index.html" }
                repo.atomicWriteFile(File(scratchDir, safeName), tab.content, tab.encoding)
                startLocalServerInternal(
                    rootPath = scratchDir.absolutePath,
                    source = FileSource.INTERNAL,
                    requestedEntry = safeName,
                    displayName = safeName,
                    reqId = reqId,
                )
                return@launch
            }

            // If active tab is an INTERNAL file, resolve its true project root so nested HTML works cleanly
            if (tab?.path != null && tab.source == FileSource.INTERNAL) {
                val tabFile = File(tab.path)
                val tabCanonical = runCatching { tabFile.canonicalPath }.getOrDefault(tabFile.absolutePath)
                val projectMatch = tab.projectId?.let { pid -> _projects.value.firstOrNull { it.id == pid } }
                    ?: _projects.value.firstOrNull { p ->
                        val pRoot = runCatching { File(p.rootPath).canonicalPath }.getOrDefault(p.rootPath)
                        tabCanonical.startsWith(pRoot + File.separator) || tabCanonical == pRoot
                    }
                val existingRoot = _previewProjectRoot.value?.takeIf { _previewSource.value == FileSource.INTERNAL && !it.startsWith("content://") }
                    ?.let { File(it) }
                    ?.takeIf { it.exists() && it.isDirectory }
                val rootDir = when {
                    projectMatch != null -> File(projectMatch.rootPath)
                    existingRoot != null && isInsideDir(tabFile, existingRoot) -> existingRoot
                    tabFile.parentFile?.exists() == true -> tabFile.parentFile!!
                    else -> repo.scratchRoot
                }
                val entry = if (isActiveHtml && isInsideDir(tabFile, rootDir)) {
                    relativePathInside(tabFile, rootDir)
                } else {
                    ""
                }
                startLocalServerInternal(
                    rootPath = rootDir.absolutePath,
                    source = FileSource.INTERNAL,
                    requestedEntry = entry,
                    displayName = projectMatch?.name ?: rootDir.name.ifBlank { "Workspace" },
                    reqId = reqId,
                )
                return@launch
            }

            // Fallback chain: last preview root -> SAF browser root -> first project -> scratch root
            val fallbackRoot = _previewProjectRoot.value
            val fallbackSrc = _previewSource.value
            when {
                !fallbackRoot.isNullOrBlank() && (fallbackSrc == FileSource.SAF || File(fallbackRoot).exists()) -> {
                    startLocalServerInternal(
                        rootPath = fallbackRoot,
                        source = fallbackSrc,
                        requestedEntry = entryOverride.orEmpty(),
                        displayName = _previewRootName.value.ifBlank { resolveRootDisplayName(fallbackRoot, fallbackSrc) },
                        reqId = reqId,
                    )
                }
                browserState.source == FileSource.SAF && !browserState.treeRootUri.isNullOrBlank() -> {
                    val tree = browserState.treeRootUri
                    startLocalServerInternal(
                        rootPath = tree,
                        source = FileSource.SAF,
                        requestedEntry = "",
                        displayName = resolveRootDisplayName(tree, FileSource.SAF),
                        reqId = reqId,
                    )
                }
                _projects.value.isNotEmpty() -> {
                    val first = _projects.value.first()
                    startLocalServerInternal(
                        rootPath = first.rootPath,
                        source = FileSource.INTERNAL,
                        requestedEntry = "",
                        displayName = first.name,
                        reqId = reqId,
                    )
                }
                else -> {
                    startLocalServerInternal(
                        rootPath = repo.scratchRoot.absolutePath,
                        source = FileSource.INTERNAL,
                        requestedEntry = "",
                        displayName = "Workspace",
                        reqId = reqId,
                    )
                }
            }
        }
    }

    /** Directly previews an HTML file chosen from File Manager (supports nested files & SAF). */
    fun previewSpecificFile(entry: FileBrowserEntry) {
        if (entry.isDirectory) return
        val ext = entry.extension.lowercase()
        if (ext != "html" && ext != "htm") {
            toast("Hanya file HTML yang dapat dipreview")
            return
        }
        val reqId = previewRequestSeq.incrementAndGet()
        val browserState = _fileBrowser.value
        _pendingNavRoute.tryEmit("preview")
        viewModelScope.launch(Dispatchers.IO) {
            if (entry.source == FileSource.SAF) {
                val treeRoot = browserState.treeRootUri
                if (treeRoot != null) {
                    val displayName = resolveRootDisplayName(treeRoot, FileSource.SAF)
                    val rel = resolveSafRelativeEntry(treeRoot, entry.path, entry.name, displayName)
                    startLocalServerInternal(treeRoot, FileSource.SAF, rel, displayName, reqId)
                } else {
                    val content = repo.readFileText(entry.path, FileSource.SAF, _settings.value.defaultEncoding).getOrDefault("")
                    val scratchDir = File(getApplication<Application>().cacheDir, "preview_saf_single").apply { mkdirs() }
                    repo.atomicWriteFile(File(scratchDir, entry.name), content, _settings.value.defaultEncoding)
                    startLocalServerInternal(scratchDir.absolutePath, FileSource.INTERNAL, entry.name, entry.name, reqId)
                }
            } else {
                val file = File(entry.path)
                val fileCanonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                val projectMatch = _projects.value.firstOrNull { p ->
                    val pRoot = runCatching { File(p.rootPath).canonicalPath }.getOrDefault(p.rootPath)
                    fileCanonical.startsWith(pRoot + File.separator) || fileCanonical == pRoot
                }
                val rootDir = projectMatch?.let { File(it.rootPath) } ?: file.parentFile ?: repo.workspaceRoot
                val rel = relativePathInside(file, rootDir)
                startLocalServerInternal(
                    rootPath = rootDir.absolutePath,
                    source = FileSource.INTERNAL,
                    requestedEntry = rel,
                    displayName = projectMatch?.name ?: rootDir.name.ifBlank { "Workspace" },
                    reqId = reqId,
                )
            }
        }
    }

    fun startLocalServer(
        rootPath: String,
        entryFile: String = "",
        source: FileSource = if (rootPath.startsWith("content://")) FileSource.SAF else FileSource.INTERNAL,
    ) {
        val reqId = previewRequestSeq.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            val displayName = resolveRootDisplayName(rootPath, source)
            startLocalServerInternal(rootPath, source, entryFile, displayName, reqId)
        }
    }

    private fun startLocalServerInternal(
        rootPath: String,
        source: FileSource,
        requestedEntry: String,
        displayName: String,
        reqId: Int,
    ) {
        if (reqId != previewRequestSeq.get()) return
        val resolver = if (source == FileSource.SAF) {
            runCatching { SafTreePreviewResolver(getApplication(), Uri.parse(rootPath), displayName) }.getOrElse { err ->
                _serverState.value = PreviewServerState.Error("Gagal membuka folder SAF: ${err.message}")
                return
            }
        } else {
            val dir = File(rootPath)
            if (!dir.exists() || !dir.isDirectory) {
                _serverState.value = PreviewServerState.Error("Folder proyek tidak ditemukan: $rootPath")
                return
            }
            FilesystemPreviewResolver(dir)
        }

        val htmls = resolver.listHtmlFiles()
        val chosenEntry = PreviewPathUtils.resolveEntryPoint(htmls, requestedEntry)

        if (reqId != previewRequestSeq.get()) {
            resolver.close()
            return
        }

        _previewProjectRoot.value = rootPath
        _previewSource.value = source
        _previewRootName.value = displayName
        _previewHtmlFiles.value = htmls

        // Reuse already-running server socket if serving the same root
        val currentState = _serverState.value
        val isReusingSocket = server.isRunning && currentState is PreviewServerState.Running &&
            currentState.rootPath == rootPath && server.resolver?.rootId == resolver.rootId
        val startedAt = if (isReusingSocket) {
            currentState.startedAtMillis
        } else {
            System.currentTimeMillis()
        }
        val res = if (isReusingSocket) {
            resolver.close()
            val updatedUrl = server.updateEntryFile(chosenEntry)
            if (updatedUrl.isNotEmpty()) Result.success(updatedUrl)
            else server.startWithResolver(
                if (source == FileSource.SAF) SafTreePreviewResolver(getApplication(), Uri.parse(rootPath), displayName)
                else FilesystemPreviewResolver(File(rootPath)),
                chosenEntry,
            )
        } else {
            server.startWithResolver(resolver, chosenEntry)
        }

        if (reqId != previewRequestSeq.get()) return
        res.onSuccess { url ->
            _serverState.value = PreviewServerState.Running(
                url = url,
                port = server.port,
                rootPath = rootPath,
                activeFile = server.defaultFile,
                source = source,
                rootDisplayName = displayName,
                startedAtMillis = startedAt,
            )
            _previewReloadSignal.update { it + 1 }
        }.onFailure { err ->
            _serverState.value = PreviewServerState.Error(err.message ?: "Server failed")
        }
    }

    fun stopLocalServer() {
        previewRequestSeq.incrementAndGet()
        server.stop()
        _serverState.value = PreviewServerState.Stopped
    }

    fun triggerPreviewReload() {
        _previewReloadSignal.update { it + 1 }
    }

    /** Returns recent files plus current file browser files for quick-open in Command Palette. */
    fun getPaletteFiles(): List<FileBrowserEntry> {
        val seen = LinkedHashMap<String, FileBrowserEntry>()
        _fileBrowser.value.entries.filter { !it.isDirectory }.forEach { seen[it.path] = it }
        _recents.value.forEach { r ->
            if (r.path !in seen) {
                seen[r.path] = FileBrowserEntry(
                    name = r.name,
                    path = r.path,
                    isDirectory = false,
                    sizeBytes = r.sizeBytes,
                    lastModified = r.lastModified,
                    extension = r.extension,
                    source = r.source,
                )
            }
        }
        return seen.values.take(40)
    }

    private fun isInsideDir(file: File, dir: File): Boolean {
        val f = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
        val d = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
        return f == d || f.startsWith(d + File.separator)
    }

    private fun relativePathInside(file: File, dir: File): String {
        val f = runCatching { file.canonicalFile }.getOrDefault(file)
        val d = runCatching { dir.canonicalFile }.getOrDefault(dir)
        return runCatching { f.relativeTo(d).path.replace('\\', '/') }.getOrDefault(file.name)
    }

    private fun resolveRootDisplayName(rootPath: String, source: FileSource): String {
        if (source == FileSource.SAF) {
            return runCatching { repo.getDisplayNameForUri(Uri.parse(rootPath)) }.getOrDefault("").ifBlank { "External Folder" }
        }
        val project = _projects.value.firstOrNull { it.rootPath == rootPath }
        return project?.name ?: File(rootPath).name.ifBlank { "Workspace" }
    }

    private fun resolveSafRelativeEntry(treeRoot: String, docUriStr: String, fileName: String, displayName: String): String {
        return runCatching {
            val treeUri = Uri.parse(treeRoot)
            val docUri = Uri.parse(docUriStr)
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val docId = DocumentsContract.getDocumentId(docUri)
            if (docId.startsWith(treeDocId)) {
                val tail = docId.removePrefix(treeDocId).trimStart('/', ':')
                if (tail.isNotEmpty()) return@runCatching tail.replace('\\', '/')
            }
            val htmls = SafTreePreviewResolver(getApplication(), treeUri, displayName).listHtmlFiles()
            htmls.firstOrNull { it.endsWith("/$fileName", true) || it.equals(fileName, true) } ?: fileName
        }.getOrDefault(fileName)
    }

    // ---- Snippets ----
    fun addOrUpdateSnippet(item: SnippetItem) {
        _snippets.update { list ->
            val exists = list.any { it.id == item.id && !it.isBuiltIn }
            val next = if (exists) list.map { if (it.id == item.id) item else it }
            else listOf(item.copy(id = UUID.randomUUID().toString(), isBuiltIn = false)) + list
            viewModelScope.launch(Dispatchers.IO) { repo.saveCustomSnippets(next) }
            next
        }
        toast("Snippet disimpan")
    }

    fun deleteSnippet(item: SnippetItem) {
        if (item.isBuiltIn) {
            toast("Snippet bawaan tidak bisa dihapus")
            return
        }
        _snippets.update { list ->
            val next = list.filterNot { it.id == item.id }
            viewModelScope.launch(Dispatchers.IO) { repo.saveCustomSnippets(next) }
            next
        }
        toast("Snippet dihapus")
    }

    fun exportSnippetsText(): String = repo.exportSnippetsJson(_snippets.value)

    fun importSnippetsFromJson(raw: String) {
        repo.importSnippetsJson(raw).onSuccess { imported ->
            val next = imported + _snippets.value
            _snippets.value = next
            viewModelScope.launch(Dispatchers.IO) { repo.saveCustomSnippets(next) }
            toast("${imported.size} snippet diimpor")
        }.onFailure { toast("JSON snippet tidak valid: ${it.message}") }
    }

    // ---- Global Search ----
    fun runGlobalSearch(query: String, caseSensitive: Boolean, wholeWord: Boolean, useRegex: Boolean) {
        if (query.isBlank()) {
            _globalSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _isSearching.value = true
            val res = repo.searchInDirectory(repo.workspaceRoot, query, caseSensitive, wholeWord, useRegex)
            _globalSearchResults.value = res
            _isSearching.value = false
        }
    }

    fun replaceAcrossWorkspace(query: String, replacement: String, caseSensitive: Boolean, wholeWord: Boolean, useRegex: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val count = repo.replaceInDirectory(repo.workspaceRoot, query, replacement, caseSensitive, wholeWord, useRegex)
            toast("$count perubahan diterapkan")
            runGlobalSearch(query, caseSensitive, wholeWord, useRegex)
        }
    }

    // ---- Intents / Clipboard / Sharing ----
    fun copyText(label: String, text: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        toast("Disalin: $text")
    }

    fun openExternalUrl(url: String) {
        val ctx = getApplication<Application>()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(intent) }.onFailure { toast("Tidak dapat membuka tautan") }
    }

    fun shareFileOrText(fileName: String, content: String, path: String? = null, source: FileSource = FileSource.INTERNAL) {
        val ctx = getApplication<Application>()
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (path != null && source == FileSource.INTERNAL && File(path).exists()) {
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", File(path))
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
                putExtra(Intent.EXTRA_TITLE, fileName)
                putExtra(Intent.EXTRA_TEXT, content)
            }
        }
        val chooser = Intent.createChooser(shareIntent, "Bagikan $fileName").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(chooser) }.onFailure { toast("Gagal berbagi file") }
    }

    fun shareProjectZip(dirPath: String, projectName: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            repo.exportDirectoryToZip(File(dirPath), "$projectName.zip").onSuccess { zip ->
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", zip)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(intent, "Bagikan $projectName.zip").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { ctx.startActivity(chooser) }.onFailure { toast("Gagal berbagi ZIP") }
            }.onFailure { toast("Gagal membuat ZIP: ${it.message}") }
        }
    }

    fun clearCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = repo.clearTemporaryCache()
            toast("Cache dibersihkan (${bytes / 1024} KB)")
        }
    }

    fun resetPreferences() {
        viewModelScope.launch {
            prefs.resetPreferencesPreserveWelcome()
            toast("Pengaturan direset")
        }
    }

    override fun onCleared() {
        super.onCleared()
        server.stop()
    }
}
