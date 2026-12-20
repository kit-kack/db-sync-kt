package com.kit.dbsync.web.service

import com.kit.dbsync.web.model.Config
import com.kit.dbsync.web.model.ConfigMapper
import com.mybatisflex.kotlin.extensions.condition.and
import com.mybatisflex.kotlin.extensions.kproperty.eq
import org.springframework.cache.CacheManager
import org.springframework.cache.annotation.Cacheable
import org.springframework.cache.get
import org.springframework.context.ApplicationContext
import org.springframework.context.ApplicationEvent
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

private const val CONFIG_CACHE_NAME = "config"

const val DEFAULT_GLOBAL_SCENE_ID = "<global>"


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
    @Cacheable(cacheNames = [CONFIG_CACHE_NAME], key = "#sceneId + ':' + #item")
    fun getConfig(item: String, sceneId: String = DEFAULT_GLOBAL_SCENE_ID): Config? {
        return configMapper.selectOneByCondition(
            (Config::sceneId eq sceneId)
                    and (Config::item eq item)
        )
    }

    private fun doGetFinalSceneId(sceneId: String?): String {
        return sceneId ?: DEFAULT_GLOBAL_SCENE_ID
    }

    /**
     * 刷新保存配置
     */
    @Transactional
    fun refreshConfig(config: Config) {
        config.sceneId = doGetFinalSceneId(config.sceneId)
        val count = configMapper.update(config)
        if (count == 0) {
            configMapper.insert(config)
        }
        // 这里手动清理缓存，而不是通过注解自动清理缓存（因为方法完成后才会清理缓存，而下面需要及时通知事件）
        val cacheKey = config.sceneId + ':' + config.item
        val cache = cacheManager[CONFIG_CACHE_NAME]
        cache?.evict(cacheKey)
        // 发布配置刷新事件
        applicationContext.publishEvent(ConfigRefreshEvent(config))
    }

    /**
     * 删除配置并清理缓存
     */
    @Transactional
    fun deleteConfig(item: String, sceneId: String = DEFAULT_GLOBAL_SCENE_ID) {
        configMapper.deleteByCondition(
            (Config::sceneId eq sceneId) and (Config::item eq item)
        )
        val cacheKey = sceneId + ':' + item
        cacheManager[CONFIG_CACHE_NAME]?.evict(cacheKey)
    }

}


class ConfigRefreshEvent(val config: Config) : ApplicationEvent("db-sync-config-refresh")
