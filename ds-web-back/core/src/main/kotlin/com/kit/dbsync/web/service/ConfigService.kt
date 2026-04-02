package com.kit.dbsync.web.service

import com.kit.dbsync.web.model.Config
import com.kit.dbsync.web.model.ConfigMapper
import org.springframework.cache.CacheManager
import org.springframework.cache.annotation.Cacheable
import org.springframework.cache.get
import org.springframework.context.ApplicationContext
import org.springframework.context.ApplicationEvent
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

private const val CONFIG_CACHE_NAME = "config"

/**
 * 配置服务
 */
@Service
class ConfigService(
    private val configMapper: ConfigMapper,
    private val applicationContext: ApplicationContext,
    private val cacheManager: CacheManager
) {

    /**
     * 获取配置
     */
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = [CONFIG_CACHE_NAME], key = "#item")
    fun getConfig(item: String): Config? {
        return configMapper.selectOneById(item)
    }


    /**
     * 刷新保存配置
     */
    @Transactional
    fun refreshConfig(config: Config) {
        val count = configMapper.update(config)
        if (count == 0) {
            configMapper.insert(config)
        }
        // 这里手动清理缓存，而不是通过注解自动清理缓存（因为方法完成后才会清理缓存，而下面需要及时通知事件）
        val cacheKey = config.item!!
        val cache = cacheManager[CONFIG_CACHE_NAME]
        cache?.evict(cacheKey)
        // 发布配置刷新事件
        applicationContext.publishEvent(ConfigRefreshEvent(cacheKey))
    }

}


class ConfigRefreshEvent(val item: String) : ApplicationEvent("db-sync-config-refresh")