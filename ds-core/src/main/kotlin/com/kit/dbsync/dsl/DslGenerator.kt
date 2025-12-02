// Created by kitkack on 2025/11/20.
package com.kit.dbsync.dsl

import com.kit.dbsync.dsl.support.DslTable
import com.kit.dbsync.dsl.support.FuncContextWithParent
import org.springframework.expression.spel.standard.SpelExpressionParser
private val parser = SpelExpressionParser()
fun generateDslSql(tableList: List<DslTable>) =  runUseTable {
    val rootContext = FuncContextWithParent()
    for (table in tableList) {
        recurseMockTable(table,rootContext)
    }
}

fun RunUseTable.recurseMockTable(table: DslTable, context: FuncContextWithParent){

    val nowMockTable = useTable(table.tableName)
    table.columns.forEach { (columnName, columnValue) ->
        if(columnValue.expr.isNullOrBlank()){
            nowMockTable.column(columnName,columnValue.value)
        }else{
            // 递归计算表达式
            val expr = columnValue.expr.trim()
            val value = parser.parseRaw(expr).getValue(context)
            nowMockTable.column(columnName,value)
        }
    }

    nowMockTable.invoke()

    // 递归遍历子表
    if(table.children.isNullOrEmpty()){
        return
    }
    val funcContext = FuncContextWithParent(nowMockTable.columns)
    for (childTable in table.children) {
        recurseMockTable(childTable, funcContext)
    }
}