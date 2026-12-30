package com.ax.edit.server

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight embedded HTTP/1.1 server for local website preview.
 *
 * Security invariants:
 * 1. Binds strictly to loopback 127.0.0.1 (never 0.0.0.0).
 * 2. Uses canonical path checks to reject path traversal (../, encoded %2e%2e, symlinks outside root).
 * 3. Serves only files within the single selected project root directory.
 * 4. Disables caching (no-store) so Live Preview always serves fresh edits.
 */
class LocalhostServer {

    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService? = null
    private val running = AtomicBoolean(false)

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
    fun start(projectRoot: File, entryFile: String = "index.html"): Result<String> = runCatching {
        stop()
        require(projectRoot.exists() && projectRoot.isDirectory) {
            "Project folder does not exist: ${projectRoot.absolutePath}"
        }
        val canonicalRoot = projectRoot.canonicalFile
        val loopback = InetAddress.getByName("127.0.0.1")
        val socket = ServerSocket(0, 32, loopback)
        serverSocket = socket
        port = socket.localPort
        rootDir = canonicalRoot
        defaultFile = entryFile.trimStart('/')
        running.set(true)

        val pool = Executors.newCachedThreadPool()
        executor = pool
        pool.execute {
            while (running.get()) {
                try {
                    val client = socket.accept()
                    if (!running.get()) {
                        client.close()
                        break
                    }
                    pool.execute { handleClient(client, canonicalRoot) }
                } catch (_: Exception) {
                    if (!running.get()) break
                }
            }
        }

        val entrySuffix = if (defaultFile.isBlank() || defaultFile == "index.html") {
            ""
        } else {
            defaultFile.split('/').joinToString("/") { seg ->
                java.net.URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
            }
        }
        "http://127.0.0.1:$port/$entrySuffix"
    }

    @Synchronized
    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        executor?.shutdownNow()
        executor = null
        port = -1
        rootDir = null
    }

    private fun handleClient(client: Socket, canonicalRoot: File) {
        client.soTimeout = 5000
        try {
            client.use { sock ->
                val reader = BufferedReader(InputStreamReader(BufferedInputStream(sock.getInputStream()), Charsets.UTF_8))
                val out = BufferedOutputStream(sock.getOutputStream())
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) {
                    sendText(out, 400, "Bad Request", "Invalid HTTP request")
                    return
                }
                val method = parts[0].uppercase()
                if (method != "GET" && method != "HEAD") {
                    sendText(out, 405, "Method Not Allowed", "Only GET and HEAD supported")
                    return
                }
                // Drain headers
                var line: String?
                while (reader.readLine().also { line = it } != null && line!!.isNotEmpty()) {
                    // ignore
                }

                val rawTarget = parts[1].substringBefore('?').substringBefore('#')
                val decoded = try {
                    URLDecoder.decode(rawTarget, "UTF-8")
                } catch (_: Exception) {
                    sendText(out, 400, "Bad Request", "Malformed path")
                    return
                }

                val targetFile = resolveSafeFile(canonicalRoot, decoded, defaultFile)
                if (targetFile == null) {
                    sendHtmlError(out, 403, "Forbidden", "Akses ditolak untuk path: ${escapeHtml(decoded)}")
                    return
                }
                if (!targetFile.exists() || !targetFile.isFile) {
                    sendHtmlError(out, 404, "File Not Found", "File tidak ditemukan: ${escapeHtml(decoded.ifBlank { "/$defaultFile" })}")
                    return
                }

                val mime = mimeTypeFor(targetFile.name)
                val length = targetFile.length()
                val header = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: $mime\r\n")
                    append("Content-Length: $length\r\n")
                    append("Cache-Control: no-store, no-cache, must-revalidate\r\n")
                    append("X-Content-Type-Options: nosniff\r\n")
                    append("Connection: close\r\n\r\n")
                }
                out.write(header.toByteArray(Charsets.US_ASCII))
                if (method == "GET") {
                    FileInputStream(targetFile).use { fis ->
                        val buf = ByteArray(8192)
                        while (true) {
                            val read = fis.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                        }
                    }
                }
                out.flush()
            }
        } catch (_: Exception) {
            // Client closed early or timed out
        }
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun sendHtmlError(out: BufferedOutputStream, code: Int, title: String, message: String) {
        val html = """<!DOCTYPE html>
<html><head><meta charset="utf-8"/><meta name="viewport" content="width=device-width,initial-scale=1"/>
<style>body{margin:0;padding:24px;background:#090909;color:#fff;font-family:system-ui,sans-serif}
.box{border:1px solid #303030;background:#141414;padding:20px;border-radius:10px;max-width:480px}
code{color:#a6a6a6;word-break:break-all}</style></head>
<body><div class="box"><h2>$code — $title</h2><p><code>$message</code></p></div></body></html>"""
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
        out.write(bytes)
        out.flush()
    }

    private fun sendText(out: BufferedOutputStream, code: Int, reason: String, body: String) {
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
        out.write(bytes)
        out.flush()
    }

    companion object {
        /**
         * Resolves a URL path safely inside [canonicalRoot].
         * Returns null if traversal outside [canonicalRoot] is attempted.
         */
        fun resolveSafeFile(canonicalRoot: File, decodedPath: String, defaultEntry: String = "index.html"): File? {
            if (decodedPath.contains('\u0000')) return null
            val normalizedRel = decodedPath.replace('\\', '/').trimStart('/')
            val effectiveRel = if (normalizedRel.isEmpty()) defaultEntry else normalizedRel
            val rootPrefix = canonicalRoot.canonicalPath.let {
                if (it.endsWith(File.separator)) it else it + File.separator
            }
            var candidate = File(canonicalRoot, effectiveRel).canonicalFile
            if (candidate.canonicalPath != canonicalRoot.canonicalPath &&
                !candidate.canonicalPath.startsWith(rootPrefix)
            ) {
                return null
            }
            if (candidate.isDirectory) {
                candidate = File(candidate, "index.html").canonicalFile
                if (!candidate.canonicalPath.startsWith(rootPrefix)) return null
            }
            return candidate
        }

        fun mimeTypeFor(fileName: String): String {
            return when (fileName.substringAfterLast('.', "").lowercase()) {
                "html", "htm", "xhtml" -> "text/html; charset=utf-8"
                "css" -> "text/css; charset=utf-8"
                "js", "mjs", "cjs" -> "application/javascript; charset=utf-8"
                "json" -> "application/json; charset=utf-8"
                "xml" -> "application/xml; charset=utf-8"
                "svg" -> "image/svg+xml"
                "png" -> "image/png"
                "jpg", "jpeg" -> "image/jpeg"
                "gif" -> "image/gif"
                "webp" -> "image/webp"
                "ico" -> "image/x-icon"
                "woff" -> "font/woff"
                "woff2" -> "font/woff2"
                "ttf" -> "font/ttf"
                "otf" -> "font/otf"
                "txt", "md", "log" -> "text/plain; charset=utf-8"
                "csv" -> "text/csv; charset=utf-8"
                "wasm" -> "application/wasm"
                "mp3" -> "audio/mpeg"
                "mp4" -> "video/mp4"
                "pdf" -> "application/pdf"
                else -> "application/octet-stream"
            }
        }
    }
}
