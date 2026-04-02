package com.kit.dbsync.core.dialect._common

import com.kit.dbsync.core.model.LiteRow
import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.DmlSqlBuilder
import com.kit.dbsync.core.result.builder.Position
import com.kit.dbsync.core.result.support.GroupifyItem
import com.kit.dbsync.core.result.support.groupify
import com.kit.dbsync.core.utils.Lookup


private val ROW_UPDATE_WHERE_ROW = Lookup<Row, Row>()
private val ROW_UPDATE_SET_ROW = Lookup<Row, Row>()
private val ROW_UPDATE_OUTER_ROW = Lookup<Row, Row>()

/**
 * update数据sql构建器
 */
class UpdateSqlBuilder(
    sqlGenerator: SqlGenerator,
    private val isOnlyUpdateDiffColumn: Boolean = false,
    val tableRowList: Collection<TableRow>
) : DmlSqlBuilder(sqlGenerator) {
    /**
     * 内部update语句set的列，小写存储
     */
    private val lowerUpdateSetColumnSet = this.getAllLowCaseColumnNames().apply {
        removeAll(sqlGenerator.table.lowerLogicPrimaryKeys)
    }

    /**
     * 内部update语句where的列，小写存储
     */
    private val lowerUpdateWhereColumnSet: MutableSet<String> = mutableSetOf<String>().apply {
        addAll(sqlGenerator.table.lowerLogicPrimaryKeys)
    }


    fun set(vararg columns: String) {
        this.overrideLowerColumnSet(lowerUpdateSetColumnSet, columns)
    }

    fun where(vararg columns: String) {
        this.overrideLowerColumnSet(lowerUpdateWhereColumnSet, columns)
    }

    private fun initUpdateRowList(
        lowerFinalUpdateSetColumnSet: MutableSet<String>,
        lowerFinalUpdateWhereColumnSet: MutableSet<String>
    ): List<Row> {
        val setAssignExtraKeys = this.getLowerExtraKey(Position.SET_ASSIGN)
        val whereAssignExtraKeys = this.getLowerExtraKey(Position.SET_ASSIGN)
        val outerRowList = tableRowList.map { tableRow ->
            // 取数的源
            val finalTableRow = if (isOnlyUpdateDiffColumn) {
                tableRow
            } else {
                // 如果不是只更新差异字段（即更新所有字段），需要使用源数据
                tableRow.sourceTableRow ?: tableRow
            }
            val outerRow = LiteRow()
            // (set) row
            outerRow.attrs[ROW_UPDATE_SET_ROW] = this.computedPosRow(
                finalTableRow,
                Position.SET_ASSIGN,
                lowerFinalUpdateSetColumnSet,
                !isOnlyUpdateDiffColumn,
                setAssignExtraKeys
            ).also {
                it.attrs[ROW_UPDATE_OUTER_ROW] = outerRow
            }
            // (where) row
            outerRow.attrs[ROW_UPDATE_WHERE_ROW] = this.computedPosRow(
                finalTableRow,
                Position.WHERE_CONDITION,
                lowerFinalUpdateWhereColumnSet,
                true,
                whereAssignExtraKeys
            ).also {
                it.attrs[ROW_UPDATE_OUTER_ROW] = outerRow
            }
            // return
            outerRow
        }

        // 添加额外的字段
        lowerFinalUpdateSetColumnSet.addAll(setAssignExtraKeys)
        lowerFinalUpdateWhereColumnSet.addAll(whereAssignExtraKeys)

        return outerRowList
    }


    override fun build(): String {
        val lowerFinalUpdateSetColumnSet = mutableSetOf<String>().also {
            it.addAll(lowerUpdateSetColumnSet)
            // 移除掉默认的主键字段赋值
            it.removeAll(lowerUpdateWhereColumnSet)
        }

        val lowerFinalUpdateWhereColumnSet = mutableSetOf<String>().also {
            it.addAll(lowerUpdateWhereColumnSet)
        }
        val outerRowList = this.initUpdateRowList(lowerFinalUpdateSetColumnSet, lowerFinalUpdateWhereColumnSet)


        // set值相同的进行分组
        val firstOuterRowGroupList = outerRowList.groupBy {
            it.attrs[ROW_UPDATE_SET_ROW]!!
        }

        val lowerFinalUpdateWhereColumnList = lowerFinalUpdateWhereColumnSet.toList()
        val whereRowGroupifyItemList = firstOuterRowGroupList.map { group ->
            groupify(
                group.value.map { it.attrs[ROW_UPDATE_WHERE_ROW]!! },
                lowerFinalUpdateWhereColumnList
            )
        }.flatten().toMutableList()
        // 用于合并没有分组的列表
        val allNonGroupRowList = mutableListOf<Row>()
        val iterator = whereRowGroupifyItemList.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (item.commonKeys == null) {
                allNonGroupRowList.addAll(item.tableRowList)
                iterator.remove()
            }
        }
        if (allNonGroupRowList.isNotEmpty()) {
            whereRowGroupifyItemList.add(
                GroupifyItem(
                    allNonGroupRowList,
                    null
                )
            )
        }


        val prefix = "${style("update")} ${sqlGenerator.transformedTableName} ${style("set")} "
        val andLinkStr = style(" and ")

        return whereRowGroupifyItemList.joinToLineString(lowerFinalUpdateWhereColumnSet) { groupifyItem, normal, originRemainKey ->
            if (normal) {
                // 没有分组情况下，使用普通的方式
                groupifyItem.tableRowList.joinToString("\n") {
                    val outerRow = it.attrs[ROW_UPDATE_OUTER_ROW]!!
                    prefix +
                            this.computeColumnJoin(
                                outerRow.attrs[ROW_UPDATE_SET_ROW]!!,
                                lowerFinalUpdateSetColumnSet,
                                ", ",
                                Position.SET_ASSIGN,
                                isOnlyUpdateDiffColumn
                            ) +
                            " ${style("where")} ${
                                computeColumnJoin(
                                    outerRow.attrs[ROW_UPDATE_WHERE_ROW]!!, lowerFinalUpdateWhereColumnSet, andLinkStr,
                                    Position.WHERE_CONDITION
                                )
                            };"
                }
            } else {
                val firstOuterRow = groupifyItem.tableRowList.first().attrs[ROW_UPDATE_OUTER_ROW]!!
                val groupPrefix = if (groupifyItem.commonKeys!!.isEmpty()) {
                    ""
                } else {
                    this.computeColumnJoin(
                        firstOuterRow.attrs[ROW_UPDATE_WHERE_ROW]!!,
                        groupifyItem.commonKeys,
                        andLinkStr,
                        Position.WHERE_CONDITION
                    ) + andLinkStr
                }
                val baseSetMiddle =
                    this.computeColumnJoin(
                        firstOuterRow.attrs[ROW_UPDATE_SET_ROW]!!,
                        lowerFinalUpdateSetColumnSet,
                        ", ",
                        Position.SET_ASSIGN,
                        isOnlyUpdateDiffColumn
                    )
                // 最后一个不同字段值使用in (...)方法
                val lastDifferentValueInSql = groupifyItem.tableRowList.joinToString(", ") {
                    val outerRow = it.attrs[ROW_UPDATE_OUTER_ROW]!!
                    this.getColumnValue(outerRow.attrs[ROW_UPDATE_WHERE_ROW]!!, originRemainKey!!.lowercase())
                }

                "$prefix$baseSetMiddle ${style("where")} $groupPrefix${sqlGenerator.transformIfIsKeyword(originRemainKey!!)} ${
                    style(
                        "in"
                    )
                } ( $lastDifferentValueInSql );"
            }
        }


    }
}