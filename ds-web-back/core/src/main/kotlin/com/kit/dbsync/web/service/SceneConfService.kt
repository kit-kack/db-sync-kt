package com.kit.dbsync.web.service

import com.kit.dbsync.core.config.utils.convertDynamicMapToGeneralList
import com.kit.dbsync.core.utils.parseSyncYml
import com.kit.dbsync.web.model.ConfJson
import com.kit.dbsync.web.model.Config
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

    fun getMergedConf(sceneId: String, tableConf: ConfJson? = null): ConfJson {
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
            map["password"] = scene.testPwd

            dataSource["test"] = map
        }
        devConf?.let {
            val map = mutableMapOf<String, Any?>()
            SUPPORT_DATASOURCE_FIELDS.forEach { field ->
                devConf[field]?.let {
                    map[field] = it
                }
            }
            map["password"] = scene.devPwd

            dataSource["dev"] = map
        }
        mergedConf["dataSource"] = dataSource


        finalTableConf?.let {
            // 处理前端dynamic部分，转成 data、structure、conf三个配置
            val dynamicMap = finalTableConf["dynamic"]
            if (dynamicMap is Map<*, *>) {
                mergedConf.putAll(convertDynamicMapToGeneralList(dynamicMap))
            }
            // 保存generate配置
            mergedConf["generate"] = finalTableConf["generate"]
        }

        return mergedConf
    }


    fun getMergedConfStr(sceneId: String, tableConf: ConfJson? = null): String {
        val yaml = Yaml(DumperOptions().also {
            it.defaultFlowStyle = DumperOptions.FlowStyle.BLOCK
        })
        return yaml.dump(this.getMergedConf(sceneId, tableConf))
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