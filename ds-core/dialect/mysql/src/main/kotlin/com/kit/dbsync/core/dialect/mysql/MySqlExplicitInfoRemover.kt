// Created by kitkack on 2026/4/3.
package com.kit.dbsync.core.dialect.mysql

import com.kit.kitool.common.syntax.SyntaxTokenizer
import java.io.StringReader

/**
 * MySQL显式字符集引入符移除工具类
 * 例如将 `_utf8mb4'-'` 转换为 `'-'`，并处理 `\'` 转义移除
 */
object MySqlExplicitInfoRemover {

    fun removeExplicitType(sql: String): String {
        val normalized = sql.replace("\\'", "'")
        val tz = SyntaxTokenizer(StringReader(normalized))
        val sb = StringBuilder()
        while (tz.hasNext()) {
            val ch = tz.next()
            if (ch == -1) {
                break
            }
            if (ch == '_'.code && isCharsetNameChar(tz.peek())) {
                val mark = StringBuilder()
                while (tz.hasNext() && isCharsetNameChar(tz.peek())) {
                    mark.append(tz.next().toChar())
                }
                while (tz.hasNext() && Character.isWhitespace(tz.peek())) {
                    mark.append(tz.next().toChar())
                }
                val quote = tz.peek()
                if (quote == '\''.code || quote == '"'.code) {
                    // 确认是字符集引入符，直接跳过
                    continue
                }
                sb.append('_')
                sb.append(mark)
                continue
            }
            sb.append(ch.toChar())
        }
        return sb.toString()
    }

    private fun isCharsetNameChar(ch: Int): Boolean {
        return ch != -1 && (Character.isLetterOrDigit(ch) || ch == '_'.code)
    }
}
