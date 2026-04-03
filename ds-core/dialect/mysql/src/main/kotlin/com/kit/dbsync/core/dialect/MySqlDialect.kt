// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect

import cn.hutool.core.date.DateTime
import cn.hutool.core.map.MapUtil
import com.kit.dbsync.core.dialect.mysql.*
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
import com.kit.dbsync.core.utils.toHexStringFast
import org.springframework.util.ObjectUtils
import org.springframework.util.StringUtils
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

//private const val DATE_FORMAT_PATTERN_FOR_SQL = "%Y-%m-%d %H:%i:%s"
private const val DATE_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss"

//private const val TIMESTAMP_FORMAT_PATTERN_FOR_SQL = "%Y-%m-%d %H:%i:%s"
private const val TIMESTAMP_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss"


@Suppress("SqlDialectInspection")
class MySqlDialect : Dialect {
    /**
     * SQL关键字转义符号
     */
    override val keywordQuote = '`' to '`'

    /**
     * 处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(value: Any, columnType: TableColumnType, context: GenContext): String {
        if (value is Number) {
            return value.toString()
        }
        if (value is Boolean) {
            return if (value) "1" else "0"
        }
        if (value is ByteArray) {
            return "0x" + value.toHexStringFast(context.sqlOutputStyle)
        }
        if (value is Date) {
            if ("year".equals(columnType.name, true)) {
                return "'${DateTime.of(value).year()}'"
            }
            if ("date".equals(columnType.name, true)) {
                val dateStr = DateTime.of(value).toString(DATE_FORMAT_PATTERN_FOR_JAVA)
                return "'$dateStr'"
            }
            if (columnType.name.contains("timestamp", true) || columnType.name.contains("datetime", true)) {
                val timestampFormatForJava = genTimestampFormatByScale(columnType.scale)
                val timestampStr = DateTimeFormatter.ofPattern(timestampFormatForJava)
                    .format(LocalDateTime.ofInstant(value.toInstant(), ZoneId.systemDefault()))
                return "'$timestampStr'"
            }
        } else if (value is LocalDateTime) {
            if (columnType.name.contains("timestamp", true) || columnType.name.contains("datetime", true)) {
                val timestampFormatForJava = genTimestampFormatByScale(columnType.scale)
                val timestampStr = DateTimeFormatter.ofPattern(timestampFormatForJava)
                    .format(value)
                return "'$timestampStr'"
            }
        }

        val valueStr = value.toString()

        val str = valueStr.replace(
            "[\r\n'\\\\]".toRegex()
        ) {
            when (it.value) {
                "\r" -> "\\r"
                "\n" -> "\\n"
                "\\" -> "\\\\"
                "'" -> "''"
                else -> it.value
            }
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
            SqlType.ADD_COLUMN -> MysqlColumnAddSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_COLUMN -> MysqlColumnModifySqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.ADD_INDEX -> MysqlIndexCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.DROP_INDEX -> MysqlIndexDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_TABLE_COMMENT -> MysqlTableCommentModifySqlBuilder(
                sqlGenerator,
                params.getChangedItem(sqlType)
            )

            SqlType.CREATE_TABLE -> MysqlTableCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            else -> return super.genSql(sqlType, sqlGenerator, params)
        }.let { Some(it) }
    }

    private fun genTimestampFormatByScale(scale: Int): String {
        if (scale <= 0) {
            return TIMESTAMP_FORMAT_PATTERN_FOR_JAVA
        }
        return (TIMESTAMP_FORMAT_PATTERN_FOR_JAVA + "." + "S".repeat(scale))
    }

    /**
     * 查询索引
     */
    override fun queryIndex(
        sqlQuery: SqlQuery,
        table: Table
    ): List<TableIndex> {
        val sql = """
            show index from ${table.tableName}
        """.trimIndent()
        val list = sqlQuery.query(sql)
        // mysql返回结果
        // non_unique: 0-唯一索引，1-普通索引
        // key_name: 索引名称
        // seq_in_index: 索引字段顺序
        // column_name: 索引字段名称
        // collation: 索引字段排序规则 A-ASC D-DESC <null>-无
        // sub_part: 索引字段长度，表明为前缀索引
        // index_type: 索引类型 BTREE-普通索引 HASH-哈希索引(MEMORY引擎支持) FULLTEXT-全文索引  RTREE-空间索引
        // index_comment: 索引注释
        // expression: 索引字段表达式,表明为函数索引
        return list.groupBy { it["key_name"].toString() }
            .map { group ->
                val indexName = group.key
                val first = group.value.first()
                val indexType = resolveIndexType(first)
                val sameIndexList = group.value

                var hasExpression = false
                var hasPrefixIndex = false
                val columnOrElList = group.value.sortedBy { it["seq_in_index"].toString() }
                    .map {
                        val prefix = if (!ObjectUtils.isEmpty(it["expression"])) {
                            hasExpression = true
                            it["expression"]
                        } else {
                            it["column_name"]
                        }
                        val subpart = if (!ObjectUtils.isEmpty(it["sub_part"])) {
                            hasPrefixIndex = true
                            "(${it["sub_part"]})"
                        } else ""
                        QuoteStr.newQuoteStr("${prefix}${subpart}${if (it["collation"] == "D") " DESC" else ""}", this)
                    }

                TableIndex(
                    indexName = indexName,
                    type = indexType,
                    columnOrElList = columnOrElList,
                ).also {
                    if (hasExpression) {
                        it.attrs[TableIndex.COMMON_HAS_EXPRESSION] = true
                    }

                    if (hasPrefixIndex) {
                        it.attrs[TableIndex.MYSQL_IS_PREFIX] = true
                    }
                    val comment = sameIndexList.first()["index_comment"]?.toString()
                    if (StringUtils.hasLength(comment)) {
                        it.attrs[TableIndex.COMMON_REMARKS] = comment!!
                    }
                }
            }
    }


    /**
     * 解析索引类型
     */
    private fun resolveIndexType(item: Map<String, Any?>): IndexType {
        if ("PRIMARY" == item["key_name"]) {
            return IndexType.PRIMARY
        }
        return when (val str = item["index_type"]) {
            "HASH" -> IndexType.HASH
            "BTREE" -> if (item["non_unique"].toString() == "0") IndexType.UNIQUE else IndexType.NORMAL
            else -> IndexType(str.toString(), isKeyword = true, supportDialect = listOf(DialectConstants.MYSQL))
        }
    }

    /**
     * 查询表字段
     */
    override fun queryColumns(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableColumn> {
        val sql = """
            select
                column_name,
                column_default,
                is_nullable,
                data_type,
                character_maximum_length,
                character_octet_length,
                numeric_precision,
                numeric_scale,
                datetime_precision,
                extra,
                column_comment,
                generation_expression
            from information_schema.columns
            where table_schema = database()
              and table_name = '${tableNameSpace.tableName}'
            order by ordinal_position
        """.trimIndent()

        val list = sqlQuery.query(sql)
        return list.map { row ->
            val columnType = TableColumnType(
                name = MapUtil.getStr(row, "data_type"),
                columnSize = MapUtil.getInt(row, "character_maximum_length", null) ?: MapUtil.getInt(
                    row,
                    "numeric_precision",
                    -1
                ),
                scale = MapUtil.getInt(row, "numeric_scale", null) ?: MapUtil.getInt(row, "datetime_precision", -1),
                charOctetLength = MapUtil.getInt(row, "character_octet_length", -1)
            )

            // 处理 extra 字段（如 auto_increment）
            val extra = MapUtil.getStr(row, "extra")
            val isAutoIncrement = extra?.contains("auto_increment", ignoreCase = true) ?: false

            // 解析生成列类型
            val generatedColumnType = when {
                extra?.contains("VIRTUAL GENERATED", ignoreCase = true) == true -> GeneratedColumnType.VIRTUAL
                extra?.contains("STORED GENERATED", ignoreCase = true) == true -> GeneratedColumnType.STORED
                else -> GeneratedColumnType.NONE
            }

            val expr = MapUtil.getStr(row, "generation_expression")
                ?.takeIf { it != "null" && it.isNotEmpty() }
                ?.let { MySqlExplicitInfoRemover.removeExplicitType(it) }

            TableColumn(
                columnName = MapUtil.getStr(row, "column_name"),
                columnType = columnType,
                nonNull = MapUtil.getStr(row, "is_nullable") == "NO",
                defaultEl = MapUtil.getStr(row, "column_default")?.takeIf { it != "null" && it.isNotEmpty() },
                remarks = MapUtil.getStr(row, "column_comment")?.takeIf { it != "null" },
                expr = expr?.let { QuoteStr.newQuoteStr(it, this) },
                isAutoIncrement = isAutoIncrement,
                generatedColumnType = generatedColumnType
            )

        }
    }
}