// Created by kitkack on 2026/7/4.
package com.kit.dbsync.core.utils

import com.kit.dbsync.core.config.Env
import java.util.concurrent.atomic.AtomicInteger

enum class OperationType {
    START,
    PARAM,
    MIXED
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

class SqlOperation {
    private val count = AtomicInteger(0)

    fun start(): Operation {
        return Operation.START
    }

    fun none(): Operation {
        return Operation.START
    }

    fun param(name: String, value: Any?): Operation {
        return Operation(OperationType.PARAM, name to value)
    }

    fun param(value: Any?): Operation {
        val param = "param" + count.incrementAndGet()
        return Operation(OperationType.PARAM, param to value)
    }
}

typealias SqlLambda = SqlOperation.() -> Operation
typealias SqlLambdaWithEnv = SqlOperation.(env: Env) -> Operation

fun resolveContextFromOperation(operation: Operation): SqlContext? {
    return operation.context
}