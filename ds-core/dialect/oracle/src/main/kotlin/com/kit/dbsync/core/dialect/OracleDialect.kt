package com.kit.dbsync.core.dialect

import cn.hutool.core.date.DateTime
import cn.hutool.core.map.MapUtil
import com.kit.dbsync.core.dialect.oracle.*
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
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

private const val DATE_FORMAT_PATTERN_FOR_SQL = "YYYY-MM-DD HH24:MI:SS"
private const val DATE_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss"
private const val TIMESTAMP_FORMAT_PATTERN_FOR_SQL = "YYYY-MM-DD HH24:MI:SS"
private const val TIMESTAMP_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss"

@Suppress("SqlDialectInspection")
class OracleDialect : Dialect {
    /**
     * SQL关键字转义符号
     */
    override val keywordQuote = '"' to '"'

    /**
     * 保存到本地文件内容时处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(
        value: Any,
        columnType: TableColumnType,
        context: GenContext
    ): String {
        if (value is Number) {
            return value.toString()
        }
        if (value is Boolean) {
            return if (value) "1" else "0"
        }
        if (value is ByteArray) {
            return "${context.style("hextoraw")}(" + value.toHexStringFast(context.sqlOutputStyle) + ")"
        }
        if (value is Date) {
            if ("date".equals(columnType.name, true)) {
                return "${context.style("to_date")}('${
                    DateTime.of(value).toString(DATE_FORMAT_PATTERN_FOR_JAVA)
                }','${DATE_FORMAT_PATTERN_FOR_SQL}')"
            }
            if (columnType.name.contains("timestamp", true)) {
                val (timestampFormatForJava, timestampFormatForSql) = genTimestampFormatByScale(columnType.scale)
                return "${context.style("to_timestamp")}('${
                    DateTimeFormatter.ofPattern(timestampFormatForJava)
                        .format(LocalDateTime.ofInstant(value.toInstant(), ZoneId.systemDefault()))
                }','${timestampFormatForSql}')"
            }
        }

        val valueStr = value.toString()

        val chr = context.style("chr")
        val str = valueStr.replace(
            "[\r\n\t']".toRegex()
        ) {
            when (it.value) {
                "\r" -> "' || ${chr}(13) || '"
                "\n" -> "' || ${chr}(10) || '"
                "\t" -> "' || ${chr}(9) || '"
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
            SqlType.ADD_COLUMN -> OracleColumnAddSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_COLUMN -> OracleColumnModifySqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.ADD_INDEX -> OracleIndexCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.DROP_INDEX -> OracleIndexDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_TABLE_COMMENT -> OracleTableCommentModifySqlBuilder(
                sqlGenerator,
                params.getChangedItem(sqlType)
            )

            SqlType.CREATE_TABLE -> OracleTableCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            else -> return super.genSql(sqlType, sqlGenerator, params)
        }.let { Some(it) }
    }


    private fun genTimestampFormatByScale(scale: Int): Pair<String, String> {
        if (scale == 0) {
            return TIMESTAMP_FORMAT_PATTERN_FOR_JAVA to TIMESTAMP_FORMAT_PATTERN_FOR_SQL
        }
        return (TIMESTAMP_FORMAT_PATTERN_FOR_JAVA + "." + "n".repeat(scale)) to ("$TIMESTAMP_FORMAT_PATTERN_FOR_SQL.FF$scale")
    }

    /**
     * 查询索引
     */
    override fun queryIndex(
        sqlQuery: SqlQuery,
        table: Table
    ): List<TableIndex> {
        val sql = """
                SELECT
                    I.TABLE_NAME,
                    I.INDEX_NAME,
                    I.INDEX_TYPE,
                    I.UNIQUENESS,
                    CASE WHEN CC.CONSTRAINT_TYPE = 'P' THEN 1 ELSE 0 END AS IS_PRIMARY_KEY,
                    -- COMPRESSION <N>
                    ( CASE WHEN(I.COMPRESSION = 'ENABLED' AND I.PREFIX_LENGTH IS NOT NUll) THEN 'COMPRESSION ' || I.PREFIX_LENGTH || ' ' ELSE '' END)
                        -- INVISIBLE
                        || ( CASE WHEN(I.VISIBILITY = 'INVISIBLE') THEN 'INVISIBLE ' ELSE '' END)
                        -- REVERSE
                        || ( CASE WHEN(INSTR(I.INDEX_TYPE,'/REV') > 0) THEN 'REVERSE ' ELSE '' END)
                        -- TABLE_SPACE <name>
                        || ( CASE WHEN(I.TABLESPACE_NAME IS NOT NULL AND I.TABLESPACE_NAME != 'USERS') THEN 'TABLESPACE ' || I.TABLESPACE_NAME || ' ' ELSE '' END)
                        -- INI_TRANS <int>
                        || ( CASE WHEN(I.INI_TRANS IS NOT NULL AND I.INI_TRANS != 2) THEN 'INI_TRANS ' || I.INI_TRANS || ' ' ELSE '' END)
                        -- MAX_TRANS <int>
                        || ( CASE WHEN(I.MAX_TRANS IS NOT NULL AND I.MAX_TRANS != 255) THEN 'MAX_TRANS ' || I.MAX_TRANS || ' ' ELSE '' END)
                        AS SUFFIX,
                    C.COLUMN_NAME AS COLUMN_NAME ,
                    C.COLUMN_POSITION,
                    C.DESCEND,
                    e.COLUMN_EXPRESSION 
                FROM
                    USER_INDEXES i
                        JOIN USER_IND_COLUMNS c ON i.index_name = c.index_name
                        LEFT JOIN USER_IND_EXPRESSIONS e ON i.index_name = e.index_name AND c.column_position = e.column_position
                        LEFT JOIN USER_CONSTRAINTS cc ON i.index_name = cc.INDEX_NAME
                WHERE
                    i.table_name = '${table.tableName.uppercase()}'
                    AND (i.GLOBAL_STATS = 'YES' OR i.CONSTRAINT_INDEX = 'YES')
                ORDER BY
                    i.index_name, c.column_position
                  """.trimIndent()
        val list = sqlQuery.query(sql)
        return list.groupBy { it["index_name"].toString() }.map { group ->
            val indexName = group.key
            val first = group.value.first()
            val indexType = resolveIndexType(first)

            var hasExpression = false
            val columnOrElList = group.value.map {
                val columnNameOrEl = removeQuote(
                    if (!ObjectUtils.isEmpty(it["column_expression"])) {
                        it["column_expression"].toString()
                    } else {
                        it["column_name"].toString()
                    }, table
                )

                // 由于 xxx desc 中oracle会将 xxx也作为expression
                // 这里去进行判断
                if (!hasExpression && !table.lowerColumnNameLookupMap.containsKey(columnNameOrEl.lowercase())) {
                    hasExpression = true
                }
                val order = if (it["descend"] == "DESC") {
                    " DESC"
                } else {
                    ""
                }
                QuoteStr.newQuoteStr("${columnNameOrEl}${order}", this)
            }
            TableIndex(
                indexName = indexName,
                type = indexType,
                columnOrElList = columnOrElList,
            ).also {
                if (hasExpression) {
                    it.attrs[TableIndex.COMMON_HAS_EXPRESSION] = true
                }
                if (!ObjectUtils.isEmpty(first["suffix"])) {
                    it.attrs[TableIndex.ORACLE_SUFFIX_PARAMS] = QuoteStr.newQuoteStr(first["suffix"].toString(), this)
                }
            }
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
            SELECT
                c.COLUMN_NAME,
                c.DATA_TYPE,
                c.DATA_LENGTH,
                c.DATA_PRECISION,
                c.DATA_SCALE,
                c.NULLABLE,
                c.DATA_DEFAULT,
                c.VIRTUAL_COLUMN,
                cc.COMMENTS
            FROM USER_TAB_COLUMNS c
            LEFT JOIN USER_COL_COMMENTS cc ON c.TABLE_NAME = cc.TABLE_NAME AND c.COLUMN_NAME = cc.COLUMN_NAME
            WHERE c.TABLE_NAME = '${tableNameSpace.tableName.uppercase()}'
            ORDER BY c.COLUMN_ID
        """.trimIndent()

        val list = sqlQuery.query(sql)
        return list.map { row ->
            val dataType = MapUtil.getStr(row, "data_type")
            val columnType = TableColumnType(
                name = dataType,
                columnSize = MapUtil.getInt(row, "data_length", -1)
                    ?.takeIf { it != -1 } ?: MapUtil.getInt(row, "data_precision", -1),
                scale = MapUtil.getInt(row, "data_scale", -1),
                charOctetLength = -1
            )

            // Oracle 虚拟列判断
            val isVirtual = MapUtil.getStr(row, "virtual_column") == "YES"
            val generatedColumnType = if (isVirtual) GeneratedColumnType.VIRTUAL else GeneratedColumnType.NONE

            // 虚拟列表达式在 DATA_DEFAULT 中
            val rawDefault = MapUtil.getStr(row, "data_default")?.trim()
            val expr = if (isVirtual) {
                rawDefault?.takeIf { it.isNotEmpty() && it != "null" }
                    ?.let { QuoteStr.newQuoteStr(it, this) }
            } else null

            TableColumn(
                columnName = MapUtil.getStr(row, "column_name"),
                columnType = columnType,
                nonNull = MapUtil.getStr(row, "nullable") == "N",
                defaultEl = if (!isVirtual) rawDefault?.takeIf { it.isNotEmpty() && it != "null" } else null,
                remarks = MapUtil.getStr(row, "comments"),
                expr = expr,
                isAutoIncrement = false,
                generatedColumnType = generatedColumnType
            )
        }
    }
}

/**
 * 解析索引类型
 */
private fun resolveIndexType(item: Map<String, Any?>): IndexType {
    if (item["is_primary_key"].asTrue()) {
        return IndexType.PRIMARY
    }
    return when (item["index_type"]) {
        "BITMAP" -> IndexType(keyword = "BITMAP", supportDialect = listOf(DialectConstants.ORACLE))
        else -> if (item["uniqueness"] == "UNIQUE") IndexType.UNIQUE else IndexType.NORMAL
    }
}

private val ORACLE_QUOTE_REGEX = Regex("\"([^\"]+)\"")

/**
 * oracle返回列中包含双引号，需要去掉
 */
private fun removeQuote(str: String, table: Table): String {
    return str.replace(ORACLE_QUOTE_REGEX) { matchResult ->
        val groupValue = matchResult.groupValues[1]
        if (table.lowerColumnNameLookupMap.containsKey(groupValue.lowercase())) {
            return@replace groupValue
        }
        return@replace matchResult.value
    }
}