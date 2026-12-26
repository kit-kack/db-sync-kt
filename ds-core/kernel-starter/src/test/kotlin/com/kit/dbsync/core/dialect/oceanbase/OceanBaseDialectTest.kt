package com.kit.dbsync.core.dialect.oceanbase

import com.alibaba.druid.DbType
import com.kit.dbsync.core.dialect.DialectRegistry
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.type.TypeMappingHelper
import com.kit.dbsync.core.model.type.TypeMappingResolver
import com.kit.dbsync.core.model.type.TypeMappingValidator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class OceanBaseDialectTest {

    @Test
    fun `oceanbase dialects are registered through SPI`() {
        val mysqlMode = DialectRegistry.load("oceanbase")
        assertIs<OceanBaseDialect>(mysqlMode)
        assertEquals(DbType.oceanbase, mysqlMode.dbType)
        assertEquals('`' to '`', mysqlMode.keywordQuote)

        val oracleMode = DialectRegistry.load("oceanbase_oracle")
        assertIs<OceanBaseOracleDialect>(oracleMode)
        assertEquals(DbType.oceanbase_oracle, oracleMode.dbType)
        assertEquals('"' to '"', oracleMode.keywordQuote)
    }

    @Test
    fun `type mappings cover every dialect pair`() {
        val dialects = listOf("mysql", "oracle", "postgresql", "kingbase", "oceanbase", "oceanbase_oracle")
        for (source in dialects) {
            for (target in dialects) {
                val mapping = TypeMappingHelper.loadRawTypeMapping("$source/$target.yml")
                assertTrue(mapping.isNotEmpty(), "$source -> $target 的类型映射为空")
            }
        }
    }

    @Test
    fun `oceanbase modes reuse the matching compatibility type mapping`() {
        val resolver = TypeMappingResolver.BUILTIN
        assertEquals(
            "int",
            resolver.convertType(TableColumnType("int", 10, 0, -1), "oceanbase", "mysql"),
        )
        assertEquals(
            "varchar2(10 char)",
            resolver.convertType(TableColumnType("varchar", 10, -1, 30), "oceanbase", "oracle"),
        )
        assertEquals(
            "decimal(10, 0)",
            resolver.convertType(TableColumnType("number", 10, 0, -1), "oceanbase_oracle", "oceanbase"),
        )
    }

    @Test
    fun `type mapping validator accepts oceanbase dialects`() {
        val normalized = TypeMappingValidator.normalize(
            mapOf(
                "oceanbase" to mapOf("oracle" to mapOf("varchar" to "varchar2(\${precision})")),
                "oceanbase_oracle" to mapOf("oceanbase" to mapOf("number" to "decimal(\${precision})")),
            )
        )
        assertEquals("varchar2(\${precision})", normalized["oceanbase"]!!["oracle"]!!["varchar"])
        assertEquals("decimal(\${precision})", normalized["oceanbase_oracle"]!!["oceanbase"]!!["number"])
    }
}
