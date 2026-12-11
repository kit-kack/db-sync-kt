package com.kit.dbsync.core.dialect.postgresql.cmd

import com.kit.dbsync.core.model.DbSequence
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.SCHEMA_PARAM
import com.kit.dbsync.core.query.TableNameSpace
import java.math.BigDecimal

/**
 * 目录中的数值列可能是 BigDecimal，统一按普通十进制输出，避免科学计数法进入 SQL
 */
private fun number(value: Any?): String {
    return (value as? BigDecimal)?.toPlainString() ?: value.toString()
}


private const val PG_HAS_PG_SEQUENCES_SQL = """
    SELECT to_regclass('pg_catalog.pg_sequences') IS NOT NULL AS has_pg_sequences
"""

private const val PG_QUERY_SEQUENCE_SQL = """
    SELECT sq.sequencename AS sequence_name,
           sq.data_type AS data_type,
           sq.start_value AS start_value,
           sq.min_value AS min_value,
           sq.max_value AS max_value,
           sq.increment_by AS increment_by,
           sq.cycle AS cycle,
           sq.cache_size AS cache_size,
           obj_description(c.oid, 'pg_class') AS sequence_comment
    FROM pg_sequences sq
             JOIN pg_class c ON c.relkind = 'S' AND c.relname = sq.sequencename
             JOIN pg_namespace n ON n.oid = c.relnamespace AND n.nspname = sq.schemaname
    WHERE sq.schemaname = :${SCHEMA_PARAM}
      AND NOT EXISTS (
          SELECT 1 FROM pg_depend d
          WHERE d.classid = 'pg_class'::regclass AND d.objid = c.oid AND d.deptype = 'a'
      )
    ORDER BY sq.sequencename
"""

/**
 * 查询独立序列（pg_sequences，PostgreSQL 10+，低版本返回空列表）。
 * serial / identity 列附带的序列已由列定义隐含创建，这里通过 pg_depend deptype = 'a' 排除，避免重复生成。
 * PostgreSQL 不保存原始 CREATE SEQUENCE 文本，这里按目录属性重建语句。
 */
class PgQuerySequenceCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbSequence>> {
    override fun execute(): List<DbSequence> {
        val hasPgSequences = sqlQuery.query(PG_HAS_PG_SEQUENCES_SQL).firstOrNull()
            ?.get("has_pg_sequences")?.toString() == "true"
        if (!hasPgSequences) {
            return emptyList()
        }
        return sqlQuery.query(PG_QUERY_SEQUENCE_SQL, tableNameSpace.toMap()).map { row ->
            val name = row["sequence_name"].toString()
            val cycle = row["cycle"]?.toString() == "true"
            DbSequence(
                name = name,
                source = buildString {
                    append("CREATE SEQUENCE ").append(name)
                    append(" AS ").append(row["data_type"])
                    append(" START WITH ").append(number(row["start_value"]))
                    append(" INCREMENT BY ").append(number(row["increment_by"]))
                    append(" MINVALUE ").append(number(row["min_value"]))
                    append(" MAXVALUE ").append(number(row["max_value"]))
                    append(" CACHE ").append(number(row["cache_size"]))
                    append(if (cycle) " CYCLE" else " NO CYCLE")
                },
                comment = row["sequence_comment"]?.toString()?.takeIf { it.isNotBlank() },
            )
        }
    }
}
