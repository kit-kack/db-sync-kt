// Created by kitkack on 2025/7/5.
package com.kit.dbsync.config

import com.kit.dbsync.RunSqlCommand
import com.kit.dbsync.file.FileWriter
import com.kit.dbsync.log.log
import com.kit.kitool.common.StringUtils
import com.zaxxer.hikari.util.DriverDataSource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionStatus
import org.springframework.transaction.support.DefaultTransactionDefinition
import java.util.concurrent.ConcurrentHashMap


/**
 * 配置共享类
 * @param profile 配置文件场景
 * @param config 数据配置
 */
@Suppress("unchecked_cast")
class ConfigFlyweight(
    val profile: String,
    val devDatasourceHolder: DatasourceHolder,
    val testDatasourceHolder: DatasourceHolder,
    val config: Map<String, Any>
){
    // internal map
    private val internalHolder: MutableMap<LookupKey<*>,Any> = ConcurrentHashMap()
    operator fun <T> get(key: LookupKey<T>): T {
        return internalHolder.computeIfAbsent(key){
            key.producer(this) as Any
        } as T
    }


    val dataTableList = convertToMagicMap("data")
    val structTableList = convertToMagicMap("structure")
    val genConfig = config[GEN_CONFIG_KEY] as Map<String, Any>
    val ignoreDiffColumns = readDiffIgnoreColumns()

    // utils
    val sqlGeneratorFactory = createSqlGenerateFactoryInstance()
    val sqlTemplate = SqlTemplate(this)
    val fileWriter = FileWriter(this)




    // jdbc
    internal val jdbcTemplate  = SceneHolder(isJdbcUrlSame, arrayOf(devDatasourceHolder,testDatasourceHolder)){
        JdbcTemplate(it.datasource)
    }
    private val transactionManager = SceneHolder<_,PlatformTransactionManager>(isJdbcUrlSame,arrayOf(devDatasourceHolder,testDatasourceHolder)){
        DataSourceTransactionManager(it.datasource)
    }





    fun execute(command: RunSqlCommand){

        // 提供外层事务包裹
        val statusHolder = SceneHolder<PlatformTransactionManager, TransactionStatus>(isJdbcUrlSame,transactionManager){
            it.getTransaction(DefaultTransactionDefinition())
        }

        try {
            command.execute(sqlTemplate)
            log("执行成功，提交")
            transactionManager.executeAll(statusHolder){
                this.commit(it)
            }
        } catch (e: Exception) {
            log("执行失败，回滚", exception = e)
            transactionManager.executeAll(statusHolder){
                this.rollback(it)
            }
            throw RuntimeException(e)
        }
    }

}

class DatasourceHolder(
    val datasource: DriverDataSource,
    val schema: String?,
    val jdbcUrl: String,
    val dialect: String,
)
internal val ConfigFlyweight.isJdbcUrlSame: Boolean
    get() = devDatasourceHolder.jdbcUrl == testDatasourceHolder.jdbcUrl


internal const val GEN_DIFF_IGNORE_COLUMNS_KEY = "diff-ignore-columns"

@Suppress("UNCHECKED_CAST")
internal fun ConfigFlyweight.readDiffIgnoreColumns(): Set<String> {
    val list: List<String>? = this.genConfig[GEN_DIFF_IGNORE_COLUMNS_KEY]?.let {
        when(it){
            is String -> it.split(",").toList()
            is List<*> -> it
            else -> null
        } as List<String>?
    }

    return list?.asSequence()
        ?.map { StringUtils.toSmallCamelCase(it) }
        ?.toSet()
        ?: emptySet()
}