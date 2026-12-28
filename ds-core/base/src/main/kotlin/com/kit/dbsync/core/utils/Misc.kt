package com.kit.dbsync.core.utils


import com.kit.dbsync.core.result.SqlOutputStyle
import org.springframework.util.StringUtils
import org.yaml.snakeyaml.Yaml
import java.io.Closeable
import java.time.format.DateTimeFormatter

/**
 * 转换为布尔值
 */
fun Any?.asTrue(): Boolean {
    if (this is Boolean) {
        return this
    }
    if (this == null) {
        return false
    }
    return when (this.toString()) {
        "true", "on", "yes", "1" -> true
        else -> false
    }
}

/**
 * 如果列表不为空，则执行函数
 */
inline fun <T> Collection<T>?.ifNotEmpty(func: (list: Collection<T>) -> Unit) {
    if (!this.isNullOrEmpty()) {
        func(this)
    }
}

/**
 * 检查字符串是否不为空
 */
inline fun requireNotBlank(str: String?, lazyMessage: () -> String): String {
    if (!StringUtils.hasText(str)) {
        throw IllegalStateException(lazyMessage())
    }
    return str!!
}

/**
 * 检查字符串是否不为空
 */
@Suppress("NOTHING_TO_INLINE")
inline fun requireNotBlank(str: String?): String {
    if (!StringUtils.hasText(str)) {
        throw IllegalStateException("${str}不能为空")
    }
    return str!!
}
inline fun <A : Closeable, B : Closeable, R> useAll(
    a: A, b: B,
    block: (A, B) -> R
): R = a.use { aa ->
    b.use { bb ->
        block(aa, bb)
    }
}

inline fun <A : Closeable, B : Closeable,C: Closeable, R> useAll(
    a: A, b: B, c: C,
    block: (A, B, C) -> R
): R = a.use { aa ->
    b.use { bb ->
        c.use { cc ->
            block(aa,bb,cc)
        }
    }
}


/**
 * 解析YAML内容
 */
fun parseYamlToMap(configuration: String): Map<String, Any> = Yaml().load(configuration)


private val HEX_CHARS_FOR_LOWER = "0123456789abcdef".toCharArray()
private val HEX_CHARS_FOR_UPPER = "0123456789ABCDEF".toCharArray()

/**
 * 字节数组转16进制字符串
 */
fun ByteArray.toHexStringFast(sqlOutputStyle: SqlOutputStyle): String {
    val chars = CharArray(size * 2)
    val hexChars = if (sqlOutputStyle == SqlOutputStyle.UPPERCASE) HEX_CHARS_FOR_UPPER else HEX_CHARS_FOR_LOWER
    var j = 0
    for (byte in this) {
        val v = byte.toInt() and 0xFF
        chars[j++] = hexChars[v ushr 4]
        chars[j++] = hexChars[v and 0x0F]
    }
    return String(chars)
}

val DEFAULT_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

/**
 * 单条 SQL 的 IN 列表最大表达式数量。
 * Oracle 限制 IN 列表最多 1000 个表达式（ORA-01795），其它数据库也按此上限切分以防超限。
 */
const val MAX_IN_CLAUSE_EXPRESSION_COUNT = 1000