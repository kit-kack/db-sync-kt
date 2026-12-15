package com.kit.dbsync.web.ext.dict

import com.fasterxml.jackson.databind.ObjectMapper
import com.kit.dbsync.web.service.ModuleService
import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.model.ChatResponse
import org.springframework.core.ParameterizedTypeReference
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

data class DictCodeGenResult(val codes: Map<String, String>)

/**
 * 字典生成模块：读取场景提示词并直接使用 starter 提供的 ChatClient 生成码值
 */
@Service
class DictCodeGenService(
    private val moduleService: ModuleService,
    private val chatClient: ChatClient,
    private val objectMapper: ObjectMapper,
) {

    /**
     * 根据中文字典项列表调用 AI 生成码值，返回「字典文本 -> 码值」映射
     */
    fun generateDictCodes(sceneId: String?, dictList: List<String>): Map<String, String> {
        val texts = dictList.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        require(texts.isNotEmpty()) { "字典项列表不能为空" }
        require(texts.size <= MAX_DICT_ITEMS) { "字典项数量不能超过 $MAX_DICT_ITEMS 个" }
        require(texts.all { it.length <= MAX_DICT_TEXT_LENGTH }) {
            "单个字典项长度不能超过 $MAX_DICT_TEXT_LENGTH 个字符"
        }

        val promptTemplate = resolvePromptTemplate(sceneId)
        require(promptTemplate.contains(DICT_LIST_PLACEHOLDER)) {
            "AI生成码值提示词缺少内置变量 $DICT_LIST_PLACEHOLDER，请在字典生成模块配置的 $DICT_GEN_PROMPT_LOOKUP 中补充"
        }

        val startedAt = System.currentTimeMillis()
        val dictListJson = objectMapper.writeValueAsString(texts)
        log.info(
            "AI字典码值生成开始: sceneId={}, dictCount={}, dictList={}, promptTemplate={}",
            sceneId,
            texts.size,
            dictListJson.abbreviate(LOG_CONTENT_MAX_LENGTH),
            promptTemplate.abbreviate(LOG_CONTENT_MAX_LENGTH),
        )
        val response = try {
            chatClient.prompt()
                .user {
                    it.text(promptTemplate)
                        .param(DICT_LIST_VARIABLE, dictListJson)
                }
                .call()
                .responseEntity(DICT_CODES_TYPE)
        } catch (e: IllegalArgumentException) {
            // 配置校验类错误直接透出（如未配置平台地址/模型、地址格式不正确）
            log.warn(
                "AI字典码值生成参数校验失败: sceneId={}, dictCount={}, 耗时={}ms, 错误={}",
                sceneId,
                texts.size,
                System.currentTimeMillis() - startedAt,
                e.message,
            )
            throw e
        } catch (e: Exception) {
            log.error(
                "AI字典码值生成失败: sceneId={}, dictCount={}, 耗时={}ms",
                sceneId,
                texts.size,
                System.currentTimeMillis() - startedAt,
                e,
            )
            val message = generateSequence<Throwable>(e) { it.cause }
                .mapNotNull { it.message }
                .firstOrNull { it.isNotBlank() }
                ?: e.javaClass.simpleName
            val statusMatch = STATUS_MESSAGE_REGEX.matchEntire(message.trim())
            if (statusMatch != null) {
                val status = statusMatch.groupValues[1]
                val detail = statusMatch.groupValues[2].abbreviate(300)
                throw IllegalStateException(
                    "AI平台返回错误（HTTP $status）${if (detail.isNotBlank()) "：$detail" else ""}",
                    e,
                )
            }
            throw IllegalStateException("调用AI平台失败：${message.abbreviate(300)}", e)
        }
        val codes = response.entity()
        val rawContent = extractResponseContent(response.response())
        log.info(
            "AI字典码值生成完成: sceneId={}, dictCount={}, 耗时={}ms, 原始响应={}, 解析结果={}",
            sceneId,
            texts.size,
            System.currentTimeMillis() - startedAt,
            rawContent.abbreviate(LOG_CONTENT_MAX_LENGTH),
            codes.toString().abbreviate(LOG_CONTENT_MAX_LENGTH),
        )
        if (codes.isNullOrEmpty()) {
            log.warn(
                "AI字典码值生成未得到有效码值: sceneId={}, dictCount={}, 原始响应={}",
                sceneId,
                texts.size,
                rawContent.abbreviate(LOG_CONTENT_MAX_LENGTH),
            )
            throw IllegalStateException("AI返回结果中未包含有效的码值")
        }
        val wanted = texts.toSet()
        return LinkedHashMap<String, String>().apply {
            for ((text, code) in codes) {
                if (text in wanted && !code.isNullOrBlank()) put(text, code)
            }
        }
    }

    /**
     * 提示词来自场景的字典生成模块配置（DICT_GEN / AI_PROMPT），未配置时使用默认提示词
     */
    private fun resolvePromptTemplate(sceneId: String?): String {
        if (!sceneId.isNullOrBlank()) {
            val module = moduleService.getModuleItem(
                sceneId = sceneId,
                domain = DICT_GEN_DOMAIN,
                lookup = DICT_GEN_PROMPT_LOOKUP,
            )
            val code = module?.takeIf { !it.disabled }?.code
            if (!code.isNullOrBlank()) {
                return code
            }
        }
        return DEFAULT_DICT_GEN_PROMPT
    }

    private fun extractResponseContent(response: ChatResponse?): String {
        return try {
            response?.result?.output?.text ?: response?.toString() ?: ""
        } catch (_: Exception) {
            response?.toString() ?: ""
        }
    }

    companion object {
        const val DICT_LIST_VARIABLE = "DICT_LIST"
        const val DICT_LIST_PLACEHOLDER = "<DICT_LIST>"
        const val DICT_GEN_DOMAIN = "DICT_GEN"
        const val DICT_GEN_PROMPT_LOOKUP = "AI_PROMPT"

        private val DICT_CODES_TYPE = object : ParameterizedTypeReference<Map<String, String>>() {}

        val DEFAULT_DICT_GEN_PROMPT = """你是一个后端开发工程师，负责字典模块的数据填充工作，请根据下面提供的中文字典项生成相应的码值，要求码值为大写英文或数字或特殊符号组合，字数控制在十个字以下，优先使用英文单词或缩写组合（包含特殊符号），无法表达或字数过长时使用拼音首字母格式。
示例，用户提供JSON字符串数组["是","否"],你需要转换返回JSON对象结果为{"是":"Y","否":"N"}，其中键为中文字典项，值为相应码值。
请按上述规则转换中文字典项列表<DICT_LIST>,并返回对应顺序的JSON对象"""

        private const val MAX_DICT_ITEMS = 500
        private const val MAX_DICT_TEXT_LENGTH = 200
        private const val LOG_CONTENT_MAX_LENGTH = 2000
        private val STATUS_MESSAGE_REGEX = Regex("""^(\d{3})\s*:\s*(.*)$""", RegexOption.DOT_MATCHES_ALL)
    }
}

private val log = LoggerFactory.getLogger(DictCodeGenService::class.java)

private fun String.abbreviate(maxLength: Int): String {
    val singleLine = replace(Regex("\\s+"), " ").trim()
    return if (singleLine.length <= maxLength) singleLine else singleLine.take(maxLength) + "..."
}
