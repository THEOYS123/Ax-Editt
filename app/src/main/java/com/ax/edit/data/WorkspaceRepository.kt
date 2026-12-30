package com.ax.edit.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.Charset
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class WorkspaceRepository(private val context: Context) {

    val workspaceRoot: File = File(context.filesDir, "workspaces").apply { mkdirs() }
    val projectsRoot: File = File(workspaceRoot, "projects").apply { mkdirs() }
    val draftsRoot: File = File(workspaceRoot, "drafts").apply { mkdirs() }
    val scratchRoot: File = File(workspaceRoot, "files").apply { mkdirs() }
    private val metaDir: File = File(context.filesDir, "ax_meta").apply { mkdirs() }
    private val exportsDir: File = File(context.cacheDir, "exports").apply { mkdirs() }

    private val recentsFile = File(metaDir, "recents.json")
    private val projectsFile = File(metaDir, "projects.json")
    private val snippetsFile = File(metaDir, "snippets.json")
    private val tabsFile = File(metaDir, "session_tabs.json")
    private val favFoldersFile = File(metaDir, "favorite_folders.json")

    init {
        ensureDefaultStarterIfEmpty()
    }

    private fun ensureDefaultStarterIfEmpty() {
        val flag = File(metaDir, "initialized_v1")
        if (flag.exists()) return
        val starter = createProjectFromTemplate(
            name = "Ax-Edit Welcome",
            template = ProjectTemplates.all.first { it.id == "html_css_js" },
        )
        val welcomeFile = File(starter.rootPath, starter.mainFile)
        if (welcomeFile.exists()) {
            val rec = FileRecord(
                name = welcomeFile.name,
                path = welcomeFile.absolutePath,
                source = FileSource.INTERNAL,
                sizeBytes = welcomeFile.length(),
                lastModified = welcomeFile.lastModified(),
                isPinned = true,
                isFavorite = true,
                projectId = starter.id,
            )
            saveRecents(listOf(rec))
        }
        flag.writeText("ok")
    }

    fun resolveSafeEncoding(name: String): Charset = try {
        Charset.forName(name)
    } catch (_: Exception) {
        Charsets.UTF_8
    }

    // ---- Atomic Internal Write ----
    fun atomicWriteFile(file: File, content: String, encoding: String = "UTF-8"): Boolean {
        return try {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, ".${file.name}.${System.nanoTime()}.tmp")
            val charset = resolveSafeEncoding(encoding)
            FileOutputStream(tmp).use { fos ->
                fos.write(content.toByteArray(charset))
                fos.fd.sync()
            }
            if (file.exists() && !tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            } else if (!file.exists()) {
                tmp.renameTo(file)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun readFileText(path: String, source: FileSource, encoding: String = "UTF-8"): Result<String> = runCatching {
        val charset = resolveSafeEncoding(encoding)
        when (source) {
            FileSource.INTERNAL -> {
                val f = File(path)
                require(f.exists()) { "File not found: $path" }
                f.readText(charset)
            }
            FileSource.SAF -> {
                val uri = Uri.parse(path)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    input.readBytes().toString(charset)
                } ?: error("Cannot open URI: $path")
            }
        }
    }

    fun writeFileText(path: String, source: FileSource, content: String, encoding: String = "UTF-8"): Result<Long> =
        runCatching {
            val charset = resolveSafeEncoding(encoding)
            when (source) {
                FileSource.INTERNAL -> {
                    val f = File(path)
                    if (!atomicWriteFile(f, content, encoding)) error("Write failed")
                    f.length()
                }
                FileSource.SAF -> {
                    val uri = Uri.parse(path)
                    val bytes = content.toByteArray(charset)
                    context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: error("Cannot write URI: $path")
                    bytes.size.toLong()
                }
            }
        }

    fun getDisplayNameForUri(uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "untitled.txt"
        } catch (_: Exception) {
            uri.lastPathSegment?.substringAfterLast('/') ?: "untitled.txt"
        }
    }

    fun takePersistablePermission(uri: Uri, write: Boolean = true) {
        try {
            var flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            if (write) flags = flags or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: Exception) {
            // Best-effort; some temporary providers reject persistable grants
        }
    }

    fun createNewInternalFile(name: String, parentDir: File = scratchRoot, content: String = ""): File {
        val safeName = sanitizeFileName(name)
        var target = File(parentDir, safeName)
        var idx = 1
        while (target.exists()) {
            val base = safeName.substringBeforeLast('.')
            val ext = safeName.substringAfterLast('.', "")
            val numbered = if (ext.isNotEmpty()) "${base}_$idx.$ext" else "${base}_$idx"
            target = File(parentDir, numbered)
            idx++
        }
        atomicWriteFile(target, content)
        return target
    }

    fun createInternalFolder(parentDir: File, name: String): File {
        val safeName = sanitizeFileName(name)
        val dir = File(parentDir, safeName)
        dir.mkdirs()
        return dir
    }

    fun listInternalEntries(dir: File): List<FileBrowserEntry> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return (dir.listFiles() ?: emptyArray())
            .filter { !it.name.startsWith(".") }
            .map { file ->
                FileBrowserEntry(
                    name = file.name,
                    path = file.absolutePath,
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isDirectory) (file.list()?.size?.toLong() ?: 0L) else file.length(),
                    lastModified = file.lastModified(),
                    extension = if (file.isDirectory) "" else file.extension.lowercase(),
                    source = FileSource.INTERNAL,
                )
            }
            .sortedWith(compareBy<FileBrowserEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
    }

    fun listSafTreeEntries(treeUriString: String, documentId: String? = null): List<FileBrowserEntry> {
        return try {
            val treeUri = Uri.parse(treeUriString)
            val parentDocId = documentId ?: DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
            val results = mutableListOf<FileBrowserEntry>()
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idIdx) ?: continue
                    val name = cursor.getString(nameIdx) ?: docId
                    val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    results += FileBrowserEntry(
                        name = name,
                        path = docUri.toString(),
                        isDirectory = isDir,
                        sizeBytes = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L,
                        lastModified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L,
                        extension = if (isDir) "" else name.substringAfterLast('.', "").lowercase(),
                        source = FileSource.SAF,
                        mimeType = mime,
                    )
                }
            }
            results.sortedWith(compareBy<FileBrowserEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun renameEntry(path: String, source: FileSource, newName: String): Result<String> = runCatching {
        val clean = sanitizeFileName(newName)
        when (source) {
            FileSource.INTERNAL -> {
                val src = File(path)
                val dst = File(src.parentFile, clean)
                require(!dst.exists()) { "Name already exists" }
                require(src.renameTo(dst)) { "Rename failed" }
                dst.absolutePath
            }
            FileSource.SAF -> {
                val renamed = DocumentsContract.renameDocument(context.contentResolver, Uri.parse(path), clean)
                renamed?.toString() ?: error("SAF rename failed")
            }
        }
    }

    fun deleteEntry(path: String, source: FileSource): Boolean = try {
        when (source) {
            FileSource.INTERNAL -> File(path).deleteRecursively()
            FileSource.SAF -> DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(path))
        }
    } catch (_: Exception) {
        false
    }

    fun duplicateInternalFile(path: String): Result<File> = runCatching {
        val src = File(path)
        require(src.exists() && src.isFile) { "Source file missing" }
        val base = src.nameWithoutExtension
        val ext = src.extension
        var idx = 1
        var dst: File
        do {
            val suffix = if (idx == 1) "_copy" else "_copy$idx"
            dst = File(src.parentFile, if (ext.isNotEmpty()) "$base$suffix.$ext" else "$base$suffix")
            idx++
        } while (dst.exists())
        src.copyTo(dst, overwrite = false)
        dst
    }

    fun copyOrMoveInternal(srcPath: String, destDir: File, move: Boolean): Result<File> = runCatching {
        val src = File(srcPath)
        require(src.exists()) { "Source missing" }
        destDir.mkdirs()
        val dst = File(destDir, src.name)
        require(src.canonicalPath != dst.canonicalPath) { "Same destination" }
        if (src.isDirectory) {
            src.copyRecursively(dst, overwrite = true)
            if (move) src.deleteRecursively()
        } else {
            src.copyTo(dst, overwrite = true)
            if (move) src.delete()
        }
        dst
    }

    // ---- Projects ----
    fun createProjectFromTemplate(name: String, template: ProjectTemplate): ProjectRecord {
        val safeFolder = sanitizeFileName(name).ifBlank { "project_${System.currentTimeMillis()}" }
        var root = File(projectsRoot, safeFolder)
        var i = 1
        while (root.exists()) {
            root = File(projectsRoot, "${safeFolder}_$i")
            i++
        }
        root.mkdirs()
        template.files.forEach { (relPath, content) ->
            val target = File(root, relPath)
            target.parentFile?.mkdirs()
            atomicWriteFile(target, content)
        }
        val project = ProjectRecord(
            name = name.trim().ifBlank { safeFolder },
            rootPath = root.absolutePath,
            source = FileSource.INTERNAL,
            mainFile = template.mainFile,
            templateId = template.id,
            createdAt = System.currentTimeMillis(),
            lastOpenedAt = System.currentTimeMillis(),
            fileCount = template.files.size,
        )
        val all = loadProjects().toMutableList()
        all.add(0, project)
        saveProjects(all)
        return project
    }

    fun countFilesRecursive(dir: File): Int {
        if (!dir.exists() || !dir.isDirectory) return 0
        return dir.walkTopDown().count { it.isFile && !it.name.startsWith(".") }
    }

    fun listHtmlFiles(rootDir: File): List<String> {
        if (!rootDir.exists() || !rootDir.isDirectory) return emptyList()
        return rootDir.walkTopDown()
            .filter { it.isFile && (it.extension.lowercase() == "html" || it.extension.lowercase() == "htm") }
            .map { it.relativeTo(rootDir).path.replace('\\', '/') }
            .sorted()
            .toList()
    }

    // ---- ZIP Import / Export with Zip-Slip Protection ----
    fun importZipProject(zipUri: Uri, projectName: String): Result<ProjectRecord> = runCatching {
        val safeFolder = sanitizeFileName(projectName).ifBlank { "imported_${System.currentTimeMillis()}" }
        var root = File(projectsRoot, safeFolder)
        var i = 1
        while (root.exists()) {
            root = File(projectsRoot, "${safeFolder}_$i")
            i++
        }
        root.mkdirs()
        val canonicalRoot = root.canonicalPath + File.separator
        var fileCount = 0
        var firstHtml: String? = null
        context.contentResolver.openInputStream(zipUri)?.use { input ->
            ZipInputStream(BufferedInputStream(input)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val outFile = File(root, entry.name)
                    // Zip-Slip path traversal protection
                    if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                        zis.closeEntry()
                        entry = zis.nextEntry
                        continue
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            zis.copyTo(fos)
                        }
                        fileCount++
                        val rel = outFile.relativeTo(root).path.replace('\\', '/')
                        if (rel.equals("index.html", true) || (firstHtml == null && rel.endsWith(".html", true))) {
                            firstHtml = rel
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: error("Cannot read ZIP stream")
        val proj = ProjectRecord(
            name = projectName.trim().ifBlank { safeFolder },
            rootPath = root.absolutePath,
            source = FileSource.INTERNAL,
            mainFile = firstHtml ?: "index.html",
            templateId = "imported_zip",
            fileCount = fileCount,
        )
        val all = loadProjects().toMutableList()
        all.add(0, proj)
        saveProjects(all)
        proj
    }

    fun exportDirectoryToZip(sourceDir: File, outputFileName: String): Result<File> = runCatching {
        require(sourceDir.exists() && sourceDir.isDirectory) { "Directory missing" }
        exportsDir.mkdirs()
        val zipFile = File(exportsDir, sanitizeFileName(outputFileName).let { if (it.endsWith(".zip")) it else "$it.zip" })
        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
            sourceDir.walkTopDown().filter { it.isFile && !it.name.startsWith(".") }.forEach { file ->
                val relPath = file.relativeTo(sourceDir).path.replace('\\', '/')
                zos.putNextEntry(ZipEntry(relPath))
                FileInputStream(file).use { fis -> fis.copyTo(zos) }
                zos.closeEntry()
            }
        }
        zipFile
    }

    fun exportZipToUri(sourceDir: File, destUri: Uri): Result<Long> = runCatching {
        val temp = exportDirectoryToZip(sourceDir, "${sourceDir.name}.zip").getOrThrow()
        context.contentResolver.openOutputStream(destUri)?.use { out ->
            FileInputStream(temp).use { fis -> fis.copyTo(out) }
        } ?: error("Cannot write destination URI")
        temp.length()
    }

    // ---- Drafts (Crash Recovery) ----
    fun saveDraft(tabId: String, content: String) {
        atomicWriteFile(File(draftsRoot, "$tabId.draft"), content)
    }

    fun loadDraft(tabId: String): String? {
        val f = File(draftsRoot, "$tabId.draft")
        return if (f.exists()) runCatching { f.readText() }.getOrNull() else null
    }

    fun clearDraft(tabId: String) {
        File(draftsRoot, "$tabId.draft").delete()
    }

    // ---- Global Search ----
    fun searchInDirectory(
        rootDir: File,
        query: String,
        caseSensitive: Boolean,
        wholeWord: Boolean,
        useRegex: Boolean,
        projectId: String? = null,
        maxResults: Int = 200,
    ): List<GlobalSearchMatch> {
        if (query.isEmpty() || !rootDir.exists()) return emptyList()
        val regex = try {
            val pattern = when {
                useRegex -> query
                wholeWord -> "\\b${Regex.escape(query)}\\b"
                else -> Regex.escape(query)
            }
            val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            Regex(pattern, options)
        } catch (_: Exception) {
            return emptyList()
        }
        val matches = mutableListOf<GlobalSearchMatch>()
        for (file in rootDir.walkTopDown()) {
            if (matches.size >= maxResults) break
            if (!file.isFile || file.name.startsWith(".") || file.length() > 2_000_000L) continue
            val lines = runCatching { file.readLines() }.getOrNull() ?: continue
            lines.forEachIndexed { idx, line ->
                if (matches.size >= maxResults) return@forEachIndexed
                val m = regex.find(line)
                if (m != null) {
                    matches += GlobalSearchMatch(
                        fileName = file.name,
                        filePath = file.absolutePath,
                        source = FileSource.INTERNAL,
                        lineNumber = idx + 1,
                        linePreview = line.trim().take(120),
                        matchStartInLine = m.range.first,
                        projectId = projectId,
                    )
                }
            }
        }
        return matches
    }

    fun replaceInDirectory(
        rootDir: File,
        query: String,
        replacement: String,
        caseSensitive: Boolean,
        wholeWord: Boolean,
        useRegex: Boolean,
    ): Int {
        if (query.isEmpty() || !rootDir.exists()) return 0
        val regex = try {
            val pattern = when {
                useRegex -> query
                wholeWord -> "\\b${Regex.escape(query)}\\b"
                else -> Regex.escape(query)
            }
            val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            Regex(pattern, options)
        } catch (_: Exception) {
            return 0
        }
        var totalReplacements = 0
        for (file in rootDir.walkTopDown()) {
            if (!file.isFile || file.name.startsWith(".") || file.length() > 2_000_000L) continue
            val text = runCatching { file.readText() }.getOrNull() ?: continue
            val count = regex.findAll(text).count()
            if (count > 0) {
                val updated = if (useRegex) regex.replace(text, replacement) else regex.replace(text) { replacement }
                atomicWriteFile(file, updated)
                totalReplacements += count
            }
        }
        return totalReplacements
    }

    // ---- Metadata JSON Persistence ----
    fun loadRecents(): List<FileRecord> {
        if (!recentsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(recentsFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                FileRecord(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    name = o.getString("name"),
                    path = o.getString("path"),
                    source = if (o.optString("source") == "SAF") FileSource.SAF else FileSource.INTERNAL,
                    extension = o.optString("extension"),
                    sizeBytes = o.optLong("sizeBytes"),
                    lastModified = o.optLong("lastModified"),
                    isFavorite = o.optBoolean("isFavorite"),
                    isPinned = o.optBoolean("isPinned"),
                    encoding = o.optString("encoding", "UTF-8"),
                    projectId = o.optString("projectId").takeIf { it.isNotEmpty() },
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveRecents(items: List<FileRecord>) {
        val arr = JSONArray()
        items.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("name", r.name)
                put("path", r.path)
                put("source", r.source.name)
                put("extension", r.extension)
                put("sizeBytes", r.sizeBytes)
                put("lastModified", r.lastModified)
                put("isFavorite", r.isFavorite)
                put("isPinned", r.isPinned)
                put("encoding", r.encoding)
                put("projectId", r.projectId ?: "")
            })
        }
        atomicWriteFile(recentsFile, arr.toString())
    }

    fun loadProjects(): List<ProjectRecord> {
        if (!projectsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(projectsFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val rootPath = o.getString("rootPath")
                val src = if (o.optString("source") == "SAF") FileSource.SAF else FileSource.INTERNAL
                val count = if (src == FileSource.INTERNAL) countFilesRecursive(File(rootPath)) else o.optInt("fileCount")
                ProjectRecord(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    name = o.getString("name"),
                    rootPath = rootPath,
                    source = src,
                    mainFile = o.optString("mainFile", "index.html"),
                    templateId = o.optString("templateId", "html_basic"),
                    createdAt = o.optLong("createdAt"),
                    lastOpenedAt = o.optLong("lastOpenedAt"),
                    fileCount = count,
                    autoRefreshPreview = o.optBoolean("autoRefreshPreview", true),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveProjects(items: List<ProjectRecord>) {
        val arr = JSONArray()
        items.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("rootPath", p.rootPath)
                put("source", p.source.name)
                put("mainFile", p.mainFile)
                put("templateId", p.templateId)
                put("createdAt", p.createdAt)
                put("lastOpenedAt", p.lastOpenedAt)
                put("fileCount", p.fileCount)
                put("autoRefreshPreview", p.autoRefreshPreview)
            })
        }
        atomicWriteFile(projectsFile, arr.toString())
    }

    fun loadSnippets(): List<SnippetItem> {
        val custom = if (!snippetsFile.exists()) emptyList() else runCatching {
            val arr = JSONArray(snippetsFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SnippetItem(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    title = o.getString("title"),
                    category = o.optString("category", "Custom"),
                    language = o.optString("language", "Plain Text"),
                    code = o.optString("code"),
                    description = o.optString("description"),
                    isBuiltIn = false,
                )
            }
        }.getOrDefault(emptyList())
        return custom + DefaultSnippets.builtIn
    }

    fun saveCustomSnippets(all: List<SnippetItem>) {
        val arr = JSONArray()
        all.filter { !it.isBuiltIn }.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("category", s.category)
                put("language", s.language)
                put("code", s.code)
                put("description", s.description)
            })
        }
        atomicWriteFile(snippetsFile, arr.toString())
    }

    fun exportSnippetsJson(snippets: List<SnippetItem>): String {
        val arr = JSONArray()
        snippets.forEach { s ->
            arr.put(JSONObject().apply {
                put("title", s.title)
                put("category", s.category)
                put("language", s.language)
                put("description", s.description)
                put("code", s.code)
            })
        }
        return arr.toString(2)
    }

    fun importSnippetsJson(rawJson: String): Result<List<SnippetItem>> = runCatching {
        val arr = JSONArray(rawJson)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SnippetItem(
                title = o.getString("title"),
                category = o.optString("category", "Imported"),
                language = o.optString("language", "Plain Text"),
                code = o.optString("code"),
                description = o.optString("description"),
                isBuiltIn = false,
            )
        }
    }

    fun saveSessionTabs(tabs: List<EditorTab>, activeTabId: String?) {
        val root = JSONObject().apply {
            put("activeId", activeTabId ?: "")
            val arr = JSONArray()
            tabs.take(16).forEach { t ->
                arr.put(JSONObject().apply {
                    put("id", t.id)
                    put("fileName", t.fileName)
                    put("path", t.path ?: "")
                    put("source", t.source.name)
                    put("encoding", t.encoding)
                    put("manualLanguage", t.manualLanguage?.name ?: "")
                    put("projectId", t.projectId ?: "")
                    put("cursorIndex", t.cursorIndex)
                    put("selectionEnd", t.selectionEnd)
                })
                if (t.isDirty || (t.path == null && t.content.isNotEmpty())) saveDraft(t.id, t.content) else clearDraft(t.id)
            }
            put("tabs", arr)
        }
        atomicWriteFile(tabsFile, root.toString())
    }

    fun loadSessionTabs(): Pair<List<EditorTab>, String?> {
        if (!tabsFile.exists()) return emptyList<EditorTab>() to null
        return runCatching {
            val root = JSONObject(tabsFile.readText())
            val activeId = root.optString("activeId").takeIf { it.isNotEmpty() }
            val arr = root.getJSONArray("tabs")
            val tabs = mutableListOf<EditorTab>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.getString("id")
                val fileName = o.getString("fileName")
                val path = o.optString("path").takeIf { it.isNotEmpty() }
                val source = if (o.optString("source") == "SAF") FileSource.SAF else FileSource.INTERNAL
                val encoding = o.optString("encoding", "UTF-8")
                val savedContent = if (path != null) {
                    readFileText(path, source, encoding).getOrDefault("")
                } else ""
                val draft = loadDraft(id)
                val content = draft ?: savedContent
                val manual = o.optString("manualLanguage").takeIf { it.isNotEmpty() }?.let { CodeLanguage.fromName(it) }
                val cur = o.optInt("cursorIndex", 0).coerceIn(0, content.length)
                val selEnd = o.optInt("selectionEnd", cur).coerceIn(0, content.length)
                tabs += EditorTab(
                    id = id,
                    fileName = fileName,
                    path = path,
                    source = source,
                    content = content,
                    savedContent = savedContent,
                    encoding = encoding,
                    cursorIndex = cur,
                    selectionEnd = selEnd,
                    manualLanguage = manual,
                    projectId = o.optString("projectId").takeIf { it.isNotEmpty() },
                )
            }
            tabs to activeId
        }.getOrDefault(emptyList<EditorTab>() to null)
    }

    fun loadFavoriteFolders(): List<FavoriteFolder> {
        if (!favFoldersFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(favFoldersFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                FavoriteFolder(
                    name = o.getString("name"),
                    path = o.getString("path"),
                    source = if (o.optString("source") == "SAF") FileSource.SAF else FileSource.INTERNAL,
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveFavoriteFolders(items: List<FavoriteFolder>) {
        val arr = JSONArray()
        items.forEach { f ->
            arr.put(JSONObject().apply {
                put("name", f.name)
                put("path", f.path)
                put("source", f.source.name)
            })
        }
        atomicWriteFile(favFoldersFile, arr.toString())
    }

    fun clearTemporaryCache(): Long {
        var cleared = 0L
        context.cacheDir.listFiles()?.forEach { child ->
            cleared += child.walkBottomUp().sumOf { if (it.isFile) it.length() else 0L }
            child.deleteRecursively()
        }
        exportsDir.mkdirs()
        return cleared
    }

    private fun sanitizeFileName(raw: String): String =
        raw.trim().replace(Regex("""[/\\:*?"<>|]"""), "_").ifBlank { "untitled.txt" }
}
