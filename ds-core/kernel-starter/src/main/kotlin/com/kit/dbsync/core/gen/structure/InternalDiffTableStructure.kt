// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.gen.structure

import com.kit.dbsync.core.action.SqlChannel
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableForeignKey
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.result.SqlType


/**
 * 对比表结构差异生成ddl语句
 * @param ignoreColumnNameCase 字段名是否忽略大小写（为 true 时字段名统一按小写作为比对键）
 */
internal fun internalDiffTableStructure(
    sqlChannel: SqlChannel,
    devTable: Table,
    testTable: Table?,
    ignoreColumnNameCase: Boolean
) {
    // 0.表不存在进行创建
    if (testTable == null) {
        sqlChannel.collect(SqlType.CREATE_TABLE, devTable)
        return
    }

    // 1.对比表注释
    if (devTable.tableComment != testTable.tableComment && !devTable.tableComment.isNullOrBlank()) {
        sqlChannel.collect(SqlType.MODIFY_TABLE_COMMENT, devTable.tableComment!!)
    }

    // 2.对比表字段
    // 获取测试环境所有的字段（ignoreColumnNameCase 为 true 时字段名统一按小写作为比对键，忽略大小写差异）
    val testColumnMap = convertColumnListToMap(testTable.columnList, ignoreColumnNameCase)
    // 遍历开发环境的所有字段
    devTable.columnList.forEach {
        val compareColumnName = if (ignoreColumnNameCase) it.columnName.lowercase() else it.columnName
        val testTableColumn = testColumnMap.remove(compareColumnName)

        if (testTableColumn == null) {
            // 测试环境没有该字段，需要新增字段
            // 新增字段
            sqlChannel.collect(SqlType.ADD_COLUMN, it)
        } else if (it.isDiff(testTableColumn)) {
            // 字段类型不一致，需要修改字段类型
            sqlChannel.collect(SqlType.MODIFY_COLUMN, it)
        }
    }

    // testColumnMap剩余的字段在 开发环境中没有，所以需要进行删除
    testColumnMap.values.forEach {
        // 删除字段
        sqlChannel.collect(SqlType.DROP_COLUMN, it)
    }


    // 3.对比表索引
    val testIndexMap = convertIndexListToMap(testTable.indexList)
    // 遍历开发环境所有的索引
    devTable.indexList.forEach {
        val testTableIndex = testIndexMap.remove(it.internalCompareIndexName)

        if (testTableIndex == null) {
            // 测试环境没有该索引，需要新增索引
            sqlChannel.collect(SqlType.ADD_INDEX, it)
        } else if (it.isDiff(testTableIndex, ignoreColumnNameCase)) {
            // 索引类型不一致，需要修改索引类型
            sqlChannel.collect(SqlType.MODIFY_INDEX, it to testTableIndex)
        }
    }

    // 测试环境剩余的索引在开发环境中没有，所以需要进行删除
    testIndexMap.values.forEach {
        sqlChannel.collect(SqlType.DROP_INDEX, it)
    }


    // 4.对比表外键
    val testForeignKeyMap = convertForeignKeyListToMap(testTable.foreignKeyList)
    // 遍历开发环境所有的外键
    devTable.foreignKeyList.forEach {
        val testTableForeignKey = testForeignKeyMap.remove(it.fkName)

        if (testTableForeignKey == null) {
            // 测试环境没有该外键，需要新增外键
            sqlChannel.collect(SqlType.ADD_FOREIGN_KEY, it)
        } else if (it.isDiff(testTableForeignKey, ignoreColumnNameCase)) {
            // 外键信息不一致，需要删除后重新添加
            sqlChannel.collect(SqlType.MODIFY_FOREIGN_KEY, it to testTableForeignKey)
        }
    }

    // 测试环境剩余的外键在开发环境中没有，所以需要进行删除
    testForeignKeyMap.values.forEach {
        sqlChannel.collect(SqlType.DROP_FOREIGN_KEY, it)
    }
}

/**
 * 将字段列表转换为map。
 * key 统一转小写，保证不同环境下字段名只有大小写差异时仍视为同一个字段。
 */
private fun convertColumnListToMap(
    columnList: List<TableColumn>,
    ignoreCase: Boolean
): MutableMap<String, TableColumn> {
    return columnList.associateByTo(mutableMapOf()) {
        if (ignoreCase) it.columnName.lowercase() else it.columnName
    }
}

/**
 * 将表字段列表转换为map
 */
private fun convertIndexListToMap(indexList: List<TableIndex>): MutableMap<String, TableIndex> {
    return indexList.associateByTo(mutableMapOf()) {
        it.internalCompareIndexName
    }
}

/**
 * 将外键列表转换为map
 */
private fun convertForeignKeyListToMap(foreignKeyList: List<TableForeignKey>): MutableMap<String, TableForeignKey> {
    return foreignKeyList.associateByTo(mutableMapOf()) {
        it.fkName
    }
}