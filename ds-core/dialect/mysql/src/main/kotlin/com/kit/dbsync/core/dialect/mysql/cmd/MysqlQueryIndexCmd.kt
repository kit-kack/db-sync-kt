package com.kit.dbsync.core.dialect.mysql.cmd

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace
import org.springframework.util.ObjectUtils
import org.springframework.util.StringUtils


private const val MYSQL_QUERY_INDEX_SQL = """
    SELECT TABLE_NAME,
           INDEX_NAME,
           NON_UNIQUE,
           SEQ_IN_INDEX,
           COLUMN_NAME,
           COLLATION,
           SUB_PART,
           INDEX_TYPE,
           INDEX_COMMENT,
           EXPRESSION
    FROM information_schema.statistics
    WHERE TABLE_SCHEMA = database() AND TABLE_NAME IN (:${TABLE_LIST_PARAM})
    ORDER BY table_name, index_name, seq_in_index
"""

private const val MYSQL_QUERY_INDEX_WITHOUT_EXPRESSION_SQL = """
    SELECT TABLE_NAME,
           INDEX_NAME,
           NON_UNIQUE,
           SEQ_IN_INDEX,
           COLUMN_NAME,
           COLLATION,
           SUB_PART,
           INDEX_TYPE,
           INDEX_COMMENT
    FROM information_schema.statistics
    WHERE TABLE_SCHEMA = database() AND TABLE_NAME IN (:${TABLE_LIST_PARAM})
    ORDER BY table_name, index_name, seq_in_index
"""

class MysqlQueryIndexCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace,
    private val dialect: Dialect,
    private val selectExpression: Boolean = true,
) : Cmd<List<TableIndex>> {
    override fun execute(): List<TableIndex> {
        val sql = if (selectExpression) MYSQL_QUERY_INDEX_SQL else MYSQL_QUERY_INDEX_WITHOUT_EXPRESSION_SQL
        val list = sqlQuery.query(sql, tableNameSpace.toMap())
        // mysql返回结果
        // non_unique: 0-唯一索引，1-普通索引
        // index_name: 索引名称
        // seq_in_index: 索引字段顺序
        // column_name: 索引字段名称
        // collation: 索引字段排序规则 A-ASC D-DESC <null>-无
        // sub_part: 索引字段长度，表明为前缀索引
        // index_type: 索引类型 BTREE-普通索引 HASH-哈希索引(MEMORY引擎支持) FULLTEXT-全文索引  RTREE-空间索引
        // index_comment: 索引注释
        // expression: 索引字段表达式,表明为函数索引
        return list.groupBy { it["table_name"].toString() + "###" + it["index_name"].toString() }
            .map { group ->

                val first = group.value.first()
                val tableName = first["table_name"].toString()
                val indexName = first["index_name"].toString()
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
                        QuoteStr.newQuoteStr(
                            "${prefix}${subpart}${if (it["collation"] == "D") " DESC" else ""}",
                            dialect
                        )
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
        if ("PRIMARY" == item["index_name"]) {
            return IndexType.PRIMARY
        }
        return when (val str = item["index_type"]) {
            "HASH" -> IndexType.HASH
            "BTREE" -> if (item["non_unique"].toString() == "0") IndexType.UNIQUE else IndexType.NORMAL
            else -> IndexType(str.toString(), isKeyword = true, supportDialect = listOf(DialectConstants.MYSQL))
        }
    }
}
