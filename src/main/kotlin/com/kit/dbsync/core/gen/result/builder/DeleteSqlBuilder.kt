package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.model.TableRow



class DeleteSqlBuilder (sqlGenerator: SqlGenerator,deleteKeyList: Collection<String>,val tableRowList: Collection<TableRow>): SqlBuilder(sqlGenerator) {
    internal val internalDeleteKeyList = mutableSetOf<String>().also {
        it.addAll(deleteKeyList)
    }
    fun columns(vararg columns: String){
        columns.forEach {
            sqlGenerator.table.assertColumnExist(it)
        }
        internalDeleteKeyList.clear()
        internalDeleteKeyList.addAll(columns)
    }


    override fun build(): String {
        val whereRowList = this.mapToPosRowList(tableRowList, Position.WHERE_ASSIGN,internalDeleteKeyList)
        val prefix = "delete from ${sqlGenerator.transformedTableName} where"
        val groupifyItemList = groupify(whereRowList,internalDeleteKeyList.toList())

        return groupifyItemList.joinToString("\n") { groupifyItem ->
            if(groupifyItem.commonKeys == null){
                // 没有分组情况下，使用普通的方式
                groupifyItem.tableRowList.joinToString("\n") {
                    "$prefix ${this.computeColumnJoin(it,internalDeleteKeyList, " and ", Position.WHERE_ASSIGN)};"
                }
            }else{
                val remainKeySet = internalDeleteKeyList.subtract(groupifyItem.commonKeys)
                val remainKey = remainKeySet.first()
                val firstRow = groupifyItem.tableRowList.first()
                val groupPrefix = if(groupifyItem.commonKeys.isEmpty()){
                    ""
                }else{
                    this.computeColumnJoin(firstRow, groupifyItem.commonKeys, " and ", Position.WHERE_ASSIGN) + " and "
                }

                // 最后一个不同字段值使用in (...)方法
                val lastDifferentValueInSql = groupifyItem.tableRowList.joinToString(", ") {
                    this.getColumnValue(it,remainKey)
                }

                "$prefix $groupPrefix${sqlGenerator.transformIfIsKeyword(remainKey)} in ( $lastDifferentValueInSql );"
            }
        }
    }
}

