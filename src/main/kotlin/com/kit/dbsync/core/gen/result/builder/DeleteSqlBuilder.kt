package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.model.Row

internal class DeleteSqlBuilder (sqlGenerator: SqlGenerator,private val deleteKeyList: MutableSet<String>): SqlBuilder(sqlGenerator) {
    fun columns(vararg columns: String){
        columns.forEach {
            sqlGenerator.table.assertColumnExist(it)
        }
        deleteKeyList.clear()
        deleteKeyList.addAll(columns)
    }


    override fun build(rowList: Collection<Row>): String {
        val prefix = "delete from ${sqlGenerator.transformedTableName} where"
        val groupifyItemList = groupify(rowList,deleteKeyList.toList())

        return groupifyItemList.joinToString("\n") { groupifyItem ->
            if(groupifyItem.commonKeys == null){
                // 没有分组情况下，使用普通的方式
                groupifyItem.rowList.joinToString("\n") {
                    "$prefix ${this.computeColumnJoin(it,deleteKeyList, " and ", Position.ASSIGN)};"
                }
            }else{
                val remainKeySet = deleteKeyList.subtract(groupifyItem.commonKeys)
                val remainKey = remainKeySet.first()
                val firstRow = groupifyItem.rowList.first()
                val groupPrefix = this.computeColumnJoin(firstRow, groupifyItem.commonKeys, " and ", Position.ASSIGN)

                // 最后一个不同字段值使用in (...)方法
                val lastDifferentValueInSql = groupifyItem.rowList.joinToString(", ") {
                    this.getColumnValue(it,Position.VALUE,remainKey)
                }

                "$prefix $groupPrefix and ${sqlGenerator.transformIfIsKeyword(remainKey)} in ( $lastDifferentValueInSql );"
            }
        }
    }
}

