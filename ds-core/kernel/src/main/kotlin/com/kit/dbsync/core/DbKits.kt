// Created by kitkack on 2025/7/5.
package com.kit.dbsync.core

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.RuntimeRule
import com.kit.dbsync.core.event.DefaultDbEventDispatcher
import com.kit.dbsync.core.event.EventLogOutputHandler
import com.kit.dbsync.core.utils.parseSyncYml

fun interface RunSqlCommand {
    @Throws(Exception::class)
    fun execute(sqlTemplate: SqlTemplate)
}

/**
 * 核心包
 */
const val CORE_PACKAGE = "com.kit.dbsync.core"


/**
 * DbSync工具类
 */
@Suppress("UNUSED")
object DbKits {

    @JvmStatic
    fun execute(
        profile: String = "default",
        runtimeRules: Iterator<RuntimeRule>? = null,
        command: RunSqlCommand
    ) {
        val configuration = readSyncYmlContent(profile)
        execute(profile, configuration, runtimeRules, command)
    }

    @JvmStatic
    fun execute(
        profile: String = "default",
        configuration: String,
        runtimeRules: Iterator<RuntimeRule>? = null,
        command: RunSqlCommand
    ) {
        // 创建配置类
        val configFlyweight = createConfigFlyweight(profile, configuration, runtimeRules)
        configFlyweight.execute(command)
    }
}


/**
 * 读取类路径下的sync-[profile].yml文件
 */
private fun readSyncYmlContent(profile: String): String {
    val filename = if (profile.isBlank() || profile == "default") "sync.yml" else "sync-$profile.yml"
    try {
        return Thread.currentThread().contextClassLoader.getResourceAsStream(filename)!!.bufferedReader().readText()
    } catch (e: Exception) {
        throw RuntimeException("请在类路径下提供有效的$filename", e)
    }
}

/**
 * 创建配置享元类
 * 优先使用[configuration]配置内容，为空则读取类路径下的sync-[profile].yml文件内容
 */
@Suppress("UNCHECKED_CAST")
private fun createConfigFlyweight(
    profile: String,
    configuration: String,
    runtimeTableRuleList: Iterator<RuntimeRule>?
): ConfigFlyweight {
    val config = parseSyncYml(configuration)

    val dispatcher = DefaultDbEventDispatcher()
    dispatcher.addListener(EventLogOutputHandler())

    val configFlyweight = ConfigFlyweight(
        profile = profile,
        config = config,
        dispatcher,
        runtimeTableRuleList,
    )

    return configFlyweight
}