package com.ax.edit.engine

import com.ax.edit.data.CodeLanguage
import com.ax.edit.data.DetectionConfidence
import com.ax.edit.data.LanguageDetectionResult

object LanguageDetector {

    fun detect(fileName: String?, content: String): LanguageDetectionResult {
        val cleanName = fileName?.trim().orEmpty()
        val ext = cleanName.substringAfterLast('.', "").takeIf { cleanName.contains('.') }?.lowercase().orEmpty()

        // 1. Strong file extension match (except generic txt/log/conf)
        if (ext.isNotEmpty() && ext != "txt" && ext != "log" && ext != "conf") {
            val byExt = CodeLanguage.fromExtension(ext)
            if (byExt != null && byExt != CodeLanguage.PLAIN_TEXT) {
                return LanguageDetectionResult(
                    language = byExt,
                    confidence = DetectionConfidence.HIGH,
                    reason = "Extension .$ext",
                )
            }
        }

        val trimmed = content.trimStart()
        if (trimmed.isEmpty()) {
            return LanguageDetectionResult(
                language = CodeLanguage.PLAIN_TEXT,
                confidence = DetectionConfidence.LOW,
                reason = "Empty content",
            )
        }

        // 2. Shebang detection
        val firstLine = trimmed.lineSequence().firstOrNull().orEmpty().trim()
        if (firstLine.startsWith("#!")) {
            val lower = firstLine.lowercase()
            val shebangLang = when {
                "python" in lower -> CodeLanguage.PYTHON
                "node" in lower -> CodeLanguage.JAVASCRIPT
                "php" in lower -> CodeLanguage.PHP
                "ruby" in lower -> CodeLanguage.RUBY
                "lua" in lower -> CodeLanguage.LUA
                "bash" in lower || "zsh" in lower -> CodeLanguage.BASH
                Regex("""\bsh\b""").containsMatchIn(lower) -> CodeLanguage.SHELL
                else -> null
            }
            if (shebangLang != null) {
                return LanguageDetectionResult(shebangLang, DetectionConfidence.HIGH, "Shebang")
            }
        }

        // 3. Signature content checks (high confidence)
        if (trimmed.startsWith("<!DOCTYPE html", ignoreCase = true) ||
            Regex("""<html[\s>]""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
        ) {
            return LanguageDetectionResult(CodeLanguage.HTML, DetectionConfidence.HIGH, "HTML signature")
        }
        if (trimmed.startsWith("<?php", ignoreCase = true)) {
            return LanguageDetectionResult(CodeLanguage.PHP, DetectionConfidence.HIGH, "PHP tag")
        }
        if (trimmed.startsWith("<?xml", ignoreCase = true)) {
            return LanguageDetectionResult(CodeLanguage.XML, DetectionConfidence.HIGH, "XML header")
        }
        if (looksLikeStrictJson(trimmed)) {
            return LanguageDetectionResult(CodeLanguage.JSON, DetectionConfidence.HIGH, "JSON structure")
        }

        // 4. Heuristic scoring across languages
        val sample = trimmed.take(4000)
        val scores = mutableMapOf<CodeLanguage, Int>()
        fun add(lang: CodeLanguage, pts: Int) {
            if (pts > 0) scores[lang] = (scores[lang] ?: 0) + pts
        }

        // HTML / XML
        val hasHtmlTags = Regex("""<(head|body|div|span|section|main|script|style|meta|link|button|form|h[1-6]|p|a|ul|li|table)[\s>/]""", RegexOption.IGNORE_CASE).containsMatchIn(sample)
        if (hasHtmlTags) {
            add(CodeLanguage.HTML, 7)
        }
        if (Regex("""</[a-zA-Z][\w:-]*>""").containsMatchIn(sample)) {
            add(CodeLanguage.HTML, 3)
            add(CodeLanguage.XML, 3)
        }
        if (Regex("""<svg[\s>]|xmlns=""", RegexOption.IGNORE_CASE).containsMatchIn(sample)) {
            add(CodeLanguage.XML, 5)
        }

        // TSX / JSX
        val hasReactImport = Regex("""import\s+.*from\s+['"]react['"]""").containsMatchIn(sample)
        val hasJsxReturn = Regex("""return\s*\(\s*<[A-Za-z]""").containsMatchIn(sample)
        val hasTsTypes = Regex(""":\s*(string|number|boolean|any|void|React\.)\b|interface\s+\w+|type\s+\w+\s*=""").containsMatchIn(sample)
        if (hasReactImport || hasJsxReturn) {
            if (hasTsTypes) add(CodeLanguage.TSX, 8) else add(CodeLanguage.JSX, 8)
        }

        // CSS (only strongly score when not inside full HTML tags with <style>)
        val cssRuleMatch = Regex("""[.#@]?[a-zA-Z_-][\w\s,.:#>*()\-]*\{\s*[a-zA-Z-]+\s*:[^;}]+;""").containsMatchIn(sample)
        if (cssRuleMatch && !Regex("""<(html|head|body|div|section|main)[\s>]""", RegexOption.IGNORE_CASE).containsMatchIn(sample)) {
            add(CodeLanguage.CSS, 7)
        }
        if (Regex("""@(media|keyframes|import|charset|root)\b""").containsMatchIn(sample) && !hasHtmlTags) {
            add(CodeLanguage.CSS, 4)
        }

        // TypeScript / JavaScript
        if (Regex("""\b(const|let|var)\s+\w+\s*=""").containsMatchIn(sample)) add(CodeLanguage.JAVASCRIPT, 4)
        if (Regex("""\bfunction\s+\w+\s*\(|=>\s*\{|console\.log\(|document\.getElementById|export\s+(default\s+)?""").containsMatchIn(sample)) {
            add(CodeLanguage.JAVASCRIPT, 4)
        }
        if (hasTsTypes) add(CodeLanguage.TYPESCRIPT, 6)

        // PHP
        if (Regex("""\$[a-zA-Z_]\w*\s*=|echo\s+['"$]|->\w+\s*\(|::\w+\s*\(""").containsMatchIn(sample)) {
            add(CodeLanguage.PHP, 4)
        }

        // Python
        if (Regex("""(?m)^def\s+\w+\s*\(.*\)\s*(->\s*[\w\[\]]+)?\s*:""").containsMatchIn(sample)) add(CodeLanguage.PYTHON, 6)
        if (Regex("""(?m)^class\s+\w+(\([^)]*\))?\s*:""").containsMatchIn(sample)) add(CodeLanguage.PYTHON, 5)
        if (Regex("""(?m)^(from\s+\S+\s+import|import\s+\S+)|print\(|if\s+__name__\s*==\s*['"]__main__['"]""").containsMatchIn(sample)) {
            add(CodeLanguage.PYTHON, 5)
        }

        // Kotlin
        if (Regex("""\bfun\s+\w+\s*\(|\bval\s+\w+|\bvar\s+\w+\s*[:=]|data\s+class\s+\w+|@Composable|println\(""").containsMatchIn(sample)) {
            add(CodeLanguage.KOTLIN, 6)
        }
        if (Regex("""\b(object|sealed\s+class|companion\s+object|suspend\s+fun)\b""").containsMatchIn(sample)) {
            add(CodeLanguage.KOTLIN, 4)
        }

        // Java
        if (Regex("""\b(public|private|protected)\s+(static\s+)?(class|interface|void|int|String)\b|System\.out\.println""").containsMatchIn(sample)) {
            add(CodeLanguage.JAVA, 6)
        }

        // C / C++
        if (Regex("""(?m)^#include\s*[<"].+[>"]""").containsMatchIn(sample)) {
            add(CodeLanguage.C, 5)
            add(CodeLanguage.CPP, 4)
        }
        if (Regex("""\b(std::|cout\s*<<|cin\s*>>|namespace\s+\w+|template\s*<|nullptr)\b""").containsMatchIn(sample)) {
            add(CodeLanguage.CPP, 6)
        }
        if (Regex("""\b(printf\(|scanf\(|malloc\(|int\s+main\s*\()""").containsMatchIn(sample)) {
            add(CodeLanguage.C, 5)
        }

        // C#
        if (Regex("""\busing\s+System\b|Console\.WriteLine\(|namespace\s+[\w.]+\s*\{""").containsMatchIn(sample)) {
            add(CodeLanguage.CSHARP, 7)
        }

        // Go
        if (Regex("""(?m)^package\s+\w+|func\s+\w*\s*\(|fmt\.Print|:= """).containsMatchIn(sample)) {
            add(CodeLanguage.GO, 6)
        }

        // Rust
        if (Regex("""\bfn\s+\w+\s*\(|let\s+mut\s+\w+|println!\(|impl\s+\w+|pub\s+struct\s+\w+""").containsMatchIn(sample)) {
            add(CodeLanguage.RUST, 7)
        }

        // Swift
        if (Regex("""\bimport\s+(Foundation|SwiftUI|UIKit)\b|\bfunc\s+\w+\(.*\)\s*->|\bguard\s+let\b""").containsMatchIn(sample)) {
            add(CodeLanguage.SWIFT, 7)
        }

        // Dart
        if (Regex("""\bimport\s+['"]package:|Widget\s+build\(|void\s+main\(\)\s*\{|final\s+\w+\s*=""").containsMatchIn(sample)) {
            add(CodeLanguage.DART, 6)
        }

        // Ruby
        if (Regex("""(?m)^def\s+\w+.*\n[\s\S]*^end\s*$|\bputs\s+|\brequire\s+['"]""").containsMatchIn(sample)) {
            add(CodeLanguage.RUBY, 6)
        }

        // Lua
        if (Regex("""\blocal\s+\w+\s*=|function\s+[\w.:]+\(.*\)|then\s*\n[\s\S]*\bend\b""").containsMatchIn(sample)) {
            add(CodeLanguage.LUA, 6)
        }

        // Bash / Shell
        if (Regex("""(?m)^(echo|export|source|fi|done|esac)\b|\$\{\w+\}|\[\[\s+.*\s+\]\]""").containsMatchIn(sample)) {
            add(CodeLanguage.BASH, 4)
            add(CodeLanguage.SHELL, 3)
        }

        // SQL
        if (Regex("""\b(SELECT\s+.+\s+FROM|INSERT\s+INTO|UPDATE\s+\w+\s+SET|DELETE\s+FROM|CREATE\s+TABLE|ALTER\s+TABLE|DROP\s+TABLE)\b""", RegexOption.IGNORE_CASE).containsMatchIn(sample)) {
            add(CodeLanguage.SQL, 8)
        }

        // YAML
        if (Regex("""(?m)^[a-zA-Z_][\w-]*:\s+.*$""").findAll(sample).count() >= 3 && !sample.contains(";") && !sample.contains("{")) {
            add(CodeLanguage.YAML, 5)
        }

        // Markdown
        if (Regex("""(?m)^#{1,6}\s+.+""").containsMatchIn(sample) ||
            Regex("""\[.+?\]\(https?://.+?\)""").containsMatchIn(sample) ||
            sample.contains("```")
        ) {
            add(CodeLanguage.MARKDOWN, 5)
        }

        val best = scores.maxByOrNull { it.value }
        return when {
            best == null || best.value < 3 -> LanguageDetectionResult(
                language = CodeLanguage.PLAIN_TEXT,
                confidence = DetectionConfidence.LOW,
                reason = "No strong syntax pattern",
            )
            best.value >= 7 -> LanguageDetectionResult(
                language = best.key,
                confidence = DetectionConfidence.HIGH,
                reason = "Syntax heuristic",
            )
            else -> LanguageDetectionResult(
                language = best.key,
                confidence = DetectionConfidence.MEDIUM,
                reason = "Estimated heuristic",
            )
        }
    }

    private fun looksLikeStrictJson(trimmed: String): Boolean {
        if (!((trimmed.startsWith("{") && trimmed.endsWith("}")) ||
                (trimmed.startsWith("[") && trimmed.endsWith("]")))
        ) return false
        return try {
            val trimmedAll = trimmed.trim()
            if (trimmedAll.length > 50_000) return trimmedAll.contains("\":")
            JsonLite.validate(trimmedAll).isValid
        } catch (_: Exception) {
            false
        }
    }
}
