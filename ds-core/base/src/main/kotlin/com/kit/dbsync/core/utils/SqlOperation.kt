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
                val ctx = SqlContext()
                ctx.sql.append(other)
                Operation(parent,OperationType.MIXED, context = ctx)
            }

            OperationType.PARAM -> {
                val ctx = SqlContext()
                if(parent.outputType == OutputType.JDBC_QUERY){
                    // 这里为 JDBC_QUERY
                    ctx.sql.append("?${other}")
                    ctx.paramsList = mutableListOf( pair!!.second)
                }else{
                    // 这里为 SPRING_NAME_QUERY
                    ctx.sql.append(":${pair!!.first}${other}")
                    ctx.paramsMap[pair.first] = pair.second
                }
                Operation(parent,OperationType.MIXED, context = ctx)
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
                        val ctx = SqlContext()

                        if(parent.outputType == OutputType.JDBC_QUERY){
                            // 这里为 JDBC_QUERY
                            ctx.sql.append("??")
                            ctx.paramsList = listOf(pair!!.second,other.pair!!.second)
                        }else{
                            // 这里为 SPRING_NAME_QUERY
                            ctx.sql.append(":${pair!!.first}:${other.pair!!.first}")
                            ctx.paramsMap[pair.first] = pair.second
                            ctx.paramsMap[other.pair.first] = other.pair.second
                        }

                        Operation(parent,OperationType.MIXED, context = ctx)
                    }

                    OperationType.MIXED -> {
                        if(parent.outputType == OutputType.JDBC_QUERY){
                            // 这里为 JDBC_QUERY
                            context!!.sql.append("?")
                            val list = context!!.paramsList.toMutableList()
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

                        val ctx = SqlContext()
                        val otherContext = other.context!!
                        if(parent.outputType == OutputType.JDBC_QUERY){
                            // 这里为 JDBC_QUERY
                            ctx.sql.append("?").append(otherContext.sql)

                            val list = mutableListOf<Any>()
                            list.add(pair!!.second)
                            list.add(otherContext.paramsList)
                            ctx.paramsList = list
                        }else{
                            // 这里为 SPRING_NAME_QUERY
                            ctx.sql.append(":${pair!!.first}").append(otherContext.sql)
                            ctx.paramsMap[pair.first] = pair.second
                            ctx.paramsMap.putAll(otherContext.paramsMap)
                        }

                        Operation(parent,OperationType.MIXED, context = ctx)
                    }

                    OperationType.MIXED -> {
                        val otherContext = other.context!!

                        context!!.sql.append(otherContext.sql)
                        if(parent.outputType == OutputType.JDBC_QUERY){
                            // 这里为 JDBC_QUERY
                            val list = context!!.paramsList.toMutableList()
                            list.addAll(otherContext.paramsList)
                            context.paramsList = list
                        }else{
                            // 这里为 SPRING_NAME_QUERY
                            context!!.paramsMap.putAll(otherContext.paramsMap)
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
        val ctx = SqlContext()
        ctx.sql.append(
            if(outputType == OutputType.GENERATE){
                sqlGenerator.transformedTableName
            }else{
                getFullScopeTableNameFn?.invoke(sqlGenerator.table.tableName) ?: sqlGenerator.table.tableName
            }
        )
        return Operation(this,OperationType.MIXED, context = ctx)
    }

    fun table(tableName: String): Operation {
        val ctx = SqlContext()
        ctx.sql.append(
            if(outputType == OutputType.GENERATE){
                sqlGenerator.getTransformedTableName(tableName)
            }else{
                getFullScopeTableNameFn?.invoke(tableName) ?: tableName
            }
        )
        return Operation(this,OperationType.MIXED, context = ctx)
    }

    fun param(value: Any): Operation {
        return param("param" + count.incrementAndGet(),value)
    }

    fun param(name: String, value: Any,tableColumnType: TableColumnType = TableColumnType.TEXT_TYPE): Operation {
        if(outputType == OutputType.GENERATE){
            val ctx = SqlContext()
            ctx.sql.append(sqlGenerator.translateEscapeCharsWhenStorage(value,tableColumnType))
            return Operation(this,OperationType.MIXED, context = ctx)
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
