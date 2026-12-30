package com.ax.edit.engine

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.Charset
import java.security.MessageDigest
import java.util.Base64

enum class DevToolId(
    val title: String,
    val category: String,
    val descriptionId: String,
    val descriptionEn: String,
) {
    JSON_FORMATTER("JSON Formatter", "Format", "Merapikan indentasi JSON", "Pretty-print JSON data"),
    JSON_VALIDATOR("JSON Validator", "Format", "Validasi sintaks JSON & posisi error", "Validate JSON syntax & error line"),
    HTML_FORMATTER("HTML Formatter", "Web", "Merapikan struktur tag HTML", "Format HTML indentation"),
    HTML_PREVIEW("HTML Preview", "Web", "Pratinjau HTML langsung di WebView", "Live render HTML snippet"),
    CSS_FORMATTER("CSS Formatter", "Web", "Merapikan aturan stylesheet CSS", "Pretty-print CSS rules"),
    CSS_MINIFIER("CSS Minifier", "Web", "Memampatkan CSS dan hapus komentar", "Minify CSS & strip comments"),
    JS_MINIFIER("JS Minifier", "Web", "Memampatkan spasi & komentar JavaScript", "Strip comments & compact JS"),
    BASE64_ENCODE("Base64 Encoder", "Encode", "Encode teks UTF-8 ke Base64", "Encode UTF-8 text to Base64"),
    BASE64_DECODE("Base64 Decoder", "Encode", "Decode Base64 ke teks UTF-8", "Decode Base64 to UTF-8 text"),
    URL_ENCODE("URL Encoder", "Encode", "Encode komponen URL aman", "Percent-encode URL string"),
    URL_DECODE("URL Decoder", "Encode", "Decode komponen URL", "Decode percent-encoded URL"),
    TEXT_FORMATTER("Text Formatter", "Text", "Rapikan paragraf & baris kosong berlebih", "Normalize paragraphs & blank lines"),
    LINE_SORTER("Line Sorter", "Text", "Urutkan baris A-Z / Z-A", "Sort lines alphabetically"),
    DUPLICATE_REMOVER("Duplicate Line Remover", "Text", "Hapus baris duplikat", "Remove duplicate lines"),
    WHITESPACE_CLEANER("Whitespace Cleaner", "Text", "Hapus trailing space & normalisasi tab", "Trim trailing spaces & normalize"),
    CASE_CONVERTER("Text Case Converter", "Text", "UPPER, lower, Title, camel, snake", "Convert text casing styles"),
    CHAR_COUNTER("Character Counter", "Analyze", "Hitung karakter total, tanpa spasi, byte", "Count chars, non-ws, bytes"),
    WORD_COUNTER("Word Counter", "Analyze", "Hitung kata, baris, kalimat", "Count words, lines, sentences"),
    DIFF_CHECKER("Diff Checker", "Analyze", "Bandingkan dua teks baris per baris", "Line-by-line unified diff"),
    HASH_CALCULATOR("Hash Calculator", "Crypto", "MD5, SHA-1, SHA-256, SHA-512", "Compute cryptographic digests"),
    FILE_INFO("File Information Viewer", "File", "Inspeksi ukuran, baris, encoding & ekstensi", "Inspect active file metadata"),
    ENCODING_CONVERTER("File Encoding Converter", "File", "Konversi UTF-8 / ISO-8859-1 / US-ASCII / UTF-16", "Preview bytes across encodings"),
}

object DeveloperToolsEngine {

    private val voidHtmlTags = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr",
    )

    fun formatHtml(raw: String, indentUnit: String = "  "): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return ""
        val tokens = Regex("""<!--[\s\S]*?-->|<[^>]+>|[^<]+""").findAll(cleaned).map { it.value }.toList()
        val out = StringBuilder()
        var depth = 0
        for (tok in tokens) {
            val t = tok.trim()
            if (t.isEmpty()) continue
            when {
                t.startsWith("</") -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    out.append(indentUnit.repeat(depth)).append(t).append('\n')
                }
                t.startsWith("<!") || t.startsWith("<?") || t.startsWith("<!--") -> {
                    out.append(indentUnit.repeat(depth)).append(t).append('\n')
                }
                t.startsWith("<") -> {
                    out.append(indentUnit.repeat(depth)).append(t).append('\n')
                    val tagName = Regex("""^<([a-zA-Z0-9-]+)""").find(t)?.groupValues?.getOrNull(1)?.lowercase()
                    val selfClosing = t.endsWith("/>") || tagName in voidHtmlTags
                    if (!selfClosing) depth++
                }
                else -> {
                    out.append(indentUnit.repeat(depth)).append(t).append('\n')
                }
            }
        }
        return out.toString().trimEnd()
    }

    fun formatCss(raw: String, indentUnit: String = "  "): String {
        val minified = minifyCss(raw)
        if (minified.isEmpty()) return ""
        val out = StringBuilder()
        var depth = 0
        var i = 0
        while (i < minified.length) {
            val c = minified[i]
            when (c) {
                '{' -> {
                    out.append(" {\n")
                    depth++
                    out.append(indentUnit.repeat(depth))
                }
                '}' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    val trimmedEnd = out.toString().trimEnd(' ', '\t')
                    out.clear()
                    out.append(trimmedEnd)
                    if (!out.endsWith("\n")) out.append('\n')
                    out.append(indentUnit.repeat(depth)).append("}\n")
                    if (depth > 0) out.append(indentUnit.repeat(depth))
                }
                ';' -> {
                    out.append(";\n")
                    if (i + 1 < minified.length && minified[i + 1] != '}') {
                        out.append(indentUnit.repeat(depth))
                    }
                }
                else -> out.append(c)
            }
            i++
        }
        return out.toString().lines().joinToString("\n") { it.trimEnd() }.trim()
    }

    fun minifyCss(raw: String): String {
        return raw
            .replace(Regex("""/\*[\s\S]*?\*/"""), "")
            .replace(Regex("""\s+"""), " ")
            .replace(Regex("""\s*([{}:;,>~+])\s*"""), "$1")
            .replace(";}", "}")
            .trim()
    }

    fun minifyJs(raw: String): String {
        // Safe token-preserving minifier: strips comments outside quotes and compacts whitespace
        val out = StringBuilder()
        var i = 0
        val n = raw.length
        var prevNonWs = ' '
        while (i < n) {
            val c = raw[i]
            // Strings
            if (c == '"' || c == '\'' || c == '`') {
                val quote = c
                out.append(c)
                i++
                while (i < n) {
                    val sc = raw[i]
                    out.append(sc)
                    if (sc == '\\' && i + 1 < n) {
                        i++
                        out.append(raw[i])
                    } else if (sc == quote) {
                        i++
                        break
                    }
                    i++
                }
                prevNonWs = quote
                continue
            }
            // Line comment
            if (c == '/' && i + 1 < n && raw[i + 1] == '/') {
                while (i < n && raw[i] != '\n') i++
                continue
            }
            // Block comment
            if (c == '/' && i + 1 < n && raw[i + 1] == '*') {
                i += 2
                while (i + 1 < n && !(raw[i] == '*' && raw[i + 1] == '/')) i++
                i += 2
                continue
            }
            if (c.isWhitespace()) {
                var j = i
                while (j < n && raw[j].isWhitespace()) j++
                val next = if (j < n) raw[j] else ' '
                val needSpace = isIdentChar(prevNonWs) && isIdentChar(next)
                if (needSpace) out.append(' ')
                i = j
                continue
            }
            out.append(c)
            prevNonWs = c
            i++
        }
        return out.toString().trim()
    }

    private fun isIdentChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_' || c == '$'

    fun base64Encode(input: String): String =
        Base64.getEncoder().encodeToString(input.toByteArray(Charsets.UTF_8))

    fun base64Decode(input: String): Result<String> = runCatching {
        val normalized = input.trim().replace("\n", "").replace("\r", "")
        String(Base64.getDecoder().decode(normalized), Charsets.UTF_8)
    }

    fun urlEncode(input: String): String = URLEncoder.encode(input, "UTF-8")

    fun urlDecode(input: String): Result<String> = runCatching {
        URLDecoder.decode(input, "UTF-8")
    }

    fun formatText(input: String): String = input
        .replace("\r\n", "\n")
        .replace(Regex("""[ \t]+$""", RegexOption.MULTILINE), "")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()

    fun sortLines(input: String, descending: Boolean = false, ignoreCase: Boolean = true): String {
        val lines = input.lines()
        val comparator = if (ignoreCase) compareBy<String> { it.lowercase() } else compareBy { it }
        val sorted = if (descending) lines.sortedWith(comparator.reversed()) else lines.sortedWith(comparator)
        return sorted.joinToString("\n")
    }

    fun removeDuplicateLines(input: String): Pair<String, Int> {
        val lines = input.lines()
        val unique = LinkedHashSet(lines)
        return unique.joinToString("\n") to (lines.size - unique.size)
    }

    fun cleanWhitespace(input: String): String = input
        .replace("\r\n", "\n")
        .replace("\t", "    ")
        .lines()
        .joinToString("\n") { it.trimEnd() }

    fun convertCase(input: String, mode: String): String = when (mode) {
        "UPPER" -> input.uppercase()
        "lower" -> input.lowercase()
        "Title Case" -> input.split(Regex("""(\s+)""")).joinToString("") { part ->
            if (part.isBlank()) part else part.lowercase().replaceFirstChar { it.uppercase() }
        }
        "camelCase" -> {
            val words = input.trim().split(Regex("""[\s_\-]+""")).filter { it.isNotEmpty() }
            words.mapIndexed { idx, w ->
                val lw = w.lowercase()
                if (idx == 0) lw else lw.replaceFirstChar { it.uppercase() }
            }.joinToString("")
        }
        "snake_case" -> input.trim()
            .replace(Regex("""([a-z0-9])([A-Z])"""), "$1_$2")
            .replace(Regex("""[\s\-]+"""), "_")
            .lowercase()
        "kebab-case" -> input.trim()
            .replace(Regex("""([a-z0-9])([A-Z])"""), "$1-$2")
            .replace(Regex("""[\s_]+"""), "-")
            .lowercase()
        else -> input
    }

    fun characterReport(input: String): String {
        val noWs = input.count { !it.isWhitespace() }
        val bytes = input.toByteArray(Charsets.UTF_8).size
        val lines = if (input.isEmpty()) 0 else input.lines().size
        return buildString {
            appendLine("Total characters : ${input.length}")
            appendLine("Without spaces   : $noWs")
            appendLine("UTF-8 bytes      : $bytes")
            appendLine("Lines            : $lines")
        }.trimEnd()
    }

    fun wordReport(input: String): String {
        val words = if (input.isBlank()) emptyList() else input.trim().split(Regex("""\s+"""))
        val lines = if (input.isEmpty()) 0 else input.lines().size
        val sentences = if (input.isBlank()) 0 else input.split(Regex("""[.!?]+""")).count { it.isNotBlank() }
        val avgLen = if (words.isEmpty()) 0.0 else words.sumOf { it.length }.toDouble() / words.size
        return buildString {
            appendLine("Words            : ${words.size}")
            appendLine("Lines            : $lines")
            appendLine("Sentences        : $sentences")
            appendLine("Avg word length  : ${"%.1f".format(avgLen)}")
        }.trimEnd()
    }

    fun computeDiff(original: String, modified: String): String {
        val a = original.replace("\r\n", "\n").lines()
        val b = modified.replace("\r\n", "\n").lines()
        val max = maxOf(a.size, b.size)
        val out = StringBuilder()
        var added = 0
        var removed = 0
        var unchanged = 0
        for (i in 0 until max) {
            val la = a.getOrNull(i)
            val lb = b.getOrNull(i)
            when {
                la == lb -> {
                    unchanged++
                    out.append("  ${i + 1}: ${la.orEmpty()}\n")
                }
                la != null && lb == null -> {
                    removed++
                    out.append("- ${i + 1}: $la\n")
                }
                la == null && lb != null -> {
                    added++
                    out.append("+ ${i + 1}: $lb\n")
                }
                else -> {
                    removed++
                    added++
                    out.append("- ${i + 1}: $la\n")
                    out.append("+ ${i + 1}: $lb\n")
                }
            }
        }
        return "Summary: +$added  -$removed  =$unchanged\n---\n${out.toString().trimEnd()}"
    }

    fun hashAll(input: String): String {
        val bytes = input.toByteArray(Charsets.UTF_8)
        return listOf("MD5", "SHA-1", "SHA-256", "SHA-512").joinToString("\n\n") { algo ->
            val digest = MessageDigest.getInstance(algo).digest(bytes)
                .joinToString("") { "%02x".format(it) }
            "$algo:\n$digest"
        }
    }

    fun convertEncodingPreview(input: String, fromCharset: String, toCharset: String): String {
        return try {
            val src = Charset.forName(fromCharset)
            val dst = Charset.forName(toCharset)
            val encodedBytes = input.toByteArray(src)
            val converted = String(encodedBytes, src).toByteArray(dst)
            val hexPreview = converted.take(24).joinToString(" ") { "%02X".format(it) }
            buildString {
                appendLine("Source: $fromCharset (${encodedBytes.size} bytes)")
                appendLine("Target: $toCharset (${converted.size} bytes)")
                appendLine("Hex preview: $hexPreview${if (converted.size > 24) " ..." else ""}")
                appendLine("---")
                append(String(converted, dst))
            }
        } catch (e: Exception) {
            "Encoding error: ${e.message}"
        }
    }
}
