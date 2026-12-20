package com.kit.dbsync.web.ai.version

import com.kit.dbsync.web.ai.tool.VitePressDocsTool
import com.kit.dbsync.web.model.AiReason
import com.kit.dbsync.web.model.AiReasonMapper
import com.kit.dbsync.web.model.SceneVersion
import com.kit.dbsync.web.model.SceneVersionMapper
import com.kit.dbsync.web.service.AiPromptTemplateService
import com.mybatisflex.kotlin.extensions.condition.and
import com.mybatisflex.kotlin.extensions.kproperty.eq
import org.slf4j.LoggerFactory
import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.messages.UserMessage
import org.springframework.ai.chat.prompt.Prompt
import org.springframework.stereotype.Service
import java.time.LocalDateTime

/**
 * 场景历史版本 AI 差异说明生成结果
 */
data class SceneVersionAiDiffResult(
    val fromVersionNo: Int,
    val toVersionNo: Int,
    val summary: String,
)

/**
 * 场景历史版本 AI 差异分析服务
 *
 * 按需对比两个历史版本的配置差异，调用平台配置的 AI 模型生成中文差异说明。
 * 说明按通用 key 缓存到 AI 生成理由表，重复查看直接复用，重新生成时覆盖。
 * 场景版本对比的 key 格式为 {@code scene-diff:sceneId:fromVersionNo:toVersionNo}。
 */
@Service
class SceneVersionAiService(
    private val sceneVersionMapper: SceneVersionMapper,
    private val aiReasonMapper: AiReasonMapper,
    private val chatClient: ChatClient,
    private val promptTemplateService: AiPromptTemplateService,
    private val vitePressDocsTool: VitePressDocsTool,
) {

    /**
     * 获取两个历史版本的差异说明；已缓存且未要求重新生成时直接返回缓存
     */
    fun analyze(
        sceneId: String,
        fromVersionNo: Int,
        toVersionNo: Int,
        regenerate: Boolean = false,
    ): SceneVersionAiDiffResult {
        require(fromVersionNo > 0 && toVersionNo > 0) { "版本号必须大于 0" }
        require(fromVersionNo != toVersionNo) { "请选择两个不同的版本进行对比" }
        val reasonKey = "scene-diff:${sceneId}:${fromVersionNo}:${toVersionNo}"
        val cached = aiReasonMapper.selectOneById(reasonKey)
        if (!regenerate && cached != null && !cached.reason.isNullOrBlank()) {
            log.info(
                "AI场景版本差异说明命中缓存: sceneId={}, fromVersion={}, toVersion={}",
                sceneId,
                fromVersionNo,
                toVersionNo,
            )
            return SceneVersionAiDiffResult(fromVersionNo, toVersionNo, cached.reason!!)
        }
        val from = this.findVersion(sceneId, fromVersionNo)
        val to = this.findVersion(sceneId, toVersionNo)
        val diffText = this.buildDiffText(from, to)
        val summary = if (diffText.isBlank()) {
            "两个版本的配置内容一致，无实际变更"
        } else {
            this.callAi(from, to, diffText)
        }
        this.saveReason(reasonKey, summary, cached)
        return SceneVersionAiDiffResult(fromVersionNo, toVersionNo, summary)
    }

    private fun saveReason(
        reasonKey: String,
        reason: String,
        existing: AiReason?,
    ) {
        val now = LocalDateTime.now()
        if (existing != null) {
            existing.reason = reason
            existing.updateTime = now
            aiReasonMapper.update(existing)
            return
        }
        val record = AiReason().apply {
            this.reasonKey = reasonKey
            this.reason = reason
            updateTime = now
        }
        aiReasonMapper.insert(record)
    }

    private fun findVersion(sceneId: String, versionNo: Int): SceneVersion {
        return checkNotNull(
            sceneVersionMapper.selectOneByCondition(
                (SceneVersion::sceneId eq sceneId) and (SceneVersion::versionNo eq versionNo)
            )
        ) {
            "未找到版本 v$versionNo"
        }
    }

    private data class LineOp(val kind: Char, val text: String)

    /**
     * 提取两个版本的配置差异：纯文本统一 diff（带上下文，保留未变化的原有内容）
     */
    private fun buildDiffText(from: SceneVersion, to: SceneVersion): String {
        val fromText = from.configuration.orEmpty()
        val toText = to.configuration.orEmpty()
        if (fromText == toText) {
            return ""
        }
        val ops = this.buildLineOps(fromText.lines(), toText.lines())
        if (ops.none { it.kind != ' ' }) {
            return ""
        }
        val diffLines = this.buildUnifiedDiff(ops)
        if (diffLines.isEmpty()) {
            return ""
        }
        val limited = diffLines.take(MAX_DIFF_LINES)
        val limitedText = limited.joinToString("\n")
        val text = if (limitedText.length > MAX_DIFF_CHARS) {
            limitedText.take(MAX_DIFF_CHARS)
        } else {
            limitedText
        }
        val truncated = diffLines.size > limited.size || text.length < limitedText.length
        return if (truncated) {
            "$text\n...（其余差异已省略）"
        } else {
            text
        }
    }

    /**
     * 生成逐行操作序列：' ' 表示未变化的原有行，'-' 表示旧版本移除，'+' 表示新版本新增
     */
    private fun buildLineOps(oldLines: List<String>, newLines: List<String>): List<LineOp> {
        var prefix = 0
        while (prefix < oldLines.size && prefix < newLines.size && oldLines[prefix] == newLines[prefix]) {
            prefix++
        }
        var suffix = 0
        while (
            suffix < oldLines.size - prefix &&
            suffix < newLines.size - prefix &&
            oldLines[oldLines.size - 1 - suffix] == newLines[newLines.size - 1 - suffix]
        ) {
            suffix++
        }
        val ops = mutableListOf<LineOp>()
        for (i in 0 until prefix) {
            ops.add(LineOp(' ', oldLines[i]))
        }
        val oldMid = oldLines.subList(prefix, oldLines.size - suffix)
        val newMid = newLines.subList(prefix, newLines.size - suffix)
        if (oldMid.isEmpty()) {
            newMid.forEach { ops.add(LineOp('+', it)) }
        } else if (newMid.isEmpty()) {
            oldMid.forEach { ops.add(LineOp('-', it)) }
        } else {
            val cellCount = oldMid.size.toLong() * newMid.size.toLong()
            if (cellCount > MAX_LCS_CELLS) {
                // 差异过大时直接整段标记移除/新增，保留完整原文
                oldMid.forEach { ops.add(LineOp('-', it)) }
                newMid.forEach { ops.add(LineOp('+', it)) }
            } else {
                val dp = Array(oldMid.size + 1) { IntArray(newMid.size + 1) }
                for (i in oldMid.indices.reversed()) {
                    for (j in newMid.indices.reversed()) {
                        dp[i][j] = if (oldMid[i] == newMid[j]) {
                            dp[i + 1][j + 1] + 1
                        } else {
                            maxOf(dp[i + 1][j], dp[i][j + 1])
                        }
                    }
                }
                var i = 0
                var j = 0
                while (i < oldMid.size && j < newMid.size) {
                    when {
                        oldMid[i] == newMid[j] -> {
                            ops.add(LineOp(' ', oldMid[i]))
                            i++
                            j++
                        }
                        dp[i + 1][j] >= dp[i][j + 1] -> {
                            ops.add(LineOp('-', oldMid[i]))
                            i++
                        }
                        else -> {
                            ops.add(LineOp('+', newMid[j]))
                            j++
                        }
                    }
                }
                while (i < oldMid.size) {
                    ops.add(LineOp('-', oldMid[i]))
                    i++
                }
                while (j < newMid.size) {
                    ops.add(LineOp('+', newMid[j]))
                    j++
                }
            }
        }
        for (i in oldLines.size - suffix until oldLines.size) {
            ops.add(LineOp(' ', oldLines[i]))
        }
        return ops
    }

    /**
     * 将操作序列输出为标准 unified diff：按差异块保留上下文中的原有内容
     */
    private fun buildUnifiedDiff(ops: List<LineOp>): List<String> {
        val changeIndices = ops.indices.filter { ops[it].kind != ' ' }
        if (changeIndices.isEmpty()) {
            return emptyList()
        }
        val ranges = mutableListOf<IntRange>()
        for (index in changeIndices) {
            val start = (index - DIFF_CONTEXT_LINES).coerceAtLeast(0)
            val end = (index + DIFF_CONTEXT_LINES).coerceAtMost(ops.size - 1)
            val last = ranges.lastOrNull()
            if (last != null && start <= last.last + 1) {
                if (end > last.last) {
                    ranges[ranges.size - 1] = last.first..end
                }
            } else {
                ranges.add(start..end)
            }
        }
        val oldLineBefore = IntArray(ops.size + 1)
        val newLineBefore = IntArray(ops.size + 1)
        var oldLine = 1
        var newLine = 1
        for (index in ops.indices) {
            oldLineBefore[index] = oldLine
            newLineBefore[index] = newLine
            when (ops[index].kind) {
                ' ' -> {
                    oldLine++
                    newLine++
                }
                '-' -> oldLine++
                '+' -> newLine++
            }
        }
        oldLineBefore[ops.size] = oldLine
        newLineBefore[ops.size] = newLine

        val lines = mutableListOf<String>()
        for (range in ranges) {
            val oldCount = range.count { ops[it].kind != '+' }
            val newCount = range.count { ops[it].kind != '-' }
            var oldStart = oldLineBefore[range.first]
            var newStart = newLineBefore[range.first]
            if (oldCount == 0) oldStart = (oldStart - 1).coerceAtLeast(0)
            if (newCount == 0) newStart = (newStart - 1).coerceAtLeast(0)
            lines.add("@@ -$oldStart,$oldCount +$newStart,$newCount @@")
            for (index in range) {
                lines.add("${ops[index].kind}${ops[index].text}")
            }
        }
        return lines
    }
    private fun callAi(from: SceneVersion, to: SceneVersion, diffText: String): String {
        val promptText = promptTemplateService.render(
            AiPromptTemplateService.KEY_SCENE_VERSION_DIFF,
            mapOf(
                "FROM_VERSION" to (from.versionNo ?: 0).toString(),
                "TO_VERSION" to (to.versionNo ?: 0).toString(),
                "FROM_REMARK" to from.remark.orEmpty(),
                "TO_REMARK" to to.remark.orEmpty(),
                "DIFF_CONTENT" to diffText,
            ),
        )
        val prompt = Prompt(listOf(UserMessage(promptText)))
        val startedAt = System.currentTimeMillis()
        log.info(
            "AI场景版本差异分析开始: fromVersion={}, toVersion={}, diffLength={}, diff={}",
            from.versionNo,
            to.versionNo,
            diffText.length,
            diffText.abbreviate(LOG_CONTENT_MAX_LENGTH),
        )
        val content = try {
            chatClient.prompt(prompt)
                .tools(vitePressDocsTool)
                .call()
                .content()
                ?.trim()
                .orEmpty()
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            log.error(
                "AI场景版本差异分析失败: fromVersion={}, toVersion={}, 耗时={}ms",
                from.versionNo,
                to.versionNo,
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
        require(content.isNotBlank()) { "AI未返回差异说明" }
        log.info(
            "AI场景版本差异分析完成: fromVersion={}, toVersion={}, 耗时={}ms, summary={}",
            from.versionNo,
            to.versionNo,
            System.currentTimeMillis() - startedAt,
            content.abbreviate(LOG_CONTENT_MAX_LENGTH),
        )
        return content
    }

    companion object {
        private const val MAX_DIFF_LINES = 300
        private const val MAX_DIFF_CHARS = 12000
        private const val MAX_LCS_CELLS = 4_000_000L
        private const val DIFF_CONTEXT_LINES = 5
        private const val LOG_CONTENT_MAX_LENGTH = 2000
        private val STATUS_MESSAGE_REGEX = Regex("""^(\d{3})\s*:\s*(.*)$""", RegexOption.DOT_MATCHES_ALL)

    }
}

private val log = LoggerFactory.getLogger(SceneVersionAiService::class.java)

private fun String.abbreviate(maxLength: Int): String {
    val singleLine = replace(Regex("\\s+"), " ").trim()
    return if (singleLine.length <= maxLength) singleLine else singleLine.take(maxLength) + "...(truncated)"
}
