package com.ax.edit.engine

data class JsonValidationResult(
    val isValid: Boolean,
    val message: String,
    val errorLine: Int? = null,
    val errorColumn: Int? = null,
)

/**
 * Pure Kotlin recursive-descent JSON parser/validator/formatter.
 * Works identically on Android, Robolectric, and plain JVM unit tests.
 */
object JsonLite {

    fun validate(raw: String): JsonValidationResult {
        val parser = Parser(raw)
        return try {
            parser.parseRoot()
            JsonValidationResult(true, "Valid JSON (${raw.length} chars)")
        } catch (e: JsonParseException) {
            val (line, col) = offsetToLineCol(raw, e.pos)
            JsonValidationResult(false, "${e.message} (line $line, col $col)", line, col)
        }
    }

    fun format(raw: String, indentSpaces: Int = 2): Result<String> = runCatching {
        val parser = Parser(raw)
        val value = parser.parseRoot()
        val unit = " ".repeat(indentSpaces.coerceIn(1, 8))
        val sb = StringBuilder()
        writeFormatted(value, sb, unit, 0)
        sb.toString()
    }

    fun minify(raw: String): Result<String> = runCatching {
        val parser = Parser(raw)
        val value = parser.parseRoot()
        val sb = StringBuilder()
        writeMinified(value, sb)
        sb.toString()
    }

    private fun writeFormatted(value: Any?, sb: StringBuilder, unit: String, depth: Int) {
        when (value) {
            null -> sb.append("null")
            is Boolean, is Number -> sb.append(value.toString())
            is String -> appendQuoted(value, sb)
            is List<*> -> {
                if (value.isEmpty()) {
                    sb.append("[]")
                    return
                }
                sb.append("[\n")
                value.forEachIndexed { idx, item ->
                    sb.append(unit.repeat(depth + 1))
                    writeFormatted(item, sb, unit, depth + 1)
                    if (idx < value.lastIndex) sb.append(',')
                    sb.append('\n')
                }
                sb.append(unit.repeat(depth)).append(']')
            }
            is Map<*, *> -> {
                if (value.isEmpty()) {
                    sb.append("{}")
                    return
                }
                sb.append("{\n")
                val entries = value.entries.toList()
                entries.forEachIndexed { idx, (k, v) ->
                    sb.append(unit.repeat(depth + 1))
                    appendQuoted(k.toString(), sb)
                    sb.append(": ")
                    writeFormatted(v, sb, unit, depth + 1)
                    if (idx < entries.lastIndex) sb.append(',')
                    sb.append('\n')
                }
                sb.append(unit.repeat(depth)).append('}')
            }
        }
    }

    private fun writeMinified(value: Any?, sb: StringBuilder) {
        when (value) {
            null -> sb.append("null")
            is Boolean, is Number -> sb.append(value.toString())
            is String -> appendQuoted(value, sb)
            is List<*> -> {
                sb.append('[')
                value.forEachIndexed { idx, item ->
                    if (idx > 0) sb.append(',')
                    writeMinified(item, sb)
                }
                sb.append(']')
            }
            is Map<*, *> -> {
                sb.append('{')
                value.entries.forEachIndexed { idx, (k, v) ->
                    if (idx > 0) sb.append(',')
                    appendQuoted(k.toString(), sb)
                    sb.append(':')
                    writeMinified(v, sb)
                }
                sb.append('}')
            }
        }
    }

    private fun appendQuoted(s: String, sb: StringBuilder) {
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch < ' ') sb.append("\\u%04x".format(ch.code)) else sb.append(ch)
            }
        }
        sb.append('"')
    }

    private fun offsetToLineCol(text: String, pos: Int): Pair<Int, Int> {
        val safe = pos.coerceIn(0, text.length)
        var line = 1
        var col = 1
        for (i in 0 until safe) {
            if (text[i] == '\n') {
                line++
                col = 1
            } else col++
        }
        return line to col
    }

    private class JsonParseException(message: String, val pos: Int) : RuntimeException(message)

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseRoot(): Any? {
            skipWs()
            if (pos >= src.length) throw JsonParseException("Unexpected empty input", pos)
            val value = parseValue()
            skipWs()
            if (pos < src.length) throw JsonParseException("Unexpected trailing token '${src[pos]}'", pos)
            return value
        }

        private fun parseValue(): Any? {
            skipWs()
            if (pos >= src.length) throw JsonParseException("Unexpected end of JSON", pos)
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> expectLiteral("true", true)
                'f' -> expectLiteral("false", false)
                'n' -> expectLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw JsonParseException("Unexpected character '${src[pos]}'", pos)
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // {
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (peek('}')) {
                pos++
                return map
            }
            while (true) {
                skipWs()
                if (!peek('"')) throw JsonParseException("Expected object key string", pos)
                val key = parseString()
                skipWs()
                if (!peek(':')) throw JsonParseException("Expected ':' after object key", pos)
                pos++
                val value = parseValue()
                map[key] = value
                skipWs()
                if (peek(',')) {
                    pos++
                    continue
                }
                if (peek('}')) {
                    pos++
                    return map
                }
                throw JsonParseException("Expected ',' or '}' in object", pos)
            }
        }

        private fun parseArray(): List<Any?> {
            pos++ // [
            val list = ArrayList<Any?>()
            skipWs()
            if (peek(']')) {
                pos++
                return list
            }
            while (true) {
                list += parseValue()
                skipWs()
                if (peek(',')) {
                    pos++
                    continue
                }
                if (peek(']')) {
                    pos++
                    return list
                }
                throw JsonParseException("Expected ',' or ']' in array", pos)
            }
        }

        private fun parseString(): String {
            pos++ // "
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw JsonParseException("Unterminated escape sequence", pos)
                        val esc = src[pos++]
                        when (esc) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) throw JsonParseException("Invalid unicode escape", pos)
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16) ?: throw JsonParseException("Invalid unicode hex '$hex'", pos)
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw JsonParseException("Invalid escape '\\$esc'", pos - 1)
                        }
                    }
                    else -> {
                        if (ch < ' ') throw JsonParseException("Unescaped control character in string", pos - 1)
                        sb.append(ch)
                    }
                }
            }
            throw JsonParseException("Unterminated string", pos)
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek('-')) pos++
            if (pos >= src.length) throw JsonParseException("Invalid number", pos)
            if (peek('0')) {
                pos++
            } else if (src[pos] in '1'..'9') {
                while (pos < src.length && src[pos] in '0'..'9') pos++
            } else throw JsonParseException("Invalid number", pos)

            var isFloat = false
            if (peek('.')) {
                isFloat = true
                pos++
                if (pos >= src.length || src[pos] !in '0'..'9') throw JsonParseException("Invalid fraction in number", pos)
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (peek('e') || peek('E')) {
                isFloat = true
                pos++
                if (peek('+') || peek('-')) pos++
                if (pos >= src.length || src[pos] !in '0'..'9') throw JsonParseException("Invalid exponent in number", pos)
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) {
                token.toDoubleOrNull() ?: throw JsonParseException("Number overflow", start)
            } else {
                token.toLongOrNull() ?: token.toDoubleOrNull() ?: throw JsonParseException("Number overflow", start)
            }
        }

        private fun expectLiteral(literal: String, result: Any?): Any? {
            if (src.startsWith(literal, pos)) {
                pos += literal.length
                return result
            }
            throw JsonParseException("Expected '$literal'", pos)
        }

        private fun skipWs() {
            while (pos < src.length && (src[pos] == ' ' || src[pos] == '\n' || src[pos] == '\r' || src[pos] == '\t')) {
                pos++
            }
        }

        private fun peek(c: Char): Boolean = pos < src.length && src[pos] == c
    }
}
