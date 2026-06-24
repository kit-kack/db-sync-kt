package com.kit.dbsync.core.dialect.mysql.cmd

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import org.springframework.util.ObjectUtils
import org.springframework.util.StringUtils


class MysqlQueryIndexCmd(
    private val sqlQuery: SqlQuery,
    private val table: Table,
    private val dialect: Dialect
) : Cmd<List<TableIndex>> {
    override fun execute(): List<TableIndex> {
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
                        QuoteStr.newQuoteStr(
                            "${prefix}${subpart}${if (it["collation"] == "D") " DESC" else ""}",
                            dialect
                        )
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
}