// Created by kitkack on 2025/7/5.
package com.kit.dbsync.config

import com.kit.dbsync.dialect.Dialect
import com.kit.dbsync.model.Table
import com.kit.dbsync.gen.SqlGenerator
import com.kit.dbsync.utils.asBoolean
import org.springframework.util.Assert
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.isSubclassOf


internal const val GEN_CONFIG_KEY = "generate"


class SqlGeneratorFactory(private val dialect: Dialect){
    val genConfig: MutableMap<String, Any> = mutableMapOf()
    var schema: String? = null


    fun build(table: Table) = SqlGenerator(table,schema,dialect)
}

@Suppress("unchecked_cast")
internal fun ConfigFlyweight.createSqlGenerateFactoryInstance(): SqlGeneratorFactory{
    // 获取test环境下的dialect
    val dialectName = testDatasourceHolder.dialect
    // 去找对应的dialect
    val dialect = loadDialect(dialectName)


    val sqlGeneratorFactory = SqlGeneratorFactory(dialect)

    sqlGeneratorFactory.apply {
        genConfig.putAll(genConfig)

        val includeSchema  =
            genConfig["includeSchema"].asBoolean() == true
                    && !devDatasourceHolder.schema.isNullOrBlank()
        if(includeSchema){
            schema = devDatasourceHolder.schema
        }
    }
    return sqlGeneratorFactory
}

private fun loadDialect(path: String): Dialect{
    try{
        val clazz = Class.forName(path).kotlin
        Assert.isTrue(clazz.isSubclassOf(Dialect::class),"$path 必须为Dialect的实现类")
        return clazz.createInstance() as Dialect
    }catch (e: Exception){
        throw RuntimeException("加载Dialect失败",e)
    }
}