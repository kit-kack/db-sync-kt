package com.kit.dbsync.core.dialect.oracle.cmd

import com.kit.dbsync.core.model.DbSequence
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import java.math.BigDecimal


private const val ORACLE_HAS_START_WITH_SQL = """
    SELECT COUNT(*) AS cnt
    FROM USER_TAB_COLUMNS
    WHERE TABLE_NAME = 'USER_SEQUENCES' AND COLUMN_NAME = 'START_WITH'
"""

private const val ORACLE_QUERY_SEQUENCE_COLUMNS = """
    SELECT SEQUENCE_NAME AS sequence_name,
           MIN_VALUE AS min_value,
           MAX_VALUE AS max_value,
           INCREMENT_BY AS increment_by,
           CYCLE_FLAG AS cycle_flag,
           CACHE_SIZE AS cache_size,
           LAST_NUMBER AS last_number
"""

private const val ORACLE_QUERY_SEQUENCE_WITH_START_SQL = """
${ORACLE_QUERY_SEQUENCE_COLUMNS},
           START_WITH AS start_with
    FROM USER_SEQUENCES
    ORDER BY SEQUENCE_NAME
"""

private const val ORACLE_QUERY_SEQUENCE_SQL = """
${ORACLE_QUERY_SEQUENCE_COLUMNS}
    FROM USER_SEQUENCES
    ORDER BY SEQUENCE_NAME
"""

/**
 * identity 列（GENERATED ... AS IDENTITY）自动创建的序列名形如 ISEQ$$_12345，由列定义隐含创建，这里排除
 */
private val IDENTITY_SEQUENCE_PREFIX = "ISEQ" + '$' + '_' + '$' + '_'

/**
 * 目录中的数值列是 BigDecimal，统一按普通十进制输出，避免科学计数法进入 SQL
 */
private fun number(value: Any?): String {
    return (value as? BigDecimal)?.toPlainString() ?: value.toString()
}

/**
 * 查询当前用户下的序列，按 USER_SEQUENCES 属性重建 CREATE SEQUENCE 语句。
 * START_WITH 列自 Oracle 12c 起才有；11g 及以下没有该列，不输出 START WITH（等同于默认从 MINVALUE 开始）。
 * CACHE_SIZE 为 0 时输出 NOCACHE。
 */
class OracleQuerySequenceCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbSequence>> {
    override fun execute(): List<DbSequence> {
        val hasStartWith = sqlQuery.query(ORACLE_HAS_START_WITH_SQL).firstOrNull()
            ?.get("cnt")?.toString()?.toIntOrNull()?.let { it > 0 } == true
        val sql = if (hasStartWith) ORACLE_QUERY_SEQUENCE_WITH_START_SQL else ORACLE_QUERY_SEQUENCE_SQL
        return sqlQuery.query(sql)
            .filter { !it["sequence_name"].toString().startsWith(IDENTITY_SEQUENCE_PREFIX) }
            .map { row ->
                val name = row["sequence_name"].toString()
                val cacheSize = row["cache_size"]?.toString()?.toLongOrNull() ?: 0L
                DbSequence(
                    name = name,
                    source = buildString {
                        append("CREATE SEQUENCE ").append(name)
                        row["start_with"]?.let { append(" START WITH ").append(number(it)) }
                        append(" INCREMENT BY ").append(number(row["increment_by"]))
                        append(" MINVALUE ").append(number(row["min_value"]))
                        append(" MAXVALUE ").append(number(row["max_value"]))
                        append(if (cacheSize > 0) " CACHE $cacheSize" else " NOCACHE")
                        append(if (row["cycle_flag"]?.toString() == "Y") " CYCLE" else " NOCYCLE")
                    },
                )
            }
    }
}
