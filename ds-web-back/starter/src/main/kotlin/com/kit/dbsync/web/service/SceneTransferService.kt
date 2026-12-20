package com.kit.dbsync.web.service

import com.kit.dbsync.core.utils.parseYamlToMap
import com.kit.dbsync.web.model.Module
import com.kit.dbsync.web.model.ModuleMapper
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.model.SceneMapper
import com.kit.dbsync.web.support.Constants
import com.kit.dbsync.web.support.WebMisc
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.Yaml
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 场景访问策略
 */
private val SCENE_POLICY_LIST = setOf("public", "auth", "draft")

private val EXPORT_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

/**
 * 场景导入导出服务（仅管理员使用）
 *
 * 导出文件为 YAML，包含三部分：
 * - scene：场景名称、分组、访问策略
 * - modules：场景下的模块配置（含模块代码）
 * - configuration：场景的同步配置，即场景页面中看到的 YAML 配置
 *
 * 数据库密码会一并导出，导入时自动还原到场景上。
 */
@Service
class SceneTransferService(
    private val sceneMapper: SceneMapper,
    private val moduleMapper: ModuleMapper,
    private val sceneConfService: SceneConfService,
    private val sceneVersionService: SceneVersionService,
) {

    private val yaml: Yaml = Yaml(DumperOptions().also {
        it.defaultFlowStyle = DumperOptions.FlowStyle.BLOCK
        it.indent = 2
    })

    /**
     * 导出场景为 YAML 文本
     */
    @Transactional(readOnly = true)
    fun exportScene(sceneId: String): String {
        val scene = checkNotNull(sceneMapper.selectOneById(sceneId)) {
            "未找到有效场景"
        }
        val sceneNo = checkNotNull(scene.id) {
            "未找到有效场景"
        }

        val root = linkedMapOf<String, Any?>(
            "scene" to linkedMapOf<String, Any?>(
                "name" to scene.name,
                "groupName" to scene.groupName,
                "policy" to scene.policy,
            ),
            "modules" to this.exportModules(sceneNo),
            "configuration" to this.exportConfiguration(scene, sceneNo),
        )

        return buildString {
            appendLine("# db-sync 场景配置导出文件，仅管理员可重新导入")
            appendLine("# 文件后缀为 .dbml，内容为 YAML 格式")
            appendLine("# 场景：${scene.name.orEmpty().replace('\n', ' ').replace('\r', ' ')}")
            appendLine("# 导出时间：${LocalDateTime.now().format(EXPORT_TIME_FORMAT)}")
            appendLine("# 说明：文件中包含数据库密码，请妥善保管")
            append(this@SceneTransferService.yaml.dump(root))
        }
    }

    /**
     * 导入场景，返回新建的场景
     */
    @Transactional
    fun importScene(yamlText: String): Scene {
        val root = this.parseImportYaml(yamlText)
        val sceneNode = root["scene"] as? Map<*, *> ?: throw IllegalArgumentException(
            "导入文件缺少 scene 信息，请使用「导出」功能生成的场景文件"
        )
        val sceneName = sceneNode["name"]?.toString()?.trim().orEmpty()
        require(sceneName.isNotEmpty()) {
            "导入文件缺少场景名称"
        }
        val scenePolicy = sceneNode["policy"]?.toString()?.trim()?.takeIf { it in SCENE_POLICY_LIST } ?: "draft"
        val sceneGroupName = sceneNode["groupName"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }

        val scene = Scene().apply {
            id = WebMisc.globalId()
            name = this@SceneTransferService.uniqueSceneName(sceneName)
            sort = sceneMapper.selectMaxSort() + 1
            policy = scenePolicy
            groupName = sceneGroupName
        }
        sceneMapper.insert(scene)

        val newSceneId = checkNotNull(scene.id)
        this.importModules(newSceneId, root["modules"])

        val confNode = root["configuration"]
        if (confNode is Map<*, *> && confNode.isNotEmpty()) {
            sceneConfService.resolveConfiguration(this.yaml.dump(confNode), newSceneId)
            scene.configuration = sceneConfService.getMergedConfStr(newSceneId)
            sceneMapper.update(scene, true)
            // 导入的配置中如带有数据库密码，需同步到场景上，否则运行时会被场景空密码覆盖
            this.syncImportedPasswords(newSceneId)
            sceneVersionService.recordSnapshot(newSceneId, "导入场景配置")
        }

        return scene
    }

    /**
     * 解析导入内容
     */
    private fun parseImportYaml(yamlText: String): Map<String, Any> {
        val text = yamlText.trim()
        require(text.isNotEmpty()) {
            "导入内容为空"
        }
        return try {
            parseYamlToMap(text)
        } catch (e: Exception) {
            throw IllegalArgumentException("导入内容为空或不是合法的 YAML：${e.message}")
        }
    }

    /**
     * 导出场景下的模块配置
     */
    private fun exportModules(sceneId: String): List<Map<String, Any?>> {
        return moduleMapper.listAllOfScene(sceneId)
            .sortedWith(compareBy({ it.domain }, { it.lookup }, { it.profile }))
            .map { module ->
                linkedMapOf<String, Any?>(
                    "domain" to module.domain,
                    "lookup" to module.lookup,
                    "profile" to module.profile,
                    "name" to module.name,
                    "desc" to module.desc,
                    "language" to module.language,
                    "code" to module.code,
                    "disabled" to module.disabled,
                ).filterValues { it != null }
            }
    }

    /**
     * 导出场景同步配置，优先取场景保存的配置文本，并补全数据库密码
     */
    private fun exportConfiguration(scene: Scene, sceneId: String): Map<String, Any?> {
        val configMap = this.resolveExportConfiguration(scene, sceneId)
        this.fillPassword(configMap, scene)
        return configMap
    }

    /**
     * 解析场景的同步配置
     */
    private fun resolveExportConfiguration(scene: Scene, sceneId: String): Map<String, Any?> {
        val candidateList = listOfNotNull(
            scene.configuration,
            runCatching { sceneConfService.getMergedConfStr(sceneId) }.getOrNull(),
        )
        for (candidate in candidateList) {
            if (candidate.isBlank()) {
                continue
            }
            val configMap = runCatching { parseYamlToMap(candidate) }.getOrNull() ?: continue
            if (configMap.isNotEmpty()) {
                return configMap
            }
        }
        return linkedMapOf()
    }

    /**
     * 场景配置文本中不保存数据库密码，导出时从场景上补全
     */
    @Suppress("UNCHECKED_CAST")
    private fun fillPassword(configMap: Map<String, Any?>, scene: Scene) {
        val dataSource = configMap["dataSource"] as? MutableMap<Any?, Any?> ?: return
        this.fillEnvPassword(dataSource, "test", scene.testPwd)
        this.fillEnvPassword(dataSource, "dev", scene.devPwd)
    }

    @Suppress("UNCHECKED_CAST")
    private fun fillEnvPassword(dataSource: MutableMap<Any?, Any?>, env: String, password: String?) {
        if (password.isNullOrBlank()) {
            return
        }
        val envMap = dataSource[env] as? MutableMap<Any?, Any?> ?: return
        envMap["password"] = password
    }

    /**
     * 导入模块配置
     */
    @Suppress("UNCHECKED_CAST")
    private fun importModules(sceneId: String, modulesNode: Any?) {
        val nodes = modulesNode as? List<*> ?: return
        val moduleList = nodes.filterIsInstance<Map<*, *>>().mapNotNull { node ->
            val domain = node["domain"]?.toString()?.trim().orEmpty()
            if (domain.isEmpty()) {
                return@mapNotNull null
            }
            Module().apply {
                this.sceneId = sceneId
                this.domain = domain
                lookup = node["lookup"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    ?: Constants.Modules.ROOT_LOOKUP
                profile = node["profile"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    ?: Constants.Modules.DEFAULT_PROFILE
                name = node["name"]?.toString()
                desc = node["desc"]?.toString()
                language = node["language"]?.toString()
                code = node["code"]?.toString()
                disabled = when (val flag = node["disabled"]) {
                    is Boolean -> flag
                    is String -> flag.toBoolean()
                    else -> false
                }
            }
        }.distinctBy { Triple(it.domain, it.lookup, it.profile) }

        if (moduleList.isEmpty()) {
            return
        }
        moduleMapper.insertBatch(moduleList)
    }

    /**
     * 将导入配置中的数据库密码同步到场景上
     */
    private fun syncImportedPasswords(sceneId: String) {
        listOf(SceneConf.TEST.key, SceneConf.DEV.key).forEach { item ->
            val conf = sceneConfService.getConfJson(sceneId, item) ?: return@forEach
            if (!conf.containsKey("password")) {
                return@forEach
            }
            sceneConfService.saveConf(sceneId, item, HashMap(conf))
        }
    }

    /**
     * 生成不重复的场景名称（场景名称在库中唯一）
     */
    private fun uniqueSceneName(name: String): String {
        val usedNameSet = sceneMapper.listAll().mapNotNull { it.name }.toSet()
        if (name !in usedNameSet) {
            return name
        }
        var index = 1
        while (true) {
            val suffix = if (index == 1) "（导入）" else "（导入$index）"
            val candidate = "$name$suffix"
            if (candidate !in usedNameSet) {
                return candidate
            }
            index++
        }
    }
}
