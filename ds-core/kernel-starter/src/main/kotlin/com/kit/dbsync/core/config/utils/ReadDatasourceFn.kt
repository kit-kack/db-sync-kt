package com.kit.dbsync.core.config.utils

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.DatasourceHolder
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.property.ConfigMap
import com.kit.dbsync.core.config.property.DataSourceProperty
import com.kit.dbsync.core.config.property.configMapOf
import com.zaxxer.hikari.util.DriverDataSource
import org.springframework.util.StringUtils
import java.util.*


internal fun ConfigFlyweight.configureDatasource(datasourceConfig: ConfigMap, env: Env): DatasourceHolder {
    val base = DataSourceProperty.BASE.readValue(datasourceConfig) ?: configMapOf()

    val target = (if (env === Env.DEV) DataSourceProperty.DEV else DataSourceProperty.TEST)
        .readValue(datasourceConfig) ?: configMapOf()
    val test = DataSourceProperty.TEST.readValue(datasourceConfig) ?: configMapOf()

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
    target: ConfigMap,
    base: ConfigMap
): String? {
    val result = (target[key] ?: base[key])?.toString()
    check(!required || StringUtils.hasText(result)) {
        "dataSource配置文件中缺少$key"
    }
    return result
}