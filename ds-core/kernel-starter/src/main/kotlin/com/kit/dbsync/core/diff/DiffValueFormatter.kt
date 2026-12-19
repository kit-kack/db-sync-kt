package com.kit.dbsync.core.diff

import java.math.BigDecimal
import java.math.BigInteger
import java.sql.Blob
import java.sql.Clob
import java.time.temporal.Temporal
import java.util.Date

/**
 * 将 JDBC 行值转换为差异报告中可展示的字符串。
 * null 保持 null（表示 SQL NULL），超长内容截断并标记 truncated。
 */
internal object DiffValueFormatter {

    data class Formatted(val text: String?, val truncated: Boolean)

    private const val BINARY_PREFIX_BYTES = 64

    fun format(value: Any?, maxLength: Int): Formatted {
        if (value == null) return Formatted(null, false)
        var extraTruncated = false
        val raw: String = when (value) {
            is ByteArray -> {
                if (value.size > BINARY_PREFIX_BYTES) extraTruncated = true
                "[binary ${value.size} bytes] " +
                        value.copyOfRange(0, minOf(value.size, BINARY_PREFIX_BYTES))
                            .joinToString("") { "%02x".format(it) }
            }

            is Clob -> readClob(value, maxLength) ?: ""

            is Blob -> {
                val bytes = try {
                    value.binaryStream.use { it.readNBytes(BINARY_PREFIX_BYTES + 1) }
                } catch (_: Exception) {
                    ByteArray(0)
                }
                if (value.length() > BINARY_PREFIX_BYTES || bytes.size > BINARY_PREFIX_BYTES) {
                    extraTruncated = true
                }
                val preview = bytes.copyOfRange(0, minOf(bytes.size, BINARY_PREFIX_BYTES))
                "[blob ${value.length()} bytes] " + preview.joinToString("") { "%02x".format(it) }
            }

            is BigDecimal -> value.toPlainString()
            is BigInteger -> value.toString()
            is Date, is Temporal -> value.toString()
            else -> value.toString()
        }
        if (raw.length > maxLength) {
            return Formatted(raw.take(maxLength) + "…", true)
        }
        return Formatted(raw, extraTruncated)
    }

    private fun readClob(clob: Clob, maxLength: Int): String? {
        return try {
            val sb = StringBuilder()
            clob.characterStream.use { reader ->
                val buf = CharArray(1024)
                while (sb.length <= maxLength) {
                    val n = reader.read(buf)
                    if (n <= 0) break
                    sb.append(buf, 0, n)
                }
            }
            if (sb.length > maxLength) sb.substring(0, maxLength + 1) else sb.toString()
        } catch (_: Exception) {
            try {
                clob.toString()
            } catch (_: Exception) {
                null
            }
        }
    }
}
