// Created by kitkack on 2025/7/27.
package com.kit.dbsync.dsl

import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.getSqlGenerator
import com.kit.dbsync.core.model.TableRow
import java.sql.Date
import java.util.*
import kotlin.random.Random

@Suppress("UNUSED")
class RunUseTable {
    internal val runStack = mutableListOf<MockTable>()
    internal val data = mutableListOf<MockTable>()
    internal val random = Random(System.currentTimeMillis())

    fun useTable(tableName: String): MockTable {
        return MockTable(tableName, runUseTable = this)
    }

    fun uuid(): String {
        return UUID.randomUUID().toString().replace("-","")
    }

    fun randomRate(): Double {
        return random.nextDouble()
    }

    fun randomDecimal(max: Int = 1000_000_000): Int {
        return random.nextInt(max)
    }

    fun randomDate(): Date {
        return Date(random.nextLong())
    }
}

class TableOperate(private val run: RunUseTable) {

    fun outputSql(sqlTemplate: SqlTemplate,env: Env){
        if(this.run.data.isEmpty()){
            return
        }
        // 进行分组
        val group = this.run.data.groupBy {
            it.tableName
        }
        println()
        group.forEach {
            val table = sqlTemplate.viewTable(env,it.key) ?: throw IllegalStateException(env.name+"环境不存在表${it.key}")
            val tableDataList = it.value.map { t->
                TableRow(table).apply{
                    putAll(t.columns)
                }
            }
            val generator = sqlTemplate.configFlyweight.getSqlGenerator(table)
            generator.unsafeGenSql(SqlType.BATCH_INSERT,tableDataList,null).ifValid {
                println(it.sql)
            }
        }
        println()
    }
}

fun runUseTable(block: RunUseTable.() -> Unit): TableOperate {
    val run = RunUseTable()
    run.block()
    return TableOperate(run)
}
