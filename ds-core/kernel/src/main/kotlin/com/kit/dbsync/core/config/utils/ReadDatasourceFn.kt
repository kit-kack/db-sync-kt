package com.kit.dbsync.core.config.utils

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.DatasourceHolder
import com.kit.dbsync.core.config.Env
import com.zaxxer.hikari.util.DriverDataSource
import org.springframework.util.StringUtils
import java.util.*


@Suppress("UNCHECKED_CAST")
internal fun ConfigFlyweight.configureDatasource(datasourceConfig: Map<String, Any>, env: Env): DatasourceHolder {
    val base = datasourceConfig["base"] as? Map<String, Any> ?: mapOf()
    val target = datasourceConfig[env.name.lowercase()] as? Map<String, Any> ?: mapOf()
    val test = datasourceConfig[Env.TEST.name.lowercase()] as? Map<String, Any> ?: mapOf()

    val datasource = DriverDataSource(
        readDataSourceProperties("jdbcUrl", true, target, base),
        readDataSourceProperties("driverClassName", true, target, base),
        Properties(),
        readDataSourceProperties("username", true, target, base),
        readDataSourceProperties("password", true, target, base),
    )

    return DatasourceHolder(
        datasource,
        readDataSourceProperties("schema", false, target, base),
        readDataSourceProperties("dialect", true, target, base)!!,
        readDataSourceProperties("dialect", true, test, base)!!,
        env,
        this
    )

}

/**
 * 读取数据源配置项
 */
private fun readDataSourceProperties(
    key: String,
    required: Boolean,
    target: Map<String, Any>,
    base: Map<String, Any>
): String? {
    val result = (target[key] ?: base[key])?.toString()
    check(!required || StringUtils.hasText(result)) {
        "dataSource配置文件中缺少$key"
    }
    return result
}