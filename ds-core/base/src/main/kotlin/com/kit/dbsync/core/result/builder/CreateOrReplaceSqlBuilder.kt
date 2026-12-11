package com.kit.dbsync.core.result.builder

import com.kit.dbsync.core.result.SqlGenerator

/**
 * 以方言给定的定义文本原样输出（CREATE / CREATE OR REPLACE ...），去掉结尾多余分号后补一个分号。
 * 不改写正文：定义文本由各方言决定是否 OR REPLACE、是否去除 DEFINER。
 */
class CreateOrReplaceSqlBuilder(private val source: String, sqlGenerator: SqlGenerator) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val body = source.trim().trimEnd(';').trimEnd()
        if (body.isEmpty()) {
            return ""
        }
        // 末行是行注释时，分号单独起一行，否则会被注释吞掉
        val lastLineIsComment = body.substringAfterLast('\n').trimStart().startsWith("--")
        return if (lastLineIsComment) "$body\n;" else "$body;"
    }
}
