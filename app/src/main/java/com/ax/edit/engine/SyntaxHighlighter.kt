package com.ax.edit.engine

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.ax.edit.data.CodeLanguage
import com.ax.edit.ui.theme.AxSyntaxColors

object SyntaxHighlighter {

    const val MAX_HIGHLIGHT_CHARS = 120_000

    private val commonKeywords = setOf(
        "if", "else", "elif", "for", "while", "do", "switch", "case", "default", "break", "continue",
        "return", "try", "catch", "finally", "throw", "throws", "new", "delete", "typeof", "instanceof",
        "import", "export", "from", "as", "package", "module", "require", "include", "using", "namespace",
        "class", "interface", "struct", "enum", "type", "extends", "implements", "object", "trait", "impl",
        "public", "private", "protected", "internal", "static", "final", "abstract", "override", "open",
        "sealed", "data", "companion", "suspend", "async", "await", "yield", "def", "fn", "fun", "func",
        "function", "let", "var", "val", "const", "mut", "readonly", "echo", "print", "println", "local",
        "then", "end", "begin", "rescue", "ensure", "elsif", "pass", "lambda", "with", "yield", "global",
        "in", "is", "not", "and", "or", "when", "guard", "defer", "where", "select", "insert", "into",
        "update", "set", "values", "create", "table", "alter", "drop", "join", "left", "right", "inner",
        "outer", "on", "group", "by", "order", "having", "limit", "distinct", "union", "declare", "fi",
        "done", "esac", "export", "source", "void", "int", "float", "double", "char", "bool", "boolean",
        "string", "long", "short", "byte", "auto", "signed", "unsigned", "typedef", "extern", "inline",
        "virtual", "template", "typename", "constexpr", "sizeof", "pub", "use", "mod", "match", "ref",
        "move", "dyn", "unsafe", "crate", "super", "self", "this", "final", "late", "required",
    )

    private val constants = setOf(
        "true", "false", "null", "nil", "none", "None", "True", "False", "undefined", "NaN", "Infinity",
        "nullptr", "EOF", "STDOUT", "STDERR", "STDIN",
    )

    private val builtIns = setOf(
        "console", "document", "window", "Math", "JSON", "Array", "Object", "String", "Number",
        "Boolean", "Promise", "Map", "Set", "Date", "RegExp", "Error", "System", "List", "MutableList",
        "fmt", "std", "cout", "cin", "len", "range", "dict", "tuple", "str", "printf", "scanf",
        "malloc", "free", "json_encode", "json_decode", "isset", "empty", "count",
    )

    private val htmlTagRegex = Regex("""</?([a-zA-Z][\w:-]*)|/?>""")
    private val attrRegex = Regex("""\s([a-zA-Z_:@][\w:-]*)(?=\s*=)""")
    private val numberRegex = Regex("""\b(0x[0-9a-fA-F]+|\d+(\.\d+)?([eE][+-]?\d+)?f?)\b""")
    private val identRegex = Regex("""\b([a-zA-Z_]\w*)\b""")
    private val cssPropRegex = Regex("""([a-zA-Z-]+)(\s*:)""")
    private val phpVarRegex = Regex("""\$[a-zA-Z_]\w*""")
    private val mdHeadingRegex = Regex("""(?m)^(#{1,6}\s+.*)$""")
    private val operatorRegex = Regex("""[+\-*/%=<>!&|^~?:;,.]+""")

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
            return applyOverlayHighlights(AnnotatedString(text), text, palette, searchQuery, searchCaseSensitive, matchingBracketIndices)
        }

        val annotated = buildAnnotatedString {
            append(text)

            // Base plain color
            addStyle(SpanStyle(color = palette.plain), 0, text.length)

            when (language) {
                CodeLanguage.PLAIN_TEXT -> { /* plain only */ }
                CodeLanguage.MARKDOWN -> highlightMarkdown(text, palette)
                CodeLanguage.HTML, CodeLanguage.XML -> highlightMarkup(text, palette)
                CodeLanguage.CSS -> highlightCss(text, palette)
                CodeLanguage.JSON -> highlightJson(text, palette)
                CodeLanguage.YAML -> highlightYaml(text, palette)
                else -> highlightCode(text, language, palette)
            }
        }

        return applyOverlayHighlights(annotated, text, palette, searchQuery, searchCaseSensitive, matchingBracketIndices)
    }

    private fun AnnotatedString.Builder.highlightMarkdown(text: String, p: AxSyntaxColors) {
        mdHeadingRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.keyword, fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
        }
        Regex("""`[^`\n]+`""").findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.string), m.range.first, m.range.last + 1)
        }
        Regex("""\*\*[^*\n]+\*\*""").findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.constant, fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
        }
        Regex("""\[[^\]]+\]\([^)]+\)""").findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.attribute), m.range.first, m.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.highlightMarkup(text: String, p: AxSyntaxColors) {
        // Attributes
        attrRegex.findAll(text).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = p.attribute, fontStyle = FontStyle.Italic), g.range.first, g.range.last + 1)
        }
        // Quoted strings
        highlightQuotedStrings(text, p, allowSingle = true)
        // Tags
        htmlTagRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.tag, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        // Comments <!-- ... -->
        Regex("""<!--[\s\S]*?-->""").findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.highlightCss(text: String, p: AxSyntaxColors) {
        cssPropRegex.findAll(text).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = p.property), g.range.first, g.range.last + 1)
        }
        Regex("""#[0-9a-fA-F]{3,8}\b""").findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.constant, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
        }
        numberRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.number), m.range.first, m.range.last + 1)
        }
        Regex("""@[a-zA-Z-]+""").findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.keyword, fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
        }
        highlightQuotedStrings(text, p, allowSingle = true)
        highlightBlockComments(text, p)
    }

    private fun AnnotatedString.Builder.highlightJson(text: String, p: AxSyntaxColors) {
        numberRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.number), m.range.first, m.range.last + 1)
        }
        Regex("""\b(true|false|null)\b""").findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.constant, fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
        }
        // Strings
        Regex(""""(?:\\.|[^"\\])*"""").findAll(text).forEach { m ->
            val after = text.getOrNull(m.range.last + 1)
            val afterTrimmed = text.substring((m.range.last + 1).coerceAtMost(text.length)).trimStart().firstOrNull()
            if (after == ':' || afterTrimmed == ':') {
                addStyle(SpanStyle(color = p.property, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
            } else {
                addStyle(SpanStyle(color = p.string), m.range.first, m.range.last + 1)
            }
        }
    }

    private fun AnnotatedString.Builder.highlightYaml(text: String, p: AxSyntaxColors) {
        Regex("""(?m)^(\s*[a-zA-Z_][\w-]*)(:)""").findAll(text).forEach { m ->
            val k = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = p.property, fontWeight = FontWeight.SemiBold), k.range.first, k.range.last + 1)
        }
        numberRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.number), m.range.first, m.range.last + 1)
        }
        highlightQuotedStrings(text, p, allowSingle = true)
        Regex("""(?m)#.*$""").findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.highlightCode(text: String, lang: CodeLanguage, p: AxSyntaxColors) {
        val commentRanges = mutableListOf<IntRange>()
        // Collect comments first so strings/keywords inside don't override them
        val lineComment = lang.lineComment
        if (lineComment == "//" || lineComment == "#" || lineComment == "--") {
            val escaped = Regex.escape(lineComment)
            Regex("""(?m)$escaped.*$""").findAll(text).forEach { m ->
                commentRanges += m.range
            }
        }
        if (lang.blockCommentStart == "/*" && lang.blockCommentEnd == "*/") {
            Regex("""/\*[\s\S]*?\*/""").findAll(text).forEach { m -> commentRanges += m.range }
        }

        // Operators
        operatorRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.operator), m.range.first, m.range.last + 1)
        }

        // Numbers
        numberRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.number), m.range.first, m.range.last + 1)
        }

        // Identifiers, keywords, constants, built-ins, function calls
        identRegex.findAll(text).forEach { m ->
            val word = m.value
            val start = m.range.first
            val end = m.range.last + 1
            val nextChar = text.getOrNull(end)
            val prevChar = if (start > 0) text[start - 1] else null
            when {
                word in commonKeywords -> addStyle(
                    SpanStyle(color = p.keyword, fontWeight = FontWeight.Bold),
                    start, end,
                )
                word in constants -> addStyle(
                    SpanStyle(color = p.constant, fontWeight = FontWeight.SemiBold),
                    start, end,
                )
                word in builtIns -> addStyle(
                    SpanStyle(color = p.builtIn, fontWeight = FontWeight.Medium),
                    start, end,
                )
                nextChar == '(' -> addStyle(
                    SpanStyle(color = p.function, fontWeight = FontWeight.Medium),
                    start, end,
                )
                prevChar == '.' -> addStyle(
                    SpanStyle(color = p.property),
                    start, end,
                )
            }
        }

        // PHP / Shell variables
        if (lang == CodeLanguage.PHP || lang == CodeLanguage.BASH || lang == CodeLanguage.SHELL) {
            phpVarRegex.findAll(text).forEach { m ->
                addStyle(SpanStyle(color = p.variable, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
            }
        }

        // Annotations / decorators / preprocessor
        if (lang == CodeLanguage.KOTLIN || lang == CodeLanguage.JAVA || lang == CodeLanguage.PYTHON ||
            lang == CodeLanguage.C || lang == CodeLanguage.CPP || lang == CodeLanguage.TYPESCRIPT
        ) {
            Regex("""(?m)(@[a-zA-Z_]\w*|^\s*#\w+)""").findAll(text).forEach { m ->
                addStyle(SpanStyle(color = p.attribute, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
            }
        }

        // Strings on top of identifiers/operators
        highlightQuotedStrings(text, p, allowSingle = true, allowBacktick = lang == CodeLanguage.JAVASCRIPT || lang == CodeLanguage.TYPESCRIPT || lang == CodeLanguage.JSX || lang == CodeLanguage.TSX || lang == CodeLanguage.GO)

        // Comments last so they always visually dominate their spans
        commentRanges.forEach { range ->
            addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal), range.first, range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.highlightQuotedStrings(
        text: String,
        p: AxSyntaxColors,
        allowSingle: Boolean = false,
        allowBacktick: Boolean = false,
    ) {
        val pattern = buildString {
            append(""""(?:\\.|[^"\\\n])*"""")
            if (allowSingle) append("""|'(?:\\.|[^'\\\n])*'""")
            if (allowBacktick) append("""|`(?:\\.|[^`\\])*`""")
        }
        Regex(pattern).findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.string, fontWeight = FontWeight.Normal), m.range.first, m.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.highlightBlockComments(text: String, p: AxSyntaxColors) {
        Regex("""/\*[\s\S]*?\*/""").findAll(text).forEach { m ->
            addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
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
                    addStyle(SpanStyle(background = p.searchMatchBg, fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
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
