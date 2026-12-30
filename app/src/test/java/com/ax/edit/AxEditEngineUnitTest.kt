package com.ax.edit

import com.ax.edit.data.CodeLanguage
import com.ax.edit.data.DetectionConfidence
import com.ax.edit.engine.DeveloperToolsEngine
import com.ax.edit.engine.EditorOperations
import com.ax.edit.engine.JsonLite
import com.ax.edit.engine.LanguageDetector
import com.ax.edit.engine.SyntaxHighlighter
import com.ax.edit.engine.TextSnapshot
import com.ax.edit.engine.UndoRedoStack
import com.ax.edit.server.LocalhostServer
import com.ax.edit.ui.theme.DarkSyntaxColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class AxEditEngineUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // ---- Language Detection ----
    @Test
    fun detectByExtension() {
        assertEquals(CodeLanguage.KOTLIN, LanguageDetector.detect("Main.kt", "").language)
        assertEquals(DetectionConfidence.HIGH, LanguageDetector.detect("Main.kt", "").confidence)
        assertEquals(CodeLanguage.HTML, LanguageDetector.detect("index.html", "").language)
        assertEquals(CodeLanguage.PYTHON, LanguageDetector.detect("app.py", "").language)
        assertEquals(CodeLanguage.TYPESCRIPT, LanguageDetector.detect("util.ts", "").language)
        assertEquals(CodeLanguage.JSON, LanguageDetector.detect("package.json", "").language)
    }

    @Test
    fun detectByShebangAndSignatures() {
        assertEquals(CodeLanguage.PYTHON, LanguageDetector.detect(null, "#!/usr/bin/env python3\nprint('hi')").language)
        assertEquals(CodeLanguage.BASH, LanguageDetector.detect(null, "#!/bin/bash\necho ok").language)
        assertEquals(CodeLanguage.HTML, LanguageDetector.detect("untitled.txt", "<!DOCTYPE html><html><body></body></html>").language)
        assertEquals(CodeLanguage.PHP, LanguageDetector.detect("untitled.txt", "<?php echo 'Ax-Edit';").language)
        assertEquals(CodeLanguage.JSON, LanguageDetector.detect("untitled.txt", """{"app":"Ax-Edit","ok":true}""").language)
    }

    @Test
    fun detectByHeuristics() {
        assertEquals(CodeLanguage.SQL, LanguageDetector.detect(null, "SELECT id, name FROM users WHERE active = 1").language)
        assertEquals(CodeLanguage.RUST, LanguageDetector.detect(null, "fn main() { let mut x = 1; println!(\"{}\", x); }").language)
        assertEquals(CodeLanguage.KOTLIN, LanguageDetector.detect(null, "data class User(val name: String)\nfun greet() = println(\"hi\")").language)
        assertEquals(CodeLanguage.CSS, LanguageDetector.detect(null, "body { background: #090909; color: #fff; }").language)
        assertEquals(CodeLanguage.PLAIN_TEXT, LanguageDetector.detect(null, "just a plain note").language)
        // HTML with large inline <style> must still detect as HTML
        val htmlWithInlineCss = """
            <html>
            <head><style>
            body { margin: 0; color: #fff; background: #000; font-size: 14px; }
            .card { padding: 12px; border: 1px solid #333; display: flex; }
            </style></head>
            <body><div><h1>Ax-Edit</h1><p>Hello</p></div></body>
            </html>
        """.trimIndent()
        assertEquals(CodeLanguage.HTML, LanguageDetector.detect("untitled.html", htmlWithInlineCss).language)
        assertEquals(CodeLanguage.HTML, LanguageDetector.detect("untitled.txt", htmlWithInlineCss).language)
        // CSS block with colons/braces must not be misdetected as YAML
        assertEquals(CodeLanguage.CSS, LanguageDetector.detect(null, "h1 {\n  color: red;\n  padding: 8px;\n}").language)
    }

    // ---- Syntax Highlighting ----
    @Test
    fun syntaxHighlighterProducesStyledSpans() {
        val code = "fun main() {\n  val msg = \"Ax-Edit\"\n  // comment\n}"
        val annotated = SyntaxHighlighter.highlight(code, CodeLanguage.KOTLIN, DarkSyntaxColors, enabled = true, searchQuery = "msg", matchingBracketIndices = 11 to code.lastIndex)
        assertEquals(code, annotated.text)
        assertTrue(annotated.spanStyles.size >= 4)
    }

    @Test
    fun syntaxHighlighterSkipsOversizedDocumentsGracefully() {
        val huge = "a".repeat(SyntaxHighlighter.MAX_HIGHLIGHT_CHARS + 500)
        val result = SyntaxHighlighter.highlight(huge, CodeLanguage.JAVASCRIPT, DarkSyntaxColors, enabled = true)
        assertEquals(huge.length, result.text.length)
    }

    // ---- Undo / Redo & Editor Operations ----
    @Test
    fun undoRedoRoundTrip() {
        val stack = UndoRedoStack()
        stack.push(TextSnapshot("a", 1))
        stack.push(TextSnapshot("ab", 2))
        assertTrue(stack.canUndo())
        assertFalse(stack.canRedo())
        val u1 = stack.undo(TextSnapshot("abc", 3))
        assertEquals("ab", u1?.text)
        assertTrue(stack.canRedo())
        val r1 = stack.redo(u1!!)
        assertEquals("abc", r1?.text)
    }

    @Test
    fun smartTypingAutoBracketAndAutoIndent() {
        val (closed, cursor) = EditorOperations.handleSmartTyping("", "(", 1, autoBrackets = true, autoIndent = false, tabUnit = "  ")
        assertEquals("()", closed)
        assertEquals(1, cursor)

        val (indented, indCur) = EditorOperations.handleSmartTyping("if (x) {}", "if (x) {\n}", 9, autoBrackets = false, autoIndent = true, tabUnit = "  ")
        assertEquals("if (x) {\n  \n}", indented)
        assertEquals(11, indCur)
    }

    @Test
    fun bracketMatchingAndLineOps() {
        val src = "fun a() { return 1 }"
        val match = EditorOperations.findMatchingBracket(src, 9)
        assertEquals(8 to 19, match)

        val (dup, _) = EditorOperations.duplicateCurrentLine("one\ntwo", 1)
        assertEquals("one\none\ntwo", dup)

        val (del, _) = EditorOperations.deleteCurrentLine("one\ntwo", 1)
        assertEquals("two", del)

        val (moved, _) = EditorOperations.moveCurrentLine("one\ntwo", 5, up = true)
        assertEquals("two\none", moved)

        val (commented, _) = EditorOperations.toggleCommentLine("val x = 1", 0, CodeLanguage.KOTLIN)
        assertEquals("// val x = 1", commented)
        val (uncommented, _) = EditorOperations.toggleCommentLine(commented, 0, CodeLanguage.KOTLIN)
        assertEquals("val x = 1", uncommented)
    }

    @Test
    fun findReplaceAndStats() {
        val text = "foo Bar foo\nFOO baz"
        assertEquals(3, EditorOperations.findAllMatches(text, "foo", caseSensitive = false).size)
        assertEquals(2, EditorOperations.findAllMatches(text, "foo", caseSensitive = true).size)
        val (replaced, count) = EditorOperations.replaceAll(text, "foo", "ax", caseSensitive = true)
        assertEquals(2, count)
        assertEquals("ax Bar ax\nFOO baz", replaced)

        val stats = EditorOperations.computeStats("hello world\nax", 14)
        assertEquals(2, stats.lines)
        assertEquals(3, stats.words)
        assertEquals(14, stats.characters)
        assertEquals(2, stats.cursorLine)
        assertEquals(3, stats.cursorColumn)
    }

    @Test
    fun cursorMovementAndToolbarKeys() {
        val sample = "abc\ndefg\nhi"
        assertEquals(1, EditorOperations.moveCursor(sample, 0, "→"))
        assertEquals(0, EditorOperations.moveCursor(sample, 1, "←"))
        assertEquals(3, EditorOperations.moveCursor(sample, 0, "End"))
        assertEquals(0, EditorOperations.moveCursor(sample, 3, "Home"))
        assertEquals(6, EditorOperations.moveCursor(sample, 2, "↓")) // col 2 on line 2 ("de|fg")
        assertEquals(2, EditorOperations.moveCursor(sample, 6, "↑")) // col 2 on line 1 ("ab|c")
        assertEquals(4, EditorOperations.moveCursor(sample, 6, "Home"))
        assertEquals(8, EditorOperations.moveCursor(sample, 6, "End"))

        val keys = EditorOperations.codingToolbarKeys(CodeLanguage.HTML)
        assertTrue(keys.containsAll(listOf("Tab", "←", "→", "↑", "↓", "Home", "End")))
    }

    // ---- JsonLite & Developer Tools ----
    @Test
    fun jsonValidateFormatMinify() {
        val raw = """{"a":1,"b":[true,null,"ok"]}"""
        assertTrue(JsonLite.validate(raw).isValid)
        assertFalse(JsonLite.validate("""{"a":1,}""").isValid)
        val formatted = JsonLite.format(raw, 2).getOrThrow()
        assertTrue(formatted.contains("\n  \"a\": 1"))
        assertEquals(raw, JsonLite.minify(formatted).getOrThrow())
    }

    @Test
    fun developerToolsTransforms() {
        assertEquals("QXgtRWRpdA==", DeveloperToolsEngine.base64Encode("Ax-Edit"))
        assertEquals("Ax-Edit", DeveloperToolsEngine.base64Decode("QXgtRWRpdA==").getOrThrow())
        assertEquals("Ax+Edit%21", DeveloperToolsEngine.urlEncode("Ax Edit!"))
        assertEquals("Ax Edit!", DeveloperToolsEngine.urlDecode("Ax+Edit%21").getOrThrow())
        assertEquals("body{color:#fff}", DeveloperToolsEngine.minifyCss("/* c */ body { color : #fff ; }"))
        assertTrue(DeveloperToolsEngine.minifyJs("// c\nconst x = 1;\n/* b */ return x;").contains("const x=1;return x;"))
        assertEquals("a\nb\nc", DeveloperToolsEngine.sortLines("c\na\nb"))
        val (dedup, removed) = DeveloperToolsEngine.removeDuplicateLines("a\nb\na")
        assertEquals("a\nb", dedup)
        assertEquals(1, removed)
        assertEquals("axEditApp", DeveloperToolsEngine.convertCase("Ax Edit App", "camelCase"))
        assertEquals("ax_edit_app", DeveloperToolsEngine.convertCase("AxEditApp", "snake_case"))
        val diff = DeveloperToolsEngine.computeDiff("a\nb", "a\nc")
        assertTrue(diff.contains("+1  -1  =1"))
        assertTrue(DeveloperToolsEngine.hashAll("Ax-Edit").contains("SHA-256:"))
    }

    // ---- Localhost Server & Security ----
    @Test
    fun localhostServerServesFilesAndBlocksTraversal() {
        val root = tempFolder.newFolder("site")
        val secretOutside = tempFolder.newFile("secret.txt").apply { writeText("TOP_SECRET") }
        File(root, "index.html").writeText("<h1>Ax-Edit Local</h1>")
        File(root, "style.css").writeText("h1{color:#fff}")

        // Unit check path traversal guard
        assertNull(LocalhostServer.resolveSafeFile(root, "/../secret.txt"))
        assertNull(LocalhostServer.resolveSafeFile(root, "/../../etc/passwd"))
        assertNotNull(LocalhostServer.resolveSafeFile(root, "/style.css"))
        assertEquals("text/css; charset=utf-8", LocalhostServer.mimeTypeFor("style.css"))
        assertEquals("application/javascript; charset=utf-8", LocalhostServer.mimeTypeFor("app.js"))

        val server = LocalhostServer()
        val urlStr = server.start(root, "index.html").getOrThrow()
        try {
            assertTrue(urlStr.startsWith("http://127.0.0.1:"))
            val conn = URL(urlStr).openConnection() as HttpURLConnection
            assertEquals(200, conn.responseCode)
            assertTrue(conn.contentType.startsWith("text/html"))
            val body = conn.inputStream.bufferedReader().readText()
            assertTrue(body.contains("Ax-Edit Local"))
            conn.disconnect()

            val cssConn = URL("http://127.0.0.1:${server.port}/style.css").openConnection() as HttpURLConnection
            assertEquals(200, cssConn.responseCode)
            assertTrue(cssConn.contentType.startsWith("text/css"))
            cssConn.disconnect()

            val badConn = URL("http://127.0.0.1:${server.port}/%2e%2e/${secretOutside.name}").openConnection() as HttpURLConnection
            assertEquals(403, badConn.responseCode)
            val err403 = badConn.errorStream.bufferedReader().readText()
            assertTrue(err403.contains("403"))
            badConn.disconnect()

            val notFoundConn = URL("http://127.0.0.1:${server.port}/missing.html").openConnection() as HttpURLConnection
            assertEquals(404, notFoundConn.responseCode)
            val err404 = notFoundConn.errorStream.bufferedReader().readText()
            assertTrue(err404.contains("404"))
            notFoundConn.disconnect()
        } finally {
            server.stop()
            assertFalse(server.isRunning)
        }
    }

    @Test
    fun localhostServerEncodesFilenamesWithSpaces() {
        val root = tempFolder.newFolder("space_site")
        File(root, "my page.html").writeText("<h1>Space File</h1>")
        val server = LocalhostServer()
        val urlStr = server.start(root, "my page.html").getOrThrow()
        try {
            assertTrue(urlStr.endsWith("/my%20page.html"))
            val conn = URL(urlStr).openConnection() as HttpURLConnection
            assertEquals(200, conn.responseCode)
            assertTrue(conn.inputStream.bufferedReader().readText().contains("Space File"))
            conn.disconnect()
        } finally {
            server.stop()
        }
    }
}
