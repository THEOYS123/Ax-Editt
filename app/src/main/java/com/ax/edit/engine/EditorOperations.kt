package com.ax.edit.engine

import com.ax.edit.data.CodeLanguage

data class TextSnapshot(val text: String, val cursor: Int)

class UndoRedoStack(private val maxHistory: Int = 80) {
    private val undoDeque = ArrayDeque<TextSnapshot>()
    private val redoDeque = ArrayDeque<TextSnapshot>()

    fun push(current: TextSnapshot) {
        if (undoDeque.lastOrNull()?.text == current.text) return
        undoDeque.addLast(current)
        if (undoDeque.size > maxHistory) undoDeque.removeFirst()
        redoDeque.clear()
    }

    fun canUndo(): Boolean = undoDeque.isNotEmpty()
    fun canRedo(): Boolean = redoDeque.isNotEmpty()

    fun undo(current: TextSnapshot): TextSnapshot? {
        if (undoDeque.isEmpty()) return null
        val prev = undoDeque.removeLast()
        redoDeque.addLast(current)
        return prev
    }

    fun redo(current: TextSnapshot): TextSnapshot? {
        if (redoDeque.isEmpty()) return null
        val next = redoDeque.removeLast()
        undoDeque.addLast(current)
        return next
    }

    fun clear() {
        undoDeque.clear()
        redoDeque.clear()
    }
}

data class DocumentStats(
    val lines: Int,
    val words: Int,
    val characters: Int,
    val cursorLine: Int,
    val cursorColumn: Int,
    val lineEnding: String,
)

object EditorOperations {

    private val bracketPairs = mapOf('(' to ')', '{' to '}', '[' to ']', '<' to '>')
    private val reverseBracketPairs = mapOf(')' to '(', '}' to '{', ']' to '[', '>' to '<')
    private val autoCloseMap = mapOf('(' to ')', '{' to '}', '[' to ']', '"' to '"', '\'' to '\'', '`' to '`')

    fun computeStats(text: String, cursorIndex: Int): DocumentStats {
        val safeCursor = cursorIndex.coerceIn(0, text.length)
        val lines = if (text.isEmpty()) 1 else text.count { it == '\n' } + 1
        val words = if (text.isBlank()) 0 else text.trim().split(Regex("""\s+""")).size
        val beforeCursor = text.substring(0, safeCursor)
        val cursorLine = beforeCursor.count { it == '\n' } + 1
        val lastNl = beforeCursor.lastIndexOf('\n')
        val cursorCol = if (lastNl == -1) safeCursor + 1 else safeCursor - lastNl
        val lineEnding = if (text.contains("\r\n")) "CRLF" else "LF"
        return DocumentStats(lines, words, text.length, cursorLine, cursorCol, lineEnding)
    }

    fun handleSmartTyping(
        oldText: String,
        newText: String,
        newCursor: Int,
        autoBrackets: Boolean,
        autoIndent: Boolean,
        tabUnit: String,
    ): Pair<String, Int> {
        // Only intervene on single-character insertions at a clean caret
        if (newText.length != oldText.length + 1 || newCursor <= 0 || newCursor > newText.length) {
            return newText to newCursor
        }
        val inserted = newText[newCursor - 1]
        val nextChar = newText.getOrNull(newCursor)

        if (autoIndent && inserted == '\n') {
            val lineStart = newText.lastIndexOf('\n', newCursor - 2).let { if (it == -1) 0 else it + 1 }
            val prevLine = newText.substring(lineStart, newCursor - 1)
            val leadingIndent = prevLine.takeWhile { it == ' ' || it == '\t' }
            val trimmedPrev = prevLine.trimEnd()
            val extra = if (trimmedPrev.endsWith("{") || trimmedPrev.endsWith(":")) tabUnit else ""
            val insertIndent = leadingIndent + extra
            return if (nextChar == '}' && extra.isNotEmpty()) {
                val built = newText.substring(0, newCursor) + insertIndent + "\n" + leadingIndent + newText.substring(newCursor)
                built to (newCursor + insertIndent.length)
            } else {
                val built = newText.substring(0, newCursor) + insertIndent + newText.substring(newCursor)
                built to (newCursor + insertIndent.length)
            }
        }

        if (autoBrackets && inserted in autoCloseMap.keys) {
            // Skip auto-close if next char is already identical closing quote
            if ((inserted == '"' || inserted == '\'' || inserted == '`') && nextChar == inserted) {
                return (newText.removeRange(newCursor - 1, newCursor)) to newCursor
            }
            val closing = autoCloseMap[inserted]!!
            val built = newText.substring(0, newCursor) + closing + newText.substring(newCursor)
            return built to newCursor
        }

        return newText to newCursor
    }

    fun moveCursor(text: String, cursor: Int, direction: String): Int {
        val safe = cursor.coerceIn(0, text.length)
        if (text.isEmpty()) return 0
        val lineStart = text.lastIndexOf('\n', (safe - 1).coerceAtLeast(0)).let { if (safe == 0 || it == -1) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', safe).let { if (it == -1) text.length else it }
        return when (direction) {
            "←" -> (safe - 1).coerceAtLeast(0)
            "→" -> (safe + 1).coerceAtMost(text.length)
            "Home" -> lineStart
            "End" -> lineEnd
            "↑" -> {
                if (lineStart == 0) 0
                else {
                    val col = safe - lineStart
                    val prevLineEnd = lineStart - 1
                    val prevLineStart = text.lastIndexOf('\n', (prevLineEnd - 1).coerceAtLeast(0)).let {
                        if (prevLineEnd == 0 || it == -1) 0 else it + 1
                    }
                    (prevLineStart + col).coerceAtMost(prevLineEnd)
                }
            }
            "↓" -> {
                if (lineEnd >= text.length) text.length
                else {
                    val col = safe - lineStart
                    val nextLineStart = lineEnd + 1
                    val nextLineEnd = text.indexOf('\n', nextLineStart).let { if (it == -1) text.length else it }
                    (nextLineStart + col).coerceAtMost(nextLineEnd)
                }
            }
            else -> safe
        }
    }

    fun findMatchingBracket(text: String, cursor: Int): Pair<Int, Int>? {
        if (text.isEmpty()) return null
        val candidates = listOf(cursor - 1, cursor).filter { it in text.indices }
        for (pos in candidates) {
            val ch = text[pos]
            val openMatch = bracketPairs[ch]
            if (openMatch != null) {
                var depth = 0
                for (i in pos until text.length) {
                    if (text[i] == ch) depth++
                    else if (text[i] == openMatch) {
                        depth--
                        if (depth == 0) return pos to i
                    }
                }
            }
            val closeMatch = reverseBracketPairs[ch]
            if (closeMatch != null) {
                var depth = 0
                for (i in pos downTo 0) {
                    if (text[i] == ch) depth++
                    else if (text[i] == closeMatch) {
                        depth--
                        if (depth == 0) return i to pos
                    }
                }
            }
        }
        return null
    }

    fun lineStartOffset(text: String, oneBasedLine: Int): Int {
        if (oneBasedLine <= 1 || text.isEmpty()) return 0
        var line = 1
        for (i in text.indices) {
            if (text[i] == '\n') {
                line++
                if (line == oneBasedLine) return (i + 1).coerceAtMost(text.length)
            }
        }
        return text.length
    }

    fun duplicateCurrentLine(text: String, cursor: Int): Pair<String, Int> {
        val safe = cursor.coerceIn(0, text.length)
        val start = text.lastIndexOf('\n', (safe - 1).coerceAtLeast(0)).let { if (safe == 0 || it == -1) 0 else it + 1 }
        val end = text.indexOf('\n', safe).let { if (it == -1) text.length else it }
        val line = text.substring(start, end)
        val updated = text.substring(0, end) + "\n" + line + text.substring(end)
        return updated to (end + 1 + (safe - start)).coerceAtMost(updated.length)
    }

    fun deleteCurrentLine(text: String, cursor: Int): Pair<String, Int> {
        if (text.isEmpty()) return "" to 0
        val safe = cursor.coerceIn(0, text.length)
        val start = text.lastIndexOf('\n', (safe - 1).coerceAtLeast(0)).let { if (safe == 0 || it == -1) 0 else it + 1 }
        val end = text.indexOf('\n', safe)
        return if (end != -1) {
            text.removeRange(start, end + 1) to start.coerceAtMost(text.length)
        } else if (start > 0) {
            text.removeRange(start - 1, text.length) to (start - 1).coerceAtLeast(0)
        } else {
            "" to 0
        }
    }

    fun moveCurrentLine(text: String, cursor: Int, up: Boolean): Pair<String, Int> {
        val lines = text.split('\n').toMutableList()
        val safe = cursor.coerceIn(0, text.length)
        val idx = text.substring(0, safe).count { it == '\n' }
        val target = if (up) idx - 1 else idx + 1
        if (target !in lines.indices) return text to safe
        val temp = lines[idx]
        lines[idx] = lines[target]
        lines[target] = temp
        val newText = lines.joinToString("\n")
        val newCursor = lineStartOffset(newText, target + 1)
        return newText to newCursor
    }

    fun toggleCommentLine(text: String, cursor: Int, language: CodeLanguage, uncommentOnly: Boolean = false): Pair<String, Int> {
        val safe = cursor.coerceIn(0, text.length)
        val start = text.lastIndexOf('\n', (safe - 1).coerceAtLeast(0)).let { if (safe == 0 || it == -1) 0 else it + 1 }
        val end = text.indexOf('\n', safe).let { if (it == -1) text.length else it }
        val line = text.substring(start, end)
        val prefix = language.lineComment
        val updatedLine = when {
            prefix != null && prefix != "/*" -> {
                val trimmed = line.trimStart()
                if (trimmed.startsWith(prefix)) {
                    val idx = line.indexOf(prefix)
                    line.removeRange(idx, (idx + prefix.length + if (line.getOrNull(idx + prefix.length) == ' ') 1 else 0).coerceAtMost(line.length))
                } else if (!uncommentOnly) {
                    "$prefix $line"
                } else line
            }
            language.blockCommentStart != null && language.blockCommentEnd != null -> {
                val s = language.blockCommentStart
                val e = language.blockCommentEnd
                val trimmed = line.trim()
                if (trimmed.startsWith(s) && trimmed.endsWith(e)) {
                    trimmed.removePrefix(s).removeSuffix(e).trim()
                } else if (!uncommentOnly) {
                    "$s $line $e"
                } else line
            }
            else -> line
        }
        val newText = text.substring(0, start) + updatedLine + text.substring(end)
        return newText to (start + updatedLine.length).coerceAtMost(newText.length)
    }

    fun findAllMatches(
        text: String,
        query: String,
        caseSensitive: Boolean = false,
        wholeWord: Boolean = false,
        useRegex: Boolean = false,
    ): List<IntRange> {
        if (query.isEmpty() || text.isEmpty()) return emptyList()
        return try {
            val pattern = when {
                useRegex -> query
                wholeWord -> "\\b${Regex.escape(query)}\\b"
                else -> Regex.escape(query)
            }
            val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            Regex(pattern, options).findAll(text).map { it.range }.toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun replaceAll(
        text: String,
        query: String,
        replacement: String,
        caseSensitive: Boolean = false,
        wholeWord: Boolean = false,
        useRegex: Boolean = false,
    ): Pair<String, Int> {
        if (query.isEmpty()) return text to 0
        return try {
            val pattern = when {
                useRegex -> query
                wholeWord -> "\\b${Regex.escape(query)}\\b"
                else -> Regex.escape(query)
            }
            val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            val regex = Regex(pattern, options)
            val count = regex.findAll(text).count()
            val updated = if (useRegex) regex.replace(text, replacement) else regex.replace(text) { replacement }
            updated to count
        } catch (_: Exception) {
            text to 0
        }
    }

    fun formatDocument(text: String, language: CodeLanguage, tabSize: Int = 2): String {
        val indent = " ".repeat(tabSize.coerceIn(2, 8))
        return when (language) {
            CodeLanguage.JSON -> JsonLite.format(text, tabSize).getOrDefault(text)
            CodeLanguage.HTML, CodeLanguage.XML -> DeveloperToolsEngine.formatHtml(text, indent)
            CodeLanguage.CSS -> DeveloperToolsEngine.formatCss(text, indent)
            else -> formatBraceIndented(text, indent)
        }
    }

    private fun formatBraceIndented(text: String, indentUnit: String): String {
        var depth = 0
        val out = StringBuilder()
        text.lines().forEachIndexed { idx, raw ->
            val trimmed = raw.trim()
            if (trimmed.startsWith("}") || trimmed.startsWith("]") || trimmed.startsWith(")")) {
                depth = (depth - 1).coerceAtLeast(0)
            }
            if (idx > 0) out.append('\n')
            if (trimmed.isNotEmpty()) {
                out.append(indentUnit.repeat(depth)).append(trimmed)
            }
            val openCount = trimmed.count { it == '{' }
            val closeCount = trimmed.count { it == '}' }
            val leadingCloses = trimmed.takeWhile { it == '}' }.length
            depth = (depth + openCount - (closeCount - leadingCloses)).coerceAtLeast(0)
        }
        return out.toString()
    }

    fun codingToolbarKeys(language: CodeLanguage): List<String> {
        val nav = listOf("Tab", "←", "→", "↑", "↓", "Home", "End")
        val base = listOf("{", "}", "[", "]", "(", ")", "<", ">", ";", ":", "=", "\"", "'", "/", "\\", "#", "!", "&", "|", "_", "-", "+", "*", "%", "@", "$", ",", ".")
        val extras = when (language) {
            CodeLanguage.HTML, CodeLanguage.XML -> listOf("<div>", "</>", "class=\"\"", "id=\"\"")
            CodeLanguage.CSS -> listOf("px", "rem", "flex", "!important")
            CodeLanguage.JAVASCRIPT, CodeLanguage.TYPESCRIPT, CodeLanguage.JSX, CodeLanguage.TSX -> listOf("=>", "===", "const ", "log()")
            CodeLanguage.PYTHON -> listOf("def ", "self.", "->", ":")
            CodeLanguage.PHP -> listOf("<?php", "->", "\$", "=>")
            CodeLanguage.KOTLIN -> listOf("fun ", "val ", "->", "?.")
            CodeLanguage.SQL -> listOf("SELECT", "FROM", "WHERE", "*")
            else -> emptyList()
        }
        return nav + extras + base
    }

    /**
     * Extracts structural symbols (functions, classes, headings, selectors, IDs)
     * so users can jump to any section without altering TextField offsets or IME composition.
     */
    fun computeOutline(text: String, language: CodeLanguage): List<OutlineItem> {
        if (text.isBlank()) return emptyList()
        val items = mutableListOf<OutlineItem>()
        val lines = text.split('\n')

        val fnRegex = Regex("""^\s*(?:export\s+)?(?:default\s+)?(?:async\s+)?(?:public|private|protected|internal|static|override|suspend|open|final|\s)*\s*(?:fun|function|def|fn|func|sub)\s+([A-Za-z_][A-Za-z0-9_]*)\s*[<(]?""")
        val arrowFnRegex = Regex("""^\s*(?:export\s+)?(?:const|let|var)\s+([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(?:async\s*)?\([^)]*\)\s*=>""")
        val classRegex = Regex("""^\s*(?:export\s+)?(?:default\s+)?(?:public|private|protected|internal|data|sealed|abstract|open|final|\s)*\s*(?:class|interface|object|struct|enum|trait|record)\s+([A-Za-z_][A-Za-z0-9_]*)""")
        val htmlHeadingRegex = Regex("""<(h[1-6]|section|header|main|nav|footer|article)\b[^>]*?(?:id=["']([^"']+)["'])?[^>]*>([^<]*)""", RegexOption.IGNORE_CASE)
        val htmlIdRegex = Regex("""\bid=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val cssRuleRegex = Regex("""^\s*([.#@A-Za-z][^{;]{0,60})\s*\{""")
        val mdHeadingRegex = Regex("""^(#{1,6})\s+(.+?)\s*$""")
        val jsonKeyRegex = Regex("""^(\s*)"([^"]+)"\s*:\s*([{\[])""")

        lines.forEachIndexed { idx, raw ->
            val lineNum = idx + 1
            if (items.size >= 150) return@forEachIndexed
            when (language) {
                CodeLanguage.HTML, CodeLanguage.XML -> {
                    htmlHeadingRegex.find(raw)?.let { m ->
                        val tag = m.groupValues[1].lowercase()
                        val idAttr = m.groupValues[2].takeIf { it.isNotBlank() }?.let { "#$it" }.orEmpty()
                        val body = m.groupValues[3].trim().take(40)
                        val label = listOf(tag, idAttr, body).filter { it.isNotBlank() }.joinToString(" ")
                        items += OutlineItem(lineNum, label, tag.uppercase())
                    } ?: htmlIdRegex.find(raw)?.let { m ->
                        items += OutlineItem(lineNum, "#${m.groupValues[1]}", "ID")
                    }
                    if (Regex("""<script\b""", RegexOption.IGNORE_CASE).containsMatchIn(raw)) {
                        items += OutlineItem(lineNum, "<script>", "JS")
                    } else if (Regex("""<style\b""", RegexOption.IGNORE_CASE).containsMatchIn(raw)) {
                        items += OutlineItem(lineNum, "<style>", "CSS")
                    }
                }
                CodeLanguage.CSS -> {
                    val trimmed = raw.trim()
                    if (!trimmed.startsWith("/*") && !trimmed.startsWith("*")) {
                        cssRuleRegex.find(raw)?.let { m ->
                            val sel = m.groupValues[1].trim()
                            val kind = when {
                                sel.startsWith("@") -> "AT"
                                sel.startsWith("#") -> "ID"
                                sel.startsWith(".") -> "CLS"
                                else -> "SEL"
                            }
                            items += OutlineItem(lineNum, sel, kind)
                        }
                    }
                }
                CodeLanguage.MARKDOWN -> {
                    mdHeadingRegex.find(raw)?.let { m ->
                        items += OutlineItem(lineNum, m.groupValues[2].trim(), "H${m.groupValues[1].length}")
                    }
                }
                CodeLanguage.JSON -> {
                    jsonKeyRegex.find(raw)?.let { m ->
                        if (m.groupValues[1].length <= 4) {
                            val kind = if (m.groupValues[3] == "{") "OBJ" else "ARR"
                            items += OutlineItem(lineNum, m.groupValues[2], kind)
                        }
                    }
                }
                else -> {
                    classRegex.find(raw)?.let { m ->
                        items += OutlineItem(lineNum, m.groupValues[1], "TYPE")
                    } ?: fnRegex.find(raw)?.let { m ->
                        items += OutlineItem(lineNum, "${m.groupValues[1]}()", "FN")
                    } ?: arrowFnRegex.find(raw)?.let { m ->
                        items += OutlineItem(lineNum, "${m.groupValues[1]}()", "FN")
                    }
                }
            }
        }
        return items
    }
}

data class OutlineItem(
    val line: Int,
    val label: String,
    val kind: String,
)

