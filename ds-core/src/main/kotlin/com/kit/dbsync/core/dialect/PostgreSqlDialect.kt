// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect

import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.support.GenContext
import com.kit.dbsync.core.gen.result.support.GenParams
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.TableIndex
import com.kit.kitool.common.syntax.SyntaxTokenizer
import org.springframework.util.ObjectUtils
import java.io.IOException
import java.io.StringReader

@Suppress("unused")
open class PostgreSqlDialect : Dialect{
    /**
     * 处理SQL关键字
     */
    override fun translateIfIsKeyword(mayBeKeywordWord: String) = "\"${mayBeKeywordWord}\""

    /**
     * 保存到本地文件内容时处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(value: Any,columnType: TableColumnType,context: GenContext): String {
        if(value is Number){
            return value.toString()
        }
        if(value is Boolean){
            return if(value) "true" else "false"
        }
        if(value is ByteArray){
            return "'\\x${value.joinToString("") { "%02X".format(it) }}'"
        }

        val valueStr = value.toString()
        val isNeedEPrefix = valueStr.contains("[\r\n]".toRegex())
        val str = valueStr.replace(
            "[\r\n'\\\\]".toRegex()
        ) {
            when (it.value) {
                "\r" -> "\\r"
                "\n" -> "\\n"
                "\\" -> if(isNeedEPrefix) "\\\\" else "\\"
                "'" -> "''"
                else -> it.value
            }
        }

        if(isNeedEPrefix){
            return "${context.style("e")}'${str}'"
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
                val tableComment = this.translateEscapeCharsWhenStorage(params.getChangedItem(sqlType),TableColumnType.TEXT_TYPE,context)
                "${style("comment on table")} ${context.transformedTableName} ${style("is")} $tableComment;"
            }
            SqlType.MODIFY_COLUMN -> {
                val column = params.getChangedItem(sqlType)
                val columnComment = this.translateEscapeCharsWhenStorage(column.remarks ?: "",TableColumnType.TEXT_TYPE,context)
                """
                    $prefix ${style("alter column")} ${transformIfIsKeyword(column.columnName)} type ${column.columnType.getSafeHumanReadableType()};
                    ${style("comment on column")} ${context.transformedTableName}.${transformIfIsKeyword(column.columnName)} ${style("is")} $columnComment;
                """.trimIndent()
            }
            SqlType.ADD_COLUMN -> {
                val column = params.getChangedItem(sqlType)
                val columnComment = this.translateEscapeCharsWhenStorage(column.remarks ?: "",TableColumnType.TEXT_TYPE,context)
                """
                    $prefix ${style("add column")} ${transformIfIsKeyword(column.columnName)} ${column.columnType.getSafeHumanReadableType()};
                    ${style("comment on column")} ${context.transformedTableName}.${transformIfIsKeyword(column.columnName)} ${style("is")} $columnComment;
                """.trimIndent()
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
            SELECT
                t.relname AS "Table",
                CASE WHEN ix.indisunique THEN 0 ELSE 1 END AS "Non_unique",
                i.relname AS "Key_name",
                k.n AS "Seq_in_index",
                COALESCE(a.attname, '(expression)') AS "Column_name",
                CASE
                    WHEN am.amname = 'btree' THEN
                        CASE WHEN (ix.indoption[k.n - 1] & 1) = 1 THEN 'D' ELSE 'A' END
                    ELSE NULL
                    END AS "Collation",
                i.reltuples::bigint AS "Cardinality",
                NULL AS "Sub_part",
                NULL AS "Packed",
                CASE WHEN a.attnotnull THEN '' ELSE 'YES' END AS "Null",
                UPPER(am.amname) AS "Index_type",
            
                -- 反显完整的 USING 声明到 Comment 列
                'USING ' || am.amname || ' (' ||
                pg_get_indexdef(i.oid, k.n::int, false) ||
                ')' AS "Comment",
            
                CASE
                    WHEN (ix.indoption[k.n - 1] & 2) = 2 THEN 'NULLS FIRST'
                    ELSE 'NULLS LAST'
                    END AS "Index_comment",
                CASE WHEN ix.indisvalid THEN 'YES' ELSE 'NO' END AS "Visible",
            
                -- 索引定义的表达式（如果是函数索引）
                pg_get_expr(ix.indexprs, ix.indrelid) AS "Expression",
            
                -- 新增列：部分索引的过滤条件 (WHERE 子句内容)
                pg_get_expr(ix.indpred, ix.indrelid) AS "filter_condition"
            
            FROM
                pg_class t
                    JOIN pg_index ix ON t.oid = ix.indrelid
                    JOIN pg_class i ON i.oid = ix.indexrelid
                    JOIN pg_am am ON i.relam = am.oid
                    JOIN pg_namespace ns ON i.relnamespace = ns.oid
                    CROSS JOIN LATERAL unnest(ix.indkey) WITH ORDINALITY AS k(attnum, n)
                    LEFT JOIN pg_attribute a ON a.attnum = k.attnum AND a.attrelid = t.oid
            WHERE
                ns.nspname = '${schemaName ?: "public"}'
              AND t.relname = '${table.tableName}' -- 替换为你的表名
            ORDER BY
                t.relname, i.relname, k.n;
        """.trimIndent()

        val list = sqlTemplate.querySql(env, sql)
        return list.groupBy { it["key_name"].toString() }
            .map {
                val indexName = it.key
                val indexType =  resolveIndexType(it.value,table)
                val sameIndexList = it.value
                TableIndex(
                    indexName = indexName,
                    type = indexType,
                    columnOrElList =  resolveColumnOrElList(sameIndexList,indexType),
                    filterCondition = sameIndexList.first()["filter_condition"].toString(),
                    remarks = null
                )
            }
    }



    /**
     * 解析索引类型
     */
    private fun resolveIndexType(itemList: List<Map<String,Any?>>,table: Table): IndexType{
        val item = itemList.first()
        if(!ObjectUtils.isEmpty(item["expression"])){
            return IndexType.FUNCTION
        }

        return when(val str =  item["index_type"]){
            "HASH" -> IndexType.HASH
            "BTREE" -> if(item["non_unique"].toString() == "0") IndexType.UNIQUE else IndexType.NORMAL
            else -> IndexType(keyword = str as String,supportDialect = listOf("postgresql"))
        }
    }

    /**
     * 解析索引字段列表
     */
    private fun resolveColumnOrElList(itemList: List<Map<String,Any?>>,indexType: IndexType): List<String>{
        val item = itemList.first()
        if(indexType == IndexType.FUNCTION){
            return listOf(PostgreExplicitTypeRemover.removeExplicitType(item["expression"].toString()))
        }
        return itemList.sortedBy { it["seq_in_index"].toString() }
            .map {
                "${it["column_name"]}${if(it["collation"] == "D" ) " DESC" else ""}"
            }
    }
}


/**
 * PG显式类型移除工具类
 */
object PostgreExplicitTypeRemover {
    class ObjectContainer(var property: String,val value: String = "") {
        var children: MutableList<ObjectContainer> = ArrayList<ObjectContainer>()

        companion object {
            val SPACE = ObjectContainer("plain"," ")
        }
    }

    fun removeExplicitType(sql: String): String {
        val tz = SyntaxTokenizer(StringReader(sql))
        var root = ObjectContainer("root")
        resolve(root,-1,tz)
        root = optimize(root)!!
        root.property = "root"
        return format(root)
    }

    private fun format(node: ObjectContainer): String {
        if ("plain" == node.property) {
            return node.value
        }
        // bracket
        val str: String = node.children.joinToString(""){
            this.format(it)
        }
        if ("root" == node.property) {
            return str
        }
        return "($str)"
    }

    private fun optimize(node: ObjectContainer): ObjectContainer? {
        if ("type" == node.property) {
            // 判断结尾是否包含空格
            if (node.value.endsWith(" ")) {
                return ObjectContainer.SPACE
            }
            return null
        }
        if ("bracket" == node.property || "root" == node.property) {
            // 遍历子节点

            val newChildrenList: List<ObjectContainer> = node.children.mapNotNull {
                optimize(it)
            }

            val size = newChildrenList.size
            if (size == 0) {
                // 无子节点的情况下，移除当前节点
                return null
            }
            if (size == 1) {
                val nestedChild: ObjectContainer = newChildrenList.get(0)
                if ("bracket" == nestedChild.property) {
                    // 双层括号，直接使用内部括号
                    return nestedChild
                }
            }
            node.children = newChildrenList.toMutableList()
        }
        return node
    }

    private fun addNewPlainIfNotEmpty(sb: StringBuilder, parent: ObjectContainer){
        if (sb.isNotEmpty()) {
            val plain = ObjectContainer("plain",sb.toString())
            parent.children.add(plain)
            sb.setLength(0)
        }
    }

    @Throws(IOException::class)
    private fun resolve(parent: ObjectContainer, end: Int, tz: SyntaxTokenizer) {
        val sb = StringBuilder()
        while (tz.hasNext()) {
            val ch = tz.next()
            val ph = tz.peek()
            if (ch == end || ch == -1) {
                break
            }
            if (ch == '('.code) {
                addNewPlainIfNotEmpty(sb, parent)
                val bracket = ObjectContainer("bracket")
                resolve(bracket, ')'.code, tz)
                parent.children.add(bracket)
                continue
            }
            if (ch == ':'.code && ph == ':'.code) {
                tz.next()
                addNewPlainIfNotEmpty(sb, parent)
                val type = ObjectContainer("type",resolveTypeCast(tz))
                parent.children.add(type)
                continue
                // resolve type
            }
            sb.append(ch.toChar())
            // plain text
        }
        addNewPlainIfNotEmpty(sb, parent)
    }

    @Throws(IOException::class)
    private fun resolveTypeCast(tz: SyntaxTokenizer): String {
        val sb = StringBuilder()
        var bracket = 0
        while (tz.hasNext()) {
            val ch = tz.next()
            if (ch == -1) {
                break
            }

            if (Character.isLetterOrDigit(ch) || Character.isWhitespace(ch) || ch == ','.code || ch == '.'.code) {
                sb.append(ch.toChar())
                continue
            }
            if (ch == '('.code) {
                bracket++
                sb.append(ch.toChar())
                continue
            }
            if (ch == ')'.code) {
                bracket--
                if (bracket >= 0) {
                    sb.append(ch.toChar())
                    continue
                }
            }
            tz.putBack()
            break
        }
        return sb.toString()
    }

}
