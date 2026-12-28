package com.kit.dbsync.core.dialect.common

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
class UpdateSqlBuilder: DmlSqlBuilder {
    private val isOnlyUpdateDiffColumn: Boolean
    private val tableRowList: Collection<TableRow>

    /**
     * 内部update语句set的列，小写存储
     */
    private val lowerUpdateSetColumnSet: MutableSet<String>

    /**
     * 内部update语句where的列，小写存储
     */
    private val lowerUpdateWhereColumnSet: MutableSet<String>

    constructor(sqlGenerator: SqlGenerator,
                tableRowList: Collection<TableRow>,
                isOnlyUpdateDiffColumn: Boolean = false,
                manualMode: Boolean = false,
                lowerLogicPrimaryKeys: Collection<String> = emptyList(),
    ) : super(sqlGenerator) {
        // manual模式下不进行初始赋值
        if(manualMode){
            this.lowerUpdateSetColumnSet = mutableSetOf()
            this.lowerUpdateWhereColumnSet = mutableSetOf()
        }else{
            // 默认update全部列（排除keys）
            this.lowerUpdateSetColumnSet = this.getAllLowCaseColumnNames().apply {
                removeAll(lowerLogicPrimaryKeys)
            }
            // 默认使用keys
            this.lowerUpdateWhereColumnSet = mutableSetOf<String>().apply {
                addAll(lowerLogicPrimaryKeys)
            }
        }


        this.isOnlyUpdateDiffColumn = isOnlyUpdateDiffColumn
        this.tableRowList = tableRowList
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
        val whereAssignExtraKeys = this.getLowerExtraKey(Position.WHERE_CONDITION)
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

        return this.joinToLineString(whereRowGroupifyItemList,lowerFinalUpdateWhereColumnSet) { groupifyItem, normal, originRemainKey ->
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
                // 最后一个不同字段值使用in (...)方法，超过单条 IN 上限时拆成多条语句
                val lastDifferentValues = groupifyItem.tableRowList.map {
                    val outerRow = it.attrs[ROW_UPDATE_OUTER_ROW]!!
                    this.getColumnValue(outerRow.attrs[ROW_UPDATE_WHERE_ROW]!!, originRemainKey!!.lowercase())
                }
                val originColumn = sqlGenerator.transformIfIsKeyword(originRemainKey!!)

                this.chunkInClauseValues(lastDifferentValues).joinToString("\n") { values ->
                    "$prefix$baseSetMiddle ${style("where")} $groupPrefix$originColumn ${
                        style(
                            "in"
                        )
                    } ( ${values.joinToString(", ")} );"
                }
            }
        }


    }
}