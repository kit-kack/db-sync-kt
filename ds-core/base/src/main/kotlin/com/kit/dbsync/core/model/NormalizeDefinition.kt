package com.kit.dbsync.core.model

/**
 * DEFINER=用户@主机 子句（连同其前面的空白一起移除，避免留下双空格）：用户与主机允许被反引号、单引号、双引号包裹或裸写
 */
private val DEFINER_CLAUSE_REGEX = Regex(
    """\s*(?i:DEFINER)\s*=\s*(?:`[^`]*`|'[^']*'|"[^"]*"|[^\s@]+)\s*@\s*(?:`[^`]*`|'[^']*'|"[^"]*"|[^\s,;)]+)"""
)

private val BLANK_RUN_REGEX = Regex("\\s+")

/**
 * 仅去除 DEFINER=用户@主机 子句，其余原文（含空白、缩进）原样保留。
 * 供 MySQL 方言生成 DDL 时使用：目标库通常不存在 dev 侧的定义者，带着 DEFINER 执行会失败。
 */
fun stripDefinerClause(text: String): String {
    val match = DEFINER_CLAUSE_REGEX.find(text) ?: return text
    return text.removeRange(match.range)
}

/**
 * 定义文本规范化，用于比较两端函数 / 过程 / 触发器 / 视图定义是否相同（按序执行）：
 * N1 去除 BOM；N2 去除 DEFINER 子句（[stripDefinerClause]）；N3 所有空白（含换行、Tab）折叠为单个空格并 trim，
 * 得到单行文本。于是“只是缩进 / 换行 / 空行不同”的两段定义视为相同。
 *
 * 刻意不做：不转换关键字大小写、不去除注释、不替换引号风格——这些会掩盖真实语义差异。
 * 注意：空白折叠会同时作用于字符串字面量内部，字面量中仅空白数量不同的两段定义会被视为相同。
 */
fun normalizeDefinition(text: String): String {
    var t = text
    if (t.startsWith('\uFEFF')) {
        t = t.substring(1)
    }
    return BLANK_RUN_REGEX.replace(stripDefinerClause(t), " ").trim()
}
