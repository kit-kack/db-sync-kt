package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.model.LiteRow
import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.utils.Lookup


private val ROW_UPDATE_WHERE_ROW = Lookup<Row, Row>()
private val ROW_UPDATE_SET_ROW = Lookup<Row, Row>()
private val ROW_UPDATE_OUTER_ROW = Lookup<Row, Row>()

class UpdateSqlBuilder (sqlGenerator: SqlGenerator,private val isOnlyUpdateDiffColumn: Boolean = false,val tableRowList: Collection<TableRow>): SqlBuilder(sqlGenerator) {
    private val updateSetColumnNames = this.getAllColumnNames()
    private val updateKeyList: MutableSet<String> = mutableSetOf<String>().apply {
        addAll(sqlGenerator.table.logicPrimaryKeys)
    }


    fun setColumns(vararg columns: String){
        columns.forEach {
            sqlGenerator.table.assertColumnExist(it)
        }
        updateSetColumnNames.clear()
        updateSetColumnNames.addAll(columns)
    }
    fun whereColumns(vararg columns: String){
        columns.forEach {
            sqlGenerator.table.assertColumnExist(it)
        }
        updateKeyList.clear()
        updateKeyList.addAll(columns)
    }

    private fun initUpdateRowList(updateSetColumnNames: Set<String>): List<Row>{
        val setAssignExtraKeys = this.getExtraKeys(Position.SET_ASSIGN)
        val whereAssignExtraKeys = this.getExtraKeys(Position.SET_ASSIGN)
        return tableRowList.map { tableRow ->
            val outerRow = LiteRow()
            // (set) row
            outerRow.attrs[ROW_UPDATE_SET_ROW] = this.computedPosRow(tableRow, Position.SET_ASSIGN,updateSetColumnNames,!isOnlyUpdateDiffColumn,setAssignExtraKeys).also {
                it.attrs[ROW_UPDATE_OUTER_ROW] = outerRow
            }
            // (where) row
            outerRow.attrs[ROW_UPDATE_WHERE_ROW] = this.computedPosRow(tableRow, Position.WHERE_ASSIGN,this.updateKeyList,true,whereAssignExtraKeys).also {
                it.attrs[ROW_UPDATE_OUTER_ROW] = outerRow
            }
            // return
            outerRow
        }

    }


    override fun build(): String {
        val finalUpdateSetColumnNames = mutableSetOf<String>().also {
            it.removeAll(updateKeyList)
            it.addAll(updateSetColumnNames)
            it.addAll(this.getExtraKeys(Position.SET_ASSIGN))
        }

        val finalUpdateKeySet = mutableSetOf<String>().also {
            it.addAll(updateKeyList)
            it.addAll(this.getExtraKeys(Position.WHERE_ASSIGN))
        }
        val outerRowList = this.initUpdateRowList( finalUpdateSetColumnNames )


        // set值相同的进行分组
        val firstOuterRowGroupList = outerRowList.groupBy {
            it.attrs[ROW_UPDATE_SET_ROW]!!
        }

        val finalUpdateKeyList = finalUpdateKeySet.toList()
        val whereRowGroupifyItemList = firstOuterRowGroupList.map { group ->
            groupify(group.value.map { it.attrs[ROW_UPDATE_WHERE_ROW]!! },finalUpdateKeyList)
        }.flatten()

        val prefix = "update ${sqlGenerator.transformedTableName} set "

        return whereRowGroupifyItemList.joinToString("\n") { whereRowGroupifyItem ->
            if(whereRowGroupifyItem.commonKeys == null){
                // 没有分组情况下，使用普通的方式
                whereRowGroupifyItem.tableRowList.joinToString("\n") {
                    val outerRow = it.attrs[ROW_UPDATE_OUTER_ROW]!!
                    prefix +
                            this.computeColumnJoin(outerRow.attrs[ROW_UPDATE_SET_ROW]!!,finalUpdateSetColumnNames," , ",Position.SET_ASSIGN,isOnlyUpdateDiffColumn) +
                            " where ${computeColumnJoin(outerRow.attrs[ROW_UPDATE_WHERE_ROW]!!,finalUpdateKeyList," and ",Position.WHERE_ASSIGN)};"
                }
            }else{
                val remainKeySet = finalUpdateKeyList.subtract(whereRowGroupifyItem.commonKeys)
                val remainKey = remainKeySet.first()
                val firstOuterRow = whereRowGroupifyItem.tableRowList.first().attrs[ROW_UPDATE_OUTER_ROW]!!
                val groupPrefix = if(whereRowGroupifyItem.commonKeys.isEmpty()){
                    ""
                }else{
                    this.computeColumnJoin(firstOuterRow.attrs[ROW_UPDATE_WHERE_ROW]!!, whereRowGroupifyItem.commonKeys, " and ", Position.WHERE_ASSIGN) + " and "
                }
                val baseSetMiddle =
                    this.computeColumnJoin(firstOuterRow.attrs[ROW_UPDATE_SET_ROW]!!,finalUpdateSetColumnNames," , ",Position.SET_ASSIGN,isOnlyUpdateDiffColumn)
                // 最后一个不同字段值使用in (...)方法
                val lastDifferentValueInSql = whereRowGroupifyItem.tableRowList.joinToString(", ") {
                    val outerRow = it.attrs[ROW_UPDATE_OUTER_ROW]!!
                    this.getColumnValue(outerRow.attrs[ROW_UPDATE_WHERE_ROW]!!,remainKey)
                }

                "$prefix$baseSetMiddle where $groupPrefix and ${sqlGenerator.transformIfIsKeyword(remainKey)} in ( $lastDifferentValueInSql );"
            }
        }
    }
}
