// Created by kitkack on 2026/6/29.
package com.kit.dbsync.core.dialect.mysql.cmd

import com.kit.dbsync.core.model.TableForeignKey
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace


private const val MYSQL_QUERY_FOREIGN_KEY_SQL = """
    SELECT
        kcu.TABLE_NAME,
        kcu.CONSTRAINT_NAME,
        kcu.COLUMN_NAME,
        kcu.ORDINAL_POSITION,
        kcu.REFERENCED_TABLE_NAME,
        kcu.REFERENCED_COLUMN_NAME,
        rc.DELETE_RULE,
        rc.UPDATE_RULE
    FROM information_schema.KEY_COLUMN_USAGE kcu
    JOIN information_schema.REFERENTIAL_CONSTRAINTS rc
        ON kcu.CONSTRAINT_NAME = rc.CONSTRAINT_NAME
        AND kcu.CONSTRAINT_SCHEMA = rc.CONSTRAINT_SCHEMA
    WHERE kcu.TABLE_SCHEMA = database()
        AND kcu.REFERENCED_TABLE_NAME IS NOT NULL
        AND kcu.TABLE_NAME IN (:${TABLE_LIST_PARAM})
    ORDER BY kcu.TABLE_NAME, kcu.CONSTRAINT_NAME, kcu.ORDINAL_POSITION
"""

private const val MYSQL_QUERY_ALL_FOREIGN_KEY_SQL = """
    SELECT
        kcu.TABLE_NAME,
        kcu.CONSTRAINT_NAME,
        kcu.COLUMN_NAME,
        kcu.ORDINAL_POSITION,
        kcu.REFERENCED_TABLE_NAME,
        kcu.REFERENCED_COLUMN_NAME,
        rc.DELETE_RULE,
        rc.UPDATE_RULE
    FROM information_schema.KEY_COLUMN_USAGE kcu
    JOIN information_schema.REFERENTIAL_CONSTRAINTS rc
        ON kcu.CONSTRAINT_NAME = rc.CONSTRAINT_NAME
        AND kcu.CONSTRAINT_SCHEMA = rc.CONSTRAINT_SCHEMA
    WHERE kcu.TABLE_SCHEMA = database()
        AND kcu.REFERENCED_TABLE_NAME IS NOT NULL
    ORDER BY kcu.TABLE_NAME, kcu.CONSTRAINT_NAME, kcu.ORDINAL_POSITION
"""

class MysqlQueryForeignKeyCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<TableForeignKey>> {
    override fun execute(): List<TableForeignKey> {
        val sql = if (tableNameSpace.tableNameList.isEmpty()) MYSQL_QUERY_ALL_FOREIGN_KEY_SQL else MYSQL_QUERY_FOREIGN_KEY_SQL
        val list = sqlQuery.query(sql, tableNameSpace.toMap())
        // mysql返回结果
        // constraint_name: 外键约束名
        // column_name: 外键字段名
        // ordinal_position: 字段顺序
        // referenced_table_name: 引用表名
        // referenced_column_name: 引用字段名
        // delete_rule: 删除规则 (CASCADE, SET NULL, RESTRICT, NO ACTION, SET DEFAULT)
        // update_rule: 更新规则 (CASCADE, SET NULL, RESTRICT, NO ACTION, SET DEFAULT)
        return list.groupBy {
            it["table_name"].toString() + "###" + it["constraint_name"].toString()
        }.map { group ->
            val first = group.value.first()
            val tableName = first["table_name"].toString()
            val constraintName = first["constraint_name"].toString()
            val referencedTableName = first["referenced_table_name"].toString()
            val deleteRule = first["delete_rule"]?.toString()
            val updateRule = first["update_rule"]?.toString()

            val sortedRows = group.value.sortedBy { it["ordinal_position"].toString().toInt() }
            val columnNameList = sortedRows.map { it["column_name"].toString() }
            val referencedColumnNameList = sortedRows.map { it["referenced_column_name"].toString() }

            TableForeignKey(
                tableName = tableName,
                fkName = constraintName,
                columnNameList = columnNameList,
                referencedTableName = referencedTableName,
                referencedColumnNameList = referencedColumnNameList,
                deleteRule = deleteRule,
                updateRule = updateRule,
            )
        }
    }
}
