package com.ax.edit.server

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Result of resolving a normalized request path inside a preview project root.
 */
sealed class ResolvedResource {
    data class Found(
        val relativePath: String,
        val fileName: String,
        val length: Long,
        val openStream: () -> InputStream,
    ) : ResolvedResource()

    data class NotFound(
        val requestedPath: String,
        val reason: String,
    ) : ResolvedResource()

    data class Forbidden(
        val requestedPath: String,
        val reason: String,
    ) : ResolvedResource()
}

/**
 * Abstraction layer allowing [LocalhostServer] to serve multi-file projects
 * from either standard Android filesystem directories or Storage Access Framework (SAF) tree URIs.
 */
interface PreviewFileResolver {
    val rootId: String
    val displayName: String

    fun listHtmlFiles(limit: Int = 200): List<String>

    fun existsFile(relativePath: String): Boolean

    fun resolve(normalizedPath: String, defaultEntry: String): ResolvedResource

    fun close() {}
}

/**
 * URL path normalization utilities (RFC-3986 safe: preserves literal '+' signs in filenames).
 */
object PreviewPathUtils {

    /**
     * Strips query/fragment and decodes percent-encoded UTF-8 sequences without turning '+' into space.
     */
    fun decodeUrlPath(rawTarget: String): Result<String> = runCatching {
        val stripped = rawTarget.substringBefore('?').substringBefore('#')
        if (stripped.isEmpty()) return@runCatching "/"
        val bytes = ArrayList<Byte>(stripped.length)
        var i = 0
        while (i < stripped.length) {
            val ch = stripped[i]
            if (ch == '%') {
                require(i + 2 < stripped.length) { "Truncated percent-encoding" }
                val hi = stripped[i + 1].digitToIntOrNull(16) ?: error("Invalid hex escape")
                val lo = stripped[i + 2].digitToIntOrNull(16) ?: error("Invalid hex escape")
                bytes.add(((hi shl 4) or lo).toByte())
                i += 3
            } else {
                val utf8 = ch.toString().toByteArray(Charsets.UTF_8)
                utf8.forEach { bytes.add(it) }
                i++
            }
        }
        String(bytes.toByteArray(), Charsets.UTF_8)
    }

    /**
     * Encodes each path segment for safe use in http://127.0.0.1 URLs.
     * Spaces become %20, literal '+' becomes %2B, slashes stay '/'.
     */
    fun encodeUrlPath(relativePath: String): String {
        val clean = relativePath.replace('\\', '/').trimStart('/')
        if (clean.isEmpty()) return ""
        return clean.split('/').filter { it.isNotEmpty() }.joinToString("/") { seg ->
            val utf8 = seg.toByteArray(Charsets.UTF_8)
            buildString(utf8.size * 2) {
                for (b in utf8) {
                    val v = b.toInt() and 0xFF
                    val c = v.toChar()
                    val unreserved = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' ||
                        c == '-' || c == '.' || c == '_' || c == '~'
                    if (unreserved) {
                        append(c)
                    } else {
                        append('%')
                        append("0123456789ABCDEF"[v ushr 4])
                        append("0123456789ABCDEF"[v and 0x0F])
                    }
                }
            }
        }
    }

    /**
     * Normalizes a relative path and detects traversal attempts outside root.
     * Returns null if null bytes or '..' escaping root are detected.
     */
    fun normalizeRelativePath(rawPath: String): String? {
        if (rawPath.contains('\u0000')) return null
        val unified = rawPath.replace('\\', '/')
        val segments = ArrayDeque<String>()
        for (part in unified.split('/')) {
            when {
                part.isEmpty() || part == "." -> continue
                part == ".." -> {
                    if (segments.isEmpty()) return null // traversal above root
                    segments.removeLast()
                }
                else -> segments.addLast(part)
            }
        }
        return segments.joinToString("/")
    }

    fun resolveEntryPoint(availableHtml: List<String>, requestedEntry: String?): String {
        val normalizedReq = requestedEntry?.let { normalizeRelativePath(it) }?.takeIf { it.isNotEmpty() }
        if (normalizedReq != null) {
            val exact = availableHtml.firstOrNull { it == normalizedReq }
            if (exact != null) return exact
            val ignoreCase = availableHtml.firstOrNull { it.equals(normalizedReq, ignoreCase = true) }
            if (ignoreCase != null) return ignoreCase
        }
        availableHtml.firstOrNull { it.equals("index.html", ignoreCase = true) }?.let { return it }
        availableHtml.firstOrNull { it.equals("index.htm", ignoreCase = true) }?.let { return it }
        availableHtml.firstOrNull { !it.contains('/') }?.let { return it }
        return availableHtml.firstOrNull() ?: (normalizedReq ?: "index.html")
    }

    fun mimeTypeFor(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "html", "htm", "xhtml" -> "text/html; charset=utf-8"
            "css" -> "text/css; charset=utf-8"
            "js", "mjs", "cjs" -> "application/javascript; charset=utf-8"
            "json", "map" -> "application/json; charset=utf-8"
            "xml", "xsd", "plist" -> "application/xml; charset=utf-8"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "avif" -> "image/avif"
            "bmp" -> "image/bmp"
            "ico" -> "image/x-icon"
            "woff" -> "font/woff"
            "woff2" -> "font/woff2"
            "ttf" -> "font/ttf"
            "otf" -> "font/otf"
            "eot" -> "application/vnd.ms-fontobject"
            "txt", "md", "markdown", "log", "ini", "conf" -> "text/plain; charset=utf-8"
            "csv" -> "text/csv; charset=utf-8"
            "wasm" -> "application/wasm"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }
    }
}

/**
 * Standard filesystem resolver confined strictly within [canonicalRoot].
 */
class FilesystemPreviewResolver(rootDir: File) : PreviewFileResolver {

    val canonicalRoot: File = rootDir.canonicalFile
    private val rootPrefix: String = canonicalRoot.canonicalPath.let {
        if (it.endsWith(File.separator)) it else it + File.separator
    }

    override val rootId: String = canonicalRoot.absolutePath
    override val displayName: String = canonicalRoot.name.ifBlank { "Project" }

    override fun listHtmlFiles(limit: Int): List<String> {
        if (!canonicalRoot.exists() || !canonicalRoot.isDirectory) return emptyList()
        return canonicalRoot.walkTopDown()
            .onEnter { dir ->
                !dir.name.startsWith(".") && dir.canonicalPath.let {
                    it == canonicalRoot.canonicalPath || it.startsWith(rootPrefix)
                }
            }
            .filter { file ->
                file.isFile && (file.extension.equals("html", ignoreCase = true) ||
                    file.extension.equals("htm", ignoreCase = true))
            }
            .map { it.relativeTo(canonicalRoot).path.replace('\\', '/') }
            .sortedWith(compareBy<String> { it.contains('/') }.thenBy { it.lowercase() })
            .take(limit)
            .toList()
    }

    override fun existsFile(relativePath: String): Boolean {
        val norm = PreviewPathUtils.normalizeRelativePath(relativePath) ?: return false
        if (norm.isEmpty()) return false
        val candidate = File(canonicalRoot, norm).canonicalFile
        return isInsideRoot(candidate) && candidate.exists() && candidate.isFile
    }

    override fun resolve(normalizedPath: String, defaultEntry: String): ResolvedResource {
        val norm = PreviewPathUtils.normalizeRelativePath(normalizedPath)
            ?: return ResolvedResource.Forbidden(
                requestedPath = normalizedPath,
                reason = "Path traversal atau karakter tidak valid terdeteksi di luar root proyek.",
            )

        val effectiveRel = if (norm.isEmpty()) {
            PreviewPathUtils.normalizeRelativePath(defaultEntry).orEmpty().ifEmpty {
                listHtmlFiles(1).firstOrNull() ?: "index.html"
            }
        } else {
            norm
        }

        var candidate = File(canonicalRoot, effectiveRel).canonicalFile
        if (!isInsideRoot(candidate)) {
            return ResolvedResource.Forbidden(
                requestedPath = normalizedPath,
                reason = "Akses ditolak karena path mengarah ke luar folder proyek (${displayName}).",
            )
        }

        if (candidate.exists() && candidate.isDirectory) {
            val idxHtml = File(candidate, "index.html").canonicalFile
            val idxHtm = File(candidate, "index.htm").canonicalFile
            candidate = when {
                isInsideRoot(idxHtml) && idxHtml.exists() && idxHtml.isFile -> idxHtml
                isInsideRoot(idxHtm) && idxHtm.exists() && idxHtm.isFile -> idxHtm
                else -> {
                    val firstHtml = candidate.listFiles()
                        ?.firstOrNull { it.isFile && (it.extension.equals("html", true) || it.extension.equals("htm", true)) }
                        ?.canonicalFile
                    if (firstHtml != null && isInsideRoot(firstHtml)) firstHtml else idxHtml
                }
            }
            if (!isInsideRoot(candidate)) {
                return ResolvedResource.Forbidden(normalizedPath, "Akses direktori ditolak.")
            }
        }

        if (!candidate.exists() || !candidate.isFile) {
            return ResolvedResource.NotFound(
                requestedPath = "/$effectiveRel",
                reason = if (!canonicalRoot.exists()) {
                    "Folder proyek tidak ditemukan: $displayName"
                } else {
                    "File '$effectiveRel' tidak ada di dalam folder proyek '$displayName'."
                },
            )
        }

        val rel = candidate.relativeTo(canonicalRoot).path.replace('\\', '/')
        return ResolvedResource.Found(
            relativePath = rel,
            fileName = candidate.name,
            length = candidate.length(),
            openStream = { FileInputStream(candidate) },
        )
    }

    private fun isInsideRoot(file: File): Boolean {
        val path = file.canonicalPath
        return path == canonicalRoot.canonicalPath || path.startsWith(rootPrefix)
    }
}

/**
 * Storage Access Framework (SAF) resolver that serves multi-file HTML/CSS/JS/asset projects
 * directly from an Android [DocumentsContract] tree URI without assuming filesystem paths.
 */
class SafTreePreviewResolver(
    private val context: Context,
    private val treeUri: Uri,
    override val displayName: String = "SAF Project",
) : PreviewFileResolver {

    private data class SafNode(
        val docId: String,
        val uri: Uri,
        val name: String,
        val isDir: Boolean,
        val size: Long,
    )

    override val rootId: String = treeUri.toString()
    private val rootDocId: String = DocumentsContract.getTreeDocumentId(treeUri)
    private val dirCache = ConcurrentHashMap<String, List<SafNode>>()

    private fun listChildren(parentDocId: String): List<SafNode> {
        dirCache[parentDocId]?.let { return it }
        val result = mutableListOf<SafNode>()
        try {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
            )
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getString(idIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    if (id == null || name == null) continue
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else ""
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else -1L
                    result += SafNode(
                        docId = id,
                        uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id),
                        name = name,
                        isDir = isDir,
                        size = size,
                    )
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        dirCache[parentDocId] = result
        return result
    }

    fun invalidateCache() {
        dirCache.clear()
    }

    override fun listHtmlFiles(limit: Int): List<String> {
        invalidateCache()
        val found = mutableListOf<String>()
        val queue = ArrayDeque<Pair<String, String>>()
        queue.addLast(rootDocId to "")
        var visitedDirs = 0
        while (queue.isNotEmpty() && found.size < limit && visitedDirs < 60) {
            val (docId, prefix) = queue.removeFirst()
            visitedDirs++
            for (node in listChildren(docId)) {
                val rel = if (prefix.isEmpty()) node.name else "$prefix/${node.name}"
                if (node.isDir) {
                    if (!node.name.startsWith(".")) queue.addLast(node.docId to rel)
                } else {
                    val lower = node.name.lowercase()
                    if (lower.endsWith(".html") || lower.endsWith(".htm")) {
                        found += rel
                    }
                }
            }
        }
        return found.sortedWith(compareBy<String> { it.contains('/') }.thenBy { it.lowercase() })
    }

    override fun existsFile(relativePath: String): Boolean {
        val norm = PreviewPathUtils.normalizeRelativePath(relativePath) ?: return false
        return findNode(norm)?.isDir == false
    }

    override fun resolve(normalizedPath: String, defaultEntry: String): ResolvedResource {
        val norm = PreviewPathUtils.normalizeRelativePath(normalizedPath)
            ?: return ResolvedResource.Forbidden(
                requestedPath = normalizedPath,
                reason = "Path traversal tidak diizinkan pada proyek SAF.",
            )
        val effectiveRel = if (norm.isEmpty()) {
            PreviewPathUtils.normalizeRelativePath(defaultEntry).orEmpty().ifEmpty {
                listHtmlFiles(1).firstOrNull() ?: "index.html"
            }
        } else {
            norm
        }

        // First try cached lookup; if missing, refresh once so newly saved files appear
        var node = findNode(effectiveRel)
        if (node == null) {
            invalidateCache()
            node = findNode(effectiveRel)
        }
        if (node != null && node.isDir) {
            val children = listChildren(node.docId)
            val fallback = children.firstOrNull { !it.isDir && it.name.equals("index.html", true) }
                ?: children.firstOrNull { !it.isDir && it.name.equals("index.htm", true) }
                ?: children.firstOrNull { !it.isDir && it.name.lowercase().let { n -> n.endsWith(".html") || n.endsWith(".htm") } }
            if (fallback != null) {
                val rel = "$effectiveRel/${fallback.name}".trimStart('/')
                return buildFound(rel, fallback)
            }
            return ResolvedResource.NotFound(
                requestedPath = "/$effectiveRel",
                reason = "Folder '$effectiveRel' tidak memiliki file index.html.",
            )
        }
        if (node == null) {
            return ResolvedResource.NotFound(
                requestedPath = "/$effectiveRel",
                reason = "File '$effectiveRel' tidak ditemukan di folder SAF '$displayName'.",
            )
        }
        return buildFound(effectiveRel, node)
    }

    private fun buildFound(rel: String, node: SafNode): ResolvedResource.Found {
        val bytesFallback by lazy {
            runCatching {
                context.contentResolver.openInputStream(node.uri)?.use { it.readBytes() } ?: ByteArray(0)
            }.getOrDefault(ByteArray(0))
        }
        val length = if (node.size >= 0L) node.size else bytesFallback.size.toLong()
        return ResolvedResource.Found(
            relativePath = rel,
            fileName = node.name,
            length = length,
            openStream = {
                if (node.size >= 0L) {
                    context.contentResolver.openInputStream(node.uri) ?: ByteArrayInputStream(ByteArray(0))
                } else {
                    ByteArrayInputStream(bytesFallback)
                }
            },
        )
    }

    private fun findNode(relativePath: String): SafNode? {
        if (relativePath.isEmpty()) return null
        val parts = relativePath.split('/').filter { it.isNotEmpty() }
        var curDocId = rootDocId
        var found: SafNode? = null
        for ((idx, seg) in parts.withIndex()) {
            val children = listChildren(curDocId)
            val match = children.firstOrNull { it.name == seg }
                ?: children.firstOrNull { it.name.equals(seg, ignoreCase = true) }
                ?: return null
            if (idx == parts.lastIndex) {
                found = match
            } else {
                if (!match.isDir) return null
                curDocId = match.docId
            }
        }
        return found
    }

    override fun close() {
        dirCache.clear()
    }
}
