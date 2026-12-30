package com.ax.edit

import androidx.compose.ui.graphics.Color
import com.ax.edit.data.CodeLanguage
import com.ax.edit.data.SyntaxTheme
import com.ax.edit.engine.SyntaxHighlighter
import com.ax.edit.ui.theme.syntaxColorsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyntaxHighlighterTest {

    private fun colorAt(
        code: String,
        language: CodeLanguage,
        substring: String,
        dark: Boolean = true,
        theme: SyntaxTheme = SyntaxTheme.AX_VIBRANT,
    ): Color? {
        val palette = syntaxColorsFor(darkTheme = dark, theme = theme)
        val annotated = SyntaxHighlighter.highlight(code, language, palette, enabled = true)
        val idx = code.indexOf(substring)
        assertTrue("Substring '$substring' not found in code", idx >= 0)
        val matching = annotated.spanStyles.filter { it.start <= idx && idx < it.end }
        return matching.lastOrNull()?.item?.color
    }

    @Test
    fun urlStringContainingDoubleSlashIsNotColoredAsComment() {
        val code = """const url = "https://example.com/api"; // trailing comment"""
        val palette = syntaxColorsFor(darkTheme = true, theme = SyntaxTheme.AX_VIBRANT)

        assertEquals(palette.string, colorAt(code, CodeLanguage.JAVASCRIPT, "https://example.com"))
        assertEquals(palette.comment, colorAt(code, CodeLanguage.JAVASCRIPT, "// trailing comment"))
        assertNotEquals(palette.comment, colorAt(code, CodeLanguage.JAVASCRIPT, "//example.com"))
    }

    @Test
    fun keywordsInsideStringsAndCommentsStayStringOrComment() {
        val code = """
            // return function class inside comment
            val msg = "if else return fun"
            return msg
        """.trimIndent()
        val palette = syntaxColorsFor(darkTheme = true, theme = SyntaxTheme.AX_VIBRANT)

        assertEquals(palette.comment, colorAt(code, CodeLanguage.KOTLIN, "function"))
        assertEquals(palette.string, colorAt(code, CodeLanguage.KOTLIN, "else"))
        assertEquals(palette.controlKeyword, colorAt(code, CodeLanguage.KOTLIN, "return msg"))
    }

    @Test
    fun htmlHighlightsEmbeddedStyleAndScriptBlocks() {
        val code = """
            <html>
            <head><style>.card { color: #ff0000; }</style></head>
            <body><script>const count = 42;</script></body>
            </html>
        """.trimIndent()
        val palette = syntaxColorsFor(darkTheme = true, theme = SyntaxTheme.AX_VIBRANT)

        assertEquals(palette.tag, colorAt(code, CodeLanguage.HTML, "html"))
        assertEquals(palette.selector, colorAt(code, CodeLanguage.HTML, ".card"))
        assertEquals(palette.keyword, colorAt(code, CodeLanguage.HTML, "const"))
        assertEquals(palette.number, colorAt(code, CodeLanguage.HTML, "42"))
    }

    @Test
    fun jsonDistinguishesKeysFromStringValues() {
        val code = """{"name": "Ax-Edit", "version": 2, "active": true}"""
        val palette = syntaxColorsFor(darkTheme = true, theme = SyntaxTheme.AX_VIBRANT)

        val keyColor = colorAt(code, CodeLanguage.JSON, "name")
        val valueColor = colorAt(code, CodeLanguage.JSON, "Ax-Edit")
        assertNotEquals(keyColor, valueColor)
        assertEquals(palette.property, keyColor)
        assertEquals(palette.string, valueColor)
        assertEquals(palette.number, colorAt(code, CodeLanguage.JSON, "2"))
        assertEquals(palette.constant, colorAt(code, CodeLanguage.JSON, "true"))
    }

    @Test
    fun pythonTripleQuotesAndCommentsAndKotlinAnnotationsWork() {
        val py = "\"\"\"hello\n# not a comment\"\"\"\n# real comment\ndef greet():\n    return 1"
        val palette = syntaxColorsFor(darkTheme = true, theme = SyntaxTheme.AX_VIBRANT)
        assertEquals(palette.string, colorAt(py, CodeLanguage.PYTHON, "# not a comment"))
        assertEquals(palette.comment, colorAt(py, CodeLanguage.PYTHON, "# real comment"))
        assertEquals(palette.keyword, colorAt(py, CodeLanguage.PYTHON, "def"))

        val kt = "@Composable\nfun Home() {}"
        assertEquals(palette.annotation, colorAt(kt, CodeLanguage.KOTLIN, "@Composable"))
    }

    @Test
    fun annotatedTextAlwaysMatchesInputExactlyAcrossAllLanguages() {
        val sample = "val x = \"https://ax.edit\" // ok\n<div><h1>Title</h1></div>\n# Heading\nSELECT * FROM users;"
        val palette = syntaxColorsFor(darkTheme = true, theme = SyntaxTheme.AX_VIBRANT)
        CodeLanguage.entries.forEach { lang ->
            val result = SyntaxHighlighter.highlight(sample, lang, palette, enabled = true)
            assertEquals("Mismatch for $lang", sample, result.text)
        }
    }

    @Test
    fun syntaxThemesExposeDistinctPalettes() {
        val vibrant = syntaxColorsFor(darkTheme = true, theme = SyntaxTheme.AX_VIBRANT)
        val soft = syntaxColorsFor(darkTheme = true, theme = SyntaxTheme.AX_SOFT)
        val mono = syntaxColorsFor(darkTheme = true, theme = SyntaxTheme.AX_MONOCHROME)

        assertNotEquals(vibrant.keyword, mono.keyword)
        assertNotEquals(vibrant.string, soft.string)
        assertNotEquals(soft.comment, vibrant.keyword)
    }
}
