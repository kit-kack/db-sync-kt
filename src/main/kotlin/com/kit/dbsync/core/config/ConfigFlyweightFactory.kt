
// Created by kitkack on 2025/7/8.
package com.kit.dbsync.core.config


import org.yaml.snakeyaml.Yaml

private val CACHE = mutableMapOf<String,ConfigFlyweight>()
@Suppress("UNCHECKED_CAST")
fun createConfigFlyweight(profile: String): ConfigFlyweight{
    if(CACHE.containsKey(profile)){
        return CACHE[profile]!!
    }
    val config = readSyncYml(profile)



    val configFlyweight = ConfigFlyweight(
        profile = profile,
        config = config,
        dataSourceConfig = requireNotNull(config["dataSource"]) as Map<String, Any>
    )
    CACHE[profile] = configFlyweight
    return configFlyweight
}


/**
 * 读取配置文件
 */
private fun readSyncYml(profile: String): Map<String, Any> {
    val filename = if(profile.isBlank() || profile == "default") "sync.yml" else "sync-$profile.yml"
    try{
        return Yaml().load(Thread.currentThread().contextClassLoader.getResourceAsStream(filename))
    }catch (e: Exception){
        throw RuntimeException("请在类路径下提供有效的$filename",e)
    }
}


