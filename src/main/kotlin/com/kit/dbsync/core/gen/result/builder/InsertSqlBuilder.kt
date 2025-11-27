package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.model.Row
internal class InsertSqlBuilder (sqlGenerator: SqlGenerator,): SqlBuilder(sqlGenerator) {
    private val insertColumnNames = this.getAllColumnNames()

    fun columns(vararg columns: String){
        columns.forEach {
            sqlGenerator.table.assertColumnExist(it)
        }
        insertColumnNames.clear()
        insertColumnNames.addAll(columns)
    }


    override fun build(rowList: Collection<Row>): String {
        val prefix = "insert into ${sqlGenerator.transformedTableName}(${
            insertColumnNames.joinToString(",") {
                sqlGenerator.transformIfIsKeyword(
                    it
                )
            }
        })  values("

        return rowList.joinToString("\n"){
            "$prefix ${this.computeColumnJoin(it,insertColumnNames,",", ignoredColumnName = true)} );"
        }
    }


}
