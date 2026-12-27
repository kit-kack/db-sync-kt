package com.kit.dbsync.core.dialect.sqlserver.cmd

import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.TableForeignKey
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace

private const val SQLSERVER_QUERY_FOREIGN_KEY_SQL = """
    SELECT t.name AS table_name,
           fk.name AS constraint_name,
           pc.name AS column_name,
           rt.name AS referenced_table_name,
           rc.name AS referenced_column_name,
           fk.delete_referential_action_desc,
           fk.update_referential_action_desc,
           fkc.constraint_column_id
    FROM sys.foreign_keys fk
    JOIN sys.foreign_key_columns fkc ON fkc.constraint_object_id = fk.object_id
    JOIN sys.tables t ON t.object_id = fk.parent_object_id
    JOIN sys.schemas s ON s.schema_id = t.schema_id
    JOIN sys.columns pc ON pc.object_id = fkc.parent_object_id AND pc.column_id = fkc.parent_column_id
    JOIN sys.tables rt ON rt.object_id = fk.referenced_object_id
    JOIN sys.columns rc ON rc.object_id = fkc.referenced_object_id AND rc.column_id = fkc.referenced_column_id
    WHERE s.name = :schema
      AND t.name IN (:tableList)
      AND t.is_ms_shipped = 0
    ORDER BY t.name, fk.name, fkc.constraint_column_id
"""

class SqlServerQueryForeignKeyCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<TableForeignKey>> {
    override fun execute(): List<TableForeignKey> {
        val list = sqlQuery.query(SQLSERVER_QUERY_FOREIGN_KEY_SQL, SqlServerUtils.tableQueryParams(tableNameSpace))
        return list.groupBy { it["table_name"].toString() + "###" + it["constraint_name"].toString() }
            .map { group ->
                val first = group.value.first()
                TableForeignKey(
                    tableName = first["table_name"].toString(),
                    fkName = first["constraint_name"].toString(),
                    columnNameList = group.value.map { it["column_name"].toString() },
                    referencedTableName = first["referenced_table_name"].toString(),
                    referencedColumnNameList = group.value.map { it["referenced_column_name"].toString() },
                    deleteRule = normalizeAction(first["delete_referential_action_desc"]),
                    updateRule = normalizeAction(first["update_referential_action_desc"]),
                )
            }
    }

    /**
     * SQL Server 返回 NO_ACTION / SET_NULL / SET_DEFAULT / CASCADE，统一成带空格的标准描述。
     */
    private fun normalizeAction(value: Any?): String? {
        return value?.toString()?.takeIf { it.isNotBlank() }?.replace("_", " ")
    }
}
