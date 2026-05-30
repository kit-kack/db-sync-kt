package com.kit.dbsync.core.config.utils

import com.kit.dbsync.core.config.CoreConfig

private const val GEN_DIFF_IGNORE_COLUMNS_KEY = "diff-ignore-columns"

@Suppress("UNCHECKED_CAST")
internal fun readDiffIgnoreColumns(genConfig: CoreConfig): Set<String> {
    val list: List<String>? = genConfig[GEN_DIFF_IGNORE_COLUMNS_KEY]?.let {
        when (it) {
            is String -> it.split(",").toList()
            is List<*> -> it
            else -> null
        } as List<String>?
    }

    return list?.asSequence()
        ?.map { it.lowercase() }
        ?.toSet()
        ?: emptySet()
}
