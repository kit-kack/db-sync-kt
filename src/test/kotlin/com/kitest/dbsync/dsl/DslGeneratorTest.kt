// Created by kitkack on 2025/11/20.
package com.kitest.dbsync.dsl

import cn.hutool.core.lang.generator.SnowflakeGenerator
import com.kit.dbsync.core.DbKits
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.dsl.generateDslSql
import com.kit.dbsync.dsl.runUseTable
import com.kit.dbsync.dsl.support.DslColumnValue
import com.kit.dbsync.dsl.support.DslTable
import kotlin.test.Test

class DslGeneratorTest {


    @Test
    fun testDslGenerator() {
        val tableList = listOf<DslTable>(
            DslTable("number_parent",
                mutableMapOf("id" to DslColumnValue(null,"uuid()")),
                listOf(
                    DslTable("number_child1",
                        mutableMapOf(
                            "id" to DslColumnValue(null,"uuid()"),
                            "parent_id" to DslColumnValue(null,"parent[id]"),
                            "child_name" to DslColumnValue(null,"randomDecimal()"),
                            "child_extra" to DslColumnValue("hello world",null)
                        ),
                        null
                    )
                )
            )
        )



        DbKits.execute{
            generateDslSql(tableList).outputSql(it, Env.DEV)
        }
    }

    @Test
    fun testDslGeneratorDirectly(){
        DbKits.execute {
            runUseTable {
                val number_parent = useTable("number_parent")
                val number_child1 = useTable("number_child1")

                number_parent(
                    "id" to uuid()
                ){
                    number_child1(
                        "id" to uuid(),
                        "parent_id" to parent!!["id"]
                    )
                }
            }.outputSql(it, Env.DEV)
        }
    }

    @Test
    fun testId(){
        println(SnowflakeGenerator().next())
    }

    @Test
    fun testMockData(){

    }
}