package com.kit.dbsync.ext.script

import com.kit.dbsync.core.DbKits
import com.kit.dbsync.core.gen.storage.useMemorySqlStorage
import com.kit.dbsync.core.utils.parseYamlToMap
import org.h2.tools.RunScript
import java.io.StringReader
import java.sql.Connection
import java.sql.DriverManager

/**
 * 调试执行 kotlin 脚本。
 *
 * [configuration] 中 `dataSource.dev` / `dataSource.test` 的 `jdbcUrl` 必须配置为 H2 内存数据库地址
 * （如 `jdbc:h2:mem:dev;MODE=MySQL;DB_CLOSE_DELAY=-1`），依次执行 [devInitSql] 与 [testInitSql] 初始化两个数据库后，
 * 再用该配置创建 configFlyweight 并执行 [script]。
 *
 * @param attrs 脚本上下文中可用的属性
 * @return 脚本返回值
 */
fun debugExecuteKotlinScript(
    devInitSql: String,
    testInitSql: String,
    configuration: String,
    script: String,
    attrs: Map<String, Any?> = emptyMap()
): Any? {
    val configMap = parseYamlToMap(configuration)
    val devConfig = resolveDataSourceConfig(configMap, "dev")
    val testConfig = resolveDataSourceConfig(configMap, "test")

    val devConnection = initH2Database(devConfig, devInitSql)
    val testConnection = try {
        initH2Database(testConfig, testInitSql)
    } catch (e: Exception) {
        devConnection.close()
        throw e
    }

    try {
        var result: Any? = null
        DbKits.execute(configuration = configuration) {
            it.useMemorySqlStorage {
                result = executeKotlinScript(script, attrs, uniqueId = null)
            }
        }
        return result
    } finally {
        devConnection.close()
        testConnection.close()
    }
}

private data class H2DataSourceConfig(
    val jdbcUrl: String,
    val username: String,
    val password: String
)

private fun resolveDataSourceConfig(config: Map<String, Any>, env: String): H2DataSourceConfig {
    val dataSource = config["dataSource"] as? Map<*, *>
        ?: throw IllegalArgumentException("yaml配置缺少dataSource节点")
    val base = dataSource["base"] as? Map<*, *> ?: emptyMap<Any?, Any?>()
    val target = dataSource[env] as? Map<*, *> ?: emptyMap<Any?, Any?>()

    fun resolve(key: String): String? = (target[key] ?: base[key])?.toString()

    val jdbcUrl = resolve("jdbcUrl")
        ?: throw IllegalArgumentException("yaml配置缺少dataSource.$env.jdbcUrl")
    require(jdbcUrl.startsWith("jdbc:h2:mem:")) {
        "调试模式要求dataSource.$env.jdbcUrl为H2内存数据库地址(jdbc:h2:mem:...)"
    }

    return H2DataSourceConfig(
        jdbcUrl = jdbcUrl,
        username = resolve("username") ?: "sa",
        password = resolve("password") ?: ""
    )
}

private fun initH2Database(config: H2DataSourceConfig, initSql: String): Connection {
    val connection = DriverManager.getConnection(config.jdbcUrl, config.username, config.password)
    try {
        connection.createStatement().use {
            it.execute("DROP ALL OBJECTS")
        }
        RunScript.execute(connection, StringReader(initSql))
    } catch (e: Exception) {
        connection.close()
        throw e
    }
    return connection
}
