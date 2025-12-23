package com.kit.dbsync.core.config

import org.springframework.beans.factory.getBean
import org.springframework.context.ApplicationContext
import org.springframework.stereotype.Component

/**
 * 运行时查找configFlyweight bean实例
 */
@Component
class ConfigFlyweightSpringHolder(private val applicationContext: ApplicationContext) {

    @Volatile
    private var configFlyweightId: String? = null
    @Volatile
    private var configFlyweight: ConfigFlyweight? = null

    fun getConfigFlyweight(configFlyweightId: String): ConfigFlyweight {
        if(this.configFlyweightId !=  configFlyweightId){
            synchronized(this){
                if(this.configFlyweightId != configFlyweightId){
                    this.configFlyweight = applicationContext.getBean<ConfigFlyweight>()
                    this.configFlyweightId = configFlyweightId
                }
            }
        }
        return requireNotNull(this.configFlyweight){
            "ConfigFlyweight not found for id: $configFlyweightId"
        }
    }
}
