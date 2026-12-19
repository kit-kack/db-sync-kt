package com.kit.dbsync.core.dialect.oracle.cmd

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.model.DefaultValueNormalizer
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

/**
 * Oracle 的 TIMESTAMP 类型在 USER_TAB_COLS.DATA_TYPE 中会内嵌小数秒精度，
 * 例如 TIMESTAMP(6)、TIMESTAMP(6) WITH TIME ZONE、TIMESTAMP(6) WITH LOCAL TIME ZONE。
 * 类型映射与判断依赖基础类型名，因此这里拆出基础类型名与小数秒精度。
 */
private val ORACLE_TIMESTAMP_TYPE_PATTERN =
    Regex("""(?i)^TIMESTAMP(?:\((\d+)\))?((?:\s+WITH\s+(?:LOCAL\s+)?TIME\s+ZONE)?)$""")

/**
 * 将 Oracle USER_TAB_COLS 的字段类型信息规范化为 TableColumnType：
 * TIMESTAMP 的 DATA_TYPE 内嵌精度（如 TIMESTAMP(6)），需要拆成基础类型名 + 精度，
 * 其余类型保持原有精度取值方式。
 */
internal fun resolveOracleColumnType(
    rawDataType: String,
    dataLength: Int,
    dataPrecision: Int,
    dataScale: Int,
): TableColumnType {
    val timestampMatch = ORACLE_TIMESTAMP_TYPE_PATTERN.matchEntire(rawDataType)
    if (timestampMatch != null) {
        // TIMESTAMP(p)：p 为小数秒精度（未显式指定时 Oracle 默认 6）
        val fractionalPrecision = timestampMatch.groupValues[1].toIntOrNull() ?: 6
        val zoneSuffix = timestampMatch.groupValues[2]
            .trim()
            .replace(Regex("""\s+"""), " ")
            .uppercase()
        return TableColumnType(
            name = if (zoneSuffix.isEmpty()) "TIMESTAMP" else "TIMESTAMP $zoneSuffix",
            precision = fractionalPrecision,
            scale = dataScale.takeIf { it != -1 } ?: fractionalPrecision,
            charOctetLength = -1,
        )
    }
    return TableColumnType(
        name = rawDataType,
        precision = dataLength.takeIf { it != -1 } ?: dataPrecision,
        scale = dataScale,
        charOctetLength = -1,
    )
}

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
            val rawDataType = MapUtil.getStr(row, "data_type") ?: ""
            val columnType = resolveOracleColumnType(
                rawDataType = rawDataType,
                dataLength = MapUtil.getInt(row, "data_length", -1),
                dataPrecision = MapUtil.getInt(row, "data_precision", -1),
                dataScale = MapUtil.getInt(row, "data_scale", -1),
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
            val defaultEl = if (!isVirtual) rawDefault?.takeIf { it.isNotEmpty() && it != "null" } else null

            TableColumn(
                tableName = MapUtil.getStr(row, "table_name"),
                columnName = MapUtil.getStr(row, "column_name"),
                columnType = columnType,
                nonNull = MapUtil.getStr(row, "nullable") == "N",
                defaultEl = defaultEl,
                remarks = MapUtil.getStr(row, "comments"),
                expr = expr,
                isAutoIncrement = false,
                generatedColumnType = generatedColumnType,
                compareDefaultEl = DefaultValueNormalizer.sqlExpressionDefaultKey(defaultEl),
            )
        }
    }
}
