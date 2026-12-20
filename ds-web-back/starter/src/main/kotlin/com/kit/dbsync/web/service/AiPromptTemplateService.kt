package com.kit.dbsync.web.service

import com.kit.dbsync.web.model.Config
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * 全局 AI 提示词模板（返回给管理界面）
 */
data class AiPromptTemplateVo(
    val key: String,
    val name: String,
    val description: String,
    val variables: List<String>,
    val content: String,
    val defaultContent: String,
    val customized: Boolean,
)

/**
 * 保存提示词模板的单项内容
 */
data class AiPromptTemplateItem(
    val key: String? = null,
    val content: String? = null,
)

/**
 * 提示词模板内置定义
 */
data class AiPromptTemplateDef(
    val key: String,
    val name: String,
    val description: String,
    val variables: List<String>,
    val requiredVariables: List<String>,
    val defaultContent: String,
)

/**
 * 全局 AI 提示词模板服务
 *
 * 所有 AI 功能的提示词统一存放在全局配置项 ai-prompts 中（db_sync_conf 的 <global> 记录），
 * 未自定义时使用代码内置默认模板；由平台配置中的「提示词模板」页面统一维护。
 */
@Service
class AiPromptTemplateService(
    private val configService: ConfigService,
) {

    companion object {
        const val CONFIG_ITEM = "ai-prompts"

        const val KEY_DICT_CODES = "DICT_CODES"
        const val KEY_SCENE_VERSION_DIFF = "SCENE_VERSION_DIFF"
        const val KEY_INTERCEPTOR_INTRO = "INTERCEPTOR_INTRO"
        const val VAR_DICT_LIST = "DICT_LIST"

        private val PLACEHOLDER_REGEX = Regex("<([A-Z0-9_]+)>")

        val TEMPLATES: List<AiPromptTemplateDef> = listOf(
            AiPromptTemplateDef(
                key = KEY_DICT_CODES,
                name = "字典码值生成",
                description = "字典生成模块调用 AI 生成码值时使用的提示词。提示词中可使用内置变量 <DICT_LIST>，调用时会替换为待生成的中文字典项 JSON 数组（如 [\"是\",\"否\"]）。AI 需返回 JSON 对象，键为字典文本，值为对应码值，例如 {\"是\":\"Y\",\"否\":\"N\"}。",
                variables = listOf(VAR_DICT_LIST),
                requiredVariables = listOf(VAR_DICT_LIST),
                defaultContent = """你是一个后端开发工程师，负责字典模块的数据填充工作，请根据下面提供的中文字典项生成相应的码值，要求码值为大写英文或数字或特殊符号组合，字数控制在十个字以下，优先使用英文单词或缩写组合（包含特殊符号），无法表达或字数过长时使用拼音首字母格式。
示例，用户提供JSON字符串数组["是","否"],你需要转换返回JSON对象结果为{"是":"Y","否":"N"}，其中键为中文字典项，值为相应码值。
请按上述规则转换中文字典项列表<DICT_LIST>,并返回对应顺序的JSON对象""",
            ),
            AiPromptTemplateDef(
                key = KEY_SCENE_VERSION_DIFF,
                name = "场景版本差异分析",
                description = "场景历史版本保存后自动分析前后版本差异、或在历史版本弹窗中手动分析差异时使用的提示词。可用变量：<FROM_VERSION>（旧版本号）、<TO_VERSION>（新版本号）、<FROM_REMARK>（旧版本说明）、<TO_REMARK>（新版本说明）、<DIFF_CONTENT>（两个版本的配置差异内容）。",
                variables = listOf(
                    "FROM_VERSION",
                    "TO_VERSION",
                    "FROM_REMARK",
                    "TO_REMARK",
                    "DIFF_CONTENT",
                ),
                requiredVariables = listOf("DIFF_CONTENT"),
                defaultContent = """你是数据库同步工具 db-sync 的配置差异分析助手。用户会提供两个历史版本（旧版本到新版本）的配置差异，请用简洁中文总结本次修改，帮助用户快速理解改了什么以及可能的影响。
输出要求：
1. 只根据给定差异总结，不臆测差异之外的改动；
2. 分析变更影响时必须同时考虑差异上下文中未变化配置项的当前取值（例如 structure-auto-check、table-data-sync 等），不能按默认值推断；例如当 structure-auto-check 为 true 时，所有未禁用表都会自动进行结构对比，不能以未出现在 structure 列表为由判断不会同步结构；
3. 如果某个影响判断依赖的配置项未出现在输入中，不要下绝对结论，请提示需结合该配置确认；
4. 涉及表范围、结构同步、数据同步、规则或配置项含义时，必须先调用 VitePress 文档工具（search_vitepress_docs 搜索文档、read_vitepress_doc 读取文档、list_vitepress_docs 列出文档）查阅正式文档确认，再结合当前配置作答，不要编造文档中不存在的内容；
5. 按变更类别归纳，例如同步策略、生成选项、类型映射、表范围与规则、数据库连接等；
6. 优先说明关键变更，例如同步模式变化、表的新增或忽略、规则调整、连接信息变化，避免逐行复述；
7. 使用纯文本，可用短横线分点，总字数不超过 200 字，不要输出 Markdown 标题或代码块；避免“不会”“必然”等绝对结论，除非输入和文档明确支持；
8. 如果差异仅为格式调整或没有实际影响，请直接说明。
旧版本：v<FROM_VERSION>（<FROM_REMARK>）
新版本：v<TO_VERSION>（<TO_REMARK>）
配置差异（标准 unified diff 格式：以 @@ 开头的行为差异块范围；以空格开头的行是未变化的原有内容；“-”开头的行为旧版本中被移除的行；“+”开头的行为新版本中新增的行）：
<DIFF_CONTENT>""",
            ),
            AiPromptTemplateDef(
                key = KEY_INTERCEPTOR_INTRO,
                name = "拦截器脚本分析介绍",
                description = "拦截器配置页面点击「AI 分析介绍」时使用的提示词。可用变量：<INTERCEPTOR_NAME>（拦截器名称）、<INTERCEPTOR_DESCRIPTION>（描述）、<INTERCEPTOR_PARAMS>（统一参数）、<INTERCEPTOR_CODE>（各脚本槽位内容）。",
                variables = listOf(
                    "INTERCEPTOR_NAME",
                    "INTERCEPTOR_DESCRIPTION",
                    "INTERCEPTOR_PARAMS",
                    "INTERCEPTOR_CODE",
                ),
                requiredVariables = listOf("INTERCEPTOR_CODE"),
                defaultContent = """你是数据库同步工具 db-sync 的拦截器配置分析助手。请阅读用户提供的拦截器名称、描述、统一参数和各脚本槽位代码，生成一段面向配置维护者的中文介绍。
输出要求：
1. 先用一两句话说明该拦截器解决什么问题、在什么时机接管 SQL 生成；
2. 按脚本槽位说明非空脚本的处理逻辑，指出接管条件（最后返回 true）及关键 API；
3. 说明统一参数的作用和取值含义（如果提供）；
4. 指出使用时需要注意的点，例如处理的是数据还是结构、与默认生成的差异、依赖的参数或限制；只根据代码和文档说明，不臆测未体现的逻辑；
5. 涉及拦截器机制或 API 用法时，可调用 VitePress 文档工具（search_vitepress_docs 搜索文档、read_vitepress_doc 读取文档、list_vitepress_docs 列出文档）查阅正式文档确认；
6. 使用纯文本中文，可分段和用短横线分点，不要输出 Markdown 标题或代码块。
拦截器名称：<INTERCEPTOR_NAME>
拦截器描述：<INTERCEPTOR_DESCRIPTION>
统一参数（参数名 -> 说明）：
<INTERCEPTOR_PARAMS>
脚本槽位内容：
<INTERCEPTOR_CODE>""",
            ),
        )

        private val TEMPLATE_MAP: Map<String, AiPromptTemplateDef> = TEMPLATES.associateBy { it.key }
    }

    private fun loadOverrides(): Map<String, String> {
        val json = configService.getConfig(CONFIG_ITEM)?.json ?: emptyMap()
        val result = LinkedHashMap<String, String>()
        for ((key, value) in json) {
            val text = value?.toString()?.takeIf { it.isNotBlank() } ?: continue
            if (key in TEMPLATE_MAP) {
                result[key] = text
            }
        }
        return result
    }

    private fun templateDef(key: String): AiPromptTemplateDef {
        return TEMPLATE_MAP[key] ?: throw IllegalArgumentException("未知提示词模板: $key")
    }

    /**
     * 查询所有提示词模板（含默认内容与是否已自定义）
     */
    fun listTemplates(): List<AiPromptTemplateVo> {
        val overrides = this.loadOverrides()
        return TEMPLATES.map { def ->
            val override = overrides[def.key]?.takeIf { it != def.defaultContent }
            AiPromptTemplateVo(
                key = def.key,
                name = def.name,
                description = def.description,
                variables = def.variables,
                content = override ?: def.defaultContent,
                defaultContent = def.defaultContent,
                customized = override != null,
            )
        }
    }

    /**
     * 获取指定模板的当前内容（已自定义则返回自定义内容，否则返回默认内容）
     */
    fun getContent(key: String): String {
        val def = this.templateDef(key)
        return this.loadOverrides()[key] ?: def.defaultContent
    }

    /**
     * 渲染提示词模板：校验必需变量并替换 <变量> 占位符
     */
    fun render(key: String, params: Map<String, String>): String {
        val def = this.templateDef(key)
        val content = this.getContent(key)
        val missing = def.requiredVariables.filter { variable -> !content.contains("<$variable>") }
        require(missing.isEmpty()) {
            "提示词模板「${def.name}」缺少内置变量：${missing.joinToString("、") { "<$it>" }}，请在平台配置-提示词模板中补充"
        }
        return PLACEHOLDER_REGEX.replace(content) { match ->
            params[match.groupValues[1]] ?: match.value
        }
    }

    /**
     * 批量保存提示词模板；内容等于默认模板时视为恢复默认（移除自定义覆盖）
     */
    @Transactional
    fun saveTemplates(items: List<AiPromptTemplateItem>): List<AiPromptTemplateVo> {
        require(items.isNotEmpty()) { "请提交需要保存的提示词模板" }
        val overrides = this.loadOverrides().toMutableMap()
        for (item in items) {
            val key = item.key?.trim().orEmpty()
            require(key.isNotEmpty()) { "提示词模板 key 不能为空" }
            val def = this.templateDef(key)
            val content = item.content?.trim().orEmpty()
            require(content.isNotEmpty()) { "提示词模板「${def.name}」内容不能为空" }
            val missing = def.requiredVariables.filter { variable -> !content.contains("<$variable>") }
            require(missing.isEmpty()) {
                "提示词模板「${def.name}」缺少内置变量：${missing.joinToString("、") { "<$it>" }}"
            }
            if (content == def.defaultContent.trim()) {
                overrides.remove(def.key)
            } else {
                overrides[def.key] = content
            }
        }
        val config = Config().apply {
            this.item = CONFIG_ITEM
            this.json = overrides
        }
        configService.refreshConfig(config)
        return this.listTemplates()
    }
}
