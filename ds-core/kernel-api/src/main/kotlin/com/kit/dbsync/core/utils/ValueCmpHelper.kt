package com.kit.dbsync.core.utils

import java.lang.reflect.Array as ReflectArray
import java.math.BigDecimal
import java.time.*
import java.time.temporal.Temporal
import java.util.*

/**
 * 判断两个值 comp 比较。
 *
 * 与 ValueEqualsHelper.canEquals 的相等判定语义保持一致（布尔/数字/字符串/日期之间可互相转换比较），
 * 在此之上返回三态比较结果：-1 / 0 / 1，分别表示 a < b、a == b、a > b。
 * 所有非 0 结果都带明确的大小方向，且满足对称性 compare(a, b) = -compare(b, a)。
 */
object ValueCmpHelper {
    private val SHANGHAI: ZoneId = ZoneId.of("Asia/Shanghai")

    /**
     * 比较两个值的大小/相等关系。
     *
     * 约定：null 视为比任何非空值大；同类型天然可比时按自然序比较，
     * 否则按可转换语义（数字/布尔/字符串、Date vs Temporal 等）精确比较，
     * 其余类型统一按字符串字典序比较。
     *
     * @return 负数表示 a < b，0 表示相等，正数表示 a > b；统一收敛到 -1 / 0 / 1
     */
    fun canCompare(a: Any?, b: Any?): Int {
        // 先进行空值判断
        if (a == null) {
            return if (b == null) 0 else 1
        }
        if (b == null) {
            return -1
        }
        // 数组（如 BLOB/BINARY 列读出的 ByteArray）需按内容比较，否则会退化成引用地址比较，
        // 导致排序结果随对象身份变化（内容相同的字节数组会被判为不相等且顺序不确定）
        if (a.javaClass.isArray() || b.javaClass.isArray()) {
            return compareArray(a, b)
        }
        // 同类型：天然可比则按自然序比较，否则回退到相等判定 + 字符串字典序
        if (a.javaClass == b.javaClass) {
            if (a is Comparable<*>) {
                @Suppress("UNCHECKED_CAST")
                return (a as Comparable<Any>).compareTo(b).signInt()
            }
            if (a == b) {
                return 0
            }
            return a.toString().compareTo(b.toString()).signInt()
        }
        // 跨类型：按可转换语义精确比较
        if (a is Number) {
            if (b is Number) {
                // 不同类型数字（如 Int vs Long）统一按十进制数值精确比较，避免字符串字典序错位
                return compareNumber(a, b)
            }
            if (b is Boolean) {
                return boolCmp(isNonZero(a), b)
            }
        } else if (a is Boolean) {
            if (b is Number) {
                return boolCmp(a, isNonZero(b))
            }
            if (b is String) {
                return boolCmp(a, isTrueStr(b))
            }
        } else if (a is Date) {
            if (b is Date) {
                // Date/Timestamp/Time 等子类字符串格式化存在差异（无法比较），按时间戳精确比较
                return a.time.compareTo(b.time).signInt()
            }
            if (b is Temporal) {
                val bInstant = toInstant(b, a.toInstant())
                if (bInstant != null) {
                    return a.toInstant().compareTo(bInstant).signInt()
                }
            }
        } else if (a is String) {
            if (b is Boolean) {
                return boolCmp(isTrueStr(a), b)
            }
        } else if (a is Temporal) {
            if (b is Date) {
                val aInstant = toInstant(a, b.toInstant())
                if (aInstant != null) {
                    return aInstant.compareTo(b.toInstant()).signInt()
                }
            }
        }

        // 其他类型，统一按字符串字典序精确比较
        val strA = a.toString()
        val strB = b.toString()
        return strA.compareTo(strB).signInt()
    }

    /**
     * 数组比较：元素类型一致时按字典序逐元素比较（较短数组为更小，字节数组按无符号字节序，
     * 与[Arrays.compareUnsigned]一致），元素类型不同或仅一侧是数组时退化为字符串比较
     */
    private fun compareArray(a: Any, b: Any): Int {
        if (!a.javaClass.isArray() || !b.javaClass.isArray() || a.javaClass.componentType != b.javaClass.componentType) {
            return a.toString().compareTo(b.toString()).signInt()
        }
        if (a is ByteArray && b is ByteArray) {
            // 字节数组为最常见的二进制列类型，走 JDK 原生比较避免逐元素装箱；
            // 使用无符号字节序，与 MySQL/PostgreSQL 等数据库对二进制列的排序（memcmp）保持一致
            return Arrays.compareUnsigned(a, b).signInt()
        }
        val lenA = ReflectArray.getLength(a)
        val lenB = ReflectArray.getLength(b)
        for (i in 0 until minOf(lenA, lenB)) {
            val compared = canCompare(ReflectArray.get(a, i), ReflectArray.get(b, i))
            if (compared != 0) {
                return compared
            }
        }
        return (lenA - lenB).signInt()
    }

    /** 不同类型数字按十进制数值精确比较 */
    private fun compareNumber(a: Number, b: Number): Int {
        return try {
            BigDecimal(a.toString()).compareTo(BigDecimal(b.toString())).signInt()
        } catch (e: NumberFormatException) {
            a.toString().compareTo(b.toString()).signInt()
        }
    }

    /** 数字视为布尔时：非 0 为真（十进制精确判断，避免 toInt() 溢出） */
    private fun isNonZero(n: Number): Boolean {
        return try {
            BigDecimal(n.toString()).signum() != 0
        } catch (e: NumberFormatException) {
            n.toDouble() != 0.0
        }
    }

    /** 布尔三态比较：false < true */
    private fun boolCmp(x: Boolean, y: Boolean): Int {
        if (x == y) return 0
        return if (x) 1 else -1
    }

    /** 收敛到 -1 / 0 / 1 */
    private fun Int.signInt(): Int = when {
        this > 0 -> 1
        this < 0 -> -1
        else -> 0
    }

    /** Temporal -> Instant；无法转换时返回 null */
    private fun toInstant(temporal: Temporal, referInstant: Instant): Instant? = when (temporal) {
        is ZonedDateTime -> temporal.withZoneSameInstant(SHANGHAI).toInstant()
        is LocalDateTime -> temporal.atZone(SHANGHAI).toInstant()
        is LocalDate -> temporal.atStartOfDay(SHANGHAI).toInstant()
        is Instant -> temporal
        is OffsetDateTime ->
            temporal.withOffsetSameInstant(SHANGHAI.getRules().getOffset(referInstant)).toInstant()

        else -> try {
            Instant.from(temporal)
        } catch (e: DateTimeException) {
            null
        }
    }

    private fun isTrueStr(value: String): Boolean {
        return "true".equals(value, ignoreCase = true)
                || "1" == value
                || "on".equals(value, ignoreCase = true)
                || "yes".equals(value, ignoreCase = true)
                || "y".equals(value, ignoreCase = true)
    }
}