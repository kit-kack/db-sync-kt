package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.model.Row

internal class UpdateSqlBuilder (sqlGenerator: SqlGenerator,private val isOnlyUpdateDiffColumn: Boolean = false): SqlBuilder(sqlGenerator) {
    private val updateKeyList: MutableSet<String> = mutableSetOf<String>().apply {
        addAll(sqlGenerator.table.logicPrimaryKeys)
    }
    fun columns(vararg columns: String){
        columns.forEach {
            sqlGenerator.table.assertColumnExist(it)
        }
        updateKeyList.clear()
        updateKeyList.addAll(columns)
    }

    override fun build(rowList: Collection<Row>): String {
        val updateSetColumnNames = this.getAllColumnNames().also {
            it.removeAll(updateKeyList)
            it.addAll(assignColumnOriginSqlContextValueMap.keys)
            it.addAll(assignColumnOriginSqlContextValueMap.keys)
        }
        return rowList.joinToString("\n"){
            "update ${sqlGenerator.transformedTableName} set " +
                    this.computeColumnJoin(it,updateSetColumnNames," , ",Position.ASSIGN,isOnlyUpdateDiffColumn) +
                    " where ${computeColumnJoin(it,updateKeyList," and ",Position.ASSIGN)};"
        }
    }
}
