package com.kit.dbsync.core.dialect.oracle.cmd

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.dialect.oracle.utils.OracleUtils
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.result.SqlContentType
import com.kit.dbsync.core.utils.asTrue
import org.springframework.util.ObjectUtils

private const val ORACLE_QUERY_INDEX_SQL = """
                SELECT
                    I.TABLE_NAME,
                    I.INDEX_NAME,
                    I.INDEX_TYPE,
                    I.UNIQUENESS,
                    I.GENERATED,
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
                    i.table_name IN (:${TABLE_LIST_PARAM})
                    AND (i.GLOBAL_STATS = 'YES' OR i.CONSTRAINT_INDEX = 'YES')
                ORDER BY
                    i.table_name, i.index_name, c.column_position
"""

private val ORACLE_QUOTE_REGEX = Regex("\"([^\"]+)\"")

class OracleQueryIndexCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace,
    private val dialect: Dialect
) : Cmd<List<TableIndex>> {

    override fun execute(): List<TableIndex> {
        val list = sqlQuery.query(
            ORACLE_QUERY_INDEX_SQL, mapOf(
                TABLE_LIST_PARAM to tableNameSpace.tableNameList.map { it.uppercase() }
            )
        )
        val allColumnNames = list.mapNotNull { it["column_name"]?.toString() }.map { it.lowercase() }.toSet()
        return list.groupBy { it["table_name"].toString() + "###" + it["index_name"].toString() }
            .map { group ->
                val first = group.value.first()
                val tableName = first["table_name"].toString()
                val indexName = first["index_name"].toString()
                val indexType = resolveIndexType(first)

                var hasExpression = false
                val columnOrElList = group.value.sortedBy { it["column_position"].toString() }
                    .map {
                        var columnNameOrEl = if (!ObjectUtils.isEmpty(it["column_expression"])) {
                            it["column_expression"].toString()
                        } else {
                            it["column_name"].toString()
                        }

                        // 由于 xxx desc 中oracle会将 xxx也作为expression
                        // 这里去进行判断
                        val sqlContentType = OracleUtils.resolveSqlContentType(columnNameOrEl)
                        if (sqlContentType == SqlContentType.IDENTIFIER) {
                            // 需要移除外层的"..."的双引号
                            columnNameOrEl = columnNameOrEl.trim('"')
                        } else {
                            // 这里必定是EXPR
                            if (!hasExpression) {
                                hasExpression = true
                            }
                        }

                        val order = if (it["descend"] == "DESC") {
                            " DESC"
                        } else {
                            ""
                        }
                        QuoteStr.newQuoteStr("${columnNameOrEl}${order}", dialect)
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
                    if (!ObjectUtils.isEmpty(first["suffix"])) {
                        it.attrs[TableIndex.ORACLE_SUFFIX_PARAMS] =
                            QuoteStr.newQuoteStr(first["suffix"].toString(), dialect)
                    }
                    if ("Y" == first["generated"]) {
                        it.attrs[TableIndex.COMMON_IS_GENERATED] = true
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
}
