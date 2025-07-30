
// Created by kitkack on 2025/7/8.
package com.kit.dbsync.config

import com.zaxxer.hikari.util.DriverDataSource
import org.springframework.util.StringUtils
import org.yaml.snakeyaml.Yaml
import java.util.Properties

private val CACHE = mutableMapOf<String,ConfigFlyweight>()
@Suppress("UNCHECKED_CAST")
fun createConfigFlyweight(profile: String): ConfigFlyweight{
    if(CACHE.containsKey(profile)){
        return CACHE[profile]!!
    }
    val config = readSyncYml(profile)
    val dataSourceConfig = requireNotNull(config["dataSource"]) as Map<String, Any>

    val dev = configureDatasource(dataSourceConfig,"dev")
    val test = configureDatasource(dataSourceConfig,"test")

    val configFlyweight = ConfigFlyweight(
        profile = profile,
        devDatasourceHolder = dev,
        testDatasourceHolder = test,
        config = config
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
        throw RuntimeException("请在类路径下提供$filename",e)
    }
}

@Suppress("UNCHECKED_CAST")
private fun configureDatasource(datasource: Map<String,Any>, type: String): DatasourceHolder {
    val base = datasource["base"] as? Map<String,Any> ?: mapOf()
    val target = datasource[type] as? Map<String,Any> ?: mapOf()

    val datasource = DriverDataSource(
        readDataSourceProperties("jdbcUrl",true,target,base),
        readDataSourceProperties("driverClassName",true,target,base),
        Properties(),
        readDataSourceProperties("username",true,target,base),
        readDataSourceProperties("password",true,target,base),
    )

    return DatasourceHolder(
        datasource,
        readDataSourceProperties("schema",false,target,base),
        readDataSourceProperties("jdbcUrl",true,target,base)!!,
        readDataSourceProperties("dialect",true,target,base)!!
    )

}


private fun readDataSourceProperties(key: String,required: Boolean,target: Map<String,Any>, base: Map<String,Any>): String? {
    val result = target[key] as? String ?: base[key] as? String
    assert(!required || StringUtils.hasText(result)){
        "dataSource配置文件中缺少$key"
    }
    return result
}


