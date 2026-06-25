package com.kit.dbsync.core.dialect.oracle.cmd

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_PARAM
import com.kit.dbsync.core.utils.asTrue
import org.springframework.util.ObjectUtils

private const val ORACLE_QUERY_INDEX_SQL = """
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
                    i.table_name = :${TABLE_PARAM}
                    AND (i.GLOBAL_STATS = 'YES' OR i.CONSTRAINT_INDEX = 'YES')
                ORDER BY
                    i.index_name, c.column_position
"""

private val ORACLE_QUOTE_REGEX = Regex("\"([^\"]+)\"")

class OracleQueryIndexCmd(
    private val sqlQuery: SqlQuery,
    private val table: Table,
    private val dialect: Dialect
) : Cmd<List<TableIndex>> {

    override fun execute(): List<TableIndex> {
        val list = sqlQuery.query(
            ORACLE_QUERY_INDEX_SQL, mapOf(
                TABLE_PARAM to table.tableName.uppercase()
            )
        )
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
                QuoteStr.newQuoteStr("${columnNameOrEl}${order}", dialect)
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
                    it.attrs[TableIndex.ORACLE_SUFFIX_PARAMS] =
                        QuoteStr.newQuoteStr(first["suffix"].toString(), dialect)
                }
            }
        }
    }

    private fun resolveIndexType(item: Map<String, Any?>): IndexType {
        if (item["is_primary_key"].asTrue()) {
            return IndexType.PRIMARY
        }
        return when (item["index_type"]) {
            "BITMAP" -> IndexType(keyword = "BITMAP", supportDialect = listOf(DialectConstants.ORACLE))
            else -> if (item["uniqueness"] == "UNIQUE") IndexType.UNIQUE else IndexType.NORMAL
        }
    }


    private fun removeQuote(str: String, table: Table): String {
        return str.replace(ORACLE_QUOTE_REGEX) { matchResult ->
            val groupValue = matchResult.groupValues[1]
            if (table.lowerColumnNameLookupMap.containsKey(groupValue.lowercase())) {
                return@replace groupValue
            }
            return@replace matchResult.value
        }
    }
}
