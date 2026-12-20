package com.kit.dbsync.web.ai.interceptor

import com.fasterxml.jackson.databind.ObjectMapper
import com.kit.dbsync.web.ai.tool.VitePressDocsTool
import com.kit.dbsync.web.model.AiReason
import com.kit.dbsync.web.model.AiReasonMapper
import com.kit.dbsync.web.service.AiPromptTemplateService
import org.slf4j.LoggerFactory
import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.messages.UserMessage
import org.springframework.ai.chat.prompt.Prompt
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.time.LocalDateTime

/**
 * 拦截器 AI 分析介绍请求
 */
data class InterceptorAiIntroRequest(
    val name: String? = null,
    val description: String? = null,
    val params: Map<String, String>? = null,
    val code: Map<String, String>? = null,
    val regenerate: Boolean? = null,
)

data class InterceptorAiIntroResult(
    val intro: String,
)

/**
 * 拦截器 AI 分析介绍服务
 */
@Service
class InterceptorAiService(
    private val promptTemplateService: AiPromptTemplateService,
    private val chatClient: ChatClient,
    private val aiReasonMapper: AiReasonMapper,
    private val vitePressDocsTool: VitePressDocsTool,
    private val objectMapper: ObjectMapper,
) {

    fun analyzeIntro(request: InterceptorAiIntroRequest): String {
        val name = request.name?.trim().orEmpty().ifBlank { "未命名拦截器" }
        val description = request.description?.trim().orEmpty()
        val params = request.params.orEmpty()
            .filterKeys { it.isNotBlank() }
            .mapValues { it.value.trim() }
            .toSortedMap()
        val code = request.code.orEmpty()
            .filterKeys { it in CODE_SLOT_LABELS }
            .filterValues { it.isNotBlank() }
            .toSortedMap()
        require(code.isNotEmpty()) { "请先填写拦截脚本" }
        require(code.values.sumOf { it.length } <= MAX_CODE_CHARS) {
            "拦截脚本内容过长，无法分析"
        }

        val codeText = CODE_SLOT_LABELS.mapNotNull { (key, label) ->
            code[key]?.takeIf { it.isNotBlank() }?.let { "【$label】\n$it" }
        }.joinToString("\n\n")
        val paramsText = if (params.isEmpty()) {
            "无"
        } else {
            params.entries.joinToString("\n") { "${it.key}：${it.value}" }
        }
        val promptText = promptTemplateService.render(
            AiPromptTemplateService.KEY_INTERCEPTOR_INTRO,
            mapOf(
                "INTERCEPTOR_NAME" to name,
                "INTERCEPTOR_DESCRIPTION" to description.ifBlank { "无" },
                "INTERCEPTOR_PARAMS" to paramsText,
                "INTERCEPTOR_CODE" to codeText,
            ),
        )
        // 缓存键同时包含输入内容与最终提示词，提示词模板调整后自动失效
        val canonicalInput = objectMapper.writeValueAsString(
            linkedMapOf(
                "name" to name,
                "description" to description,
                "params" to params,
                "code" to code,
            )
        )
        val cacheKey = "interceptor-intro:" + this.sha256("$canonicalInput\n$promptText")
        val cached = aiReasonMapper.selectOneById(cacheKey)
        if (request.regenerate != true && !cached?.reason.isNullOrBlank()) {
            log.info("拦截器AI分析介绍命中缓存: name={}, cacheKey={}", name, cacheKey)
            return cached.reason!!
        }
        val startedAt = System.currentTimeMillis()
        log.info(
            "拦截器AI分析介绍开始: name={}, codeLength={}, regenerate={}",
            name,
            codeText.length,
            request.regenerate == true,
        )
        val intro = try {
            chatClient.prompt(Prompt(listOf(UserMessage(promptText))))
                .tools(vitePressDocsTool)
                .call()
                .content()
                ?.trim()
                .orEmpty()
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            log.error(
                "拦截器AI分析介绍失败: name={}, 耗时={}ms",
                name,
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
        require(intro.isNotBlank()) { "AI未返回有效的分析介绍" }
        this.saveReason(cacheKey, intro, cached)
        log.info(
            "拦截器AI分析介绍完成: name={}, 耗时={}ms, introLength={}",
            name,
            System.currentTimeMillis() - startedAt,
            intro.length,
        )
        return intro
    }

    private fun saveReason(cacheKey: String, reason: String, existing: AiReason?) {
        val now = LocalDateTime.now()
        if (existing != null) {
            existing.reason = reason
            existing.updateTime = now
            aiReasonMapper.update(existing)
            return
        }
        aiReasonMapper.insert(
            AiReason().apply {
                this.reasonKey = cacheKey
                this.reason = reason
                updateTime = now
            }
        )
    }

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MAX_CODE_CHARS = 60_000
        private val CODE_SLOT_LABELS = linkedMapOf(
            "data-full" to "数据-全量",
            "data-diff" to "数据-差异",
            "structure-full" to "结构-全量",
            "structure-diff" to "结构-差异",
        )
        private val STATUS_MESSAGE_REGEX = Regex("""^(\d{3})\s*:\s*(.*)$""", RegexOption.DOT_MATCHES_ALL)
    }
}

private val log = LoggerFactory.getLogger(InterceptorAiService::class.java)

private fun String.abbreviate(maxLength: Int): String {
    val singleLine = replace(Regex("\\s+"), " ").trim()
    return if (singleLine.length <= maxLength) singleLine else singleLine.take(maxLength) + "..."
}
