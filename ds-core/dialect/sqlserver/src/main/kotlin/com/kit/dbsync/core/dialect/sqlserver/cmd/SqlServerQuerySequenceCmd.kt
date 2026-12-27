package com.kit.dbsync.core.dialect.sqlserver.cmd

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.DbSequence
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.utils.asTrue

private const val SQLSERVER_QUERY_SEQUENCE_SQL = """
    SELECT sq.name AS sequence_name,
           TYPE_NAME(sq.system_type_id) AS data_type,
           sq.precision,
           sq.scale,
           CAST(sq.start_value AS nvarchar(100)) AS start_value,
           CAST(sq.increment AS nvarchar(100)) AS increment_value,
           CAST(sq.minimum_value AS nvarchar(100)) AS minimum_value,
           CAST(sq.maximum_value AS nvarchar(100)) AS maximum_value,
           sq.is_cycling,
           sq.is_cached,
           sq.cache_size,
           CAST(ep.value AS nvarchar(max)) AS sequence_comment
    FROM sys.sequences sq
    JOIN sys.schemas s ON s.schema_id = sq.schema_id
    LEFT JOIN sys.extended_properties ep
           ON ep.class = 1
          AND ep.major_id = sq.object_id
          AND ep.minor_id = 0
          AND ep.name = N'MS_Description'
    WHERE sq.is_ms_shipped = 0
      AND s.name = :schema
    ORDER BY sq.name
"""

/**
 * 查询独立序列（SQL Server 2012+），按 sys.sequences 属性重建 CREATE SEQUENCE 语句。
 */
class SqlServerQuerySequenceCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbSequence>> {
    override fun execute(): List<DbSequence> {
        return sqlQuery.query(SQLSERVER_QUERY_SEQUENCE_SQL, SqlServerUtils.tableQueryParams(tableNameSpace)).map { row ->
            val name = row["sequence_name"].toString()
            val dataType = row["data_type"].toString().lowercase()
            val precision = MapUtil.getInt(row, "precision", 0)
            val scale = MapUtil.getInt(row, "scale", 0)
            val typeText = if (dataType == "decimal" || dataType == "numeric") {
                "$dataType($precision, $scale)"
            } else {
                dataType
            }
            val isCached = row["is_cached"].asTrue()
            val cacheSize = row["cache_size"]?.toString()
            val source = buildString {
                append("CREATE SEQUENCE ").append(SqlServerUtils.quoteIdentifier(name))
                append(" AS ").append(typeText)
                append(" START WITH ").append(row["start_value"])
                append(" INCREMENT BY ").append(row["increment_value"])
                append(" MINVALUE ").append(row["minimum_value"])
                append(" MAXVALUE ").append(row["maximum_value"])
                append(if (row["is_cycling"].asTrue()) " CYCLE" else " NO CYCLE")
                if (isCached) {
                    append(" CACHE")
                    if (!cacheSize.isNullOrBlank()) {
                        append(' ').append(cacheSize)
                    }
                } else {
                    append(" NO CACHE")
                }
            }
            DbSequence(
                name = name,
                source = source,
                comment = row["sequence_comment"]?.toString()?.takeIf { it.isNotBlank() },
            )
        }
    }
}
