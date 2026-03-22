// Created by kitkack on 2025/11/20.
package com.kit.dbsync.ext.usetable

import cn.hutool.core.lang.generator.SnowflakeGenerator
import java.util.*
import kotlin.random.Random

private val SNOWFLAKE_GENERATOR = SnowflakeGenerator(13, 14)


@Suppress("UNUSED")
open class FuncContext {
    private val random = Random(System.currentTimeMillis())
    private val _now by lazy { Date() }

    /**
     * 生成uuid
     */
    fun uuid(): String {
        return UUID.randomUUID().toString().replace("-", "")
    }

    /**
     * 生成雪花算法id
     */
    fun snowflake(): String {
        return SNOWFLAKE_GENERATOR.next().toString()
    }

    /**
     * 生成利率
     */
    fun randomRate(): Double {
        return random.nextDouble()
    }

    /**
     * 生成金额
     */
    fun randomDecimal(): Int {
        return random.nextInt(1000_000_000)
    }

    /**
     * 生成金额
     */
    fun randomDecimal(max: Int): Int {
        return random.nextInt(max)
    }

    /**
     * 生成日期
     */
    fun randomDate(): Date {
        return Date(random.nextLong())
    }

    /**
     * 获取当前时间
     */
    fun now() = _now
}

@Suppress("UNUSED")
class FuncContextWithParent(
    val parent: Map<String, Any?> = mutableMapOf()
) : FuncContext()