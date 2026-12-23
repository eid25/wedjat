package com.eid.wedjat.library

/**
 * The small JSON writer and reader the library needs.
 *
 * org.json exists on Android but not on a plain JVM, and the backup payload is
 * the one thing here that has to round-trip exactly, so the format is written
 * once and tested instead of depending on whichever parser is on the classpath.
 */
object Json {

    fun write(value: Any?): String {
        val out = StringBuilder()
        append(out, value)
        return out.toString()
    }

    fun parse(text: String): Any? {
        val reader = Reader(text)
        val value = reader.value()
        reader.skipSpace()
        if (!reader.done()) throw IllegalArgumentException("trailing text at ${reader.position}")
        return value
    }

    private fun append(out: StringBuilder, value: Any?) {
        when (value) {
            null -> out.append("null")
            is String -> appendString(out, value)
            is Boolean -> out.append(if (value) "true" else "false")
            is Int -> out.append(value)
            is Long -> out.append(value)
            is Short -> out.append(value.toInt())
            is Byte -> out.append(value.toInt())
            is Double -> appendNumber(out, value)
            is Float -> appendNumber(out, value.toDouble())
            is Map<*, *> -> {
                out.append('{')
                var first = true
                value.forEach { (key, item) ->
                    if (!first) out.append(',')
                    first = false
                    appendString(out, key?.toString().orEmpty())
                    out.append(':')
                    append(out, item)
                }
                out.append('}')
            }
            is Iterable<*> -> {
                out.append('[')
                var first = true
                value.forEach { item ->
                    if (!first) out.append(',')
                    first = false
                    append(out, item)
                }
                out.append(']')
            }
            is Array<*> -> append(out, value.toList())
            else -> appendString(out, value.toString())
        }
    }

    private fun appendNumber(out: StringBuilder, value: Double) {
        if (!value.isFinite()) {
            out.append("null")
        } else if (value == Math.floor(value) && Math.abs(value) < 1e15) {
            out.append(value.toLong())
        } else {
            out.append(value)
        }
    }

    private fun appendString(out: StringBuilder, text: String) {
        out.append('"')
        text.forEach { ch ->
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                else ->
                    if (ch < ' ') out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    else out.append(ch)
            }
        }
        out.append('"')
    }

    private class Reader(private val text: String) {
        var position = 0

        fun done(): Boolean = position >= text.length

        fun skipSpace() {
            while (position < text.length && text[position].isWhitespace()) position++
        }

        fun value(): Any? {
            skipSpace()
            if (done()) throw IllegalArgumentException("unexpected end of text")
            return when (val ch = text[position]) {
                '{' -> objectValue()
                '[' -> arrayValue()
                '"' -> stringValue()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> if (ch == '-' || ch.isDigit()) numberValue() else throw IllegalArgumentException("unexpected '$ch' at $position")
            }
        }

        private fun objectValue(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipSpace()
            if (peek() == '}') {
                position++
                return map
            }
            while (true) {
                skipSpace()
                val key = stringValue()
                skipSpace()
                expect(':')
                map[key] = value()
                skipSpace()
                when (peek()) {
                    ',' -> position++
                    '}' -> {
                        position++
                        return map
                    }
                    else -> throw IllegalArgumentException("expected ',' or '}' at $position")
                }
            }
        }

        private fun arrayValue(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipSpace()
            if (peek() == ']') {
                position++
                return list
            }
            while (true) {
                list.add(value())
                skipSpace()
                when (peek()) {
                    ',' -> position++
                    ']' -> {
                        position++
                        return list
                    }
                    else -> throw IllegalArgumentException("expected ',' or ']' at $position")
                }
            }
        }

        private fun stringValue(): String {
            expect('"')
            val out = StringBuilder()
            while (true) {
                if (done()) throw IllegalArgumentException("unterminated string")
                val ch = text[position++]
                when (ch) {
                    '"' -> return out.toString()
                    '\\' -> {
                        if (done()) throw IllegalArgumentException("unterminated escape")
                        when (val escape = text[position++]) {
                            '"' -> out.append('"')
                            '\\' -> out.append('\\')
                            '/' -> out.append('/')
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> {
                                if (position + 4 > text.length) throw IllegalArgumentException("short unicode escape")
                                val hex = text.substring(position, position + 4)
                                position += 4
                                out.append(hex.toInt(16).toChar())
                            }
                            else -> throw IllegalArgumentException("unknown escape '$escape'")
                        }
                    }
                    else -> out.append(ch)
                }
            }
        }

        private fun numberValue(): Any {
            val start = position
            if (peek() == '-') position++
            while (!done() && text[position].isDigit()) position++
            var integral = true
            if (!done() && text[position] == '.') {
                integral = false
                position++
                while (!done() && text[position].isDigit()) position++
            }
            if (!done() && (text[position] == 'e' || text[position] == 'E')) {
                integral = false
                position++
                if (!done() && (text[position] == '+' || text[position] == '-')) position++
                while (!done() && text[position].isDigit()) position++
            }
            val raw = text.substring(start, position)
            if (raw.isEmpty() || raw == "-") throw IllegalArgumentException("bad number at $start")
            return if (integral) raw.toLong() else raw.toDouble()
        }

        private fun literal(word: String, value: Any?): Any? {
            if (!text.startsWith(word, position)) throw IllegalArgumentException("bad literal at $position")
            position += word.length
            return value
        }

        private fun peek(): Char = if (done()) throw IllegalArgumentException("unexpected end of text") else text[position]

        private fun expect(ch: Char) {
            if (done() || text[position] != ch) throw IllegalArgumentException("expected '$ch' at $position")
            position++
        }
    }
}
