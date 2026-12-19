package com.kit.dbsync.core.gen.structure

import com.kit.dbsync.core.action.SqlChannel
import com.kit.dbsync.core.config.property.StructureDiffItem
import com.kit.dbsync.core.diff.ColumnChange
import com.kit.dbsync.core.diff.ColumnDefinition
import com.kit.dbsync.core.diff.DiffRecorder
import com.kit.dbsync.core.diff.ForeignKeyChange
import com.kit.dbsync.core.diff.ForeignKeyDefinition
import com.kit.dbsync.core.diff.IndexChange
import com.kit.dbsync.core.diff.IndexDefinition
import com.kit.dbsync.core.diff.TableStructureDiff
import com.kit.dbsync.core.diff.ValueChange
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableForeignKey
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.result.SqlType
import java.util.*


/**
 * 对比表结构差异生成ddl语句
 * @param ignoreColumnNameCase 字段名是否忽略大小写（为 true 时字段名统一按小写作为比对键）
 * @param diffItems 参与对比的结构项（对应 generate.structure-diff-items）：
 *   [StructureDiffItem.BASIC] 控制建表、表注释、字段；[StructureDiffItem.INDEX] 控制索引；
 *   [StructureDiffItem.FOREIGN_INDEX] 控制外键；[StructureDiffItem.TRIGGER] 控制触发器（写入 @trigger 命名空间）。
 *   表不存在时只有在包含 BASIC 的情况下才会整表创建（建表语句本身含索引、外键）
 * @param comparableIndexAttrKeys 跨方言对比时参与比较的索引属性 key（两端方言共同支持的属性）；
 *   为 null 时比较全部索引属性
 * @param recorder 结构化差异采集器；为 null 时不做任何额外记录
 */
internal fun internalDiffTableStructure(
    sqlChannel: SqlChannel,
    devTable: Table,
    testTable: Table?,
    ignoreColumnNameCase: Boolean,
    diffItems: Set<StructureDiffItem>,
    comparableIndexAttrKeys: Set<String>? = null,
    recorder: DiffRecorder? = null,
) {
    val comparedItems = StructureDiffItem.entries.filter { it in diffItems }.map { it.key }

    // 0.表不存在进行创建（整表创建，语句内含索引、外键），由 BASIC 控制
    if (testTable == null) {
        if (StructureDiffItem.BASIC in diffItems) {
            sqlChannel.collect(SqlType.CREATE_TABLE, devTable)
        }
        recorder?.recordStructure(
            devTable.tableName.lowercase(),
            missingTableStructure(devTable, diffItems, comparedItems)
        )
        return
    }

    val columnChanges = if (recorder != null) mutableListOf<ColumnChange>() else null
    var commentChange: ValueChange? = null
    if (StructureDiffItem.BASIC in diffItems) {
        // 1.对比表注释
        val commentChanged =
            devTable.tableComment != testTable.tableComment && !devTable.tableComment.isNullOrBlank()
        if (commentChanged) {
            sqlChannel.collect(SqlType.MODIFY_TABLE_COMMENT, devTable.tableComment!!)
        }
        if (recorder != null) {
            commentChange = ValueChange(devTable.tableComment, testTable.tableComment, commentChanged)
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
                sqlChannel.collect(SqlType.ADD_COLUMN, it)
                columnChanges?.add(
                    ColumnChange(name = it.columnName, change = "added", dev = toColumnDefinition(it))
                )
            } else if (it.isDiff(testTableColumn)) {
                // 字段类型不一致，需要修改字段类型
                sqlChannel.collect(SqlType.MODIFY_COLUMN, it)
                columnChanges?.add(
                    ColumnChange(
                        name = it.columnName,
                        change = "modified",
                        dev = toColumnDefinition(it),
                        test = toColumnDefinition(testTableColumn),
                        changedFields = columnChangedFields(it, testTableColumn),
                    )
                )
            }
        }

        // testColumnMap剩余的字段在 开发环境中没有，所以需要进行删除
        testColumnMap.values.forEach {
            // 删除字段
            sqlChannel.collect(SqlType.DROP_COLUMN, it)
            columnChanges?.add(
                ColumnChange(name = it.columnName, change = "removed", test = toColumnDefinition(it))
            )
        }
    }

    val indexChanges = if (recorder != null) mutableListOf<IndexChange>() else null
    if (StructureDiffItem.INDEX in diffItems) {
        // 3.对比表索引（先按名称匹配，名称未命中的再按结构二次匹配）
        val testIndexMap = convertIndexListToMap(testTable.indexList)
        val unmatchedDevIndexList = mutableListOf<TableIndex>()
        // 遍历开发环境所有的索引
        devTable.indexList.forEach {
            val testTableIndex = testIndexMap.remove(it.internalCompareIndexName)

            if (testTableIndex == null) {
                unmatchedDevIndexList.add(it)
            } else if (it.isDiff(testTableIndex, ignoreColumnNameCase, comparableIndexAttrKeys)) {
                // 索引类型不一致，需要修改索引类型
                sqlChannel.collect(SqlType.MODIFY_INDEX, it to testTableIndex)
                indexChanges?.add(
                    IndexChange(
                        name = it.indexName,
                        change = "modified",
                        dev = toIndexDefinition(it),
                        test = toIndexDefinition(testTableIndex),
                        changedFields = indexChangedFields(it, testTableIndex, ignoreColumnNameCase, comparableIndexAttrKeys),
                    )
                )
            }
        }

        // 名称未命中：按 (类型, 列列表) 二次匹配，命中视为同一索引（自动命名不同），收集为 MODIFY_INDEX
        val unmatchedTestIndexList = testIndexMap.values.toList()
        val structurePairs =
            matchIndexesByStructure(unmatchedDevIndexList, unmatchedTestIndexList, ignoreColumnNameCase)
        val pairedDevIndexSet = Collections.newSetFromMap(IdentityHashMap<TableIndex, Boolean>())
        val pairedTestIndexSet = Collections.newSetFromMap(IdentityHashMap<TableIndex, Boolean>())
        for ((devIndex, testIndex) in structurePairs) {
            pairedDevIndexSet.add(devIndex)
            pairedTestIndexSet.add(testIndex)
            sqlChannel.collect(SqlType.MODIFY_INDEX, devIndex to testIndex)
            indexChanges?.add(
                IndexChange(
                    name = devIndex.indexName,
                    change = "modified",
                    dev = toIndexDefinition(devIndex),
                    test = toIndexDefinition(testIndex),
                    changedFields = indexChangedFields(devIndex, testIndex, ignoreColumnNameCase, comparableIndexAttrKeys),
                )
            )
        }

        // 二次匹配后仍未命中的开发环境索引：新增
        unmatchedDevIndexList.forEach {
            if (!pairedDevIndexSet.contains(it)) {
                sqlChannel.collect(SqlType.ADD_INDEX, it)
                indexChanges?.add(
                    IndexChange(name = it.indexName, change = "added", dev = toIndexDefinition(it))
                )
            }
        }

        // 二次匹配后仍未命中的测试环境索引：删除
        unmatchedTestIndexList.forEach {
            if (!pairedTestIndexSet.contains(it)) {
                sqlChannel.collect(SqlType.DROP_INDEX, it)
                indexChanges?.add(
                    IndexChange(name = it.indexName, change = "removed", test = toIndexDefinition(it))
                )
            }
        }
    }


    val foreignKeyChanges = if (recorder != null) mutableListOf<ForeignKeyChange>() else null
    if (StructureDiffItem.FOREIGN_INDEX in diffItems) {
        // 4.对比表外键（各方言 Cmd 返回的 referencedTableName 均不含库名前缀，两端形态天然一致）
        val devForeignKeyList = devTable.foreignKeyList
        val testForeignKeyList = testTable.foreignKeyList
        val testForeignKeyMap = convertForeignKeyListToMap(testForeignKeyList)
        // 遍历开发环境所有的外键
        devForeignKeyList.forEach {
            val testTableForeignKey = testForeignKeyMap.remove(it.fkName)

            if (testTableForeignKey == null) {
                // 测试环境没有该外键，需要新增外键
                sqlChannel.collect(SqlType.ADD_FOREIGN_KEY, it)
                foreignKeyChanges?.add(
                    ForeignKeyChange(name = it.fkName, change = "added", dev = toForeignKeyDefinition(it))
                )
            } else if (it.isDiff(testTableForeignKey, ignoreColumnNameCase)) {
                // 外键信息不一致，需要删除后重新添加
                sqlChannel.collect(SqlType.MODIFY_FOREIGN_KEY, it to testTableForeignKey)
                foreignKeyChanges?.add(
                    ForeignKeyChange(
                        name = it.fkName,
                        change = "modified",
                        dev = toForeignKeyDefinition(it),
                        test = toForeignKeyDefinition(testTableForeignKey),
                        changedFields = foreignKeyChangedFields(it, testTableForeignKey, ignoreColumnNameCase),
                    )
                )
            }
        }

        // 测试环境剩余的外键在开发环境中没有，所以需要进行删除
        testForeignKeyMap.values.forEach {
            sqlChannel.collect(SqlType.DROP_FOREIGN_KEY, it)
            foreignKeyChanges?.add(
                ForeignKeyChange(name = it.fkName, change = "removed", test = toForeignKeyDefinition(it))
            )
        }
    }

    recorder?.recordStructure(
        devTable.tableName.lowercase(),
        TableStructureDiff(
            existsInDev = true,
            existsInTest = true,
            comment = commentChange,
            columns = columnChanges.orEmpty(),
            indexes = indexChanges.orEmpty(),
            foreignKeys = foreignKeyChanges.orEmpty(),
            comparedItems = comparedItems,
        )
    )
}

private fun missingTableStructure(
    devTable: Table,
    diffItems: Set<StructureDiffItem>,
    comparedItems: List<String>,
): TableStructureDiff {
    if (StructureDiffItem.BASIC !in diffItems) {
        return TableStructureDiff(
            existsInDev = true,
            existsInTest = false,
            comparedItems = comparedItems,
        )
    }
    return TableStructureDiff(
        existsInDev = true,
        existsInTest = false,
        columns = devTable.columnList.map {
            ColumnChange(name = it.columnName, change = "added", dev = toColumnDefinition(it))
        },
        indexes = devTable.indexList.map {
            IndexChange(name = it.indexName, change = "added", dev = toIndexDefinition(it))
        },
        foreignKeys = devTable.foreignKeyList.map {
            ForeignKeyChange(name = it.fkName, change = "added", dev = toForeignKeyDefinition(it))
        },
        comparedItems = comparedItems,
    )
}

private fun toColumnDefinition(column: TableColumn): ColumnDefinition {
    return ColumnDefinition(
        name = column.columnName,
        type = column.columnType.lowerHumanReadableType ?: column.columnType.name,
        nullable = !column.nonNull,
        defaultValue = column.defaultEl,
        comment = column.remarks,
        autoIncrement = column.isAutoIncrement,
        generated = column.generatedColumnType.takeIf { it != GeneratedColumnType.NONE }?.name,
        expression = column.expr?.buildStrWithoutQuote(),
    )
}

private fun columnChangedFields(dev: TableColumn, test: TableColumn): List<String> {
    val fields = mutableListOf<String>()
    if (dev.columnType.lowerHumanReadableType != test.columnType.lowerHumanReadableType) fields += "type"
    if (dev.nonNull != test.nonNull) fields += "nullable"
    if (dev.compareDefaultEl != test.compareDefaultEl) fields += "default"
    if (dev.remarks != test.remarks) fields += "comment"
    if (dev.expr != test.expr) fields += "expression"
    if (dev.isAutoIncrement != test.isAutoIncrement) fields += "autoIncrement"
    if (dev.generatedColumnType != test.generatedColumnType) fields += "generated"
    return fields
}

private fun toIndexDefinition(index: TableIndex): IndexDefinition {
    return IndexDefinition(
        name = index.indexName,
        type = index.type.keyword,
        columns = index.columnOrElList.map { it.buildStrWithoutQuote() },
        attrs = index.attrs.attrs.mapValues { it.value.toString() },
    )
}

private fun indexChangedFields(
    dev: TableIndex,
    test: TableIndex,
    ignoreColumnNameCase: Boolean,
    comparableIndexAttrKeys: Set<String>?,
): List<String> {
    val fields = mutableListOf<String>()
    if (dev.internalCompareIndexName != test.internalCompareIndexName) fields += "name"
    if (dev.type.keyword != test.type.keyword) fields += "type"
    if (!indexColumnListEquals(dev.columnOrElList, test.columnOrElList, ignoreColumnNameCase)) fields += "columns"
    val attrsEqual = if (comparableIndexAttrKeys == null) {
        dev.attrs == test.attrs
    } else {
        dev.attrs.attrs.filterKeys { it in comparableIndexAttrKeys } ==
                test.attrs.attrs.filterKeys { it in comparableIndexAttrKeys }
    }
    if (!attrsEqual) fields += "attrs"
    return fields
}

private fun indexColumnListEquals(a: List<QuoteStr>, b: List<QuoteStr>, ignoreCase: Boolean): Boolean {
    if (a == b) return true
    if (!ignoreCase || a.size != b.size) return false
    return a.indices.all {
        a[it].buildStrWithoutQuote().equals(b[it].buildStrWithoutQuote(), ignoreCase = true)
    }
}

private fun toForeignKeyDefinition(fk: TableForeignKey): ForeignKeyDefinition {
    return ForeignKeyDefinition(
        name = fk.fkName,
        columns = fk.columnNameList,
        referencedTable = fk.referencedTableName,
        referencedColumns = fk.referencedColumnNameList,
        deleteRule = fk.deleteRule,
        updateRule = fk.updateRule,
    )
}

private fun foreignKeyChangedFields(
    dev: TableForeignKey,
    test: TableForeignKey,
    ignoreColumnNameCase: Boolean,
): List<String> {
    val fields = mutableListOf<String>()
    if (dev.fkName != test.fkName) fields += "name"
    if (!stringListEquals(dev.columnNameList, test.columnNameList, ignoreColumnNameCase)) fields += "columns"
    if (dev.referencedTableName != test.referencedTableName) fields += "referencedTable"
    if (!stringListEquals(dev.referencedColumnNameList, test.referencedColumnNameList, ignoreColumnNameCase)) {
        fields += "referencedColumns"
    }
    if (dev.deleteRule != test.deleteRule) fields += "deleteRule"
    if (dev.updateRule != test.updateRule) fields += "updateRule"
    if (dev.attrs != test.attrs) fields += "attrs"
    return fields
}

private fun stringListEquals(a: List<String>, b: List<String>, ignoreCase: Boolean): Boolean {
    if (a == b) return true
    if (!ignoreCase || a.size != b.size) return false
    return a.indices.all { a[it].equals(b[it], ignoreCase = true) }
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
