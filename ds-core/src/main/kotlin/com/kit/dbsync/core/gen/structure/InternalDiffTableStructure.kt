// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.gen.structure

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumn


/**
 * 对比表结构差异生成ddl语句
 */
internal fun internalDiffTableStructure(configFlyweight: ConfigFlyweight,devTable: Table,testTable: Table): Chain{
    //  val sqlGenerator = this.configFlyweight.getSqlGenerator(devTable)
    val chain = Chain(devTable.tableName)
    // TODO: 1.对比表注释
    //    if(devTable.tableComment != testTable.tableComment && !devTable.tableComment.isNullOrBlank()){
    //        chain.collect(SqlType.MODIFY_TABLE_COMMENT,devTable.tableComment)
    //    }

    // 2.对比表字段
    // 获取测试环境所有的字段
    val testColumnMap = convertColumnListToMap(testTable.columnList)
    // 遍历开发环境的所有字段
    devTable.columnList.forEach {
        val testTableColumn = testColumnMap.remove(it.columnName)

        if(testTableColumn == null){
            // 测试环境没有该字段，需要新增字段
            // 新增字段
            chain.collect(SqlType.ADD_COLUMN, it)
        }else if(it.columnType.humanReadableType != testTableColumn.columnType.humanReadableType){
            // 字段类型不一致，需要修改字段类型
            chain.collect(SqlType.MODIFY_COLUMN, it)
        }
    }

    // testColumnMap剩余的字段在 开发环境中没有，所以需要进行删除
    testColumnMap.values.forEach {
        // 删除字段
        chain.collect(SqlType.DROP_COLUMN, it)
    }

    return chain
}

/**
 * 将字段列表转换为map
 */
private fun convertColumnListToMap(columnList: List<TableColumn>): MutableMap<String, TableColumn> {
    return columnList.associateByTo(mutableMapOf()) {
        it.columnName
    }
}
