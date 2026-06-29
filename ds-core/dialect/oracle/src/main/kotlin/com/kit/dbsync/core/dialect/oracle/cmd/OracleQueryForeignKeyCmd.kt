// Created by kitkack on 2026/6/29.
package com.kit.dbsync.core.dialect.oracle.cmd

import com.kit.dbsync.core.model.TableForeignKey
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace


private const val ORACLE_QUERY_FOREIGN_KEY_SQL = """
    SELECT
        uc.TABLE_NAME,
        uc.CONSTRAINT_NAME,
        ucc.COLUMN_NAME,
        ucc.POSITION,
        uc.R_CONSTRAINT_NAME,
        (SELECT TABLE_NAME FROM USER_CONSTRAINTS WHERE CONSTRAINT_NAME = uc.R_CONSTRAINT_NAME) AS REFERENCED_TABLE_NAME,
        (SELECT COLUMN_NAME FROM USER_CONS_COLUMNS
          WHERE CONSTRAINT_NAME = uc.R_CONSTRAINT_NAME AND POSITION = ucc.POSITION) AS REFERENCED_COLUMN_NAME,
        uc.DELETE_RULE
    FROM USER_CONSTRAINTS uc
    JOIN USER_CONS_COLUMNS ucc ON uc.CONSTRAINT_NAME = ucc.CONSTRAINT_NAME
    WHERE uc.CONSTRAINT_TYPE = 'R'
        AND uc.TABLE_NAME IN (:${TABLE_LIST_PARAM})
    ORDER BY uc.TABLE_NAME, uc.CONSTRAINT_NAME, ucc.POSITION
"""

private const val ORACLE_QUERY_ALL_FOREIGN_KEY_SQL = """
    SELECT
        uc.TABLE_NAME,
        uc.CONSTRAINT_NAME,
        ucc.COLUMN_NAME,
        ucc.POSITION,
        uc.R_CONSTRAINT_NAME,
        (SELECT TABLE_NAME FROM USER_CONSTRAINTS WHERE CONSTRAINT_NAME = uc.R_CONSTRAINT_NAME) AS REFERENCED_TABLE_NAME,
        (SELECT COLUMN_NAME FROM USER_CONS_COLUMNS
          WHERE CONSTRAINT_NAME = uc.R_CONSTRAINT_NAME AND POSITION = ucc.POSITION) AS REFERENCED_COLUMN_NAME,
        uc.DELETE_RULE
    FROM USER_CONSTRAINTS uc
    JOIN USER_CONS_COLUMNS ucc ON uc.CONSTRAINT_NAME = ucc.CONSTRAINT_NAME
    WHERE uc.CONSTRAINT_TYPE = 'R'
    ORDER BY uc.TABLE_NAME, uc.CONSTRAINT_NAME, ucc.POSITION
"""

class OracleQueryForeignKeyCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<TableForeignKey>> {
    override fun execute(): List<TableForeignKey> {
        val hasFilter = tableNameSpace.tableNameList.isNotEmpty()
        val sql = if (hasFilter) ORACLE_QUERY_FOREIGN_KEY_SQL else ORACLE_QUERY_ALL_FOREIGN_KEY_SQL
        val list = sqlQuery.query(
            sql, mapOf(
                TABLE_LIST_PARAM to tableNameSpace.tableNameList.map { it.uppercase() }
            )
        )
        // oracle返回结果
        // constraint_name: 外键约束名
        // column_name: 外键字段名
        // position: 字段顺序
        // referenced_table_name: 引用表名
        // referenced_column_name: 引用字段名
        // delete_rule: 删除规则 (CASCADE, SET NULL, NO ACTION)
        // Oracle 无 update_rule，默认为 NO ACTION
        return list.groupBy {
            it["table_name"].toString() + "###" + it["constraint_name"].toString()
        }.map { group ->
            val first = group.value.first()
            val tableName = first["table_name"].toString()
            val constraintName = first["constraint_name"].toString()
            val referencedTableName = first["referenced_table_name"].toString()
            val deleteRule = first["delete_rule"]?.toString()

            val sortedRows = group.value.sortedBy { it["position"].toString().toInt() }
            val columnNameList = sortedRows.map { it["column_name"].toString() }
            val referencedColumnNameList = sortedRows.map { it["referenced_column_name"].toString() }

            TableForeignKey(
                tableName = tableName,
                fkName = constraintName,
                columnNameList = columnNameList,
                referencedTableName = referencedTableName,
                referencedColumnNameList = referencedColumnNameList,
                deleteRule = deleteRule,
                updateRule = null, // Oracle 没有 update_rule
            )
        }
    }
}
