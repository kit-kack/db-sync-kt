package com.kit.dbsync.core.dialect.mysql.utils

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * MySQL 元数据表达式清理工具
 *
 * MySQL 的 `information_schema` 返回的表达式文本（`COLUMNS.GENERATION_EXPRESSION`、
 * `STATISTICS.EXPRESSION`）相对 `SHOW CREATE TABLE` 多了一层失真，本类负责还原：
 *
 * 1. 移除 `_utf8mb4'-'` 这类显式字符集引入符，得到 `'-'`；
 * 2. 还原字面量里额外的一层转义（`\'` → `'`、`\\` → `\`）；
 * 3. 还原被按单字节 latin1 呈现的多字节内容（`ï¼ˆ` → `（`），仅对 utf8 系引入符生效。
 *
 * 以上三点都以 `SHOW CREATE TABLE` 为基准，还原不成立时（例如内容本身已是正确字符）原样保留。
 */
object MySqlExplicitInfoRemover {

    fun removeExplicitType(sql: String): String {
        // information_schema 把表达式里的引号一律写成 `\'`，先归一化成普通引号再扫描；
        // 字面量内容里因转义而多出来的反斜杠（`\\`）留到 readLiteral 里还原。
        val normalized = sql.replace("\\'", "'")
        val out = StringBuilder(normalized.length)
        var i = 0
        while (i < normalized.length) {
            val ch = normalized[i]
            // 显式字符集引入符：`_utf8mb4'…'`
            if (ch == '_' && i + 1 < normalized.length && isCharsetNameChar(normalized[i + 1])) {
                var j = i + 1
                while (j < normalized.length && isCharsetNameChar(normalized[j])) {
                    j++
                }
                val charset = normalized.substring(i + 1, j)
                var k = j
                while (k < normalized.length && normalized[k].isWhitespace()) {
                    k++
                }
                if (k < normalized.length && (normalized[k] == '\'' || normalized[k] == '"')) {
                    // 确认是字符集引入符：丢掉 `_charset` 与它后面的空白，保留引号与内容
                    val quote = normalized[k]
                    val literal = readLiteral(normalized, k, quote)
                    val content = if (charset.startsWith("utf8", ignoreCase = true)) {
                        restoreLatin1BytesAsUtf8(literal.content)
                    } else {
                        literal.content
                    }
                    out.append(quote).append(content).append(quote)
                    i = literal.next
                    continue
                }
                // 只是普通标识符，原样保留
                out.append('_').append(charset).append(normalized, j, k)
                i = k
                continue
            }
            // 不带引入符的普通字面量：只还原额外转义
            if (ch == '\'' || ch == '"') {
                val literal = readLiteral(normalized, i, ch)
                out.append(ch).append(literal.content).append(ch)
                i = literal.next
                continue
            }
            out.append(ch)
            i++
        }
        return out.toString()
    }

    private class Literal(val content: String, val next: Int)

    /**
     * 读取从 [startIndex] 处引号开始的字面量，并还原 information_schema 多加的一层转义：
     * `\'`→`'`、`\"`→`"`、`\\`→`\`；其余 `\n`、`\t` 等原本的转义序列保持原样。
     */
    private fun readLiteral(sql: String, startIndex: Int, quote: Char): Literal {
        val content = StringBuilder()
        var i = startIndex + 1
        while (i < sql.length) {
            val ch = sql[i]
            if (ch == '\\' && i + 1 < sql.length) {
                val next = sql[i + 1]
                if (next == '\'' || next == '"' || next == '\\') {
                    content.append(next)
                } else {
                    content.append(ch).append(next)
                }
                i += 2
                continue
            }
            if (ch == quote) {
                return Literal(content.toString(), i + 1)
            }
            content.append(ch)
            i++
        }
        return Literal(content.toString(), sql.length)
    }

    /**
     * 把“UTF-8 字节被逐字节当成 latin1 字符”的内容还原成正常字符。
     *
     * 只处理连续的非 ASCII 段落：取每个字符的低 8 位组成字节串，严格按 UTF-8 解码；
     * 解码失败（说明本身就是正常字符，例如 `（`）时原样保留。
     */
    private fun restoreLatin1BytesAsUtf8(content: String): String {
        if (content.all { it.code < 0x80 }) {
            return content
        }
        val sb = StringBuilder(content.length)
        var i = 0
        while (i < content.length) {
            val ch = content[i]
            if (ch.code < 0x80) {
                sb.append(ch)
                i++
                continue
            }
            var end = i
            while (end < content.length && content[end].code >= 0x80) {
                end++
            }
            sb.append(decodeUtf8OrKeep(content.substring(i, end)))
            i = end
        }
        return sb.toString()
    }

    private fun decodeUtf8OrKeep(segment: String): String {
        val bytes = ByteArray(segment.length) { (segment[it].code and 0xFF).toByte() }
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: Exception) {
            segment
        }
    }

    private fun isCharsetNameChar(ch: Char): Boolean {
        return Character.isLetterOrDigit(ch) || ch == '_'
    }
}
