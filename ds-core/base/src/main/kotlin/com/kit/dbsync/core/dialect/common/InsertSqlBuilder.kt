package com.kit.dbsync.core.dialect.common

import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.DmlSqlBuilder
import com.kit.dbsync.core.result.builder.Position

/**
 * insert语句构建器
 * @param sqlGenerator 内部工具类
 * @param tableRowList 数据行列表
 */
class InsertSqlBuilder(
    sqlGenerator: SqlGenerator,
    val tableRowList: Collection<TableRow>
) :
    DmlSqlBuilder(sqlGenerator) {
    /**
     * 内部insert语句的列，小写存储
     */
    private val lowerInsertColumnSet = this.getAllLowCaseColumnNames()

    /**
     * 覆盖insert语句的列
     */
    fun columns(vararg columns: String) {
        this.overrideLowerColumnSet(lowerInsertColumnSet, columns)
    }


    override fun build(): String {
        val valueRowList = this.mapToPosRowList(
            tableRowList,
            Position.VALUE,
            lowerInsertColumnSet
        )
        val prefix = "${style("insert into")} ${sqlGenerator.transformedTableName}(${
            lowerInsertColumnSet.joinToString(", ") {
                sqlGenerator.transformIfIsKeyword(
                    sqlGenerator.table.getOriginColumnName(it)
                )
            }
        }) ${style("values")}"


        return valueRowList.joinToString("\n") {
            "$prefix (${
                this.computeColumnJoin(
                    it,
                    lowerInsertColumnSet,
                    ", ",
                    Position.VALUE
                )
            });"
        }
    }


}
