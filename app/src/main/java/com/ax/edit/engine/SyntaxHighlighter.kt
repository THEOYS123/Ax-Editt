package com.ax.edit.engine

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.ax.edit.data.CodeLanguage
import com.ax.edit.ui.theme.AxSyntaxColors

/**
 * Single-pass stateful lexer/tokenizer for Ax-Edit.
 *
 * Unlike global Regex passes:
 * - Strings containing `//`, block-comment markers, or `#` are NEVER miscolored as comments.
 * - Keywords inside strings or comments are NEVER falsely highlighted.
 * - Escape sequences (`\"`, `\\`, `\n`) are highlighted distinctly inside strings.
 * - Supports triple-quoted strings (Python/Kotlin) and JS/TS template literals (`` `...` ``).
 * - HTML/XML delegates embedded `<style>...</style>` to CSS lexer and `<script>...</script>` to JS lexer.
 * - Preserves `annotated.text == inputText` strictly so cursor/selection mapping stays 1:1.
 */
object SyntaxHighlighter {

    const val MAX_HIGHLIGHT_CHARS = 120_000

    private val controlKeywords = setOf(
        "if", "else", "elif", "elsif", "for", "while", "do", "switch", "case", "default",
        "break", "continue", "return", "try", "catch", "finally", "throw", "throws",
        "when", "match", "then", "end", "begin", "rescue", "ensure", "guard", "defer",
        "pass", "yield", "await", "fi", "done", "esac", "in", "of", "where", "until",
        "select", "from", "join", "on", "group", "order", "by", "having", "limit",
        "union", "except", "intersect", "goto", "with", "as",
    )

    private val declKeywords = setOf(
        "class", "interface", "struct", "enum", "type", "extends", "implements", "object",
        "trait", "impl", "package", "module", "import", "export", "require", "include",
        "using", "namespace", "def", "fn", "fun", "func", "function", "let", "var", "val",
        "const", "mut", "readonly", "public", "private", "protected", "internal", "static",
        "final", "abstract", "override", "open", "sealed", "data", "companion", "suspend",
        "async", "new", "delete", "typeof", "instanceof", "is", "not", "and", "or", "xor",
        "lambda", "global", "nonlocal", "local", "echo", "print", "println", "typedef",
        "extern", "inline", "virtual", "template", "typename", "constexpr", "sizeof",
        "pub", "use", "mod", "ref", "move", "dyn", "unsafe", "crate", "super", "self",
        "this", "late", "required", "dynamic", "operator", "infix", "tailrec", "reified",
        "create", "table", "alter", "drop", "insert", "into", "update", "set", "values",
        "distinct", "primary", "key", "foreign", "references", "null", "not", "auto_increment",
        "source", "alias", "declare", "function", "void", "int", "float", "double", "char",
        "bool", "boolean", "string", "long", "short", "byte", "auto", "signed", "unsigned",
        "decimal", "usize", "isize", "i32", "i64", "u32", "u64", "f32", "f64", "str",
    )

    private val constants = setOf(
        "true", "false", "null", "nil", "none", "None", "True", "False", "undefined",
        "NaN", "Infinity", "nullptr", "EOF", "STDOUT", "STDERR", "STDIN", "TRUE", "FALSE", "NULL",
    )

    private val builtIns = setOf(
        "console", "document", "window", "Math", "JSON", "Array", "Object", "String", "Number",
        "Boolean", "Promise", "Map", "Set", "Date", "RegExp", "Error", "Symbol", "BigInt",
        "System", "List", "MutableList", "MutableMap", "HashMap", "ArrayList", "StringBuilder",
        "fmt", "std", "cout", "cin", "cerr", "endl", "vector", "len", "range", "dict", "tuple",
        "printf", "scanf", "fprintf", "sprintf", "malloc", "calloc", "realloc", "free",
        "json_encode", "json_decode", "isset", "empty", "count", "strlen", "explode", "implode",
        "fetch", "setTimeout", "setInterval", "clearTimeout", "parseInt", "parseFloat",
        "require", "println", "print", "readln", "TODO", "println!", "format!", "vec!",
        "Option", "Result", "Some", "Ok", "Err", "Box", "Vec", "Arc", "Rc",
    )

    private val sqlKeywords = setOf(
        "select", "from", "where", "insert", "into", "values", "update", "set", "delete",
        "create", "table", "database", "index", "view", "alter", "drop", "add", "column",
        "join", "inner", "left", "right", "full", "outer", "cross", "on", "group", "by",
        "order", "asc", "desc", "having", "limit", "offset", "distinct", "union", "all",
        "and", "or", "not", "in", "like", "between", "is", "null", "as", "case", "when",
        "then", "else", "end", "primary", "key", "foreign", "references", "unique", "default",
        "constraint", "check", "exists", "count", "sum", "avg", "min", "max",
        "integer", "varchar", "text", "boolean", "real", "blob", "bigint", "timestamp",
    )

    private val cssAtRules = setOf(
        "@media", "@keyframes", "@import", "@font-face", "@supports", "@layer", "@charset",
        "@namespace", "@page", "@container", "@property", "@scope",
    )

    fun highlight(
        text: String,
        language: CodeLanguage,
        palette: AxSyntaxColors,
        enabled: Boolean,
        searchQuery: String = "",
        searchCaseSensitive: Boolean = false,
        matchingBracketIndices: Pair<Int, Int>? = null,
    ): AnnotatedString {
        if (!enabled || text.length > MAX_HIGHLIGHT_CHARS || text.isEmpty()) {
            return applyOverlayHighlights(
                AnnotatedString(text),
                text,
                palette,
                searchQuery,
                searchCaseSensitive,
                matchingBracketIndices,
            )
        }

        val annotated = buildAnnotatedString {
            append(text)
            addStyle(SpanStyle(color = palette.plain), 0, text.length)
            when (language) {
                CodeLanguage.PLAIN_TEXT -> Unit
                CodeLanguage.MARKDOWN -> lexMarkdown(text, 0, text.length, palette)
                CodeLanguage.HTML -> lexMarkup(text, 0, text.length, palette, embedCode = true)
                CodeLanguage.XML -> lexMarkup(text, 0, text.length, palette, embedCode = false)
                CodeLanguage.CSS -> lexCss(text, 0, text.length, palette)
                CodeLanguage.JSON -> lexJson(text, 0, text.length, palette)
                CodeLanguage.YAML -> lexYaml(text, 0, text.length, palette)
                else -> lexGeneralCode(text, 0, text.length, language, palette)
            }
        }

        return applyOverlayHighlights(
            annotated,
            text,
            palette,
            searchQuery,
            searchCaseSensitive,
            matchingBracketIndices,
        )
    }

    // ---- Stateful General Code Lexer (JS/TS/Kotlin/Java/Python/PHP/C/C++/C#/Go/Rust/Swift/Dart/Ruby/Lua/Shell/Bash/SQL) ----
    private fun AnnotatedString.Builder.lexGeneralCode(
        text: String,
        startOffset: Int,
        endOffset: Int,
        lang: CodeLanguage,
        p: AxSyntaxColors,
    ) {
        val supportsSlashSlash = lang.lineComment == "//" || lang == CodeLanguage.PHP
        val supportsHashComment = lang.lineComment == "#" || lang == CodeLanguage.PHP
        val supportsDashDash = lang.lineComment == "--"
        val supportsBlockSlashStar = lang.blockCommentStart == "/*"
        val supportsLuaBlock = lang == CodeLanguage.LUA
        val supportsBacktick = lang in setOf(
            CodeLanguage.JAVASCRIPT, CodeLanguage.TYPESCRIPT, CodeLanguage.JSX,
            CodeLanguage.TSX, CodeLanguage.GO, CodeLanguage.SHELL, CodeLanguage.BASH,
        )
        val supportsTripleQuote = lang == CodeLanguage.PYTHON || lang == CodeLanguage.KOTLIN
        val supportsDollarVar = lang in setOf(CodeLanguage.PHP, CodeLanguage.BASH, CodeLanguage.SHELL)
        val supportsAtAnnotation = lang in setOf(
            CodeLanguage.KOTLIN, CodeLanguage.JAVA, CodeLanguage.PYTHON,
            CodeLanguage.TYPESCRIPT, CodeLanguage.TSX, CodeLanguage.DART, CodeLanguage.SWIFT,
        )
        val supportsPreproc = lang in setOf(CodeLanguage.C, CodeLanguage.CPP, CodeLanguage.CSHARP)
        val isSql = lang == CodeLanguage.SQL
        val isPhp = lang == CodeLanguage.PHP

        var i = startOffset
        var atLineStart = true

        while (i < endOffset) {
            val c = text[i]
            val next = if (i + 1 < endOffset) text[i + 1] else '\u0000'

            // Whitespace tracking
            if (c == '\n') {
                atLineStart = true
                i++
                continue
            }
            if (c == ' ' || c == '\t' || c == '\r') {
                i++
                continue
            }

            // PHP open/close tags
            if (isPhp && c == '<' && text.startsWith("<?php", i, ignoreCase = true)) {
                addStyle(SpanStyle(color = p.tag, fontWeight = FontWeight.Bold), i, (i + 5).coerceAtMost(endOffset))
                i += 5
                atLineStart = false
                continue
            }
            if (isPhp && c == '?' && next == '>') {
                addStyle(SpanStyle(color = p.tag, fontWeight = FontWeight.Bold), i, i + 2)
                i += 2
                atLineStart = false
                continue
            }

            // C / C++ / C# preprocessor directives at start of line
            if (supportsPreproc && atLineStart && c == '#') {
                val end = scanToNewline(text, i, endOffset)
                addStyle(SpanStyle(color = p.annotation, fontWeight = FontWeight.Medium), i, end)
                i = end
                continue
            }

            // Line comments
            if (supportsSlashSlash && c == '/' && next == '/') {
                val end = scanToNewline(text, i, endOffset)
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }
            if (supportsHashComment && c == '#') {
                val end = scanToNewline(text, i, endOffset)
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }
            if (supportsDashDash && c == '-' && next == '-') {
                if (supportsLuaBlock && text.startsWith("--[[", i)) {
                    val close = text.indexOf("]]", i + 4)
                    val end = if (close == -1 || close >= endOffset) endOffset else close + 2
                    addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), i, end)
                    i = end
                    atLineStart = false
                    continue
                }
                val end = scanToNewline(text, i, endOffset)
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }

            // Block comment /* ... */
            if (supportsBlockSlashStar && c == '/' && next == '*') {
                val close = text.indexOf("*/", i + 2)
                val end = if (close == -1 || close + 2 > endOffset) endOffset else close + 2
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), i, end)
                i = end
                atLineStart = false
                continue
            }

            // Triple-quoted strings (Python / Kotlin)
            if (supportsTripleQuote && (c == '"' || c == '\'') && i + 2 < endOffset &&
                text[i + 1] == c && text[i + 2] == c
            ) {
                val delim = if (c == '"') "\"\"\"" else "'''"
                val close = text.indexOf(delim, i + 3)
                val end = if (close == -1 || close + 3 > endOffset) endOffset else close + 3
                addStyle(SpanStyle(color = p.string), i, end)
                i = end
                atLineStart = false
                continue
            }

            // Quoted strings with escape sequence styling
            if (c == '"' || c == '\'' || (supportsBacktick && c == '`')) {
                val end = scanStringWithEscapes(text, i, endOffset, c, allowMultiline = (c == '`'), p)
                i = end
                atLineStart = false
                continue
            }

            // PHP / Shell variables ($foo, ${BAR})
            if (supportsDollarVar && c == '$' && (next.isLetter() || next == '_' || next == '{')) {
                var j = i + 1
                if (next == '{') {
                    j = text.indexOf('}', i + 2).let { if (it == -1 || it >= endOffset) endOffset else it + 1 }
                } else {
                    while (j < endOffset && (text[j].isLetterOrDigit() || text[j] == '_')) j++
                }
                addStyle(SpanStyle(color = p.variable, fontStyle = FontStyle.Italic), i, j)
                i = j
                atLineStart = false
                continue
            }

            // Annotations / Decorators (@Override, @Composable, @decorator)
            if (supportsAtAnnotation && c == '@' && next.isLetter()) {
                var j = i + 1
                while (j < endOffset && (text[j].isLetterOrDigit() || text[j] == '_' || text[j] == '.')) j++
                addStyle(SpanStyle(color = p.annotation, fontWeight = FontWeight.Medium), i, j)
                i = j
                atLineStart = false
                continue
            }

            // Numbers (hex, binary, float, exponent)
            if (c.isDigit() || (c == '.' && next.isDigit())) {
                val end = scanNumber(text, i, endOffset)
                addStyle(SpanStyle(color = p.number), i, end)
                i = end
                atLineStart = false
                continue
            }

            // Identifiers & Keywords
            if (c.isLetter() || c == '_') {
                val prevChar = if (i > startOffset) text[i - 1] else '\u0000'
                var j = i + 1
                while (j < endOffset && (text[j].isLetterOrDigit() || text[j] == '_' || (lang == CodeLanguage.RUST && text[j] == '!'))) {
                    j++
                }
                val word = text.substring(i, j)
                val lowerWord = word.lowercase()
                var k = j
                while (k < endOffset && (text[k] == ' ' || text[k] == '\t')) k++
                val followedByParen = k < endOffset && text[k] == '('

                when {
                    isSql && lowerWord in sqlKeywords ->
                        addStyle(SpanStyle(color = p.keyword, fontWeight = FontWeight.Bold), i, j)
                    word in controlKeywords ->
                        addStyle(SpanStyle(color = p.controlKeyword, fontWeight = FontWeight.Bold), i, j)
                    word in declKeywords ->
                        addStyle(SpanStyle(color = p.keyword, fontWeight = FontWeight.Bold), i, j)
                    word in constants ->
                        addStyle(SpanStyle(color = p.constant, fontWeight = FontWeight.SemiBold), i, j)
                    word in builtIns ->
                        addStyle(SpanStyle(color = p.builtIn, fontWeight = FontWeight.Medium), i, j)
                    followedByParen ->
                        addStyle(SpanStyle(color = p.function, fontWeight = FontWeight.Medium), i, j)
                    prevChar == '.' ->
                        addStyle(SpanStyle(color = p.property), i, j)
                    word.first().isUpperCase() && word.any { it.isLowerCase() } ->
                        addStyle(SpanStyle(color = p.typeName), i, j)
                }
                i = j
                atLineStart = false
                continue
            }

            // Operators vs Punctuation
            when (c) {
                '(', ')', '{', '}', '[', ']', ',', ';', ':' ->
                    addStyle(SpanStyle(color = p.punctuation), i, i + 1)
                '+', '-', '*', '/', '%', '=', '<', '>', '!', '&', '|', '^', '~', '?' ->
                    addStyle(SpanStyle(color = p.operator), i, i + 1)
            }
            atLineStart = false
            i++
        }
    }

    // ---- Stateful HTML / XML Lexer (with embedded <style> CSS & <script> JS) ----
    private fun AnnotatedString.Builder.lexMarkup(
        text: String,
        startOffset: Int,
        endOffset: Int,
        p: AxSyntaxColors,
        embedCode: Boolean,
    ) {
        var i = startOffset
        while (i < endOffset) {
            val lt = text.indexOf('<', i)
            if (lt == -1 || lt >= endOffset) break

            // HTML Comment <!-- ... -->
            if (text.startsWith("<!--", lt)) {
                val close = text.indexOf("-->", lt + 4)
                val end = if (close == -1 || close + 3 > endOffset) endOffset else close + 3
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), lt, end)
                i = end
                continue
            }

            // Doctype / Processing instruction
            if (text.startsWith("<!", lt) || text.startsWith("<?", lt)) {
                val gt = text.indexOf('>', lt + 2)
                val end = if (gt == -1 || gt + 1 > endOffset) endOffset else gt + 1
                addStyle(SpanStyle(color = p.annotation, fontWeight = FontWeight.Medium), lt, end)
                i = end
                continue
            }

            // Opening or closing tag
            var pos = lt + 1
            val isClosing = pos < endOffset && text[pos] == '/'
            if (isClosing) pos++

            val nameStart = pos
            while (pos < endOffset && (text[pos].isLetterOrDigit() || text[pos] in "-_:.")) pos++
            if (pos == nameStart) {
                i = lt + 1
                continue
            }
            val tagName = text.substring(nameStart, pos).lowercase()
            addStyle(SpanStyle(color = p.punctuation), lt, nameStart)
            addStyle(SpanStyle(color = p.tag, fontWeight = FontWeight.SemiBold), nameStart, pos)

            // Parse attributes until '>'
            var tagClosed = false
            while (pos < endOffset) {
                val ch = text[pos]
                if (ch == '>') {
                    addStyle(SpanStyle(color = p.punctuation), pos, pos + 1)
                    pos++
                    tagClosed = true
                    break
                }
                if (ch == '/' && pos + 1 < endOffset && text[pos + 1] == '>') {
                    addStyle(SpanStyle(color = p.punctuation), pos, pos + 2)
                    pos += 2
                    break
                }
                if (ch.isWhitespace()) {
                    pos++
                    continue
                }
                if (ch == '"' || ch == '\'') {
                    pos = scanStringWithEscapes(text, pos, endOffset, ch, allowMultiline = false, p)
                    continue
                }
                if (ch == '=') {
                    addStyle(SpanStyle(color = p.operator), pos, pos + 1)
                    pos++
                    continue
                }
                // Attribute name
                val aStart = pos
                while (pos < endOffset && !text[pos].isWhitespace() && text[pos] !in "=>/\"") pos++
                if (pos > aStart) {
                    addStyle(SpanStyle(color = p.attribute, fontStyle = FontStyle.Italic), aStart, pos)
                } else {
                    pos++
                }
            }

            // Embedded <style> or <script> block highlighting!
            if (embedCode && !isClosing && tagClosed && (tagName == "style" || tagName == "script")) {
                val closeTag = "</$tagName"
                val closeIdx = text.indexOf(closeTag, pos, ignoreCase = true)
                if (closeIdx != -1 && closeIdx <= endOffset) {
                    if (tagName == "style") {
                        lexCss(text, pos, closeIdx, p)
                    } else {
                        lexGeneralCode(text, pos, closeIdx, CodeLanguage.JAVASCRIPT, p)
                    }
                    i = closeIdx
                    continue
                }
            }
            i = pos
        }
    }

    // ---- Stateful CSS Lexer ----
    private fun AnnotatedString.Builder.lexCss(
        text: String,
        startOffset: Int,
        endOffset: Int,
        p: AxSyntaxColors,
    ) {
        var i = startOffset
        var inBlock = false
        var afterColon = false

        while (i < endOffset) {
            val c = text[i]
            val next = if (i + 1 < endOffset) text[i + 1] else '\u0000'

            if (c == '/' && next == '*') {
                val close = text.indexOf("*/", i + 2)
                val end = if (close == -1 || close + 2 > endOffset) endOffset else close + 2
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }
            if (c == '"' || c == '\'') {
                i = scanStringWithEscapes(text, i, endOffset, c, allowMultiline = false, p)
                continue
            }
            if (c == '{') {
                addStyle(SpanStyle(color = p.punctuation), i, i + 1)
                inBlock = true
                afterColon = false
                i++
                continue
            }
            if (c == '}') {
                addStyle(SpanStyle(color = p.punctuation), i, i + 1)
                inBlock = false
                afterColon = false
                i++
                continue
            }
            if (c == ';') {
                addStyle(SpanStyle(color = p.punctuation), i, i + 1)
                afterColon = false
                i++
                continue
            }
            if (c == ':') {
                addStyle(SpanStyle(color = p.operator), i, i + 1)
                if (inBlock) afterColon = true
                i++
                continue
            }
            // At-rule (@media, @keyframes, etc.)
            if (c == '@') {
                var j = i + 1
                while (j < endOffset && (text[j].isLetterOrDigit() || text[j] == '-')) j++
                val word = text.substring(i, j).lowercase()
                addStyle(
                    SpanStyle(
                        color = if (word in cssAtRules || j > i + 1) p.controlKeyword else p.annotation,
                        fontWeight = FontWeight.Bold,
                    ),
                    i,
                    j,
                )
                i = j
                continue
            }
            // Hex color (#fff, #141414) or ID selector (#header)
            if (c == '#') {
                var j = i + 1
                while (j < endOffset && (text[j].isLetterOrDigit() || text[j] in "-_")) j++
                val color = if (inBlock) p.constant else p.selector
                addStyle(SpanStyle(color = color, fontWeight = FontWeight.Medium), i, j)
                i = j
                continue
            }
            // Numbers with CSS units (12px, 1.5rem, 100%)
            if (inBlock && (c.isDigit() || (c == '.' && next.isDigit()))) {
                var j = scanNumber(text, i, endOffset)
                while (j < endOffset && (text[j].isLetter() || text[j] == '%')) j++
                addStyle(SpanStyle(color = p.number), i, j)
                i = j
                continue
            }
            // Property / Value / Selector
            if (c.isLetter() || c == '-' || c == '_' || c == '.') {
                var j = i + 1
                while (j < endOffset && (text[j].isLetterOrDigit() || text[j] in "-_")) j++
                if (!inBlock) {
                    addStyle(SpanStyle(color = p.selector, fontWeight = FontWeight.Medium), i, j)
                } else if (!afterColon) {
                    addStyle(SpanStyle(color = p.property), i, j)
                } else {
                    val word = text.substring(i, j)
                    val nextChar = text.getOrNull(j)
                    when {
                        word == "important" && i > startOffset && text[i - 1] == '!' ->
                            addStyle(SpanStyle(color = p.keyword, fontWeight = FontWeight.Bold), i - 1, j)
                        nextChar == '(' ->
                            addStyle(SpanStyle(color = p.function), i, j)
                        else ->
                            addStyle(SpanStyle(color = p.string), i, j)
                    }
                }
                i = j
                continue
            }
            i++
        }
    }

    // ---- Stateful JSON Lexer (keys vs string values) ----
    private fun AnnotatedString.Builder.lexJson(
        text: String,
        startOffset: Int,
        endOffset: Int,
        p: AxSyntaxColors,
    ) {
        var i = startOffset
        while (i < endOffset) {
            val c = text[i]
            if (c == '"') {
                val strEnd = scanStringRawEnd(text, i, endOffset, '"', allowMultiline = false)
                var k = strEnd
                while (k < endOffset && text[k].isWhitespace()) k++
                val isKey = k < endOffset && text[k] == ':'
                if (isKey) {
                    addStyle(SpanStyle(color = p.property, fontWeight = FontWeight.SemiBold), i, strEnd)
                } else {
                    scanStringWithEscapes(text, i, endOffset, '"', allowMultiline = false, p)
                }
                i = strEnd
                continue
            }
            if (c.isDigit() || (c == '-' && i + 1 < endOffset && text[i + 1].isDigit())) {
                val end = scanNumber(text, i, endOffset)
                addStyle(SpanStyle(color = p.number), i, end)
                i = end
                continue
            }
            if (c.isLetter()) {
                var j = i + 1
                while (j < endOffset && text[j].isLetter()) j++
                val word = text.substring(i, j)
                if (word == "true" || word == "false" || word == "null") {
                    addStyle(SpanStyle(color = p.constant, fontWeight = FontWeight.Bold), i, j)
                }
                i = j
                continue
            }
            if (c in "{}[],:") {
                addStyle(SpanStyle(color = p.punctuation), i, i + 1)
            }
            i++
        }
    }

    // ---- Stateful YAML Lexer ----
    private fun AnnotatedString.Builder.lexYaml(
        text: String,
        startOffset: Int,
        endOffset: Int,
        p: AxSyntaxColors,
    ) {
        var lineStart = startOffset
        while (lineStart < endOffset) {
            val nl = text.indexOf('\n', lineStart).let { if (it == -1 || it > endOffset) endOffset else it }
            var i = lineStart
            while (i < nl && (text[i] == ' ' || text[i] == '\t')) i++
            if (i < nl && text[i] == '#') {
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), i, nl)
            } else {
                // List dash
                if (i < nl && text[i] == '-' && (i + 1 >= nl || text[i + 1] == ' ')) {
                    addStyle(SpanStyle(color = p.punctuation, fontWeight = FontWeight.Bold), i, i + 1)
                    i++
                    while (i < nl && text[i] == ' ') i++
                }
                val colon = text.indexOf(':', i).takeIf { it in i until nl }
                if (colon != null) {
                    addStyle(SpanStyle(color = p.property, fontWeight = FontWeight.SemiBold), i, colon)
                    addStyle(SpanStyle(color = p.punctuation), colon, colon + 1)
                    var v = colon + 1
                    while (v < nl && v < endOffset) {
                        val ch = text[v]
                        if (ch == '#') {
                            addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), v, nl)
                            break
                        } else if (ch == '"' || ch == '\'') {
                            v = scanStringWithEscapes(text, v, nl, ch, allowMultiline = false, p)
                        } else if (ch.isDigit()) {
                            val end = scanNumber(text, v, nl)
                            addStyle(SpanStyle(color = p.number), v, end)
                            v = end
                        } else if (ch.isLetter()) {
                            var j = v + 1
                            while (j < nl && text[j].isLetter()) j++
                            val w = text.substring(v, j)
                            if (w in constants) addStyle(SpanStyle(color = p.constant, fontWeight = FontWeight.SemiBold), v, j)
                            v = j
                        } else {
                            v++
                        }
                    }
                }
            }
            lineStart = nl + 1
        }
    }

    // ---- Stateful Markdown Lexer ----
    private fun AnnotatedString.Builder.lexMarkdown(
        text: String,
        startOffset: Int,
        endOffset: Int,
        p: AxSyntaxColors,
    ) {
        var lineStart = startOffset
        var inFence = false
        while (lineStart < endOffset) {
            val nl = text.indexOf('\n', lineStart).let { if (it == -1 || it > endOffset) endOffset else it }
            val trimmedStart = run {
                var idx = lineStart
                while (idx < nl && text[idx] == ' ') idx++
                idx
            }
            if (text.startsWith("```", trimmedStart)) {
                inFence = !inFence
                addStyle(SpanStyle(color = p.controlKeyword, fontWeight = FontWeight.Bold), trimmedStart, nl)
            } else if (inFence) {
                addStyle(SpanStyle(color = p.string), lineStart, nl)
            } else if (trimmedStart < nl && text[trimmedStart] == '#') {
                addStyle(SpanStyle(color = p.keyword, fontWeight = FontWeight.Bold), trimmedStart, nl)
            } else if (trimmedStart < nl && text[trimmedStart] == '>') {
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), trimmedStart, nl)
            } else {
                var i = lineStart
                while (i < nl) {
                    val ch = text[i]
                    if (ch == '`') {
                        val close = text.indexOf('`', i + 1)
                        if (close != -1 && close < nl) {
                            addStyle(SpanStyle(color = p.string), i, close + 1)
                            i = close + 1
                            continue
                        }
                    }
                    if (ch == '*' && i + 1 < nl && text[i + 1] == '*') {
                        val close = text.indexOf("**", i + 2)
                        if (close != -1 && close < nl) {
                            addStyle(SpanStyle(color = p.constant, fontWeight = FontWeight.Bold), i, close + 2)
                            i = close + 2
                            continue
                        }
                    }
                    if (ch == '[') {
                        val mid = text.indexOf("](", i + 1)
                        val end = if (mid != -1 && mid < nl) text.indexOf(')', mid + 2) else -1
                        if (mid != -1 && end != -1 && end < nl) {
                            addStyle(SpanStyle(color = p.attribute), i, end + 1)
                            i = end + 1
                            continue
                        }
                    }
                    i++
                }
            }
            lineStart = nl + 1
        }
    }

    // ---- Helper Scanners ----
    private fun scanToNewline(text: String, start: Int, endOffset: Int): Int {
        val nl = text.indexOf('\n', start)
        return if (nl == -1 || nl > endOffset) endOffset else nl
    }

    private fun scanNumber(text: String, start: Int, endOffset: Int): Int {
        var i = start
        if (text[i] == '-') i++
        if (i + 1 < endOffset && text[i] == '0' && (text[i + 1] == 'x' || text[i + 1] == 'X')) {
            i += 2
            while (i < endOffset && (text[i].isDigit() || text[i] in 'a'..'f' || text[i] in 'A'..'F' || text[i] == '_')) i++
            return i
        }
        if (i + 1 < endOffset && text[i] == '0' && (text[i + 1] == 'b' || text[i + 1] == 'B')) {
            i += 2
            while (i < endOffset && (text[i] == '0' || text[i] == '1' || text[i] == '_')) i++
            return i
        }
        while (i < endOffset && (text[i].isDigit() || text[i] == '_')) i++
        if (i < endOffset && text[i] == '.' && i + 1 < endOffset && text[i + 1].isDigit()) {
            i++
            while (i < endOffset && (text[i].isDigit() || text[i] == '_')) i++
        }
        if (i < endOffset && (text[i] == 'e' || text[i] == 'E')) {
            var j = i + 1
            if (j < endOffset && (text[j] == '+' || text[j] == '-')) j++
            if (j < endOffset && text[j].isDigit()) {
                i = j
                while (i < endOffset && text[i].isDigit()) i++
            }
        }
        if (i < endOffset && text[i] in "fFdDlL") i++
        return i
    }

    private fun scanStringRawEnd(
        text: String,
        start: Int,
        endOffset: Int,
        quote: Char,
        allowMultiline: Boolean,
    ): Int {
        var i = start + 1
        while (i < endOffset) {
            val ch = text[i]
            if (ch == '\\') {
                i += 2
                continue
            }
            if (ch == quote) return i + 1
            if (!allowMultiline && ch == '\n') return i
            i++
        }
        return endOffset
    }

    private fun AnnotatedString.Builder.scanStringWithEscapes(
        text: String,
        start: Int,
        endOffset: Int,
        quote: Char,
        allowMultiline: Boolean,
        p: AxSyntaxColors,
    ): Int {
        var i = start + 1
        while (i < endOffset) {
            val ch = text[i]
            if (ch == '\\' && i + 1 < endOffset) {
                addStyle(SpanStyle(color = p.string), start, i)
                addStyle(SpanStyle(color = p.escape, fontWeight = FontWeight.Medium), i, i + 2)
                i += 2
                continue
            }
            if (ch == quote) {
                addStyle(SpanStyle(color = p.string), start, i + 1)
                // Re-apply escape highlights cleanly by scanning once
                var e = start + 1
                while (e + 1 < i) {
                    if (text[e] == '\\') {
                        addStyle(SpanStyle(color = p.escape, fontWeight = FontWeight.Medium), e, e + 2)
                        e += 2
                    } else {
                        e++
                    }
                }
                return i + 1
            }
            if (!allowMultiline && ch == '\n') {
                addStyle(SpanStyle(color = p.string), start, i)
                return i
            }
            i++
        }
        addStyle(SpanStyle(color = p.string), start, endOffset)
        return endOffset
    }

    private fun applyOverlayHighlights(
        base: AnnotatedString,
        rawText: String,
        p: AxSyntaxColors,
        searchQuery: String,
        searchCaseSensitive: Boolean,
        matchingBracketIndices: Pair<Int, Int>?,
    ): AnnotatedString {
        if (searchQuery.isEmpty() && matchingBracketIndices == null) return base
        return buildAnnotatedString {
            append(base)
            if (searchQuery.isNotEmpty() && rawText.length <= MAX_HIGHLIGHT_CHARS) {
                val opts = if (searchCaseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
                val matches = try {
                    Regex(Regex.escape(searchQuery), opts).findAll(rawText).take(200)
                } catch (_: Exception) {
                    emptySequence()
                }
                matches.forEach { m ->
                    addStyle(
                        SpanStyle(background = p.searchMatchBg, fontWeight = FontWeight.Bold),
                        m.range.first,
                        m.range.last + 1,
                    )
                }
            }
            matchingBracketIndices?.let { (a, b) ->
                if (a in rawText.indices) {
                    addStyle(SpanStyle(background = p.bracketMatchBg, fontWeight = FontWeight.Bold), a, a + 1)
                }
                if (b in rawText.indices) {
                    addStyle(SpanStyle(background = p.bracketMatchBg, fontWeight = FontWeight.Bold), b, b + 1)
                }
            }
        }
    }
}
