package com.kit.dbsync.core.model.type

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.result.KeywordHandleFunc
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.kitool.common.syntax.SyntaxTokenizer
import java.io.StringReader

data class QuoteStr(val chars: IntArray) {


    fun buildStr(sqlGenerator: SqlGenerator): String {
        var isStart = false
        val total = StringBuilder()
        val now = StringBuilder()
        val transformIfIsKeyword = sqlGenerator.transformIfIsKeyword

        for (chr in chars) {
            if (chr == END_QUOTE_FLAG && isStart) {
                appendStr(transformIfIsKeyword, total, now, true)
                isStart = false
                continue
            }
            if (chr == START_QUOTE_FLAG) {
                appendStr(transformIfIsKeyword, total, now, false)
                isStart = true
                continue
            }
            now.append(chr.toChar())
        }
        appendStr(transformIfIsKeyword, total, now, false)
        return total.toString()
    }


    fun buildStrWithoutQuote(): String {
        val total = StringBuilder()
        for (chr in chars) {
            if (chr == END_QUOTE_FLAG || chr == START_QUOTE_FLAG) {
                continue
            }
            total.append(chr.toChar())
        }
        return total.toString()
    }

    private fun appendStr(
        transformIfIsKeyword: KeywordHandleFunc,
        total: StringBuilder,
        now: StringBuilder,
        isQuoteContent: Boolean
    ) {
        if (now.isEmpty()) {
            return
        }
        val str = now.toString().let {
            if (isQuoteContent) {
                transformIfIsKeyword(it)
            } else {
                it
            }
        }
        total.append(str)
        now.setLength(0)
    }


    companion object {
        fun newQuoteStr(str: String, dialect: Dialect): QuoteStr {
            return newQuoteStr(str, dialect.keywordQuote.first, dialect.keywordQuote.second)
        }

        fun newQuoteStr(str: String, startQuoteChar: Char, endQuoteChar: Char): QuoteStr {
            val indexedWithMap = mutableMapOf<Int, Boolean>()
            val tz = SyntaxTokenizer(StringReader(str))
            resolve(tz, startQuoteChar.code, endQuoteChar.code, indexedWithMap)

            var index = 0
            val chars = str.chars()
                .map {
                    val isQuoteStart = indexedWithMap[index]
                    index++
                    if (isQuoteStart == null) {
                        it
                    } else if (isQuoteStart) {
                        START_QUOTE_FLAG
                    } else {
                        END_QUOTE_FLAG
                    }
                }.toArray()
            return QuoteStr(chars)
        }

        private const val START_QUOTE_FLAG = -2
        private const val END_QUOTE_FLAG = -1
        private const val SQL_STR_QUOTE_CHAR = '\"'.code

        private fun resolve(
            tz: SyntaxTokenizer,
            startQuoteChar: Int,
            endQuoteChar: Int,
            map: MutableMap<Int, Boolean>
        ) {
            while (tz.hasNext()) {
                val ch = tz.next()
                if (ch == -1) {
                    break
                }
                if (ch == SQL_STR_QUOTE_CHAR) {
                    tz.ignoreUntil(SQL_STR_QUOTE_CHAR, SQL_STR_QUOTE_CHAR)
                    continue
                }
                if (ch == startQuoteChar) {
                    map[tz.offset] = true
                } else if (ch == endQuoteChar) {
                    map[tz.offset] = false
                }
            }
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is QuoteStr) return false

        var i = 0
        var j = 0
        val thisChars = this.chars
        val otherChars = other.chars
        val thisSize = thisChars.size
        val otherSize = otherChars.size

        while (i < thisSize || j < otherSize) {
            // 跳过 this 中的标记值
            while (i < thisSize && (thisChars[i] == START_QUOTE_FLAG || thisChars[i] == END_QUOTE_FLAG)) {
                i++
            }
            // 跳过 other 中的标记值
            while (j < otherSize && (otherChars[j] == START_QUOTE_FLAG || otherChars[j] == END_QUOTE_FLAG)) {
                j++
            }

            // 如果其中一个已到达末尾，则检查另一个是否也到达末尾
            if (i >= thisSize || j >= otherSize) {
                return i >= thisSize && j >= otherSize
            }

            // 比较当前元素
            if (thisChars[i] != otherChars[j]) {
                return false
            }

            i++
            j++
        }

        return true
    }

    override fun hashCode(): Int {
        val chars = this.chars
        var hash = 0
        for (chr in chars) {
            if (chr != START_QUOTE_FLAG && chr != END_QUOTE_FLAG) {
                hash = hash * 31 + chr
            }
        }
        return hash
    }
}