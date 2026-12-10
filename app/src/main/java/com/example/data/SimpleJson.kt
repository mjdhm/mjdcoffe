package com.example.data

internal object SimpleJson {

  fun encodeObject(map: Map<String, Any?>): String = buildString {
    appendObject(map)
  }

  @Suppress("UNCHECKED_CAST")
  fun decodeObject(raw: String?): Map<String, Any?>? {
    if (raw.isNullOrBlank()) return null
    return try {
      val parser = Parser(raw)
      val value = parser.parseValue()
      parser.skipWhitespace()
      if (!parser.isAtEnd()) return null
      value as? Map<String, Any?>
    } catch (_: Exception) {
      null
    }
  }

  private fun StringBuilder.appendValue(value: Any?) {
    when (value) {
      null -> append("null")
      is Boolean -> append(if (value) "true" else "false")
      is Number -> append(value.toString())
      is String -> appendQuoted(value)
      is Map<*, *> -> appendObject(value)
      is Iterable<*> -> appendArray(value)
      else -> appendQuoted(value.toString())
    }
  }

  private fun StringBuilder.appendObject(map: Map<*, *>) {
    append('{')
    var first = true
    for ((k, v) in map) {
      if (k == null) continue
      if (!first) append(',')
      first = false
      appendQuoted(k.toString())
      append(':')
      appendValue(v)
    }
    append('}')
  }

  private fun StringBuilder.appendArray(list: Iterable<*>) {
    append('[')
    var first = true
    for (item in list) {
      if (!first) append(',')
      first = false
      appendValue(item)
    }
    append(']')
  }

  private fun StringBuilder.appendQuoted(str: String) {
    append('"')
    var chunkStart = 0
    val len = str.length
    for (i in 0 until len) {
      val ch = str[i]
      if (ch == '"' || ch == '\\' || ch.code < 0x20) {
        if (i > chunkStart) {
          append(str, chunkStart, i)
        }
        when (ch) {
          '"' -> append("\\\"")
          '\\' -> append("\\\\")
          '\b' -> append("\\b")
          '\u000C' -> append("\\f")
          '\n' -> append("\\n")
          '\r' -> append("\\r")
          '\t' -> append("\\t")
          else -> {
            append("\\u")
            append(ch.code.toString(16).padStart(4, '0'))
          }
        }
        chunkStart = i + 1
      }
    }
    if (chunkStart < len) {
      append(str, chunkStart, len)
    }
    append('"')
  }

  private class Parser(private val src: String) {
    private var idx = 0

    fun isAtEnd(): Boolean = idx >= src.length

    fun skipWhitespace() {
      while (idx < src.length && src[idx].isWhitespace()) {
        idx++
      }
    }

    fun parseValue(): Any? {
      skipWhitespace()
      if (idx >= src.length) error("Unexpected EOF")
      return when (val ch = src[idx]) {
        '{' -> parseObject()
        '[' -> parseArray()
        '"' -> parseString()
        't' -> parseLiteral("true", true)
        'f' -> parseLiteral("false", false)
        'n' -> parseLiteral("null", null)
        '-', in '0'..'9' -> parseNumber()
        else -> error("Unexpected char: $ch")
      }
    }

    private fun parseObject(): Map<String, Any?> {
      idx++ // '{'
      val result = linkedMapOf<String, Any?>()
      skipWhitespace()
      if (idx < src.length && src[idx] == '}') {
        idx++
        return result
      }
      while (true) {
        skipWhitespace()
        if (idx >= src.length || src[idx] != '"') error("Expected string key")
        val key = parseString()
        skipWhitespace()
        if (idx >= src.length || src[idx] != ':') error("Expected ':'")
        idx++
        result[key] = parseValue()
        skipWhitespace()
        if (idx >= src.length) error("Unterminated object")
        when (src[idx]) {
          ',' -> idx++
          '}' -> {
            idx++
            return result
          }
          else -> error("Expected ',' or '}'")
        }
      }
    }

    private fun parseArray(): List<Any?> {
      idx++ // '['
      val result = mutableListOf<Any?>()
      skipWhitespace()
      if (idx < src.length && src[idx] == ']') {
        idx++
        return result
      }
      while (true) {
        result.add(parseValue())
        skipWhitespace()
        if (idx >= src.length) error("Unterminated array")
        when (src[idx]) {
          ',' -> idx++
          ']' -> {
            idx++
            return result
          }
          else -> error("Expected ',' or ']'")
        }
      }
    }

    private fun parseString(): String {
      idx++ // '"'
      val len = src.length
      val firstQuoteOrEscape = run {
        var p = idx
        while (p < len) {
          val c = src[p]
          if (c == '"' || c == '\\') break
          p++
        }
        p
      }
      if (firstQuoteOrEscape < len && src[firstQuoteOrEscape] == '"') {
        val fast = src.substring(idx, firstQuoteOrEscape)
        idx = firstQuoteOrEscape + 1
        return fast
      }
      val sb = StringBuilder()
      if (firstQuoteOrEscape > idx) {
        sb.append(src, idx, firstQuoteOrEscape)
        idx = firstQuoteOrEscape
      }
      while (idx < len) {
        val ch = src[idx++]
        when (ch) {
          '"' -> return sb.toString()
          '\\' -> {
            if (idx >= len) error("Unterminated escape")
            when (val esc = src[idx++]) {
              '"' -> sb.append('"')
              '\\' -> sb.append('\\')
              '/' -> sb.append('/')
              'b' -> sb.append('\b')
              'f' -> sb.append('\u000C')
              'n' -> sb.append('\n')
              'r' -> sb.append('\r')
              't' -> sb.append('\t')
              'u' -> {
                if (idx + 4 > len) error("Invalid unicode escape")
                val code = src.substring(idx, idx + 4).toInt(16)
                sb.append(code.toChar())
                idx += 4
              }
              else -> sb.append(esc)
            }
          }
          else -> sb.append(ch)
        }
      }
      error("Unterminated string")
    }

    private fun parseLiteral(literal: String, value: Any?): Any? {
      if (!src.startsWith(literal, idx)) error("Invalid literal")
      idx += literal.length
      return value
    }

    private fun parseNumber(): Number {
      val start = idx
      if (src[idx] == '-') idx++
      while (idx < src.length && src[idx] in '0'..'9') idx++
      var isDouble = false
      if (idx < src.length && src[idx] == '.') {
        isDouble = true
        idx++
        while (idx < src.length && src[idx] in '0'..'9') idx++
      }
      if (idx < src.length && (src[idx] == 'e' || src[idx] == 'E')) {
        isDouble = true
        idx++
        if (idx < src.length && (src[idx] == '+' || src[idx] == '-')) idx++
        while (idx < src.length && src[idx] in '0'..'9') idx++
      }
      val raw = src.substring(start, idx)
      return if (isDouble) raw.toDouble() else raw.toLong()
    }
  }
}
