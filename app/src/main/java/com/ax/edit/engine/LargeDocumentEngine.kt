package com.ax.edit.engine

import android.net.Uri
import android.content.Context
import kotlinx.coroutines.ensureActive
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

/**
 * Metadata detected quickly before or during opening a file.
 */
data class FileInspection(
    val byteSize: Long,
    val estimatedLines: Int,
    val maxSampleLineLength: Int,
    val isLargeFile: Boolean,
    val isVeryLargeFile: Boolean,
    val isMinifiedLine: Boolean,
    val reason: String,
    val memoryWarning: String? = null,
)

data class LargeSearchResult(
    val lineIndex: Int, // 0-based
    val lineNumber: Int, // 1-based
    val column: Int, // 0-based
    val snippet: String,
)

data class LargeLineDelta(
    val lineIndex: Int,
    val oldText: String,
    val newText: String,
) {
    val approxBytes: Long get() = (oldText.length + newText.length) * 2L + 48L
}

/**
 * Memory-bounded undo/redo stack using compact line-level deltas
 * instead of snapshotting the entire multi-megabyte document.
 */
class LargeEditHistory(
    private val maxEntries: Int = 120,
    private val maxBytes: Long = 8L * 1024L * 1024L,
) {
    private val undoDeque = ArrayDeque<LargeLineDelta>()
    private val redoDeque = ArrayDeque<LargeLineDelta>()
    private var totalBytes: Long = 0L

    val canUndo: Boolean get() = undoDeque.isNotEmpty()
    val canRedo: Boolean get() = redoDeque.isNotEmpty()
    val approxMemoryBytes: Long get() = totalBytes

    fun push(delta: LargeLineDelta) {
        if (delta.oldText == delta.newText) return
        // Drop redo branch
        while (redoDeque.isNotEmpty()) {
            totalBytes -= redoDeque.removeLast().approxBytes
        }
        undoDeque.addLast(delta)
        totalBytes += delta.approxBytes
        while (undoDeque.size > maxEntries || totalBytes > maxBytes) {
            if (undoDeque.isEmpty()) break
            totalBytes -= undoDeque.removeFirst().approxBytes
        }
        if (totalBytes < 0L) totalBytes = 0L
    }

    fun undo(): LargeLineDelta? {
        if (undoDeque.isEmpty()) return null
        val d = undoDeque.removeLast()
        redoDeque.addLast(d)
        return d
    }

    fun redo(): LargeLineDelta? {
        if (redoDeque.isEmpty()) return null
        val d = redoDeque.removeLast()
        undoDeque.addLast(d)
        return d
    }

    fun clear() {
        undoDeque.clear()
        redoDeque.clear()
        totalBytes = 0L
    }
}

/**
 * Chunked line-indexed document engine capable of opening, virtual-scrolling,
 * searching, editing, undoing, and safely streaming-saving large files
 * (100k+ lines, 5-50MB+, or minified single-line bundles) without ever
 * allocating the entire document as a single contiguous Kotlin [String].
 */
class LargeDocument private constructor(
    private val chunks: MutableList<MutableList<String>>,
    val sourcePath: String?,
    val encoding: String,
    initialByteSize: Long,
    initialMaxLineLength: Int,
    val isTruncated: Boolean = false,
    val truncationNotice: String? = null,
) {
    private val chunkLineOffsets = ArrayList<Int>(chunks.size + 1)
    private var cachedTotalLines: Int = 0
    private var dirtyLineCount: Int = 0
    private val revisionCounter = AtomicLong(1L)

    @Volatile
    var byteSize: Long = initialByteSize
        private set

    @Volatile
    var maxLineLength: Int = initialMaxLineLength
        private set

    @Volatile
    var isDirty: Boolean = false
        private set

    val revision: Long get() = revisionCounter.get()
    val history = LargeEditHistory()

    init {
        rebuildChunkIndex()
    }

    val lineCount: Int get() = cachedTotalLines
    val chunkCount: Int get() = chunks.size

    private fun rebuildChunkIndex() {
        chunkLineOffsets.clear()
        var acc = 0
        for (chunk in chunks) {
            chunkLineOffsets.add(acc)
            acc += chunk.size
        }
        chunkLineOffsets.add(acc)
        cachedTotalLines = acc.coerceAtLeast(1)
    }

    /** Binary search locating (chunkIndex, indexInsideChunk) for a 0-based line index. */
    private fun locateLine(lineIndex: Int): Pair<Int, Int> {
        val safe = lineIndex.coerceIn(0, (cachedTotalLines - 1).coerceAtLeast(0))
        var lo = 0
        var hi = chunks.size - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val start = chunkLineOffsets[mid]
            val end = chunkLineOffsets[mid + 1]
            when {
                safe < start -> hi = mid - 1
                safe >= end -> lo = mid + 1
                else -> return mid to (safe - start)
            }
        }
        return (chunks.lastIndex.coerceAtLeast(0)) to 0
    }

    fun getLine(lineIndex: Int): String {
        if (chunks.isEmpty()) return ""
        val (ci, li) = locateLine(lineIndex)
        return chunks[ci].getOrElse(li) { "" }
    }

    /**
     * Returns a safe viewport slice for minified / ultra-long lines
     * so Jetpack Compose never measures a multi-megabyte single line.
     */
    fun getLineWindow(lineIndex: Int, startChar: Int, maxChars: Int = MAX_SEGMENT_CHARS): String {
        val full = getLine(lineIndex)
        if (full.length <= maxChars && startChar <= 0) return full
        val safeStart = startChar.coerceIn(0, full.length)
        val safeEnd = (safeStart + maxChars).coerceAtMost(full.length)
        return full.substring(safeStart, safeEnd)
    }

    fun setLine(lineIndex: Int, newText: String, recordUndo: Boolean = true): Boolean {
        if (chunks.isEmpty()) return false
        val clean = newText.replace("\r\n", "\n").replace('\r', '\n')
        val (ci, li) = locateLine(lineIndex)
        val old = chunks[ci][li]
        if (old == clean) return false
        if (recordUndo) {
            history.push(LargeLineDelta(lineIndex, old, clean))
        }
        val deltaBytes = (clean.length - old.length).toLong()
        chunks[ci][li] = clean
        byteSize = (byteSize + deltaBytes).coerceAtLeast(0L)
        if (clean.length > maxLineLength) maxLineLength = clean.length
        dirtyLineCount++
        isDirty = true
        revisionCounter.incrementAndGet()
        return true
    }

    /** Replaces only a window inside a very long minified line without copying outside slices in UI. */
    fun replaceLineWindow(lineIndex: Int, startChar: Int, oldWindowLength: Int, replacement: String): Boolean {
        val full = getLine(lineIndex)
        val safeStart = startChar.coerceIn(0, full.length)
        val safeEnd = (safeStart + oldWindowLength).coerceIn(safeStart, full.length)
        val updated = buildString(full.length - (safeEnd - safeStart) + replacement.length) {
            append(full, 0, safeStart)
            append(replacement)
            append(full, safeEnd, full.length)
        }
        return setLine(lineIndex, updated, recordUndo = true)
    }

    fun insertLineAfter(lineIndex: Int, text: String = "") {
        val (ci, li) = locateLine(lineIndex)
        chunks[ci].add(li + 1, text)
        if (chunks[ci].size >= CHUNK_SPLIT_SIZE) {
            splitChunk(ci)
        } else {
            rebuildChunkIndex()
        }
        byteSize += text.length + 1L
        isDirty = true
        dirtyLineCount++
        revisionCounter.incrementAndGet()
    }

    fun deleteLine(lineIndex: Int): Boolean {
        if (cachedTotalLines <= 1) {
            return setLine(0, "", recordUndo = true)
        }
        val (ci, li) = locateLine(lineIndex)
        val removed = chunks[ci].removeAt(li)
        if (chunks[ci].isEmpty() && chunks.size > 1) {
            chunks.removeAt(ci)
        }
        rebuildChunkIndex()
        byteSize = (byteSize - removed.length - 1L).coerceAtLeast(0L)
        isDirty = true
        dirtyLineCount++
        revisionCounter.incrementAndGet()
        return true
    }

    fun undo(): Int? {
        val delta = history.undo() ?: return null
        setLine(delta.lineIndex, delta.oldText, recordUndo = false)
        return delta.lineIndex
    }

    fun redo(): Int? {
        val delta = history.redo() ?: return null
        setLine(delta.lineIndex, delta.newText, recordUndo = false)
        return delta.lineIndex
    }

    private fun splitChunk(index: Int) {
        val source = chunks[index]
        val half = source.size / 2
        val right = ArrayList(source.subList(half, source.size))
        source.subList(half, source.size).clear()
        chunks.add(index + 1, right)
        rebuildChunkIndex()
    }

    fun markSaved() {
        isDirty = false
        dirtyLineCount = 0
        revisionCounter.incrementAndGet()
    }

    /**
     * Cancellable streaming search across chunks — never concatenates the entire file.
     */
    suspend fun search(
        query: String,
        caseSensitive: Boolean = false,
        maxHits: Int = 500,
    ): List<LargeSearchResult> {
        if (query.isEmpty()) return emptyList()
        val hits = ArrayList<LargeSearchResult>(minOf(64, maxHits))
        var globalLine = 0
        for (chunk in chunks) {
            coroutineContext.ensureActive()
            for (line in chunk) {
                val col = line.indexOf(query, startIndex = 0, ignoreCase = !caseSensitive)
                if (col >= 0) {
                    val snipStart = (col - 30).coerceAtLeast(0)
                    val snipEnd = (col + query.length + 50).coerceAtMost(line.length)
                    val snippet = line.substring(snipStart, snipEnd)
                    hits.add(LargeSearchResult(globalLine, globalLine + 1, col, snippet))
                    if (hits.size >= maxHits) return hits
                }
                globalLine++
            }
        }
        return hits
    }

    /**
     * Streaming write to any [BufferedWriter] without materializing the full file string.
     */
    fun streamWriteTo(writer: BufferedWriter): Long {
        var charsWritten = 0L
        val totalChunks = chunks.size
        chunks.forEachIndexed { cIdx, chunk ->
            val lastChunk = cIdx == totalChunks - 1
            chunk.forEachIndexed { lIdx, line ->
                writer.write(line)
                charsWritten += line.length
                val isVeryLastLine = lastChunk && lIdx == chunk.lastIndex
                if (!isVeryLastLine) {
                    writer.newLine()
                    charsWritten += 1
                }
            }
        }
        writer.flush()
        return charsWritten
    }

    /**
     * Safe atomic save for internal files:
     * 1. Streams to sibling temp file
     * 2. fsyncs file descriptor
     * 3. Verifies written size > 0 when document has content
     * 4. Atomically replaces original (never destroys original on failure)
     */
    fun saveToFileAtomically(target: File): Result<Long> = runCatching {
        if (isTruncated) {
            error("File dibuka dalam mode terbatas (read-truncated). Simpan sebagai salinan baru untuk melindungi data asli.")
        }
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, ".${target.name}.${System.nanoTime()}.axtmp")
        val charset = resolveCharset(encoding)
        try {
            FileOutputStream(tmp).use { fos ->
                val writer = BufferedWriter(OutputStreamWriter(fos, charset), 64 * 1024)
                val written = streamWriteTo(writer)
                if (written == 0L && cachedTotalLines > 1) {
                    error("Verifikasi penyimpanan gagal: hasil 0 byte")
                }
                writer.flush()
                fos.flush()
                fos.fd.sync()
            }
            if (target.exists()) {
                if (!tmp.renameTo(target)) {
                    // Fallback copy + verify size
                    tmp.copyTo(target, overwrite = true)
                    if (target.length() != tmp.length()) {
                        error("Verifikasi ukuran setelah salin gagal")
                    }
                    tmp.delete()
                }
            } else {
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
            }
            byteSize = target.length()
            markSaved()
            target.length()
        } catch (e: Throwable) {
            runCatching { if (tmp.exists()) tmp.delete() }
            throw e
        }
    }

    /** Safe streaming save to a Storage Access Framework (SAF) URI. */
    fun saveToSafUri(context: Context, uri: Uri): Result<Long> = runCatching {
        if (isTruncated) {
            error("File dibuka dalam mode terbatas. Gunakan Save As agar file asli tetap aman.")
        }
        val charset = resolveCharset(encoding)
        val out = context.contentResolver.openOutputStream(uri, "wt")
            ?: error("Tidak dapat membuka URI untuk menulis: $uri")
        var approxBytes = 0L
        out.use { stream ->
            BufferedWriter(OutputStreamWriter(BufferedOutputStream(stream, 64 * 1024), charset), 64 * 1024).use { writer ->
                approxBytes = streamWriteTo(writer)
            }
        }
        markSaved()
        approxBytes
    }

    companion object {
        const val CHUNK_SIZE = 256
        const val CHUNK_SPLIT_SIZE = 512
        const val MAX_SEGMENT_CHARS = 2048
        const val DEFAULT_LARGE_FILE_BYTES = 256L * 1024L // 256 KB
        const val VERY_LARGE_FILE_BYTES = 5L * 1024L * 1024L // 5 MB
        const val LARGE_FILE_LINES = 2_500
        const val MINIFIED_LINE_CHARS = 1_500

        fun resolveCharset(name: String): Charset = try {
            Charset.forName(name)
        } catch (_: Exception) {
            Charsets.UTF_8
        }

        /**
         * Fast header-sampling inspection without loading the whole file into memory.
         */
        fun inspectStream(
            byteSize: Long,
            streamProvider: () -> InputStream?,
            encoding: String = "UTF-8",
            largeThresholdBytes: Long = DEFAULT_LARGE_FILE_BYTES,
        ): FileInspection {
            val charset = resolveCharset(encoding)
            val decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
            var sampleNewlines = 0
            var currentLineLen = 0
            var maxLineLen = 0
            var sampleBytes = 0
            val sampleCap = 128 * 1024
            try {
                streamProvider()?.use { raw ->
                    BufferedReader(InputStreamReader(BufferedInputStream(raw, 16 * 1024), decoder)).use { reader ->
                        val buf = CharArray(8192)
                        while (sampleBytes < sampleCap) {
                            val read = reader.read(buf)
                            if (read <= 0) break
                            sampleBytes += read
                            for (i in 0 until read) {
                                if (buf[i] == '\n') {
                                    sampleNewlines++
                                    if (currentLineLen > maxLineLen) maxLineLen = currentLineLen
                                    currentLineLen = 0
                                } else {
                                    currentLineLen++
                                }
                            }
                        }
                        if (currentLineLen > maxLineLen) maxLineLen = currentLineLen
                    }
                }
            } catch (_: Exception) {
                // Keep safe defaults
            }

            val estLines = if (sampleBytes > 0 && byteSize > sampleBytes) {
                ((sampleNewlines.coerceAtLeast(1).toDouble() / sampleBytes.toDouble()) * byteSize).toInt().coerceAtLeast(1)
            } else {
                sampleNewlines + 1
            }
            val isMinified = maxLineLen >= MINIFIED_LINE_CHARS
            val isLarge = byteSize >= largeThresholdBytes || estLines >= LARGE_FILE_LINES || isMinified
            val isVeryLarge = byteSize >= VERY_LARGE_FILE_BYTES || estLines >= 50_000

            val rt = Runtime.getRuntime()
            val freeHeadroom = rt.maxMemory() - (rt.totalMemory() - rt.freeMemory())
            val memoryWarning = when {
                byteSize > freeHeadroom / 2 -> "Ukuran file mendekati batas memori bebas heap. Gunakan Mode File Besar hemat memori."
                isVeryLarge -> "File sangat besar (${formatBytes(byteSize)}, ~$estLines baris). Mode Virtualized aktif otomatis."
                isMinified -> "Terdeteksi baris sangat panjang ($maxLineLen karakter, kemungkinan minified). Segmentasi aktif otomatis."
                else -> null
            }

            val reason = when {
                isMinified -> "Baris minified (${maxLineLen} char)"
                byteSize >= largeThresholdBytes -> "Ukuran besar (${formatBytes(byteSize)})"
                estLines >= LARGE_FILE_LINES -> "Banyak baris (~$estLines)"
                else -> "Normal"
            }

            return FileInspection(
                byteSize = byteSize,
                estimatedLines = estLines,
                maxSampleLineLength = maxLineLen,
                isLargeFile = isLarge,
                isVeryLargeFile = isVeryLarge,
                isMinifiedLine = isMinified,
                reason = reason,
                memoryWarning = memoryWarning,
            )
        }

        fun inspectFile(
            file: File,
            encoding: String = "UTF-8",
            largeThresholdBytes: Long = DEFAULT_LARGE_FILE_BYTES,
        ): FileInspection = inspectStream(
            byteSize = if (file.exists()) file.length() else 0L,
            streamProvider = { if (file.exists()) FileInputStream(file) else null },
            encoding = encoding,
            largeThresholdBytes = largeThresholdBytes,
        )

        /**
         * Streams an [InputStream] into chunked line storage with memory protection.
         * Never throws OOM silently: if heap headroom drops dangerously low during read,
         * stops cleanly and marks [isTruncated] = true with an honest user notice.
         */
        fun loadFromStream(
            stream: InputStream,
            sourcePath: String?,
            encoding: String = "UTF-8",
            expectedBytes: Long = 0L,
            maxSafeHeapRatio: Double = 0.78,
        ): LargeDocument {
            val charset = resolveCharset(encoding)
            val decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
            val chunks = mutableListOf<MutableList<String>>()
            var currentChunk = ArrayList<String>(CHUNK_SIZE)
            var maxLineLen = 0
            var totalChars = 0L
            var linesRead = 0
            var truncated = false
            var notice: String? = null

            val rt = Runtime.getRuntime()
            BufferedReader(InputStreamReader(BufferedInputStream(stream, 64 * 1024), decoder), 64 * 1024).use { reader ->
                val lineBuf = StringBuilder(256)
                val charBuf = CharArray(16 * 1024)
                var readCount: Int
                loop@ while (reader.read(charBuf).also { readCount = it } != -1) {
                    for (i in 0 until readCount) {
                        val c = charBuf[i]
                        if (c == '\r') continue
                        if (c == '\n') {
                            val line = lineBuf.toString()
                            lineBuf.setLength(0)
                            if (line.length > maxLineLen) maxLineLen = line.length
                            currentChunk.add(line)
                            totalChars += line.length + 1
                            linesRead++
                            if (currentChunk.size >= CHUNK_SIZE) {
                                chunks.add(currentChunk)
                                currentChunk = ArrayList(CHUNK_SIZE)
                                if (chunks.size % 16 == 0) {
                                    val used = rt.totalMemory() - rt.freeMemory()
                                    if (used.toDouble() / rt.maxMemory().toDouble() > maxSafeHeapRatio) {
                                        truncated = true
                                        notice = "Pembacaan dihentikan aman pada baris $linesRead untuk mencegah OutOfMemory (memori heap tinggi)."
                                        break@loop
                                    }
                                }
                            }
                        } else {
                            lineBuf.append(c)
                        }
                    }
                }
                if (!truncated && (lineBuf.isNotEmpty() || (chunks.isEmpty() && currentChunk.isEmpty()))) {
                    val last = lineBuf.toString()
                    if (last.length > maxLineLen) maxLineLen = last.length
                    currentChunk.add(last)
                    totalChars += last.length
                }
                if (currentChunk.isNotEmpty()) {
                    chunks.add(currentChunk)
                }
            }
            if (chunks.isEmpty()) {
                chunks.add(mutableListOf(""))
            }
            return LargeDocument(
                chunks = chunks,
                sourcePath = sourcePath,
                encoding = encoding,
                initialByteSize = if (expectedBytes > 0L && !truncated) expectedBytes else totalChars,
                initialMaxLineLength = maxLineLen,
                isTruncated = truncated,
                truncationNotice = notice,
            )
        }

        fun loadFromFile(
            file: File,
            encoding: String = "UTF-8",
        ): Result<LargeDocument> = runCatching {
            require(file.exists()) { "File tidak ditemukan: ${file.name}" }
            FileInputStream(file).use { fis ->
                loadFromStream(fis, file.absolutePath, encoding, expectedBytes = file.length())
            }
        }

        fun fromString(
            content: String,
            sourcePath: String? = null,
            encoding: String = "UTF-8",
        ): LargeDocument {
            val chunks = mutableListOf<MutableList<String>>()
            var current = ArrayList<String>(CHUNK_SIZE)
            var maxLen = 0
            val lines = content.replace("\r\n", "\n").replace('\r', '\n').split('\n')
            for (line in lines) {
                if (line.length > maxLen) maxLen = line.length
                current.add(line)
                if (current.size >= CHUNK_SIZE) {
                    chunks.add(current)
                    current = ArrayList(CHUNK_SIZE)
                }
            }
            if (current.isNotEmpty() || chunks.isEmpty()) {
                chunks.add(current)
            }
            return LargeDocument(
                chunks = chunks,
                sourcePath = sourcePath,
                encoding = encoding,
                initialByteSize = content.toByteArray(resolveCharset(encoding)).size.toLong(),
                initialMaxLineLength = maxLen,
            )
        }

        fun formatBytes(bytes: Long): String {
            return when {
                bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
                bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
                else -> "$bytes B"
            }
        }
    }
}
