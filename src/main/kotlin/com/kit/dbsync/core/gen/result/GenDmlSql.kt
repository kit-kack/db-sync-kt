// Created by kitkack on 2025/7/6.
package com.kit.dbsync.core.gen.result

import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.Table
import java.util.*

/**
 * 如果可以生成dml语句，返回生成的sql语句，否则返回null
 */
@Suppress("unchecked_cast")
internal fun SqlGenerator.genDmlSql(sqlType: SqlType<*>,params: Any?): Optional<SqlResult>?{
    if(sqlType.statementType != StatementType.DML || params !is Collection<*>){
        return null
    }
    val rowList = params as Collection<Row>
    if(rowList.isEmpty()){
        return Optional.empty<SqlResult>()
    }

    return when(sqlType){
        SqlType.BATCH_INSERT -> genBatchInsertSql(rowList)
        SqlType.BATCH_INSERT_WITHOUT_DELETE -> genBatchInsertSql(rowList,false)
        SqlType.BATCH_DELETE -> genBatchDeleteSql(rowList)
        SqlType.BATCH_DELETE_GROUP -> genBatchDeleteGroupSql(rowList)
        SqlType.BATCH_UPDATE_ALL -> genBatchUpdateSql(rowList,false)
        SqlType.BATCH_UPDATE_DIFF -> genBatchUpdateSql(rowList,true)
        else -> null
    }?.let{
        Optional.of(SqlResult(sqlType,it))
    }
}


/**
 * 获取所有列名
 */
private fun Table.getAllColumnNames(): MutableSet<String> {
    return this.columnList.map {
        it.columnName
    }.toMutableSet()
}


/**
 * 生成批量更新语句
 * @param isOnlyUpdateDiffColumn 是否只更新差异列
 */
private fun SqlGenerator.genBatchUpdateSql(rowList: Collection<Row>, isOnlyUpdateDiffColumn: Boolean): String {
    val updateSetColumnNames = table.getAllColumnNames().also {
        it.removeAll(table.logicPrimaryKeys)
    }
    return rowList.joinToString("\n"){
        "update ${this.transformedTableName} set " +
        computeColumnJoin(it,updateSetColumnNames," , ",isOnlyUpdateDiffColumn) +
        " where ${computeColumnJoin(it,table.logicPrimaryKeys," and ")};"
    }
}

/**
 * 生成批量删除语句
 */
private fun SqlGenerator.genBatchDeleteSql(rowList: Collection<Row>): String{
    val primaryKeys = table.logicPrimaryKeys
    val prefix = "delete from ${this.transformedTableName} where"
    // 如果只有一个主键，优化为 in (...)
    if(primaryKeys.size == 1){
        val primaryKey = primaryKeys.first()
        return "$prefix ${transformIfIsKeyword(primaryKey)} in ( ${rowList.joinToString(", ") { getColumnValue(it,primaryKey) }} );"
    }

    return rowList.joinToString("\n") {
        "$prefix ${computeColumnJoin(it,primaryKeys, " and ")};"
    }
}

private fun SqlGenerator.genBatchDeleteGroupSql(groupRowList: Collection<Row>): String {
    val prefix = "delete from ${this.transformedTableName} where"

    val columnList = groupRowList.first().keys

    // 如果只有一个字段，优化为 in (...)
    if(columnList.size == 1){
        val column = columnList.first()
        return "$prefix ${transformIfIsKeyword(column)} in ( ${groupRowList.joinToString(", ") { getColumnValue(it,column) }} );"
    }
    return groupRowList.joinToString("\n"){
        "$prefix (${computeColumnJoin(it,columnList," and ")});"
    }
}


/**
 * 生成批量插入语句
 * @param firstGenerateDeleteSt 是否在前面生成删除语句
 */
private fun SqlGenerator.genBatchInsertSql(rowList: Collection<Row>, firstGenerateDeleteSt: Boolean = true): String{
    val allColumnNames = table.getAllColumnNames()
    val prefix = "insert into ${this.transformedTableName}(${
        allColumnNames.joinToString(",") {
            transformIfIsKeyword(
                it
            )
        }
    })  values("

    return rowList.joinToString("\n"){
        "$prefix ${computeColumnJoin(it,allColumnNames,",", ignoredColumnName = true)} );"
    }.let {
        if(firstGenerateDeleteSt) genBatchDeleteSql(rowList) + "\n" + it else it
    }
}






