// Created by kitkack on 2026/6/29.
package com.kit.dbsync.core.dialect.postgresql.cmd

import com.kit.dbsync.core.model.TableForeignKey
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SCHEMA_PARAM
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace


private const val PG_QUERY_FOREIGN_KEY_SQL = """
    SELECT
        t.relname AS table_name,
        c.conname AS constraint_name,
        (SELECT attname FROM pg_attribute WHERE attrelid = c.conrelid AND attnum = c.conkey[k]) AS column_name,
        ft.relname AS referenced_table_name,
        (SELECT attname FROM pg_attribute WHERE attrelid = c.confrelid AND attnum = c.confkey[k]) AS referenced_column_name,
        CASE c.confdeltype
            WHEN 'c' THEN 'CASCADE'
            WHEN 'n' THEN 'SET NULL'
            WHEN 'r' THEN 'RESTRICT'
            WHEN 'a' THEN 'NO ACTION'
            WHEN 'd' THEN 'SET DEFAULT'
        END AS delete_rule,
        CASE c.confupdtype
            WHEN 'c' THEN 'CASCADE'
            WHEN 'n' THEN 'SET NULL'
            WHEN 'r' THEN 'RESTRICT'
            WHEN 'a' THEN 'NO ACTION'
            WHEN 'd' THEN 'SET DEFAULT'
        END AS update_rule
    FROM pg_constraint c
             JOIN pg_class t ON c.conrelid = t.oid
             JOIN pg_class ft ON c.confrelid = ft.oid
             JOIN pg_namespace n ON t.relnamespace = n.oid
             JOIN generate_subscripts(c.conkey, 1) k ON TRUE
    WHERE c.contype = 'f'
        AND n.nspname = :${SCHEMA_PARAM}
        AND t.relname IN (:${TABLE_LIST_PARAM})
    ORDER BY t.relname, c.conname, k
"""

private const val PG_QUERY_ALL_FOREIGN_KEY_SQL = """
    SELECT
        t.relname AS table_name,
        c.conname AS constraint_name,
        (SELECT attname FROM pg_attribute WHERE attrelid = c.conrelid AND attnum = c.conkey[k]) AS column_name,
        ft.relname AS referenced_table_name,
        (SELECT attname FROM pg_attribute WHERE attrelid = c.confrelid AND attnum = c.confkey[k]) AS referenced_column_name,
        CASE c.confdeltype
            WHEN 'c' THEN 'CASCADE'
            WHEN 'n' THEN 'SET NULL'
            WHEN 'r' THEN 'RESTRICT'
            WHEN 'a' THEN 'NO ACTION'
            WHEN 'd' THEN 'SET DEFAULT'
        END AS delete_rule,
        CASE c.confupdtype
            WHEN 'c' THEN 'CASCADE'
            WHEN 'n' THEN 'SET NULL'
            WHEN 'r' THEN 'RESTRICT'
            WHEN 'a' THEN 'NO ACTION'
            WHEN 'd' THEN 'SET DEFAULT'
        END AS update_rule
    FROM pg_constraint c
             JOIN pg_class t ON c.conrelid = t.oid
             JOIN pg_class ft ON c.confrelid = ft.oid
             JOIN pg_namespace n ON t.relnamespace = n.oid
             JOIN generate_subscripts(c.conkey, 1) k ON TRUE
    WHERE c.contype = 'f'
        AND n.nspname = :${SCHEMA_PARAM}
    ORDER BY t.relname, c.conname, k
"""

class PgQueryForeignKeyCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<TableForeignKey>> {
    override fun execute(): List<TableForeignKey> {
        val hasFilter = tableNameSpace.tableNameList.isNotEmpty()
        val sql = if (hasFilter) PG_QUERY_FOREIGN_KEY_SQL else PG_QUERY_ALL_FOREIGN_KEY_SQL
        val list = sqlQuery.query(
            sql, mapOf(
                SCHEMA_PARAM to (tableNameSpace.schemaName ?: "public"),
                TABLE_LIST_PARAM to tableNameSpace.tableNameList
            )
        )
        // pg返回结果
        // constraint_name: 外键约束名
        // column_name: 外键字段名
        // referenced_table_name: 引用表名
        // referenced_column_name: 引用字段名
        // delete_rule 和 update_rule: 规则文本
        return list.groupBy {
            it["table_name"].toString() + "###" + it["constraint_name"].toString()
        }.map { group ->
            val first = group.value.first()
            val tableName = first["table_name"].toString()
            val constraintName = first["constraint_name"].toString()
            val referencedTableName = first["referenced_table_name"].toString()
            val deleteRule = first["delete_rule"]?.toString()
            val updateRule = first["update_rule"]?.toString()

            val columnNameList = group.value.map { it["column_name"].toString() }
            val referencedColumnNameList = group.value.map { it["referenced_column_name"].toString() }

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
