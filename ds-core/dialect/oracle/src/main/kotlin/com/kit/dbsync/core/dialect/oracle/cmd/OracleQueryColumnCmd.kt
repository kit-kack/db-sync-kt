package com.kit.dbsync.core.dialect.oracle.cmd

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace

private const val ORACLE_QUERY_COLUMN_SQL = """
    SELECT
        c.TABLE_NAME,
        c.COLUMN_NAME,
        c.DATA_TYPE,
        c.DATA_LENGTH,
        c.DATA_PRECISION,
        c.DATA_SCALE,
        c.NULLABLE,
        c.DATA_DEFAULT,
        c.VIRTUAL_COLUMN,
        -- c.HIDDEN_COLUMN,
        cc.COMMENTS
    FROM USER_TAB_COLS c
    LEFT JOIN USER_COL_COMMENTS cc ON c.TABLE_NAME = cc.TABLE_NAME AND c.COLUMN_NAME = cc.COLUMN_NAME
    WHERE c.TABLE_NAME IN (:${TABLE_LIST_PARAM})
    AND c.USER_GENERATED = 'YES'
    ORDER BY c.TABLE_NAME, c.COLUMN_ID
"""

class OracleQueryColumnCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace,
    private val dialect: Dialect
) : Cmd<List<TableColumn>> {

    override fun execute(): List<TableColumn> {
        val list = sqlQuery.query(
            ORACLE_QUERY_COLUMN_SQL, mapOf(
                TABLE_LIST_PARAM to tableNameSpace.tableNameList.map { it.uppercase() }
            )
        )
        return list.map { row ->
            val dataType = MapUtil.getStr(row, "data_type")
            val columnType = TableColumnType(
                name = dataType,
                precision = MapUtil.getInt(row, "data_length", -1)
                    ?.takeIf { it != -1 } ?: MapUtil.getInt(row, "data_precision", -1),
                scale = MapUtil.getInt(row, "data_scale", -1),
                charOctetLength = -1
            )
            // Oracle 虚拟列判断
            val isVirtual = MapUtil.getStr(row, "virtual_column") == "YES"
            val generatedColumnType = if (isVirtual) GeneratedColumnType.VIRTUAL else GeneratedColumnType.NONE
            // 虚拟列表达式在 DATA_DEFAULT 中
            val rawDefault = MapUtil.getStr(row, "data_default")?.trim()
            val expr = if (isVirtual) {
                rawDefault?.takeIf { it.isNotEmpty() && it != "null" }
                    ?.let { QuoteStr.newQuoteStr(it, dialect) }
            } else null

            TableColumn(
                tableName = MapUtil.getStr(row, "table_name"),
                columnName = MapUtil.getStr(row, "column_name"),
                columnType = columnType,
                nonNull = MapUtil.getStr(row, "nullable") == "N",
                defaultEl = if (!isVirtual) rawDefault?.takeIf { it.isNotEmpty() && it != "null" } else null,
                remarks = MapUtil.getStr(row, "comments"),
                expr = expr,
                isAutoIncrement = false,
                generatedColumnType = generatedColumnType
            )
        }
    }
}
