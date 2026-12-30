package com.ax.edit

import com.ax.edit.engine.LargeDocument
import com.ax.edit.server.FilesystemPreviewResolver
import com.ax.edit.server.LocalhostServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class LargeFileAndIsolationTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun generateLineFile(name: String, lineCount: Int, linePrefix: String = "const lineValue"): File {
        val f = temp.newFile(name)
        BufferedWriter(OutputStreamWriter(FileOutputStream(f), Charsets.UTF_8), 64 * 1024).use { w ->
            for (i in 1..lineCount) {
                w.write("$linePrefix$i = $i; // ax-edit-stress-row-$i")
                if (i < lineCount) w.newLine()
            }
        }
        return f
    }

    private fun generateByteSizedFile(name: String, targetBytes: Long): File {
        val f = temp.newFile(name)
        val unit = "export const payloadItem = { id: 12345, name: 'Ax-Edit-Ultimate-Stress', ok: true };\n"
        var written = 0L
        BufferedWriter(OutputStreamWriter(FileOutputStream(f), Charsets.UTF_8), 64 * 1024).use { w ->
            var idx = 0
            while (written < targetBytes) {
                val line = if (idx == 500) {
                    "export const TARGET_NEEDLE = 'AX_EDIT_FOUND_HERE';\n"
                } else {
                    unit
                }
                w.write(line)
                written += line.length
                idx++
            }
        }
        return f
    }

    @Test
    fun largeEngineHandles1k_10k_50k_100kLines() = runBlocking {
        for (count in listOf(1_000, 10_000, 50_000, 100_000)) {
            val file = generateLineFile("stress_${count}.js", count)
            val t0 = System.nanoTime()
            val doc = LargeDocument.loadFromFile(file).getOrThrow()
            val loadMs = (System.nanoTime() - t0) / 1_000_000L
            assertEquals("Line count mismatch for $count", count, doc.lineCount)
            assertFalse("Unexpected truncation for $count", doc.isTruncated)

            val needle = "ax-edit-stress-row-${count / 2}"
            val hits = doc.search(needle, caseSensitive = true, maxHits = 5)
            assertTrue("Expected search hit for $count ($needle)", hits.isNotEmpty())
            assertEquals(count / 2, hits.first().lineNumber)

            // Single-line edit + undo + redo
            val original = doc.getLine(count - 1)
            assertTrue(doc.setLine(count - 1, "// modified-end-$count"))
            assertTrue(doc.isDirty)
            assertEquals("// modified-end-$count", doc.getLine(count - 1))
            val undoneLine = doc.undo()
            assertEquals(count - 1, undoneLine)
            assertEquals(original, doc.getLine(count - 1))
            val redoneLine = doc.redo()
            assertEquals(count - 1, redoneLine)
            assertEquals("// modified-end-$count", doc.getLine(count - 1))

            // Safe atomic save
            val savedBytes = doc.saveToFileAtomically(file).getOrThrow()
            assertTrue(savedBytes > 0L)
            assertFalse(doc.isDirty)
            println("STRESS_LINES count=$count bytes=$savedBytes loadMs=$loadMs chunks=${doc.chunkCount}")
        }
    }

    @Test
    fun largeEngineHandles5MbAnd20MbStreamingFiles() = runBlocking {
        for (mb in listOf(5, 20)) {
            val targetBytes = mb.toLong() * 1024L * 1024L
            val f = generateByteSizedFile("stress_${mb}mb.js", targetBytes)
            val inspect = LargeDocument.inspectFile(f)
            assertTrue("inspectFile should flag ${mb}MB as large", inspect.isLargeFile)
            assertTrue("inspectFile should flag ${mb}MB as very large", inspect.isVeryLargeFile)

            val t0 = System.nanoTime()
            val doc = LargeDocument.loadFromFile(f).getOrThrow()
            val loadMs = (System.nanoTime() - t0) / 1_000_000L
            assertFalse("Unexpected truncation on ${mb}MB", doc.isTruncated)

            val tSearch = System.nanoTime()
            val hits = doc.search("AX_EDIT_FOUND_HERE", caseSensitive = true, maxHits = 3)
            val searchMs = (System.nanoTime() - tSearch) / 1_000_000L
            assertEquals(1, hits.size)

            val editedLine = hits.first().lineIndex
            assertTrue(doc.setLine(editedLine, "export const TARGET_NEEDLE = 'UPDATED_${mb}MB';"))
            val saveStart = System.nanoTime()
            val savedSize = doc.saveToFileAtomically(f).getOrThrow()
            val saveMs = (System.nanoTime() - saveStart) / 1_000_000L
            assertTrue(savedSize >= targetBytes - 64)

            val reloaded = LargeDocument.loadFromFile(f).getOrThrow()
            assertEquals("export const TARGET_NEEDLE = 'UPDATED_${mb}MB';", reloaded.getLine(editedLine))
            println("STRESS_BYTES sizeMB=$mb actualBytes=$savedSize lines=${reloaded.lineCount} loadMs=$loadMs searchMs=$searchMs saveMs=$saveMs")
        }
    }

    @Test
    fun largeEngineHandlesMinifiedSingleLineSafely() {
        val f = temp.newFile("bundle.min.js")
        val prefix = "function a(){return 1;}"
        val content = buildString {
            repeat(22_000) { append(prefix) } // ~506 KB on a single line
        }
        f.writeText(content, Charsets.UTF_8)

        val inspect = LargeDocument.inspectFile(f)
        assertTrue("Minified single line must be detected", inspect.isMinifiedLine)
        assertTrue("Minified file must trigger large file mode", inspect.isLargeFile)

        val doc = LargeDocument.loadFromFile(f).getOrThrow()
        assertEquals(1, doc.lineCount)
        assertTrue(doc.maxLineLength > 400_000)

        val window = doc.getLineWindow(0, startChar = 0, maxChars = LargeDocument.MAX_SEGMENT_CHARS)
        assertEquals(LargeDocument.MAX_SEGMENT_CHARS, window.length)

        val replaced = doc.replaceLineWindow(0, startChar = 0, oldWindowLength = prefix.length, replacement = "function b(){return 2;}")
        assertTrue(replaced)
        assertTrue(doc.getLineWindow(0, 0, 64).startsWith("function b(){return 2;}"))
        assertTrue(doc.saveToFileAtomically(f).isSuccess)
        assertTrue(f.readText(Charsets.UTF_8).startsWith("function b(){return 2;}"))
    }

    @Test
    fun failureAndSafetyGuardsProtectOriginalData() {
        val missing = File(temp.root, "does_not_exist.txt")
        val missingResult = LargeDocument.loadFromFile(missing)
        assertTrue(missingResult.isFailure)

        // Invalid UTF-8 bytes must decode safely via REPLACE instead of crashing
        val badUtf8 = temp.newFile("bad_encoding.txt")
        badUtf8.writeBytes(byteArrayOf('A'.code.toByte(), 0xFF.toByte(), 0xFE.toByte(), 'B'.code.toByte(), '\n'.code.toByte(), 'C'.code.toByte()))
        val badDoc = LargeDocument.loadFromFile(badUtf8, "UTF-8").getOrThrow()
        assertEquals(2, badDoc.lineCount)
        assertTrue(badDoc.getLine(0).startsWith("A"))
        assertTrue(badDoc.getLine(0).endsWith("B"))

        // Truncated safety guard: force low heap ratio so load marks isTruncated = true
        val sample = generateLineFile("trunc_source.txt", 5_000)
        val truncatedDoc = sample.inputStream().use {
            LargeDocument.loadFromStream(it, sample.absolutePath, "UTF-8", sample.length(), maxSafeHeapRatio = 0.0)
        }
        assertTrue("Forced heap guard must mark document truncated", truncatedDoc.isTruncated)
        assertNotNull(truncatedDoc.truncationNotice)
        val origLength = sample.length()
        val saveAttempt = truncatedDoc.saveToFileAtomically(sample)
        assertTrue("Saving truncated document over original must fail safely", saveAttempt.isFailure)
        assertEquals("Original file size must remain intact", origLength, sample.length())
    }

    @Test
    fun localhostServerIsolatesMultipleProjects() {
        val projA = temp.newFolder("Website Portfolio")
        File(projA, "index.html").writeText("<html><body>PORTFOLIO_ROOT</body></html>")
        File(projA, "portfolio-only.txt").writeText("SECRET_A")

        val projB = temp.newFolder("Website School")
        File(projB, "index.html").writeText("<html><body>SCHOOL_ROOT</body></html>")
        File(projB, "pages").mkdirs()
        File(projB, "css").mkdirs()
        File(projB, "pages/profile.html").writeText("<html><body>SCHOOL_PROFILE</body></html>")
        File(projB, "css/style.css").writeText("body { color: #000; }")

        val server = LocalhostServer()
        try {
            // Start Project A
            server.startWithResolver(FilesystemPreviewResolver(projA), "index.html").getOrThrow()
            val portA = server.port
            val (codeA, bodyA) = httpGet("http://127.0.0.1:$portA/")
            assertEquals(200, codeA)
            assertTrue(bodyA.contains("PORTFOLIO_ROOT"))
            assertEquals(200, httpGet("http://127.0.0.1:$portA/portfolio-only.txt").first)

            // Switch server to Project B — Project A assets MUST be 404 (isolated!)
            server.startWithResolver(FilesystemPreviewResolver(projB), "index.html").getOrThrow()
            val portB = server.port
            val (codeB, bodyB) = httpGet("http://127.0.0.1:$portB/")
            assertEquals(200, codeB)
            assertTrue(bodyB.contains("SCHOOL_ROOT"))
            assertEquals(404, httpGet("http://127.0.0.1:$portB/portfolio-only.txt").first)

            // Relative assets inside Project B resolve cleanly
            val (profCode, profBody) = httpGet("http://127.0.0.1:$portB/pages/profile.html")
            assertEquals(200, profCode)
            assertTrue(profBody.contains("SCHOOL_PROFILE"))
            val (cssCode, cssBody) = httpGet("http://127.0.0.1:$portB/css/style.css")
            assertEquals(200, cssCode)
            assertTrue(cssBody.contains("color: #000"))
        } finally {
            server.stop()
        }
    }

    private fun httpGet(urlStr: String): Pair<Int, String> {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 3000
        conn.readTimeout = 3000
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        conn.disconnect()
        return code to body
    }
}
