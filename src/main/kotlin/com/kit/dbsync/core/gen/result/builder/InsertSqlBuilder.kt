package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.model.TableRow
class InsertSqlBuilder (sqlGenerator: SqlGenerator,val tableRowList: Collection<TableRow>): SqlBuilder(sqlGenerator) {
    private val insertColumnNames = this.getAllColumnNames()

    fun columns(vararg columns: String){
        columns.forEach {
            sqlGenerator.table.assertColumnExist(it)
        }
        insertColumnNames.clear()
        insertColumnNames.addAll(columns)
    }


    override fun build(): String {
        val valueRowList = this.mapToPosRowList(tableRowList, Position.VALUE,insertColumnNames)
        val prefix = "insert into ${sqlGenerator.transformedTableName}(${
            insertColumnNames.joinToString(",") {
                sqlGenerator.transformIfIsKeyword(
                    it
                )
            }
        })  values("

        return valueRowList.joinToString("\n"){
            "$prefix ${this.computeColumnJoin(it,insertColumnNames,",", Position.VALUE)} );"
        }
    }


}
