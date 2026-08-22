// Created by kitkack on 2026/7/4.
package com.kit.dbsync.core.utils

import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlGenerator
import java.util.concurrent.atomic.AtomicInteger

enum class OperationType {
    START,
    PARAM,
    MIXED
}
 enum class OutputType{
    QUERY,GENERATE
}
class SqlContext {
    val sql = StringBuilder()
    val params = mutableMapOf<String, Any?>()
}

class Operation(
    internal val operationType: OperationType,
    internal val pair: Pair<String, Any?>? = null,
    internal val context: SqlContext? = null,
) {

    companion object {
        internal val START = Operation(OperationType.START)
    }

    operator fun plus(other: String): Operation {
        return when (operationType) {
            OperationType.START -> {
                val context = SqlContext()
                context.sql.append(other)
                Operation(OperationType.MIXED, context = context)
            }

            OperationType.PARAM -> {
                val context = SqlContext()
                context.sql.append(":${pair!!.first}${other}")
                context.params[pair.first] = pair.second
                Operation(OperationType.MIXED, context = context)
            }

            OperationType.MIXED -> {
                context!!.sql.append(other)
                this
            }
        }
    }

    operator fun plus(other: Operation): Operation {
        return when (other.operationType) {
            OperationType.START -> {
                this
            }

            OperationType.PARAM -> {
                when (operationType) {
                    OperationType.START -> this
                    OperationType.PARAM -> {
                        val context = SqlContext()
                        context.sql.append(":${pair!!.first}:${other.pair!!.first}")
                        context.params[pair.first] = pair.second
                        context.params[other.pair.first] = other.pair.second
                        Operation(OperationType.MIXED, context = context)
                    }

                    OperationType.MIXED -> {
                        context!!.sql.append(":${other.pair!!.first}")
                        context.params[other.pair.first] = other.pair.second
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
                        context.sql.append(":${pair!!.first}").append(otherContext.sql)
                        context.params[pair.first] = pair.second
                        context.params.putAll(otherContext.params)
                        Operation(OperationType.MIXED, context = context)
                    }

                    OperationType.MIXED -> {
                        val otherContext = other.context!!
                        context!!.sql.append(otherContext.sql)
                        context.params.putAll(otherContext.params)
                        this
                    }
                }
            }
        }
    }
}

class SqlOperation (
    private val outputType: OutputType = OutputType.QUERY,
    private val sqlGenerator: SqlGenerator) {
    private val count = AtomicInteger(0)

    fun start(): Operation {
        return Operation.START
    }

    fun none(): Operation {
        return Operation.START
    }

    fun table(): Operation {
        val context = SqlContext()
        context.sql.append(if(outputType == OutputType.QUERY) "[[${sqlGenerator.table.tableName}]]" else sqlGenerator.transformedTableName)
        return Operation(OperationType.MIXED, context = context)
    }

    fun table(tableName: String): Operation {
        val context = SqlContext()
        context.sql.append(if(outputType == OutputType.QUERY) "[[$tableName]]" else sqlGenerator.getTransformedTableName(tableName))
        return Operation(OperationType.MIXED, context = context)
    }

    fun param(value: Any?): Operation {
        return param("param" + count.incrementAndGet(),value)
    }

    fun param(name: String, value: Any?,tableColumnType: TableColumnType = TableColumnType.TEXT_TYPE): Operation {
        if(outputType == OutputType.GENERATE){
            val context = SqlContext()
            if(value == null){
                context.sql.append(sqlGenerator.style("null"))
            }else{
                context.sql.append(sqlGenerator.translateEscapeCharsWhenStorage(value,tableColumnType))
            }
            return Operation(OperationType.MIXED, context = context)
        }
        return Operation(OperationType.PARAM, name to value)
    }


}

typealias SqlLambda = SqlOperation.() -> Operation
typealias SqlLambdaWithEnv = SqlOperation.(env: Env) -> Operation

fun resolveContextFromOperation(operation: Operation): SqlContext? {
    return operation.context
}