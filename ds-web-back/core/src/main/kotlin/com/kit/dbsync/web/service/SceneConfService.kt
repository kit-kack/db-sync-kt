package com.kit.dbsync.web.service

import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.property.CoreProperty
import com.kit.dbsync.core.config.property.DataSourceProperty
import com.kit.dbsync.core.config.property.mutableConfigMapOf
import com.kit.dbsync.core.config.utils.convertDynamicMapToGeneralList
import com.kit.dbsync.core.utils.parseSyncYml
import com.kit.dbsync.core.utils.requireNotBlank
import com.kit.dbsync.web.model.ConfJson
import com.kit.dbsync.web.model.Config
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.model.SceneMapper
import org.springframework.stereotype.Service
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.Yaml


private val SUPPORT_DATASOURCE_FIELDS = arrayOf(
    "dialect", "driverClassName", "jdbcUrl", "username", "schema"
)

/**
 * 场景配置服务
 */
@Service
class SceneConfService(
    private val sceneMapper: SceneMapper,
    private val configService: ConfigService,
) {

    fun getFullConf(scene: Scene, configuration: String): ConfJson {
        val config = parseSyncYml(requireNotBlank(configuration) {
            "场景配置为空,请检查配置"
        })
        overridePwdIfBlank(config, Env.DEV, scene.devPwd)
        overridePwdIfBlank(config, Env.TEST, scene.testPwd)
        return config
    }


    /**
     * 覆盖密码
     */
    @Suppress("UNCHECKED_CAST")
    private fun overridePwdIfBlank(config: Map<String, Any>, env: Env, pwd: String?) {
        if (pwd.isNullOrBlank()) {
            return
        }
        val dataSourceConfig = CoreProperty.DATA_SOURCE.readRequiredMutableMap(config)

        val target = (if (env === Env.DEV) DataSourceProperty.DEV else DataSourceProperty.TEST)
            .readMutableMap(dataSourceConfig) ?: mutableConfigMapOf()

        target["password"] = pwd
        dataSourceConfig[env.name.lowercase()] = target
    }

    fun getMergedConf(sceneId: String, tableConf: ConfJson? = null, usePassword: Boolean = true): ConfJson {
        val scene = sceneMapper.selectOneById(sceneId)!!
        val testConf = getConfJson(sceneId, "test")
        val devConf = getConfJson(sceneId, "dev")
        val finalTableConf = tableConf ?: this.getConfJson(sceneId, "main")

        val mergedConf = mutableMapOf<String, Any?>()
        val dataSource = mutableMapOf<String, Any>()
        testConf?.let {
            val map = mutableMapOf<String, Any?>()
            SUPPORT_DATASOURCE_FIELDS.forEach { field ->
                testConf[field]?.let {
                    map[field] = it
                }
            }
            if (usePassword) {
                map["password"] = scene.testPwd
            }

            dataSource["test"] = map
        }
        devConf?.let {
            val map = mutableMapOf<String, Any?>()
            SUPPORT_DATASOURCE_FIELDS.forEach { field ->
                devConf[field]?.let {
                    map[field] = it
                }
            }
            if (usePassword) {
                map["password"] = scene.devPwd
            }

            dataSource["dev"] = map
        }
        mergedConf["dataSource"] = dataSource


        finalTableConf?.let {
            // 保存generate配置
            mergedConf["generate"] = finalTableConf["generate"]
            // 处理前端dynamic部分，转成 data、structure、conf三个配置
            val dynamicMap = finalTableConf["dynamic"]
            if (dynamicMap is Map<*, *>) {
                mergedConf.putAll(convertDynamicMapToGeneralList(dynamicMap))
            }

        }

        return mergedConf
    }


    fun getMergedConfStr(sceneId: String, tableConf: ConfJson? = null): String {
        val yaml = Yaml(DumperOptions().also {
            it.defaultFlowStyle = DumperOptions.FlowStyle.BLOCK
            it.indicatorIndent = 2
            it.indentWithIndicator = true
        })
        return yaml.dump(this.getMergedConf(sceneId, tableConf, usePassword = false))
    }


    fun getConfJson(sceneId: String, item: String): ConfJson? {
        return configService.getConfig(sceneId, item)?.json
    }


    /**
     * 将初始 YAML 拆分为 3 条 conf 保存
     */
    fun resolveConfiguration(yaml: String, sceneId: String) {
        @Suppress("UNCHECKED_CAST")
        val config = parseSyncYml(yaml) as MutableMap<String, Any>

        @Suppress("UNCHECKED_CAST")
        val dataSource = (config.remove("dataSource") as? Map<String, Any>)?.toMutableMap() ?: mutableMapOf()

        dataSource.remove("test")?.let {
            @Suppress("UNCHECKED_CAST")
            saveConfEntity(sceneId, "test", it as Map<String, Any?>)
        }
        dataSource.remove("dev")?.let {
            @Suppress("UNCHECKED_CAST")
            saveConfEntity(sceneId, "dev", it as Map<String, Any?>)
        }


        saveConfEntity(sceneId, "main", config)
    }

    /**
     * 保存单条 conf，保存后自动合并更新 scene.configuration
     */
    fun saveConf(sceneId: String, item: String, json: ConfJson) {
        check(item in setOf("test", "dev", "main")) {
            "非法的配置项: $item"
        }
        this.saveConfEntity(sceneId, item, json)
        // 重新合并并更新 scene.configuration
        val scene = checkNotNull(sceneMapper.selectOneById(sceneId)) {
            "场景不存在"
        }
        scene.configuration = this.getMergedConfStr(sceneId)
        sceneMapper.update(scene)
    }

    private fun saveConfEntity(sceneId: String, item: String, json: ConfJson) {
        val config = Config().apply {
            this.sceneId = sceneId
            this.item = item
            this.json = json
        }
        configService.refreshConfig(config)
    }
}