// Created by kitkack on 2025/11/20.
package com.kit.dbsync.ext.usetable

import cn.hutool.core.lang.generator.SnowflakeGenerator
import cn.hutool.core.util.IdUtil
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.ZoneId
import java.util.*
import kotlin.random.Random

private val SNOWFLAKE_GENERATOR = SnowflakeGenerator(13, 14)


@Suppress("UNUSED")
open class FuncContext {
    private val random = Random(System.currentTimeMillis())
    private val _now by lazy { Date() }

    /**
     * 生成uuid（去除横线）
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
     * 生成nanoid
     */
    fun nanoid(): String {
        return IdUtil.nanoId()
    }

    /**
     * 生成0.0-1.0之间的随机利率
     */
    fun randomRate(): Double {
        return random.nextDouble()
    }

    /**
     * 生成指定范围内的随机利率
     * @param min 最小值（包含）
     * @param max 最大值（不包含）
     */
    fun randomRate(min: Double, max: Double): Double {
        return min + random.nextDouble() * (max - min)
    }

    /**
     * 生成随机金额（0 到 1,000,000,000）
     */
    fun randomDecimal(): Int {
        return random.nextInt(1_000_000_000)
    }

    /**
     * 生成指定范围内的随机金额
     * @param max 最大值（不包含）
     */
    fun randomDecimal(max: Int): Int {
        return random.nextInt(max)
    }

    /**
     * 生成指定范围内的随机金额
     * @param min 最小值（包含）
     * @param max 最大值（不包含）
     */
    fun randomDecimal(min: Int, max: Int): Int {
        return random.nextInt(min, max)
    }

    /**
     * 生成随机BigDecimal金额
     * @param scale 小数位数，默认2位
     */
    fun randomBigDecimal(scale: Int = 2): BigDecimal {
        val value = random.nextDouble() * 1_000_000
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP)
    }

    /**
     * 生成指定范围内的随机BigDecimal
     */
    fun randomBigDecimal(min: Double, max: Double, scale: Int = 2): BigDecimal {
        val value = min + random.nextDouble() * (max - min)
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP)
    }


    // 日期范围基准值
    private val minDateMillis = LocalDate.of(2000, 1, 1)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    private val maxDateMillis = LocalDate.of(2030, 12, 31)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

    /**
     * 生成2000-2030年范围内的随机日期
     */
    fun randomDate(): Date {
        val randomMillis = random.nextLong(minDateMillis, maxDateMillis)
        return Date(randomMillis)
    }

    /**
     * 获取当前时间
     */
    fun now() = _now
}