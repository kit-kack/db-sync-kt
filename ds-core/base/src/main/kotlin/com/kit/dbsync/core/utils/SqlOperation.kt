// Created by kitkack on 2026/7/4.
package com.kit.dbsync.core.utils

import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlGenerator
import java.util.concurrent.atomic.AtomicInteger

enum class OperationType {
    START, PARAM, MIXED
}
 enum class OutputType{
    JDBC_QUERY,SPRING_NAME_QUERY,GENERATE
}
class SqlContext internal constructor(){
    val sql = StringBuilder()
    val paramsMap = mutableMapOf<String, Any>()
    var paramsList = emptyList<Any>()
}

class Operation  internal constructor(
    internal val parent: SqlOperation,
    internal val operationType: OperationType,
    internal val pair: Pair<String, Any>? = null,
    internal val context: SqlContext? = null,
) {


    operator fun plus(other: String): Operation {
        return when (operationType) {
            OperationType.START -> {
                val context = SqlContext()
                context.sql.append(other)
                Operation(parent,OperationType.MIXED, context = context)
            }

            OperationType.PARAM -> {
                val context = SqlContext()
                if(parent.outputType == OutputType.JDBC_QUERY){
                    // 这里为 JDBC_QUERY
                    context.sql.append("?${other}")
                    context.paramsList = mutableListOf( pair!!.second)
                }else{
                    // 这里为 SPRING_NAME_QUERY
                    context.sql.append(":${pair!!.first}${other}")
                    context.paramsMap[pair.first] = pair.second
                }
                Operation(parent,OperationType.MIXED, context = context)
            }

            OperationType.MIXED -> {
                context!!.sql.append(other)
                this
            }
        }
    }

    operator fun plus(other: Operation): Operation {
        check(this.parent === other.parent){
            "Operation必须在同一个SqlOperation中被创建组合使用"
        }

        return when (other.operationType) {
            OperationType.START -> {
                this
            }

            OperationType.PARAM -> {
                when (operationType) {
                    OperationType.START -> this
                    OperationType.PARAM -> {
                        val context = SqlContext()

                        if(parent.outputType == OutputType.JDBC_QUERY){
                            // 这里为 JDBC_QUERY
                            context.sql.append("??")
                            context.paramsList = listOf(pair!!.second,other.pair!!.second)
                        }else{
                            // 这里为 SPRING_NAME_QUERY
                            context.sql.append(":${pair!!.first}:${other.pair!!.first}")
                            context.paramsMap[pair.first] = pair.second
                            context.paramsMap[other.pair.first] = other.pair.second
                        }

                        Operation(parent,OperationType.MIXED, context = context)
                    }

                    OperationType.MIXED -> {
                        if(parent.outputType == OutputType.JDBC_QUERY){
                            // 这里为 JDBC_QUERY
                            context!!.sql.append("?")
                            val list = context.paramsList.toMutableList()
                            list.add(other.pair!!.second)
                            context.paramsList = list
                        }else{
                            // 这里为 SPRING_NAME_QUERY
                            context!!.sql.append(":${other.pair!!.first}")
                            context.paramsMap[other.pair.first] = other.pair.second
                        }

                        this
                    }
                }
            }

            OperationType.MIXED -> {
                when (operationType) {
                    OperationType.START -> this
                    OperationType.PARAM -> {

                        val context = SqlContext()
                        val otherContext = other.context!!
                        if(parent.outputType == OutputType.JDBC_QUERY){
                            // 这里为 JDBC_QUERY
                            context.sql.append("?").append(otherContext.sql)

                            val list = mutableListOf<Any>()
                            list.add(pair!!.second)
                            list.add(otherContext.paramsList)
                            context.paramsList = list
                        }else{
                            // 这里为 SPRING_NAME_QUERY
                            context.sql.append(":${pair!!.first}").append(otherContext.sql)
                            context.paramsMap[pair.first] = pair.second
                            context.paramsMap.putAll(otherContext.paramsMap)
                        }

                        Operation(parent,OperationType.MIXED, context = context)
                    }

                    OperationType.MIXED -> {
                        val otherContext = other.context!!

                        context!!.sql.append(otherContext.sql)
                        if(parent.outputType == OutputType.JDBC_QUERY){
                            // 这里为 JDBC_QUERY
                            val list = context.paramsList.toMutableList()
                            list.addAll(otherContext.paramsList)
                            context.paramsList = list
                        }else{
                            // 这里为 SPRING_NAME_QUERY
                            context.paramsMap.putAll(otherContext.paramsMap)
                        }

                        this
                    }
                }
            }
        }
    }
}

class SqlOperation (
    private val sqlGenerator: SqlGenerator,
    internal val outputType: OutputType = OutputType.SPRING_NAME_QUERY,
    private val getFullScopeTableNameFn: ((String) -> String)? = null
    ) {
    private val count = AtomicInteger(0)

    fun start(): Operation {
        return Operation(this, OperationType.START)
    }

    fun none(): Operation {
        return Operation(this, OperationType.START)
    }

    fun table(): Operation {
        val context = SqlContext()
        context.sql.append(
            if(outputType == OutputType.GENERATE){
                sqlGenerator.transformedTableName
            }else{
                getFullScopeTableNameFn?.invoke(sqlGenerator.table.tableName) ?: sqlGenerator.table.tableName
            }
        )
        return Operation(this,OperationType.MIXED, context = context)
    }

    fun table(tableName: String): Operation {
        val context = SqlContext()
        context.sql.append(
            if(outputType == OutputType.GENERATE){
                sqlGenerator.getTransformedTableName(tableName)
            }else{
                getFullScopeTableNameFn?.invoke(tableName) ?: tableName
            }
        )
        return Operation(this,OperationType.MIXED, context = context)
    }

    fun param(value: Any): Operation {
        return param("param" + count.incrementAndGet(),value)
    }

    fun param(name: String, value: Any,tableColumnType: TableColumnType = TableColumnType.TEXT_TYPE): Operation {
        if(outputType == OutputType.GENERATE){
            val context = SqlContext()
            context.sql.append(sqlGenerator.translateEscapeCharsWhenStorage(value,tableColumnType))
            return Operation(this,OperationType.MIXED, context = context)
        }
        return Operation(this,OperationType.PARAM, name to value)
    }


}

typealias SqlLambda = SqlOperation.() -> Operation
typealias SqlLambdaWithEnv = SqlOperation.(env: Env) -> Operation

fun resolveContextFromOperation(parent: SqlOperation,operation: Operation): SqlContext? {
    check(operation.parent === parent){
        "Operation只能被提供的SqlOperation对象来创建"
    }
    return operation.context
}