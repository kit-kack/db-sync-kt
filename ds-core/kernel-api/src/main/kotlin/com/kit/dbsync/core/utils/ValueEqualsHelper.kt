package com.kit.dbsync.core.utils

import java.time.*
import java.time.temporal.Temporal
import java.util.*

/**
 * 判断两个值是否可被视为相等
 *
 * @author kitkack
 * @since 2026/3/4
 */
object ValueEqualsHelper {
    private val SHANGHAI: ZoneId = ZoneId.of("Asia/Shanghai")

    /**
     * 比较两个值是否可被视为相等
     */
    fun canEquals(a: Any?, b: Any?): Boolean {
        // 先进行空值判断
        if (a == null) {
            return b == null
        }
        if (b == null) {
            return false
        }
        // 如果两个值类型，则直接进行判断
        if (a.javaClass == b.javaClass) {
            // 用 deepEquals 而不是 ==：数组（如 BLOB/BINARY 列读出的 ByteArray）的 equals 是引用比较，
            // 内容相同的两个字节数组会被判为不相等（如 act_ge_bytearray 的 BYTES_ 列）；
            // 非数组时 deepEquals 与 equals 完全等价
            return Objects.deepEquals(a, b)
        }
        if (a is Number) {
            if (b is Boolean) {
                // 布尔值判断
                return (a.toInt() > 0) == b
            }
        } else if (a is Boolean) {
            if (b is Number) {
                // 布尔值判断
                return a == ((b).toInt() > 0)
            } else if (b is String) {
                return a == isTrueStr(b)
            }
        } else if (a is Date) {
            if (b is Date) {
                // 日期类型可能为 Date Timestamp Time 等,不同的子类字符串格式化格式存在差异（无法比较），这里需要先转换比较
                return a.time == b.time
            } else if (b is Temporal) {
                return isDateEquals(a, b)
            }
        } else if (a is String) {
            if (b is Boolean) {
                return b == isTrueStr(a)
            }
        } else if (a is Temporal) {
            if (b is Date) {
                return isDateEquals(b, a)
            }
        }

        // 其他类型，统一进行字符串比较
        return a.toString() == b.toString()
    }

    private fun isTrueStr(value: String): Boolean {
        return "true".equals(value, ignoreCase = true)
                || "1" == value
                || "on".equals(value, ignoreCase = true)
                || "yes".equals(value, ignoreCase = true)
                || "y".equals(value, ignoreCase = true)
    }


    /**
     * 判断两个日期是否相等
     */
    private fun isDateEquals(date: Date, temporal: Temporal): Boolean {
        // date -> instant
        val instantFromDate = date.toInstant()
        if (temporal is ZonedDateTime) {
            return temporal.withZoneSameInstant(SHANGHAI).toInstant() == instantFromDate
        } else if (temporal is LocalDateTime) {
            return temporal.atZone(SHANGHAI).toInstant() == instantFromDate
        } else if (temporal is LocalDate) {
            return temporal.atStartOfDay(SHANGHAI).toInstant() == instantFromDate
        } else if (temporal is Instant) {
            return temporal == instantFromDate
        } else if (temporal is OffsetDateTime) {
            return temporal.withOffsetSameInstant(SHANGHAI.getRules().getOffset(instantFromDate))
                .toInstant() == instantFromDate
        } else {
            try {
                return Instant.from(temporal) == instantFromDate
            } catch (e: DateTimeException) {
                return false
            }
        }
    }
}