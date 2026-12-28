package com.kit.dbsync.core.dialect.common

import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.DmlSqlBuilder
import com.kit.dbsync.core.result.builder.Position
import com.kit.dbsync.core.result.support.groupify

/**
 * delete数据sql构建器
 * @param sqlGenerator 内部工具类
 * @param deleteKeyList 初始传入的delete语句where列，一般情况下为相应表的主键列表
 * @param tableRowList 数据行列表
 */
class DeleteSqlBuilder(
    sqlGenerator: SqlGenerator,
    deleteKeyList: Collection<String>,
    val tableRowList: Collection<TableRow>
) : DmlSqlBuilder(sqlGenerator) {
    /**
     * 内部delete语句where的列，小写存储
     */
    internal val lowerInternalDeleteWhereSet = mutableSetOf<String>().also {
        it.addAll(deleteKeyList.map { key -> key.lowercase() })
    }

    /**
     * 覆盖delete的where列
     */
    fun where(vararg columns: String) {
        this.overrideLowerColumnSet(lowerInternalDeleteWhereSet, columns)
    }


    override fun build(): String {
        val whereRowList = this.mapToPosRowList(
            tableRowList,
            Position.WHERE_CONDITION,
            lowerInternalDeleteWhereSet
        )
        val prefix = "${style("delete from ")}${sqlGenerator.transformedTableName} ${style("where")}"
        // 可以抽取where的相同条件进行分组
        val groupifyItemList = groupify(
            whereRowList,
            lowerInternalDeleteWhereSet.toList()
        )
        val andLinkStr = style(" and ")

        return this.joinToLineString(groupifyItemList,lowerInternalDeleteWhereSet) { groupifyItem, normal, originRemainKey ->
            if (normal) {
                // 没有分组情况下，使用普通的方式
                groupifyItem.tableRowList.joinToString("\n") {
                    "$prefix ${
                        this.computeColumnJoin(
                            it,
                            lowerInternalDeleteWhereSet,
                            andLinkStr,
                            Position.WHERE_CONDITION
                        )
                    };"
                }
            } else {
                val firstRow = groupifyItem.tableRowList.first()
                val groupPrefix = if (groupifyItem.commonKeys!!.isEmpty()) {
                    ""
                } else {
                    this.computeColumnJoin(
                        firstRow,
                        groupifyItem.commonKeys,
                        andLinkStr,
                        Position.WHERE_CONDITION
                    ) + andLinkStr
                }

                // 最后一个不同字段值使用in (...)方法，超过单条 IN 上限时拆成多条语句
                val lastDifferentValues = groupifyItem.tableRowList.map {
                    this.getColumnValue(it, originRemainKey!!.lowercase())
                }
                val originColumn = sqlGenerator.transformIfIsKeyword(originRemainKey!!)

                this.chunkInClauseValues(lastDifferentValues).joinToString("\n") { values ->
                    "$prefix $groupPrefix$originColumn ${style("in")} ( ${values.joinToString(", ")} );"
                }
            }

        }


    }
}