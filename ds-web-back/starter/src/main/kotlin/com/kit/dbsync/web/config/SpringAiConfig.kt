package com.kit.dbsync.web.config

import com.fasterxml.jackson.databind.ObjectMapper
import com.kit.dbsync.web.service.ConfigService
import org.slf4j.LoggerFactory
import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.model.ChatModel
import org.springframework.ai.chat.model.ChatResponse
import org.springframework.ai.chat.prompt.ChatOptions
import org.springframework.ai.chat.prompt.Prompt
import org.springframework.ai.openai.OpenAiChatModel
import org.springframework.ai.openai.OpenAiChatOptions
import org.springframework.ai.template.st.StTemplateRenderer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import reactor.core.publisher.Flux
import java.net.URI
import java.time.Duration

/**
 * 平台配置中保存的 AI 配置（配置项 ai）
 */
data class AiConfig(
    /**
     * AI 平台接口地址，OpenAI v1 基础地址（如 https://api.openai.com/v1）
     */
    val url: String? = null,
    val apiKey: String? = null,
    val model: String? = null,
)

/**
 * Spring AI 相关 Bean 配置，供 ext 等扩展模块直接注入使用
 */
@Configuration
class SpringAiConfig {

    @Bean
    fun platformChatModel(configService: ConfigService, objectMapper: ObjectMapper): ChatModel {
        return PlatformOpenAiChatModel(configService, objectMapper)
    }

    @Bean
    fun chatClient(chatModel: ChatModel): ChatClient {
        return ChatClient.builder(chatModel)
            // 提示词模板使用 <变量> 语法，避免与 JSON 示例中的花括号冲突
            .defaultTemplateRenderer(
                StTemplateRenderer.builder()
                    .startDelimiterToken('<')
                    .endDelimiterToken('>')
                    .build()
            )
            .build()
    }
}

/**
 * 基于平台 AI 配置的 ChatModel 委托实现：
 * 每次调用读取最新配置，配置（平台地址/API Key/模型）变化时自动重建底层 OpenAiChatModel
 */
class PlatformOpenAiChatModel(
    private val configService: ConfigService,
    private val objectMapper: ObjectMapper,
) : ChatModel {
    private data class ClientKey(
        val baseUrl: String,
        val apiKey: String,
        val model: String,
    )

    @Volatile
    private var cachedModel: Pair<ClientKey, OpenAiChatModel>? = null
    private val lock = Any()

    override fun call(prompt: Prompt): ChatResponse {
        val startedAt = System.currentTimeMillis()
        val chatModel = getModel()
        val model = chatModel.options.model
        val promptText = prompt.contents
        aiLog.info(
            "AI模型调用开始: model={}, promptLength={}, prompt={}",
            model,
            promptText.length,
            promptText.abbreviate(LOG_CONTENT_MAX_LENGTH),
        )
        try {
            val response = chatModel.call(prompt)
            aiLog.info(
                "AI模型调用完成: model={}, 耗时={}ms, 响应={}",
                model,
                System.currentTimeMillis() - startedAt,
                response.result?.output?.text?.abbreviate(LOG_CONTENT_MAX_LENGTH),
            )
            return response
        } catch (e: Exception) {
            aiLog.error(
                "AI模型调用异常: model={}, 耗时={}ms, 错误={}",
                model,
                System.currentTimeMillis() - startedAt,
                e.message,
                e,
            )
            throw e
        }
    }

    override fun stream(prompt: Prompt): Flux<ChatResponse> {
        val chatModel = getModel()
        val model = chatModel.options.model
        aiLog.info("AI模型流式调用开始: model={}, promptLength={}", model, prompt.contents.length)
        return chatModel.stream(prompt)
            .doOnComplete { aiLog.info("AI模型流式调用完成: model={}", model) }
            .doOnError { aiLog.error("AI模型流式调用异常: model={}, 错误={}", model, it.message, it) }
    }

    override fun getOptions(): ChatOptions {
        return getModel().options
    }


    private fun getConfig(): AiConfig {
        val json = configService.getConfig(AI_CONFIG_ITEM)?.json ?: emptyMap()
        return objectMapper.convertValue(json, AiConfig::class.java)
    }

    private fun getModel(): OpenAiChatModel {
        val config = getConfig()
        val baseUrl = resolveOpenAiV1BaseUrl(config.url)
        val apiKey = config.apiKey?.trim().orEmpty()
        val model = config.model?.trim().orEmpty()
        require(model.isNotEmpty()) { "未配置AI模型，请在平台配置-AI配置中填写模型名称" }
        val key = ClientKey(baseUrl, apiKey, model)
        cachedModel?.let { (cachedKey, cached) ->
            if (cachedKey == key) return cached
        }
        synchronized(lock) {
            cachedModel?.let { (cachedKey, cached) ->
                if (cachedKey == key) return cached
            }
            val options = OpenAiChatOptions.builder()
                .baseUrl(baseUrl)
                // Spring AI 要求 API Key 非空；平台无需鉴权时使用占位值
                .apiKey(apiKey.ifBlank { OPENAI_NO_API_KEY_PLACEHOLDER })
                .model(model)
                .timeout(Duration.ofSeconds(REQUEST_TIMEOUT_SECONDS))
                .maxRetries(0)
                .build()
            val chatModel = OpenAiChatModel.builder()
                .options(options)
                .build()
            aiLog.info(
                "初始化AI模型客户端: baseUrl={}, model={}, timeout={}s, hasApiKey={}",
                baseUrl,
                model,
                REQUEST_TIMEOUT_SECONDS,
                apiKey.isNotBlank(),
            )
            cachedModel = key to chatModel
            return chatModel
        }
    }

    companion object {
        const val AI_CONFIG_ITEM = "ai"
        private const val REQUEST_TIMEOUT_SECONDS = 120L
    }
}

const val OPENAI_NO_API_KEY_PLACEHOLDER = "no-api-key"

private const val LOG_CONTENT_MAX_LENGTH = 2000

private val aiLog = LoggerFactory.getLogger(PlatformOpenAiChatModel::class.java)

private fun String.abbreviate(maxLength: Int): String {
    val singleLine = replace(Regex("\\s+"), " ").trim()
    return if (singleLine.length <= maxLength) singleLine else singleLine.take(maxLength) + "...(truncated)"
}

/**
 * 校验并规范化 OpenAI v1 基础地址（仅接受 .../v1 形式，后续接口路径由客户端拼接）
 */
fun resolveOpenAiV1BaseUrl(rawUrl: String?): String {
    val url = rawUrl?.trim().orEmpty()
    require(url.isNotEmpty()) { "未配置AI平台地址，请在平台配置-AI配置中填写" }
    require(!url.contains("{{prompt}}")) {
        "AI平台地址请填写OpenAI v1地址（如 https://api.openai.com/v1），不支持网页聊天地址"
    }
    val parsed = try {
        URI(url)
    } catch (_: Exception) {
        throw IllegalArgumentException("AI平台地址格式不正确")
    }
    require(parsed.scheme == "http" || parsed.scheme == "https") {
        "AI平台地址需以 http:// 或 https:// 开头"
    }
    require(!parsed.host.isNullOrBlank()) { "AI平台地址格式不正确" }
    val base = url.trimEnd('/')
    require(base.endsWith("/v1")) {
        "AI平台地址请填写OpenAI v1地址（如 https://api.openai.com/v1）"
    }
    return base
}
