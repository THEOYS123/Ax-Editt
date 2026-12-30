package com.ax.edit

import com.ax.edit.server.FilesystemPreviewResolver
import com.ax.edit.server.LocalhostServer
import com.ax.edit.server.PreviewPathUtils
import com.ax.edit.server.ResolvedResource
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URL
import java.nio.file.Files

class LocalhostPreviewTest {

    private lateinit var tempRoot: File
    private lateinit var projectDir: File
    private lateinit var server: LocalhostServer

    private val pngBytes = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
    )

    @Before
    fun setup() {
        tempRoot = Files.createTempDirectory("ax_preview_test").toFile()
        projectDir = File(tempRoot, "test-project").apply { mkdirs() }
        File(projectDir, "css").mkdirs()
        File(projectDir, "js").mkdirs()
        File(projectDir, "images").mkdirs()
        File(projectDir, "nested").mkdirs()

        File(projectDir, "index.html").writeText(
            """<!DOCTYPE html><html><head><link rel="stylesheet" href="css/style.css"></head>
               |<body><h1>Home</h1><a href="about.html">About</a><a href="nested/contact.html">Contact</a>
               |<img src="images/logo.png"><script src="js/app.js"></script></body></html>""".trimMargin(),
        )
        File(projectDir, "about.html").writeText("<html><body><h1>About Page</h1><a href=\"index.html\">Back</a></body></html>")
        File(projectDir, "nested/contact.html").writeText("<html><head><link rel=\"stylesheet\" href=\"../css/style.css\"></head><body><h1>Contact</h1></body></html>")
        File(projectDir, "css/style.css").writeText("body { color: #111; background: #fff; }")
        File(projectDir, "js/app.js").writeText("console.log('Ax-Edit ready');")
        File(projectDir, "images/logo.png").writeBytes(pngBytes)
        File(projectDir, "my page.html").writeText("<html><body><h1>Space Filename</h1></body></html>")
        File(projectDir, "c++ guide.html").writeText("<html><body><h1>Plus Filename</h1></body></html>")
        File(tempRoot, "secret.txt").writeText("TOP_SECRET")

        server = LocalhostServer()
    }

    @After
    fun tearDown() {
        server.stop()
        tempRoot.deleteRecursively()
    }

    private fun httpRequest(url: String, method: String = "GET"): Triple<Int, Map<String, List<String>>, ByteArray> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 4000
            readTimeout = 4000
            instanceFollowRedirects = false
        }
        val code = conn.responseCode
        val stream = if (code >= 400) conn.errorStream else conn.inputStream
        val body = stream?.use { it.readBytes() } ?: ByteArray(0)
        val headers = conn.headerFields
        conn.disconnect()
        return Triple(code, headers, body)
    }

    private fun rawHttpGet(port: Int, rawPath: String): Pair<Int, String> {
        Socket("127.0.0.1", port).use { sock ->
            sock.soTimeout = 4000
            val out = sock.getOutputStream()
            out.write("GET $rawPath HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
            out.flush()
            val response = sock.getInputStream().readBytes().toString(Charsets.UTF_8)
            val statusLine = response.lineSequence().firstOrNull().orEmpty()
            val code = statusLine.split(' ').getOrNull(1)?.toIntOrNull() ?: -1
            return code to response
        }
    }

    @Test
    fun servesRootIndexAndAboutAndNestedContact() {
        val entryUrl = server.start(projectDir, "index.html").getOrThrow()
        assertTrue(entryUrl.startsWith("http://127.0.0.1:"))

        val (rootCode, rootHdr, rootBody) = httpRequest(server.baseUrl)
        assertEquals(200, rootCode)
        assertTrue(rootHdr["Content-Type"]?.firstOrNull().orEmpty().contains("text/html"))
        assertTrue(rootBody.toString(Charsets.UTF_8).contains("<h1>Home</h1>"))

        val (aboutCode, _, aboutBody) = httpRequest("${server.baseUrl}about.html")
        assertEquals(200, aboutCode)
        assertTrue(aboutBody.toString(Charsets.UTF_8).contains("<h1>About Page</h1>"))

        val (nestedCode, _, nestedBody) = httpRequest("${server.baseUrl}nested/contact.html")
        assertEquals(200, nestedCode)
        assertTrue(nestedBody.toString(Charsets.UTF_8).contains("<h1>Contact</h1>"))
        assertTrue(nestedBody.toString(Charsets.UTF_8).contains("../css/style.css"))
    }

    @Test
    fun servesCssJsAndBinaryImageWithProperMimeAndHeaders() {
        server.start(projectDir, "index.html").getOrThrow()

        val (cssCode, cssHdr, cssBody) = httpRequest("${server.baseUrl}css/style.css")
        assertEquals(200, cssCode)
        assertTrue(cssHdr["Content-Type"]?.firstOrNull().orEmpty().contains("text/css"))
        assertTrue(cssBody.toString(Charsets.UTF_8).contains("color: #111"))
        assertEquals("nosniff", cssHdr["X-Content-Type-Options"]?.firstOrNull())

        val (jsCode, jsHdr, jsBody) = httpRequest("${server.baseUrl}js/app.js")
        assertEquals(200, jsCode)
        assertTrue(jsHdr["Content-Type"]?.firstOrNull().orEmpty().contains("javascript"))
        assertTrue(jsBody.toString(Charsets.UTF_8).contains("Ax-Edit ready"))

        val (imgCode, imgHdr, imgBody) = httpRequest("${server.baseUrl}images/logo.png")
        assertEquals(200, imgCode)
        assertEquals("image/png", imgHdr["Content-Type"]?.firstOrNull())
        assertArrayEquals(pngBytes, imgBody)
    }

    @Test
    fun handlesSpacesLiteralPlusQueryStringsAndHeadRequests() {
        server.start(projectDir, "index.html").getOrThrow()

        val (spaceCode, _, spaceBody) = httpRequest("${server.baseUrl}my%20page.html?v=2#section")
        assertEquals(200, spaceCode)
        assertTrue(spaceBody.toString(Charsets.UTF_8).contains("Space Filename"))

        val (plusCode, _, plusBody) = httpRequest("${server.baseUrl}c++%20guide.html")
        assertEquals(200, plusCode)
        assertTrue(plusBody.toString(Charsets.UTF_8).contains("Plus Filename"))

        val (headCode, headHdr, headBody) = httpRequest("${server.baseUrl}css/style.css", method = "HEAD")
        assertEquals(200, headCode)
        assertEquals(0, headBody.size)
        val cl = headHdr["Content-Length"]?.firstOrNull()?.toIntOrNull() ?: 0
        assertTrue(cl > 0)
    }

    @Test
    fun returnsInformative404WithNavigationLinksForMissingFile() {
        server.start(projectDir, "index.html").getOrThrow()

        val (code, hdr, body) = httpRequest("${server.baseUrl}does/not-exist.html")
        assertEquals(404, code)
        assertTrue(hdr["Content-Type"]?.firstOrNull().orEmpty().contains("text/html"))
        val html = body.toString(Charsets.UTF_8)
        assertTrue(html.contains("404"))
        assertTrue(html.contains("does/not-exist.html"))
        assertTrue(html.contains("history.back()"))
        assertTrue(html.contains("about.html"))
        assertTrue(html.contains("nested/contact.html"))
    }

    @Test
    fun blocksPathTraversalAttemptsWith403() {
        server.start(projectDir, "index.html").getOrThrow()
        val p = server.port

        val (c1, r1) = rawHttpGet(p, "/../secret.txt")
        assertEquals(403, c1)
        assertTrue(!r1.contains("TOP_SECRET"))

        val (c2, r2) = rawHttpGet(p, "/%2e%2e/secret.txt")
        assertEquals(403, c2)
        assertTrue(!r2.contains("TOP_SECRET"))
    }

    @Test
    fun servesProjectWithoutIndexHtmlUsingFallbackAndManualEntrySwitch() {
        val noIndexDir = File(tempRoot, "no-index-project").apply { mkdirs() }
        File(noIndexDir, "landing.html").writeText("<html><body><h1>Landing Only</h1></body></html>")
        File(noIndexDir, "dashboard.html").writeText("<html><body><h1>Dashboard Entry</h1></body></html>")

        val firstUrl = server.start(noIndexDir, "").getOrThrow()
        val portBefore = server.port
        assertTrue(firstUrl.endsWith("/dashboard.html") || firstUrl.endsWith("/landing.html"))

        val (rootCode, _, rootBody) = httpRequest(server.baseUrl)
        assertEquals(200, rootCode)
        val rootHtml = rootBody.toString(Charsets.UTF_8)
        assertTrue(rootHtml.contains("Dashboard Entry") || rootHtml.contains("Landing Only"))

        // Switch entry point manually and ensure same socket/port is reused
        val switchedUrl = server.start(noIndexDir, "landing.html").getOrThrow()
        assertEquals(portBefore, server.port)
        assertTrue(switchedUrl.endsWith("/landing.html"))

        val (switchedRootCode, _, switchedRootBody) = httpRequest(server.baseUrl)
        assertEquals(200, switchedRootCode)
        assertTrue(switchedRootBody.toString(Charsets.UTF_8).contains("Landing Only"))
    }

    @Test
    fun pathNormalizationAndMimeTableAndResolverContracts() {
        assertEquals("a+b c.html", PreviewPathUtils.decodeUrlPath("/a+b%20c.html?x=1#top").getOrThrow().trimStart('/'))
        assertEquals("my%20dir/c%2B%2B%20guide.html", PreviewPathUtils.encodeUrlPath("my dir/c++ guide.html"))
        assertNull(PreviewPathUtils.normalizeRelativePath("../../etc/passwd"))
        assertNull(PreviewPathUtils.normalizeRelativePath("index.html\u0000.txt"))
        assertEquals("css/style.css", PreviewPathUtils.normalizeRelativePath("nested/../css/./style.css"))

        assertEquals("application/javascript; charset=utf-8", PreviewPathUtils.mimeTypeFor("module.mjs"))
        assertEquals("font/woff2", PreviewPathUtils.mimeTypeFor("inter.woff2"))
        assertEquals("image/svg+xml", PreviewPathUtils.mimeTypeFor("icon.svg"))
        assertEquals("image/webp", PreviewPathUtils.mimeTypeFor("hero.webp"))
        assertEquals("application/wasm", PreviewPathUtils.mimeTypeFor("engine.wasm"))

        val resolver = FilesystemPreviewResolver(projectDir)
        val found = resolver.resolve("nested/contact.html", "index.html")
        assertTrue(found is ResolvedResource.Found)
        val missing = resolver.resolve("missing.js", "index.html")
        assertTrue(missing is ResolvedResource.NotFound)
        val list = resolver.listHtmlFiles()
        assertNotNull(list.firstOrNull { it == "index.html" })
        assertTrue(list.contains("nested/contact.html"))
    }
}
