package com.kit.dbsync.core.dialect.oracle.cmd

import com.kit.dbsync.core.model.type.TypeMappingHelper
import kotlin.test.Test
import kotlin.test.assertEquals

class OracleQueryColumnTypeTest {

    @Test
    fun `timestamp precision is separated from type name`() {
        val type = resolveOracleColumnType(
            rawDataType = "TIMESTAMP(6)",
            dataLength = 11,
            dataPrecision = -1,
            dataScale = 6,
        )
        assertEquals("TIMESTAMP", type.name)
        assertEquals(6, type.precision)
        assertEquals(6, type.scale)
        assertEquals("timestamp(6)", TypeMappingHelper.convertType(type, "oracle", "mysql"))
    }

    @Test
    fun `timestamp with time zone is normalized`() {
        val type = resolveOracleColumnType(
            rawDataType = "TIMESTAMP(6) WITH TIME ZONE",
            dataLength = 13,
            dataPrecision = -1,
            dataScale = 6,
        )
        assertEquals("TIMESTAMP WITH TIME ZONE", type.name)
        assertEquals(6, type.precision)
        assertEquals("timestamp(6)", TypeMappingHelper.convertType(type, "oracle", "mysql"))
    }

    @Test
    fun `timestamp with local time zone is normalized`() {
        val type = resolveOracleColumnType(
            rawDataType = "TIMESTAMP(6) WITH LOCAL TIME ZONE",
            dataLength = 13,
            dataPrecision = -1,
            dataScale = 6,
        )
        assertEquals("TIMESTAMP WITH LOCAL TIME ZONE", type.name)
        assertEquals(6, type.precision)
        assertEquals("timestamp(6)", TypeMappingHelper.convertType(type, "oracle", "mysql"))
    }

    @Test
    fun `timestamp without explicit precision defaults to 6`() {
        val type = resolveOracleColumnType(
            rawDataType = "TIMESTAMP",
            dataLength = 11,
            dataPrecision = -1,
            dataScale = -1,
        )
        assertEquals("TIMESTAMP", type.name)
        assertEquals(6, type.precision)
        assertEquals(6, type.scale)
    }

    @Test
    fun `other column types keep original metadata`() {
        val type = resolveOracleColumnType(
            rawDataType = "VARCHAR2",
            dataLength = 100,
            dataPrecision = -1,
            dataScale = -1,
        )
        assertEquals("VARCHAR2", type.name)
        assertEquals(100, type.precision)
        assertEquals(-1, type.scale)
    }
}
