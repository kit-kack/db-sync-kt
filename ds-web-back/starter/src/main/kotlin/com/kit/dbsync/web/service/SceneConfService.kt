package com.kit.dbsync.web.service

import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.property.CoreProperty
import com.kit.dbsync.core.config.property.DataSourceProperty
import com.kit.dbsync.core.config.property.mutableConfigMapOf
import com.kit.dbsync.core.config.table.convertDynamicMapToGeneralList
import com.kit.dbsync.core.config.table.convertGeneralListToDynamicMap
import com.kit.dbsync.core.model.type.TypeMappingValidator
import com.kit.dbsync.core.utils.parseYamlToMap
import com.kit.dbsync.core.utils.requireNotBlank
import com.kit.dbsync.web.model.ConfJson
import com.kit.dbsync.web.model.Config
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.model.SceneMapper
import org.springframework.stereotype.Service
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.Yaml


enum class SceneConf {
    MAIN,
    TEST,
    DEV;

    val key by lazy { this.name.lowercase() }

    companion object {
        fun ofKey(key: String): SceneConf? {
            entries.forEach { entry ->
                if (entry.key == key) {
                    return entry
                }
            }
            return null
        }
    }
}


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
        val config = parseYamlToMap(requireNotBlank(configuration) {
            "场景配置为空,请检查配置"
        })
        validateTypeMapping(config)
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
        val testConf = getConfJson(sceneId, SceneConf.TEST.key)
        val devConf = getConfJson(sceneId, SceneConf.DEV.key)
        val finalTableConf = tableConf ?: this.getConfJson(sceneId, SceneConf.MAIN.key)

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
            // 保存类型映射覆盖配置（顶层节点）
            finalTableConf["type-mapping"]?.let {
                mergedConf["type-mapping"] = it
            }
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
        return configService.getConfig(item, sceneId)?.json
    }


    /**
     * 将初始 YAML 拆分为 3 条 conf 保存
     */
    @Suppress("UNCHECKED_CAST")
    fun resolveConfiguration(yaml: String, sceneId: String) {

        val config = parseYamlToMap(yaml) as MutableMap<String, Any>
        validateTypeMapping(config)

        // 这里需要移除dataSource配置
        val dataSource = config.remove("dataSource")?.let {
            if (it is Map<*, *>) {
                it as Map<String, Any>
            } else {
                null
            }
        } ?: emptyMap()

        val baseMap = mutableMapOf<String, Any?>()
        putInIfIsMap(dataSource, "base", targetMap = baseMap)

        val testMap = mutableMapOf<String, Any?>()
        testMap.putAll(baseMap)
        putInIfIsMap(dataSource, "test", targetMap = testMap)
        saveConfEntity(sceneId, SceneConf.TEST, testMap)

        val devMap = mutableMapOf<String, Any?>()
        devMap.putAll(baseMap)
        putInIfIsMap(dataSource, "dev", targetMap = devMap)
        saveConfEntity(sceneId, SceneConf.DEV, devMap)

        config.put("dynamic", convertGeneralListToDynamicMap(config))


        saveConfEntity(sceneId, SceneConf.MAIN, config)
    }

    @Suppress("UNCHECKED_CAST")
    private fun putInIfIsMap(map: Map<String, Any?>, key: String, targetMap: MutableMap<String, Any?>) {
        map[key]?.let {
            if (it is Map<*, *>) {
                targetMap.putAll(it as Map<String, Any?>)
            }
        }
    }

    /**
     * 保存单条 conf，保存后自动合并更新 scene.configuration
     */
    fun saveConf(sceneId: String, item: String, json: ConfJson) {
        val sceneConf = checkNotNull(SceneConf.ofKey(item)) {
            "非法的配置项: $item"
        }
        if (sceneConf == SceneConf.MAIN) {
            validateTypeMapping(json)
        }
        this.saveConfEntity(sceneId, sceneConf, json)
        // 重新合并并更新 scene.configuration
        val scene = checkNotNull(sceneMapper.selectOneById(sceneId)) {
            "场景不存在"
        }
        scene.configuration = this.getMergedConfStr(sceneId)
        val map = json as HashMap
        if (sceneConf == SceneConf.DEV) {
            scene.devPwd = map.remove("password")?.toString()
        } else if (sceneConf == SceneConf.TEST) {
            scene.testPwd = map.remove("password")?.toString()
        }
        sceneMapper.update(scene)
    }

    private fun saveConfEntity(sceneId: String, item: SceneConf, json: ConfJson) {
        val config = Config().apply {
            this.sceneId = sceneId
            this.item = item.key
            this.json = json
        }
        configService.refreshConfig(config)
    }

    /**
     * 校验场景配置中的顶层 type-mapping 覆盖配置（未配置或 null 时回退内置映射）。
     */
    private fun validateTypeMapping(config: Map<*, *>) {
        val raw = config["type-mapping"] ?: return
        if (raw !is Map<*, *>) {
            throw IllegalArgumentException("type-mapping 配置必须是映射")
        }
        TypeMappingValidator.normalize(raw)
    }
}
