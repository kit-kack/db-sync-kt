package com.kit.dbsync.web.config

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.http.MediaType
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException

/**
 * 平台 AI 模型列表服务：调用 OpenAI 兼容的 GET {v1}/models 获取可选模型
 */
@Service
class PlatformAiModelService(private val objectMapper: ObjectMapper) {

    private val restClient: RestClient = RestClient.builder()
        .requestFactory(
            SimpleClientHttpRequestFactory().apply {
                setConnectTimeout(10_000)
                setReadTimeout(30_000)
            }
        )
        .build()

    fun listModels(url: String?, apiKey: String?): List<String> {
        val baseUrl = resolveOpenAiV1BaseUrl(url)
        val key = apiKey?.trim().orEmpty()
        log.info("获取AI模型列表开始: baseUrl={}, hasApiKey={}", baseUrl, key.isNotBlank())
        val body = try {
            restClient.get()
                .uri("$baseUrl/models")
                .header("Authorization", "Bearer ${key.ifBlank { OPENAI_NO_API_KEY_PLACEHOLDER }}")
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(String::class.java)
                ?: throw IllegalStateException("获取模型列表失败：AI平台未返回内容")
        } catch (e: RestClientResponseException) {
            val detail = extractErrorDetail(e.responseBodyAsString)
            val message =
                "获取模型列表失败（HTTP ${e.statusCode.value()}）${if (detail.isNotBlank()) "：$detail" else ""}"
            log.error("获取AI模型列表失败: baseUrl={}, {}", baseUrl, message, e)
            throw IllegalStateException(message, e)
        } catch (e: ResourceAccessException) {
            val message = "获取模型列表失败：${e.message ?: e.javaClass.simpleName}".abbreviate(300)
            log.error("获取AI模型列表请求异常: baseUrl={}, {}", baseUrl, message, e)
            throw IllegalStateException(message, e)
        }
        val models = try {
            parseModelIds(body)
        } catch (e: Exception) {
            log.error(
                "解析AI模型列表失败: baseUrl={}, 错误={}, 响应={}",
                baseUrl,
                e.message,
                body.abbreviate(2000),
            )
            throw e
        }
        log.info("获取AI模型列表完成: baseUrl={}, modelCount={}, models={}", baseUrl, models.size, models)
        return models
    }

    private fun parseModelIds(body: String): List<String> {
        val node = try {
            objectMapper.readTree(body)
        } catch (_: Exception) {
            throw IllegalStateException("获取模型列表失败：返回内容不是有效的JSON")
        }
        val data = node.path("data")
        if (!data.isArray) {
            throw IllegalStateException("获取模型列表失败：返回内容缺少 data 列表")
        }
        val models = data.mapNotNull { item ->
            item.path("id").asText("").trim().takeIf { it.isNotEmpty() }
        }.distinct()
        if (models.isEmpty()) {
            throw IllegalStateException("AI平台未返回可用模型")
        }
        return models
    }

    private fun extractErrorDetail(body: String): String {
        return try {
            val root = objectMapper.readTree(body)
            val message = root.path("error").path("message").asText("")
                .ifBlank { root.path("message").asText("") }
                .ifBlank { root.path("error").asText("") }
                .ifBlank { body }
            message.abbreviate(300)
        } catch (_: Exception) {
            body.abbreviate(300)
        }
    }
}

private val log = LoggerFactory.getLogger(PlatformAiModelService::class.java)

private fun String.abbreviate(maxLength: Int): String {
    val singleLine = replace(Regex("\\s+"), " ").trim()
    return if (singleLine.length <= maxLength) singleLine else singleLine.take(maxLength) + "..."
}
