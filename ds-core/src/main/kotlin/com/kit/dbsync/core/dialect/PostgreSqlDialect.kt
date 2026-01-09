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
import com.kit.dbsync.core.utils.asTrue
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
                    n.nspname AS schema_name,           -- 模式名 (Schema)
                    t.relname AS table_name,            -- 表名
                    i.relname AS index_name,            -- 索引名
                    upper(am.amname) AS index_type,     -- 索引类型 (BTREE, GIN, GIST, etc.)
                    ix.indisunique AS is_unique,        -- 是否唯一索引
                    ix.indisprimary AS is_primary,      -- 是否主键
                    pg_get_indexdef(ix.indexrelid, k + 1, true) as index_column,  -- 索引列/表达式
                    CASE WHEN (ix.indoption[k] & 1) = 1 THEN 'D' ELSE 'A' END as index_order, -- 索引列顺序 (A: ASC, D: DESC)
                    ix.indkey[k] = 0 AS is_expression, -- 是否索引列是表达式
                    -- 索引存储参数 (WITH 部分，如 fillfactor)
                    array_to_string(i.reloptions, ', ') AS index_options,
                    -- 部分索引的条件表达式 (WHERE 部分)
                    pg_get_expr(ix.indpred, ix.indrelid) AS index_predicate,
                    -- 完整的创建语句 (作为参考)
                    pg_get_indexdef(i.oid) AS index_definition
                FROM pg_index ix
                         JOIN pg_class i ON ix.indexrelid = i.oid
                         JOIN pg_class t ON ix.indrelid = t.oid
                         JOIN pg_namespace n ON i.relnamespace = n.oid
                         JOIN pg_am am ON i.relam = am.oid
                         JOIN generate_subscripts(ix.indkey, 1) as k ON TRUE
                WHERE
                    n.nspname = '${schemaName ?: "public"}' -- schema
                    AND t.relname = '${table.tableName}' -- 表名
                    ORDER BY n.nspname, t.relname, i.relname;
        """.trimIndent()

        val list = sqlTemplate.querySql(env, sql)
        return list.groupBy { it["index_name"].toString() }.map { group ->
                val indexName = group.key
                val first = group.value.first()
                val indexType =  resolveIndexType(first)

                var hasExpression = false
                val columnOrElList = group.value.map {
                    if(it["is_expression"].asTrue()){
                        hasExpression = true
                    }
                    val prefix = PostgreExplicitTypeRemover.removeExplicitType(it["index_column"].toString())
                    "${prefix}${if(it["index_order"] == "D" ) " DESC" else ""}"
                }
                TableIndex(
                    indexName = indexName,
                    type = indexType,
                    columnOrElList =  columnOrElList,
                    remarks = null
                ).also {
                    if(hasExpression){
                        it.attrs[TableIndex.TABLE_INDEX_HAS_EXPRESSION] = true
                    }
                    if(!ObjectUtils.isEmpty(first["index_options"])){
                        it.attrs[TableIndex.TABLE_INDEX_PG_WITH_PARAMS] = PostgreExplicitTypeRemover.removeExplicitType(first["index_options"].toString())
                    }
                    if(!ObjectUtils.isEmpty(first["index_predicate"])){
                        it.attrs[TableIndex.TABLE_INDEX_FILTER_CONDITION] = PostgreExplicitTypeRemover.removeExplicitType(first["index_predicate"].toString())
                    }
                }
            }
    }



    /**
     * 解析索引类型
     */
    private fun resolveIndexType(item: Map<String,Any?>): IndexType{
        if(item["is_primary"].asTrue()){
            return IndexType.PRIMARY
        }
        return when(val str =  item["index_type"]){
            "HASH" -> IndexType.HASH
            "BTREE" -> if(item["indisunique"].asTrue()) IndexType.UNIQUE else IndexType.NORMAL
            else -> IndexType(keyword = str as String,supportDialect = listOf("postgresql"))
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
                val nestedChild: ObjectContainer = newChildrenList[0]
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
