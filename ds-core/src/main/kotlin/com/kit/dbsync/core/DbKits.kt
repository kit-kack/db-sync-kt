// Created by kitkack on 2025/7/5.
package com.kit.dbsync.core

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.RuntimeTableRule
import com.kit.dbsync.core.utils.parseSyncYml
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.support.GenericApplicationContext
import java.util.function.Supplier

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
        runtimeTableRuleList: List<RuntimeTableRule>? = null,
        command: RunSqlCommand
    ) {
        val configuration = readSyncYmlContent(profile)
        execute(profile, configuration, runtimeTableRuleList, command)
    }

    @JvmStatic
    fun execute(
        profile: String = "default",
        configuration: String,
        runtimeTableRuleList: List<RuntimeTableRule>? = null,
        command: RunSqlCommand
    ) {
        val applicationContext = AnnotationConfigApplicationContext()
        applicationContext.environment.setActiveProfiles("core", profile)
        // 扫包
        applicationContext.scan(CORE_PACKAGE)
        // 创建配置类
        val configFlyweight = createConfigFlyweight(profile, applicationContext, configuration, runtimeTableRuleList)
        // 刷新上下文
        applicationContext.refresh()

        configFlyweight.execute(command)

        applicationContext.close()
    }

    @JvmStatic
    fun execute(
        profile: String = "default",
        configuration: String,
        applicationContext: GenericApplicationContext,
        runtimeTableRuleList: List<RuntimeTableRule>? = null,
        command: RunSqlCommand
    ) {
        // 创建ConfigFlyweight并执行
        createConfigFlyweight(profile, applicationContext, configuration, runtimeTableRuleList)
            .execute(command)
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
    applicationContext: GenericApplicationContext,
    configuration: String,
    runtimeTableRuleList: List<RuntimeTableRule>?
): ConfigFlyweight {
    val config = parseSyncYml(configuration)

    val configFlyweight = ConfigFlyweight(
        profile = profile,
        config = config,
        applicationContext,
        runtimeTableRuleList
    )

    // 进行注册
    applicationContext.defaultListableBeanFactory.isAllowBeanDefinitionOverriding = true
    applicationContext.registerBean(ConfigFlyweight::class.java, Supplier { configFlyweight })

    return configFlyweight
}