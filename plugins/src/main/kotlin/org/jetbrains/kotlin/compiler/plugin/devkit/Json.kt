package org.jetbrains.kotlin.compiler.plugin.devkit

// A parsed JSON document: objects as `LinkedHashMap`s, arrays as lists, strings as `String`s,
// numbers as `Long` or `Double`, and the literals `true`, `false` and `null`. Strict: anything
// the grammar doesn't allow fails the parse, and so does content after the document.

internal fun parseJson(text: String): Any? = JsonParser(text).parse()

/** The member of a parsed object, or null for anything that isn't an object. */
@Suppress("UNCHECKED_CAST")
internal operator fun Any?.get(key: String): Any? = (this as? Map<String, Any?>)?.get(key)

internal fun Any?.asStringOrNull(): String? = this as? String

internal fun Any?.asArrayOrNull(): List<*>? = this as? List<*>

private class JsonParser(private val text: String) {
    private var index = 0

    fun parse(): Any? {
        val value = parseValue()
        whitespace()
        check(index == text.length) { "content after the JSON document at $index" }
        return value
    }

    private fun parseValue(): Any? {
        whitespace()
        return when (peek()) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> literal("true", true)
            'f' -> literal("false", false)
            'n' -> literal("null", null)
            in '0'..'9',
            '-' -> parseNumber()
            else -> error("expected a JSON value at $index")
        }
    }

    private fun literal(word: String, value: Any?): Any? {
        require(text.regionMatches(index, word, 0, word.length)) { "expected '$word' at $index" }
        index += word.length
        return value
    }

    private fun parseObject(): LinkedHashMap<String, Any?> {
        expect('{')
        val members = linkedMapOf<String, Any?>()
        whitespace()
        if (peek() == '}') {
            index++
            return members
        }
        while (true) {
            whitespace()
            val key = parseString()
            whitespace()
            expect(':')
            members[key] = parseValue()
            when (separator("object")) {
                ',' -> {}
                '}' -> return members
            }
        }
    }

    private fun parseArray(): MutableList<Any?> {
        expect('[')
        val items = mutableListOf<Any?>()
        whitespace()
        if (peek() == ']') {
            index++
            return items
        }
        while (true) {
            items += parseValue()
            when (separator("array")) {
                ',' -> {}
                ']' -> return items
            }
        }
    }

    private fun separator(of: String): Char {
        whitespace()
        val separator = consume()
        check(separator == ',' || separator == if (of == "object") '}' else ']') {
            "expected ',' or '${if (of == "object") '}' else ']'}' at ${index - 1}"
        }
        return separator
    }

    private fun parseString(): String {
        expect('"')
        val value = StringBuilder()
        while (true) {
            when (val c = consume()) {
                '"' -> return value.toString()
                '\\' -> value.append(escape())
                else -> value.append(c)
            }
        }
    }

    private fun escape(): Char =
        when (val c = consume()) {
            '"',
            '\\',
            '/' -> c
            'b' -> '\b'
            'f' -> '\u000C'
            'n' -> '\n'
            'r' -> '\r'
            't' -> '\t'
            'u' -> text.substring(index, index + 4).also { index += 4 }.toInt(16).toChar()
            else -> error("unknown escape '\\$c' at ${index - 1}")
        }

    private fun parseNumber(): Any {
        val start = index
        consume()
        digits()
        var double = false
        if (peekAtEnd() == '.') {
            double = true
            index++
            digits()
        }
        if (peekAtEnd() == 'e' || peekAtEnd() == 'E') {
            double = true
            index++
            if (peekAtEnd() == '+' || peekAtEnd() == '-') index++
            digits()
        }
        val number = text.substring(start, index)
        return if (double) number.toDouble() else number.toLong()
    }

    private fun digits() {
        while (peekAtEnd() in '0'..'9') index++
    }

    private fun peekAtEnd(): Char? = text.getOrNull(index)

    private fun whitespace() {
        while (index < text.length && text[index] in " \t\n\r") index++
    }

    private fun peek(): Char {
        check(index < text.length) { "unexpected end of the JSON document" }
        return text[index]
    }

    private fun consume(): Char {
        val c = peek()
        index++
        return c
    }

    private fun expect(c: Char) {
        check(consume() == c) { "expected '$c' at ${index - 1}" }
    }
}
