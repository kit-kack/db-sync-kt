// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect

import cn.hutool.core.date.DateTime
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.support.GenContext
import com.kit.dbsync.core.gen.result.support.GenParams
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.TableIndex
import org.springframework.util.ObjectUtils
import java.util.*


@Suppress("unused")
class MySqlDialect : Dialect {
    /**
     * 处理SQL关键字
     */
    override fun translateIfIsKeyword(mayBeKeywordWord: String) = "`${mayBeKeywordWord}`"

    /**
     * 处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(value: Any,columnType: TableColumnType,context: GenContext): String {
        if(value is Number){
            return value.toString()
        }
        if(value is Boolean){
            return if(value){
                "1"
            }else{
                "0"
            }
        }
        if(value is ByteArray){
            return  "0x" + value.joinToString("") { "%02X".format(it) }
        }
        if(value is Date && "year".equals(columnType.name,true)){
            return "'${DateTime.of(value).year()}'"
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
     * 生成ddl语句
     * @param sqlType sql类型
     * @param params 参数
     */
    override fun genDdlSql(
        sqlType: SqlType<*>,
        context: GenContext,
        params: GenParams
    ): String {

       val style = context.style
       val transformIfIsKeyword = context.transformIfIsKeyword
        val prefix = "${style("alter table")} ${context.transformedTableName}"
        return when(sqlType){
            SqlType.DROP_COLUMN -> "$prefix ${style("drop column")} ${transformIfIsKeyword(params.getChangedItem(sqlType).columnName)};"
            SqlType.MODIFY_TABLE_COMMENT -> {
                val tableComment = this.translateEscapeCharsWhenStorage(params.getChangedItem(sqlType), TableColumnType.TEXT_TYPE,context)
                "$prefix ${style("comment")} $tableComment;"
            }
            SqlType.MODIFY_COLUMN,SqlType.ADD_COLUMN -> {
                val column = params.getChangedItem(sqlType)
                val columnComment = this.translateEscapeCharsWhenStorage(column.remarks ?: "",TableColumnType.TEXT_TYPE,context)
                "$prefix ${style(if(sqlType == SqlType.MODIFY_COLUMN) "modify" else "add")} ${transformIfIsKeyword(column.columnName)} ${column.columnType.getSafeHumanReadableType()} comment $columnComment;"
            }
            SqlType.DROP_INDEX -> {
                val index = params.getChangedItem(sqlType)
                if(index.isType(IndexType.PRIMARY)){
                    return "$prefix ${style("drop primary key")};"
                }
                "${style("drop index")} ${transformIfIsKeyword(index.indexName)} ${style("on")} ${context.transformedTableName};"
            }
            SqlType.ADD_INDEX -> {
                val index = params.getChangedItem(sqlType)
                index.checkSupport(listOf(TableIndex.TABLE_INDEX_HAS_EXPRESSION, TableIndex.TABLE_INDEX_MYSQL_IS_PREFIX),"mysql")
                val bracketContent = index.columnOrElList.joinToString(", ")
                if(index.isType(IndexType.PRIMARY)){
                    return "$prefix ${style("add primary key")} ($bracketContent);"
                }
                val keyword = if(index.type.isKeyword) " "+style(index.type.keyword.lowercase()) else ""
                val suffix =  if(index.isType(IndexType.HASH)) " "+style("using hash") else ""
                "${style("create")}${keyword} ${style("index")} ${transformIfIsKeyword(index.indexName)} ${style("on")} ${context.transformedTableName} ($bracketContent)${suffix};"
            }
            else -> error("not support sqlType: $sqlType")
        }
    }

    /**
     * 查询索引
     */
    override fun queryIndex(
        sqlTemplate: SqlTemplate,
        table: Table,
        schemaName: String?,
        env: Env
    ): List<TableIndex> {
        val sql = """
            show index from [[${table.tableName}]]
        """.trimIndent()
        val list = sqlTemplate.querySql(env,sql)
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
                val indexType =  resolveIndexType(first)
                val sameIndexList = group.value

                var hasExpression = false
                var hasPrefixIndex = false
                val columnOrElList = group.value.sortedBy { it["seq_in_index"].toString() }
                    .map {
                        val prefix = if(!ObjectUtils.isEmpty(it["expression"])){
                            hasExpression = true
                            it["expression"]
                        }else{
                            it["column_name"]
                        }
                        val subpart = if(!ObjectUtils.isEmpty(it["sub_part"])) {
                            hasPrefixIndex = true
                            "(${it["sub_part"]})"
                        } else ""
                        "${prefix}${subpart}${if(it["collation"] == "D" ) " DESC" else ""}"
                    }

                TableIndex(
                    indexName = indexName,
                    type = indexType,
                    columnOrElList =  columnOrElList,
                    remarks = sameIndexList.first()["index_comment"].toString(),
                ).also {
                    if(hasExpression){
                        it.attrs[TableIndex.TABLE_INDEX_HAS_EXPRESSION] = true
                    }

                    if(hasPrefixIndex){
                        it.attrs[TableIndex.TABLE_INDEX_MYSQL_IS_PREFIX] = true
                    }
                }
            }
    }


    /**
     * 解析索引类型
     */
    private fun resolveIndexType(item: Map<String,Any?>): IndexType{
        if("PRIMARY" == item["key_name"]){
            return IndexType.PRIMARY
        }
        return when(item["index_type"]){
            "HASH" -> IndexType.HASH
            "FULLTEXT" -> IndexType.MYSQL_FULLTEXT
            "RTREE" -> IndexType.MYSQL_SPATIAL
            else -> if(item["non_unique"].toString() == "0") IndexType.UNIQUE else IndexType.NORMAL
        }
    }
}
