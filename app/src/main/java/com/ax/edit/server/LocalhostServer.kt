package com.ax.edit.server

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lightweight embedded HTTP/1.1 loopback server for multi-file HTML/CSS/JS preview.
 *
 * Security invariants:
 * 1. Binds strictly to loopback 127.0.0.1 (never 0.0.0.0).
 * 2. Uses [PreviewFileResolver] canonical path checks (filesystem) or DocumentsContract tree traversal (SAF).
 * 3. Rejects null bytes and path traversal (../, %2e%2e, backslashes, symlinks outside root).
 * 4. Disables caching (no-store) so live edits always reflect immediately on reload.
 */
class LocalhostServer {

    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var workerPool: ExecutorService? = null
    private val running = AtomicBoolean(false)

    @Volatile
    var resolver: PreviewFileResolver? = null
        private set

    @Volatile
    var rootDir: File? = null
        private set

    @Volatile
    var port: Int = -1
        private set

    @Volatile
    var defaultFile: String = "index.html"
        private set

    val isRunning: Boolean get() = running.get()

    val baseUrl: String get() = if (isRunning && port > 0) "http://127.0.0.1:$port/" else ""

    @Synchronized
    fun start(projectRoot: File, entryFile: String = "index.html"): Result<String> {
        if (!projectRoot.exists() || !projectRoot.isDirectory) {
            return Result.failure(IllegalArgumentException("Project folder does not exist: ${projectRoot.absolutePath}"))
        }
        return startWithResolver(FilesystemPreviewResolver(projectRoot), entryFile)
    }

    @Synchronized
    fun startWithResolver(newResolver: PreviewFileResolver, requestedEntry: String = ""): Result<String> = runCatching {
        val availableHtml = newResolver.listHtmlFiles()
        val resolvedEntry = PreviewPathUtils.resolveEntryPoint(availableHtml, requestedEntry)

        // Reuse existing socket if serving the exact same root to avoid unnecessary restarts
        val currentResolver = resolver
        if (running.get() && port > 0 && serverSocket?.isClosed == false &&
            currentResolver != null && currentResolver.rootId == newResolver.rootId
        ) {
            resolver = newResolver
            rootDir = (newResolver as? FilesystemPreviewResolver)?.canonicalRoot
            defaultFile = resolvedEntry
            return@runCatching buildEntryUrl(port, resolvedEntry)
        }

        stop()

        val loopback = InetAddress.getByName("127.0.0.1")
        val socket = ServerSocket(0, 64, loopback).apply {
            reuseAddress = true
        }
        val threadCounter = AtomicInteger(1)
        val pool = Executors.newFixedThreadPool(8) { r ->
            Thread(r, "ax-preview-worker-${threadCounter.getAndIncrement()}").apply {
                isDaemon = true
            }
        }

        serverSocket = socket
        workerPool = pool
        resolver = newResolver
        rootDir = (newResolver as? FilesystemPreviewResolver)?.canonicalRoot
        port = socket.localPort
        defaultFile = resolvedEntry
        running.set(true)

        val acceptor = Thread({
            while (running.get()) {
                try {
                    val client = socket.accept()
                    if (!running.get()) {
                        runCatching { client.close() }
                        break
                    }
                    pool.execute { handleClient(client) }
                } catch (_: Exception) {
                    if (!running.get()) break
                }
            }
        }, "ax-preview-accept-$port").apply {
            isDaemon = true
        }
        acceptThread = acceptor
        acceptor.start()

        buildEntryUrl(port, resolvedEntry)
    }

    @Synchronized
    fun updateEntryFile(entryFile: String): String {
        val current = resolver ?: return ""
        val available = current.listHtmlFiles()
        val resolved = PreviewPathUtils.resolveEntryPoint(available, entryFile)
        defaultFile = resolved
        return if (isRunning && port > 0) buildEntryUrl(port, resolved) else ""
    }

    @Synchronized
    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread?.interrupt()
        acceptThread = null
        workerPool?.shutdownNow()
        workerPool = null
        runCatching { resolver?.close() }
        resolver = null
        rootDir = null
        port = -1
    }

    private fun buildEntryUrl(activePort: Int, entryFile: String): String {
        val clean = PreviewPathUtils.normalizeRelativePath(entryFile).orEmpty()
        val suffix = if (clean.isEmpty()) "" else PreviewPathUtils.encodeUrlPath(clean)
        return "http://127.0.0.1:$activePort/$suffix"
    }

    private fun handleClient(client: Socket) {
        val activeResolver = resolver ?: return
        val entrySnapshot = defaultFile
        client.soTimeout = 5000
        try {
            client.use { sock ->
                val reader = BufferedReader(InputStreamReader(BufferedInputStream(sock.getInputStream()), Charsets.UTF_8))
                val out = BufferedOutputStream(sock.getOutputStream())
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) {
                    sendPlainError(out, 400, "Bad Request", "Invalid HTTP request", sendBody = true)
                    return
                }
                val method = parts[0].uppercase()
                if (method != "GET" && method != "HEAD") {
                    sendPlainError(out, 405, "Method Not Allowed", "Only GET and HEAD are supported", sendBody = true)
                    return
                }
                // Drain HTTP headers
                var line: String?
                while (reader.readLine().also { line = it } != null && line!!.isNotEmpty()) {
                    // no-op
                }

                val sendBody = method == "GET"
                val decoded = PreviewPathUtils.decodeUrlPath(parts[1]).getOrElse {
                    sendPlainError(out, 400, "Bad Request", "Malformed URL path", sendBody)
                    return
                }

                val result = activeResolver.resolve(decoded, entrySnapshot)
                when (result) {
                    is ResolvedResource.Forbidden -> {
                        sendHtmlError(
                            out = out,
                            code = 403,
                            title = "Forbidden",
                            requestedPath = result.requestedPath,
                            reason = result.reason,
                            entryFile = entrySnapshot,
                            htmlFiles = activeResolver.listHtmlFiles(20),
                            sendBody = sendBody,
                        )
                    }
                    is ResolvedResource.NotFound -> {
                        sendHtmlError(
                            out = out,
                            code = 404,
                            title = "File Not Found",
                            requestedPath = result.requestedPath,
                            reason = result.reason,
                            entryFile = entrySnapshot,
                            htmlFiles = activeResolver.listHtmlFiles(20),
                            sendBody = sendBody,
                        )
                    }
                    is ResolvedResource.Found -> {
                        val mime = PreviewPathUtils.mimeTypeFor(result.fileName)
                        val header = buildString {
                            append("HTTP/1.1 200 OK\r\n")
                            append("Content-Type: $mime\r\n")
                            append("Content-Length: ${result.length}\r\n")
                            append("Cache-Control: no-store, no-cache, must-revalidate\r\n")
                            append("Pragma: no-cache\r\n")
                            append("X-Content-Type-Options: nosniff\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(header.toByteArray(Charsets.US_ASCII))
                        if (sendBody) {
                            result.openStream().use { input ->
                                val buf = ByteArray(16 * 1024)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read <= 0) break
                                    out.write(buf, 0, read)
                                }
                            }
                        }
                        out.flush()
                    }
                }
            }
        } catch (_: Exception) {
            // Client disconnected or timed out
        }
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun sendHtmlError(
        out: BufferedOutputStream,
        code: Int,
        title: String,
        requestedPath: String,
        reason: String,
        entryFile: String,
        htmlFiles: List<String>,
        sendBody: Boolean,
    ) {
        val entryHref = "/" + PreviewPathUtils.encodeUrlPath(entryFile)
        val fileListHtml = if (htmlFiles.isNotEmpty()) {
            val items = htmlFiles.joinToString("") { rel ->
                val href = "/" + PreviewPathUtils.encodeUrlPath(rel)
                "<li><a href=\"$href\">${escapeHtml(rel)}</a></li>"
            }
            "<div class=\"section\"><h3>File HTML yang Tersedia</h3><ul>$items</ul></div>"
        } else {
            "<div class=\"section\"><p class=\"muted\">Tidak ada file HTML ditemukan di root proyek ini.</p></div>"
        }

        val html = """<!DOCTYPE html>
<html lang="id"><head><meta charset="utf-8"/><meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>$code — $title</title>
<style>
*{box-sizing:border-box}
body{margin:0;padding:24px;background:#090909;color:#fff;font-family:system-ui,-apple-system,sans-serif;line-height:1.5}
.box{border:1px solid #303030;background:#141414;padding:20px;border-radius:12px;max-width:540px;margin:0 auto}
h2{margin:0 0 8px;font-size:20px}
h3{margin:16px 0 8px;font-size:13px;text-transform:uppercase;letter-spacing:.05em;color:#a6a6a6}
.meta{background:#0f0f0f;border:1px solid #262626;border-radius:8px;padding:10px 12px;font-family:monospace;font-size:13px;word-break:break-all;margin:12px 0}
.muted{color:#a6a6a6;font-size:14px;margin:6px 0}
.actions{display:flex;flex-wrap:wrap;gap:8px;margin-top:14px}
.btn{display:inline-block;padding:9px 14px;border-radius:8px;border:1px solid #3a3a3a;background:#1d1d1d;color:#fff;text-decoration:none;font-size:13px;font-weight:600;cursor:pointer}
.btn.primary{background:#fff;color:#090909;border-color:#fff}
.section{margin-top:16px;padding-top:14px;border-top:1px solid #262626}
ul{margin:0;padding-left:18px}
li{margin:4px 0}
a{color:#fff;text-decoration:underline;text-underline-offset:3px}
</style></head>
<body><div class="box">
<h2>$code — ${escapeHtml(title)}</h2>
<p class="muted">${escapeHtml(reason)}</p>
<div class="meta">Path diminta: <strong>${escapeHtml(requestedPath)}</strong><br/>Entry point: <strong>/${escapeHtml(entryFile)}</strong></div>
<div class="actions">
<a class="btn" href="javascript:history.back()">← Kembali</a>
<a class="btn primary" href="$entryHref">Buka Entry Point</a>
</div>
$fileListHtml
</div></body></html>"""

        val bytes = html.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 $code $title\r\n")
            append("Content-Type: text/html; charset=utf-8\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.US_ASCII))
        if (sendBody) {
            out.write(bytes)
        }
        out.flush()
    }

    private fun sendPlainError(
        out: BufferedOutputStream,
        code: Int,
        reason: String,
        body: String,
        sendBody: Boolean,
    ) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: text/plain; charset=utf-8\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.US_ASCII))
        if (sendBody) out.write(bytes)
        out.flush()
    }

    companion object {
        fun resolveSafeFile(canonicalRoot: File, decodedPath: String, defaultEntry: String = "index.html"): File? {
            val resolver = FilesystemPreviewResolver(canonicalRoot)
            return when (val res = resolver.resolve(decodedPath, defaultEntry)) {
                is ResolvedResource.Found -> File(canonicalRoot, res.relativePath).canonicalFile
                is ResolvedResource.NotFound -> {
                    val norm = PreviewPathUtils.normalizeRelativePath(decodedPath) ?: return null
                    val eff = if (norm.isEmpty()) defaultEntry else norm
                    File(canonicalRoot, eff).canonicalFile
                }
                is ResolvedResource.Forbidden -> null
            }
        }

        fun mimeTypeFor(fileName: String): String = PreviewPathUtils.mimeTypeFor(fileName)
    }
}
