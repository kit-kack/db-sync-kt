package com.kit.dbsync.web.ai.tool

import org.slf4j.LoggerFactory
import org.springframework.ai.tool.annotation.Tool
import org.springframework.ai.tool.annotation.ToolParam
import org.springframework.core.io.support.PathMatchingResourcePatternResolver
import org.springframework.stereotype.Component
import org.springframework.web.util.HtmlUtils
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Spring AI 工具：读取 VitePress 用户文档（ds-web-app/docs）
 *
 * 优先读取仓库中的 Markdown 源文件；打包运行且源文件不存在时，回退读取
 * classpath 中已构建的 static/docs HTML 页面（转换为纯文本）。
 */
@Component
class VitePressDocsTool {

    private data class DocPage(
        val path: String,
        val title: String,
        val content: String,
    )

    private val log = LoggerFactory.getLogger(VitePressDocsTool::class.java)

    /**
     * 搜索 VitePress 文档，返回匹配的文档路径、标题和命中片段
     */
    @Tool(
        name = "search_vitepress_docs",
        description = "搜索 VitePress 用户文档（ds-web-app/docs），返回匹配的文档路径、标题与命中片段。用于查询配置项含义、规则用法、API 说明等。",
    )
    fun searchVitePressDocs(
        @ToolParam(description = "搜索关键词，可包含配置项名称、规则名或功能描述，例如 table-data-sync、structure-diff-items、FilterRule")
        query: String,
        @ToolParam(description = "返回的最大文档数量，默认 5", required = false)
        limit: Int? = null,
    ): String {
        val keyword = query.trim()
        if (keyword.isBlank()) {
            return "搜索关键词不能为空"
        }
        val pages = this.loadDocs()
        if (pages.isEmpty()) {
            return "未找到可用的 VitePress 文档"
        }
        val terms = keyword.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        val maxResults = (limit ?: DEFAULT_SEARCH_LIMIT).coerceIn(1, MAX_SEARCH_LIMIT)
        val matched = pages.mapNotNull { page ->
            val contentLower = page.content.lowercase()
            val titleLower = page.title.lowercase()
            var score = 0
            var firstIndex = -1
            for (term in terms) {
                val count = Regex(Regex.escape(term)).findAll(contentLower).count()
                if (count > 0) {
                    score += count + if (titleLower.contains(term)) 20 else 0
                    val index = contentLower.indexOf(term)
                    if (firstIndex < 0 || index < firstIndex) {
                        firstIndex = index
                    }
                }
            }
            if (score > 0 && firstIndex >= 0) {
                Triple(score, page, this.buildSnippet(page.content, firstIndex))
            } else {
                null
            }
        }.sortedByDescending { it.first }.take(maxResults)

        log.info("VitePress文档工具调用: tool=search, query={}, resultCount={}", keyword, matched.size)
        if (matched.isEmpty()) {
            return "未在 VitePress 文档中找到与「$keyword」匹配的内容。可调用 list_vitepress_docs 查看全部文档路径。"
        }
        return matched.joinToString("\n\n") { (_, page, snippet) ->
            "文档路径：${page.path}\n标题：${page.title}\n命中片段：$snippet"
        }
    }

    /**
     * 读取指定 VitePress 文档的完整内容
     */
    @Tool(
        name = "read_vitepress_doc",
        description = "按文档路径读取 VitePress 文档的完整内容。路径可来自 search_vitepress_docs/list_vitepress_docs 的结果，例如 guide/getting-started 或 /docs/guide/getting-started.html。",
    )
    fun readVitePressDoc(
        @ToolParam(description = "文档路径，例如 guide/getting-started、/guide/rules/filter-rule 或 code/getting-started.md")
        path: String,
    ): String {
        val normalized = this.normalizePath(path)
        if (normalized.isBlank()) {
            return "文档路径不能为空"
        }
        val pages = this.loadDocs()
        if (pages.isEmpty()) {
            return "未找到可用的 VitePress 文档"
        }
        val page = pages.firstOrNull { it.path == normalized }
            ?: pages.firstOrNull { it.path.endsWith("/$normalized") || normalized.endsWith("/${it.path}") }
        log.info("VitePress文档工具调用: tool=read, path={}, found={}", normalized, page != null)
        if (page == null) {
            val available = pages.take(30).joinToString("、") { it.path }
            return "未找到文档：$path（规范化路径：$normalized）。可用文档路径：$available"
        }
        val content = if (page.content.length > MAX_READ_CHARS) {
            page.content.take(MAX_READ_CHARS) + "\n...(文档过长已截断)"
        } else {
            page.content
        }
        return "文档路径：${page.path}\n标题：${page.title}\n\n$content"
    }

    /**
     * 列出全部 VitePress 文档路径与标题
     */
    @Tool(
        name = "list_vitepress_docs",
        description = "列出当前可用的全部 VitePress 文档路径与标题，便于按路径读取或确认文档范围。",
    )
    fun listVitePressDocs(): String {
        val pages = this.loadDocs()
        log.info("VitePress文档工具调用: tool=list, pageCount={}", pages.size)
        if (pages.isEmpty()) {
            return "未找到可用的 VitePress 文档"
        }
        return pages.joinToString("\n") { "${it.path}：${it.title}" }
    }

    private fun loadDocs(): List<DocPage> {
        val docsRoot = this.findDocsRoot()
        if (docsRoot != null) {
            return this.loadFileSystemDocs(docsRoot)
        }
        return this.loadClasspathDocs()
    }

    private fun findDocsRoot(): Path? {
        val configured = System.getProperty("db-sync.docs-dir")?.trim()
        if (!configured.isNullOrEmpty()) {
            val configuredPath = Paths.get(configured).toAbsolutePath().normalize()
            if (this.isDocsDir(configuredPath)) {
                return configuredPath
            }
        }
        var current: Path? = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize()
        while (current != null) {
            val candidate = current.resolve("ds-web-app").resolve("docs")
            if (this.isDocsDir(candidate)) {
                return candidate
            }
            current = current.parent
        }
        return null
    }

    private fun isDocsDir(path: Path): Boolean {
        return Files.isDirectory(path) && Files.isRegularFile(path.resolve("index.md"))
    }

    private fun loadFileSystemDocs(docsRoot: Path): List<DocPage> {
        val files = mutableListOf<Path>()
        try {
            Files.walk(docsRoot).use { stream ->
                stream.filter { path ->
                    Files.isRegularFile(path) &&
                        path.fileName.toString().endsWith(".md") &&
                        path.none { it.toString() == ".vitepress" || it.toString() == "node_modules" }
                }.forEach { files.add(it) }
            }
        } catch (e: Exception) {
            log.warn("读取VitePress文档目录失败: dir={}, 原因={}", docsRoot, e.message)
            return emptyList()
        }
        return files.map { file ->
            val relativePath = docsRoot.relativize(file).toString()
                .replace('\\', '/')
                .removeSuffix(".md")
            val content = runCatching { Files.readString(file) }.getOrDefault("")
            DocPage(
                path = relativePath,
                title = this.extractTitle(content, relativePath),
                content = content.trim(),
            )
        }.sortedBy { it.path }
    }

    private fun loadClasspathDocs(): List<DocPage> {
        val resolver = PathMatchingResourcePatternResolver(Thread.currentThread().contextClassLoader)
        val resources = runCatching {
            resolver.getResources("classpath*:static/docs/**/*.html")
        }.getOrDefault(emptyArray())
        val pages = resources.mapNotNull { resource ->
            val url = resource.url.toString()
            val marker = "static/docs/"
            val markerIndex = url.indexOf(marker)
            if (markerIndex < 0) {
                return@mapNotNull null
            }
            val relativePath = url.substring(markerIndex + marker.length)
                .substringBefore('?')
                .substringBefore('#')
                .removeSuffix(".html")
            if (relativePath.startsWith("assets/") || relativePath == "404") {
                return@mapNotNull null
            }
            val html = resource.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            val text = this.htmlToText(html)
            if (text.isBlank()) {
                return@mapNotNull null
            }
            DocPage(
                path = relativePath,
                title = this.extractTitle(text, relativePath),
                content = text,
            )
        }.sortedBy { it.path }
        log.info("从 classpath 读取VitePress文档: pageCount={}", pages.size)
        return pages
    }

    private fun htmlToText(html: String): String {
        val cleaned = html
            .replace(Regex("(?is)<script.*?</script>"), " ")
            .replace(Regex("(?is)<style.*?</style>"), " ")
            .replace(Regex("(?is)<nav.*?</nav>"), " ")
            .replace(Regex("(?is)<footer.*?</footer>"), " ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|h[1-6]|li|tr|section|article)>"), "\n")
            .replace(Regex("(?s)<[^>]+>"), " ")
        return HtmlUtils.htmlUnescape(cleaned)
            .lines()
            .map { it.replace(Regex("[ \\t\\u00A0]+"), " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    private fun extractTitle(content: String, fallbackPath: String): String {
        val heading = Regex("(?m)^#\\s+(.+)$").find(content)?.groupValues?.get(1)?.trim()
        if (!heading.isNullOrBlank()) {
            return heading
        }
        return fallbackPath.substringAfterLast('/').ifBlank { fallbackPath }
    }

    private fun normalizePath(rawPath: String): String {
        var path = rawPath.trim()
            .substringBefore('#')
            .substringBefore('?')
            .replace('\\', '/')
        val docsMarker = "/docs/"
        if (path.contains(docsMarker)) {
            path = path.substringAfter(docsMarker)
        } else {
            path = path.removePrefix("docs/")
        }
        path = path.removePrefix("ds-web-app/docs/").removePrefix("/")
        path = path.removeSuffix(".md").removeSuffix(".html")
        return path.trim('/').trim()
    }

    private fun buildSnippet(content: String, index: Int): String {
        val start = (index - SNIPPET_RADIUS).coerceAtLeast(0)
        val end = (index + SNIPPET_RADIUS).coerceAtMost(content.length)
        val prefix = if (start > 0) "..." else ""
        val suffix = if (end < content.length) "..." else ""
        return prefix + content.substring(start, end).replace(Regex("\\s+"), " ").trim() + suffix
    }

    companion object {
        private const val DEFAULT_SEARCH_LIMIT = 5
        private const val MAX_SEARCH_LIMIT = 10
        private const val SNIPPET_RADIUS = 120
        private const val MAX_READ_CHARS = 12000
    }
}
