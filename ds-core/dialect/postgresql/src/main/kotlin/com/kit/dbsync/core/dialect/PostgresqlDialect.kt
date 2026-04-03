// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.core.dialect.postgresql.*
import com.kit.dbsync.core.model.*
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.builder.SqlBuilder
import com.kit.dbsync.core.result.support.GenContext
import com.kit.dbsync.core.result.support.GenParams
import com.kit.dbsync.core.utils.Option
import com.kit.dbsync.core.utils.Some
import com.kit.dbsync.core.utils.asTrue
import com.kit.dbsync.core.utils.toHexStringFast
import org.springframework.util.ObjectUtils


@Suppress("SqlDialectInspection")
open class PostgresqlDialect : Dialect {
    /**
     * SQL关键字转义符号
     */
    override val keywordQuote = '"' to '"'


    /**
     * 保存到本地文件内容时处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(value: Any, columnType: TableColumnType, context: GenContext): String {
        if (value is Number) {
            return value.toString()
        }
        if (value is Boolean) {
            return context.style(if (value) "true" else "false")
        }
        if (value is ByteArray) {
            return "'\\x${value.toHexStringFast(context.sqlOutputStyle)}'"
        }

        val valueStr = value.toString()
        val isNeedEPrefix = valueStr.contains("[\r\n]".toRegex())
        val str = valueStr.replace(
            "[\r\n'\\\\]".toRegex()
        ) {
            when (it.value) {
                "\r" -> "\\r"
                "\n" -> "\\n"
                "\\" -> if (isNeedEPrefix) "\\\\" else "\\"
                "'" -> "''"
                else -> it.value
            }
        }

        if (isNeedEPrefix) {
            return "${context.style("e")}'${str}'"
        }
        return "'${str}'"
    }

    /**
     * 生成sql语句
     * @param sqlType sql类型
     * @param params 参数
     */
    override fun genSql(
        sqlType: SqlType<*>,
        sqlGenerator: SqlGenerator,
        params: GenParams
    ): Option<SqlBuilder> {
        return when (sqlType) {
            SqlType.ADD_COLUMN -> PgColumnAddSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_COLUMN -> PgColumnModifySqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.ADD_INDEX -> PgIndexCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.DROP_INDEX -> PgIndexDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_TABLE_COMMENT -> PgTableCommentModifySqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.CREATE_TABLE -> PgTableCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            else -> return super.genSql(sqlType, sqlGenerator, params)
        }.let { Some(it) }
    }

    /**
     * 查询索引
     */
    override fun queryIndex(
        sqlQuery: SqlQuery,
        table: Table,
    ): List<TableIndex> {

        val sql = """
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
                    n.nspname = '${table.schemaName ?: "public"}' -- schema
                    AND t.relname = '${table.tableName}' -- 表名
                    ORDER BY n.nspname, t.relname, i.relname, k;
        """.trimIndent()

        val list = sqlQuery.query(sql)
        return list.groupBy { it["index_name"].toString() }.map { group ->
            val indexName = group.key
            val first = group.value.first()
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
                QuoteStr.newQuoteStr("${prefix}${opsclass}${order}", this)

            }
            TableIndex(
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
                        this
                    )
                }
                if (!ObjectUtils.isEmpty(first["index_predicate"])) {
                    it.attrs[TableIndex.COMMON_FILTER_CONDITION] = QuoteStr.newQuoteStr(
                        PgExplicitTypeRemover.removeExplicitType(first["index_predicate"].toString()),
                        this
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

    /**
     * 查询表字段
     */
    override fun queryColumns(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableColumn> {
        val schema = tableNameSpace.schemaName ?: "public"
        val sql = """
            SELECT
                c.column_name,
                c.data_type,
                c.character_maximum_length,
                c.numeric_precision,
                c.numeric_scale,
                c.is_nullable,
                c.column_default,
                pg_catalog.col_description(pgc.oid, a.attnum) as comment,
                a.attgenerated as generated_type,
                pg_get_expr(ad.adbin, ad.adrelid) as generation_expr
            FROM information_schema.columns c
            JOIN pg_catalog.pg_class pgc ON pgc.relname = c.table_name
            JOIN pg_catalog.pg_attribute a ON a.attrelid = pgc.oid AND a.attname = c.column_name
            LEFT JOIN pg_attrdef ad ON ad.adrelid = pgc.oid AND ad.adnum = a.attnum
            WHERE c.table_schema = '$schema'
              AND c.table_name = '${tableNameSpace.tableName}'
            ORDER BY c.ordinal_position
        """.trimIndent()

        val list = sqlQuery.query(sql)
        return list.map { row ->
            val dataType = MapUtil.getStr(row, "data_type")
            val columnType = TableColumnType(
                name = dataType,
                columnSize = MapUtil.getInt(row, "character_maximum_length", -1)
                    .takeIf { it != -1 } ?: MapUtil.getInt(row, "numeric_precision", -1),
                scale = MapUtil.getInt(row, "numeric_scale", -1),
                charOctetLength = -1
            )

            // 检查是否为 serial 类型
            val isSerial = dataType.contains("serial", ignoreCase = true)
            val defaultEl = if (isSerial) {
                // serial字段不需要设置默认值
                null
            } else {
                MapUtil.getStr(row, "column_default")?.let {
                    if (it.isEmpty()) null else PgExplicitTypeRemover.removeExplicitType(it)
                }?.takeIf { it.isNotEmpty() && it != "null" }
            }

            // 解析生成列类型 (PostgreSQL 12+ 支持 STORED 生成列, 's' 表示 STORED)
            val generatedType = when (MapUtil.getStr(row, "generated_type")) {
                "s" -> GeneratedColumnType.STORED
                else -> GeneratedColumnType.NONE
            }

            // 获取生成列表达式
            val expr = MapUtil.getStr(row, "generation_expr")?.let {
                if (it.isEmpty() || it == "null") null else it
            }?.let { QuoteStr.newQuoteStr(it, this) }

            TableColumn(
                columnName = MapUtil.getStr(row, "column_name"),
                columnType = columnType,
                nonNull = MapUtil.getStr(row, "is_nullable") == "NO",
                defaultEl = defaultEl,
                remarks = MapUtil.getStr(row, "comment"),
                expr = expr,
                isAutoIncrement = isSerial,
                generatedColumnType = generatedType
            )
        }
    }
}