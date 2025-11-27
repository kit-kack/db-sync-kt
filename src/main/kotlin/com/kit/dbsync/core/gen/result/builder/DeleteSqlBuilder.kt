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
        // 如果只有一个删除关联字段，优化为 in (...)
        if(deleteKeyList.size == 1){
            val deleteKey = deleteKeyList.first()
            return "$prefix ${sqlGenerator.transformIfIsKeyword(deleteKey)} in ( ${rowList.joinToString(", ") { this.getColumnValue(it,deleteKey) }} );"
        }

        return rowList.joinToString("\n") {
            "$prefix ${this.computeColumnJoin(it,deleteKeyList, " and ")};"
        }
    }

    private fun groupify(rowList: Collection<Row>){
        // 如果只有一个删除关联字段
//        val deleteKeys = deleteKeyList.toList()
//        val countMap = mutableMapOf<String, List<Row>>()
//        for(row in rowList){
//            val key = deleteKeys.map {
//                it to row.getColumnValue(it)
//            }.toList()
//            val keyStr = key.joinToString("_") {
//                it.first + "=" + it.second
//            }
//            countMap.computeIfAbsent(keyStr){
//                mutableListOf<Row>()
//            }.add(row)
//        }
    }

    /**
     * 生成删除关联字段组成的分组
     */
    private fun generateDeleteKeyGroup(): List<List<String>>{
        // 生成2个至(key -1 )个组成的字段
        val deleteKeys = deleteKeyList.toList()
        val groupifyItemList = mutableListOf<List<String>>()
        for (i in 2..< deleteKeys.size){ // size: 6   2-5
            for(j in 0..< (deleteKeys.size - i)){ // 0-4
                groupifyItemList.add(deleteKeys.subList(j, j + i))
            }
        }
        return groupifyItemList
    }


    class GroupifyItem(val rowList: List<Row>,val commonValue: List<Pair<String, Any?>>, val remainKey: String)
}

