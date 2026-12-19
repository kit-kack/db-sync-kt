package com.kit.dbsync.core.model.type

import com.kit.dbsync.core.config.property.CoreProperty
import com.kit.dbsync.core.gen.storage.FileStartContentContext
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.utils.EmbedSpElPayload
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TypeMappingResolverTest {

    private fun type(
        name: String,
        precision: Int = -1,
        scale: Int = -1,
        charOctetLength: Int = -1,
        isAutoIncrement: Boolean = false,
    ) = TableColumnType(
        name = name,
        precision = precision,
        scale = scale,
        charOctetLength = charOctetLength,
        isAutoIncrement = isAutoIncrement,
    )

    private fun overlay(template: String) = mapOf(
        "oracle" to mapOf("mysql" to mapOf("timestamp" to template))
    )

    @Test
    fun `builtin mapping unchanged without overlay`() {
        val timestamp = type("timestamp", 6, 6, -1)
        assertEquals("timestamp(6)", TypeMappingResolver.BUILTIN.convertType(timestamp, "oracle", "mysql"))
        assertEquals("timestamp(6)", TypeMappingResolver.fromConfig(emptyMap<String, Any>()).convertType(timestamp, "oracle", "mysql"))
    }

    @Test
    fun `top-level overlay overrides only matching pair and type`() {
        val resolver = TypeMappingResolver.fromConfig(overlay("datetime(\${precision})"))
        assertEquals(
            "datetime(6)",
            resolver.convertType(type("timestamp", 6, 6, -1), "oracle", "mysql"),
        )
        // 未覆盖的类型继续走内置映射
        assertEquals(
            "decimal(10, 2)",
            resolver.convertType(type("number", 10, 2, -1), "oracle", "mysql"),
        )
        // 其他方言对不受影响
        assertEquals(
            "timestamp(6)",
            resolver.convertType(type("timestamp", 6, 6, -1), "mysql", "oracle"),
        )
        // 内置解析器不被覆盖污染
        assertEquals(
            "timestamp(6)",
            TypeMappingResolver.BUILTIN.convertType(type("timestamp", 6, 6, -1), "oracle", "mysql"),
        )
    }

    @Test
    fun `overlay keys are trimmed and case-insensitive`() {
        val resolver = TypeMappingResolver.fromConfig(
            mapOf(
                " Oracle " to mapOf(
                    " MySQL " to mapOf(" TimeStamp " to "datetime(\${precision})")
                )
            )
        )
        assertEquals(
            "datetime(6)",
            resolver.convertType(type("timestamp", 6, 6, -1), "oracle", "mysql"),
        )
    }

    @Test
    fun `not support overlay returns null`() {
        val resolver = TypeMappingResolver.fromConfig(overlay("<not_support>"))
        assertNull(resolver.convertType(type("timestamp", 6, 6, -1), "oracle", "mysql"))
    }

    @Test
    fun `unsafe expressions are rejected with rule path`() {
        val error = assertFailsWith<IllegalArgumentException> {
            TypeMappingResolver.fromConfig(overlay("\${T(java.lang.Runtime).getRuntime()}"))
        }
        assertTrue(error.message!!.contains("oracle->mysql.timestamp"))
        assertTrue(error.message!!.contains("不合法"))
    }

    @Test
    fun `invalid structures are rejected`() {
        assertFailsWith<IllegalArgumentException> {
            TypeMappingResolver.fromConfig(mapOf("unknown" to mapOf("mysql" to mapOf("timestamp" to "datetime"))))
        }
        assertFailsWith<IllegalArgumentException> {
            TypeMappingResolver.fromConfig(mapOf("oracle" to mapOf("mysql" to mapOf("timestamp" to 123))))
        }
        assertFailsWith<IllegalArgumentException> {
            TypeMappingResolver.fromConfig(mapOf("oracle" to "mysql"))
        }
    }

    @Test
    fun `builtin conditional expressions still evaluate in safe context`() {
        val resolver = TypeMappingResolver.BUILTIN
        assertEquals(
            "varchar2(10 char)",
            resolver.convertType(type("varchar2", 10, 0, 40), "oracle", "oracle"),
        )
        assertEquals(
            "varchar2(10 byte)",
            resolver.convertType(type("varchar2", 10, 0, 10), "oracle", "oracle"),
        )
        assertEquals(
            "serial",
            resolver.convertType(type("int", 10, 0, -1, isAutoIncrement = true), "mysql", "postgresql"),
        )
    }

    @Test
    fun `meta file-start-content expression still resolves`() {
        val payload = EmbedSpElPayload("\${username}(\${ip}) at \${now}")
        val text = payload.resolve(FileStartContentContext("tester", "127.0.0.1", "2026-12-19 00:00:00"))
        assertEquals("tester(127.0.0.1) at 2026-12-19 00:00:00", text)
    }

    @Test
    fun `top-level core property reads type-mapping node`() {
        val config = mapOf(
            "type-mapping" to mapOf(
                "oracle" to mapOf(
                    "mysql" to mapOf("timestamp" to "datetime(\${precision})")
                )
            )
        )
        val value = CoreProperty.TYPE_MAPPING.readValue(config)!!
        val resolver = TypeMappingResolver.fromConfig(value)
        assertEquals(
            "datetime(6)",
            resolver.convertType(type("timestamp", 6, 6, -1), "oracle", "mysql"),
        )
    }
}
