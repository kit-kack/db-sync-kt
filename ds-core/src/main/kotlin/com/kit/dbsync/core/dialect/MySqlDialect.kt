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
            .map {
                val indexName = it.key
                val indexType =  resolveIndexType(it.value.first())
                val sameIndexList = it.value
                TableIndex(
                    indexName = indexName,
                    type = indexType,
                    columnOrElList =  resolveColumnOrElList(sameIndexList,indexType),
                    filterCondition = sameIndexList.first()["index_comment"].toString(),
                    remarks = sameIndexList.first()["index_comment"].toString(),
                )
            }
    }


    /**
     * 解析索引类型
     */
    private fun resolveIndexType(item: Map<String,Any?>): IndexType{
        if("PRIMARY" == item["key_name"]){
            return IndexType.PRIMARY
        }
        if(!ObjectUtils.isEmpty(item["expression"])){
            return IndexType.FUNCTION
        }
        if(!ObjectUtils.isEmpty(item["sub_part"])){
            return IndexType.MYSQL_PREFIX
        }


        return when(item["index_type"]){
            "HASH" -> IndexType.HASH
            "FULLTEXT" -> IndexType.MYSQL_FULLTEXT
            "RTREE" -> IndexType.MYSQL_SPATIAL
            else -> if(item["non_unique"].toString() == "0") IndexType.UNIQUE else IndexType.NORMAL
        }
    }

    /**
     * 解析索引字段列表
     */
    private fun resolveColumnOrElList(itemList: List<Map<String,Any?>>,indexType: IndexType): List<String>{
        if(indexType == IndexType.FUNCTION){
            return listOf("${itemList[0]["expression"]}")
        }
        if(indexType == IndexType.MYSQL_PREFIX){
            return listOf("${itemList[0]["column_name"]}(${itemList[0]["sub_part"]})")
        }
        return itemList.sortedBy { it["seq_in_index"].toString() }
            .map {
                "${it["column_name"]}${if(it["collation"] == "D" ) " DESC" else ""}"
            }
    }
}
