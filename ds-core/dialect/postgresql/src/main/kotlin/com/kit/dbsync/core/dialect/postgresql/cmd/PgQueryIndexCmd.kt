// Created by kitkack on 2026/6/21.
package com.kit.dbsync.core.dialect.postgresql.cmd

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.dialect.postgresql.utils.PgExplicitTypeRemover
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.query.*
import com.kit.dbsync.core.utils.asTrue
import org.springframework.util.ObjectUtils


private const val PG_QUERY_INDEX_SQL = """
        SELECT
        n.nspname AS schema_name,           -- 模式名 (Schema)
        t.relname AS table_name,            -- 表名
        i.relname AS index_name,            -- 索引名
        upper(am.amname) AS index_type,     -- 索引类型 (BTREE, GIN, GIST, etc.)
        ix.indisunique AS is_unique,        -- 是否唯一索引
        ix.indisprimary AS is_primary,      -- 是否主键
        pg_get_indexdef(ix.indexrelid, k + 1, true) as index_column,  -- 索引列/表达式
        CASE WHEN (ix.indoption[k] & 1) = 1 THEN 'D' ELSE 'A' END as index_order, -- 索引列顺序 (A: ASC, D: DESC)
        ix.indkey[k] = 0                                          AS is_expression, -- 是否索引列是表达式
        case when opc.opcdefault = false then opc.opcname end     as opclass_name,  -- 索引列的比较类
        -- 索引存储参数 (WITH 部分，如 fillfactor)
        array_to_string(i.reloptions, ', ')                       AS index_options,
        -- 部分索引的条件表达式 (WHERE 部分)
        pg_get_expr(ix.indpred, ix.indrelid)                      AS index_predicate,
        -- 完整的创建语句 (作为参考)
        pg_get_indexdef(i.oid)                                    AS index_definition
    FROM pg_index ix
             JOIN pg_class i ON ix.indexrelid = i.oid
             JOIN pg_class t ON ix.indrelid = t.oid
             JOIN pg_namespace n ON i.relnamespace = n.oid
             JOIN pg_am am ON i.relam = am.oid
             JOIN generate_subscripts(ix.indkey, 1) as k ON TRUE
             LEFT JOIN pg_tablespace spc ON i.reltablespace = spc.oid
             LEFT JOIN pg_opclass opc ON opc.oid = ix.indclass[k]
    WHERE
        n.nspname = :${SCHEMA_PARAM} -- schema
        AND t.relname IN :${TABLE_LIST_PARAM} -- 表名
    ORDER BY n.nspname, t.relname, i.relname, k;
"""

class PgQueryIndexCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace,
    private val dialect: Dialect
) : Cmd<List<TableIndex>> {

    override fun execute(): List<TableIndex> {

        val list = sqlQuery.query(
            PG_QUERY_INDEX_SQL, mapOf(
                SCHEMA_PARAM to (tableNameSpace.schemaName ?: "public"),
                TABLE_LIST_PARAM to tableNameSpace.tableNameList
            )
        )
        return list.groupBy { it["table_name"].toString() + "###" + it["index_name"].toString() }
            .map { group ->
                val first = group.value.first()
                val tableName = first["table_name"].toString()
                val indexName = first["index_name"].toString()
                val indexType = resolveIndexType(first)

                var hasExpression = false
                var hasOps = false
                val columnOrElList = group.value.map {
                    if (it["is_expression"].asTrue()) {
                        hasExpression = true
                    }
                    val prefix = PgExplicitTypeRemover.removeExplicitType(it["index_column"].toString())
                    val opsclass = if (!ObjectUtils.isEmpty(it["opclass_name"])) {
                        hasOps = true
                        " ${it["opclass_name"]}"
                    } else {
                        ""
                    }
                    val order = if (it["index_order"] == "D") {
                        " DESC"
                    } else {
                        ""
                    }
                    QuoteStr.newQuoteStr("${prefix}${opsclass}${order}", dialect)

                }
                TableIndex(
                    tableName = tableName,
                    indexName = indexName,
                    type = indexType,
                    columnOrElList = columnOrElList,
                ).also {
                    if (hasExpression) {
                        it.attrs[TableIndex.COMMON_HAS_EXPRESSION] = true
                    }
                    if (hasOps) {
                        it.attrs[TableIndex.PG_HAS_OPS] = true
                    }
                    if (!ObjectUtils.isEmpty(first["index_options"])) {
                        it.attrs[TableIndex.PG_WITH_PARAMS] = QuoteStr.newQuoteStr(
                            PgExplicitTypeRemover.removeExplicitType(first["index_options"].toString()),
                            dialect
                        )
                    }
                    if (!ObjectUtils.isEmpty(first["index_predicate"])) {
                        it.attrs[TableIndex.COMMON_FILTER_CONDITION] = QuoteStr.newQuoteStr(
                            PgExplicitTypeRemover.removeExplicitType(first["index_predicate"].toString()),
                            dialect
                        )
                    }
                }
            }
    }

    /**
     * 解析索引类型
     */
    private fun resolveIndexType(item: Map<String, Any?>): IndexType {
        if (item["is_primary"].asTrue()) {
            return IndexType.PRIMARY
        }
        return when (val str = item["index_type"]) {
            "HASH" -> IndexType.HASH
            "BTREE" -> if (item["indisunique"].asTrue()) IndexType.UNIQUE else IndexType.NORMAL
            else -> IndexType(keyword = str as String, supportDialect = listOf(DialectConstants.POSTGRESQL))
        }
    }
}
