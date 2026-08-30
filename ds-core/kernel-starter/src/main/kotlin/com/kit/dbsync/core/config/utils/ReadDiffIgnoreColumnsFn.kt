package com.kit.dbsync.core.config.utils

import com.kit.dbsync.core.config.property.ConfigMap
import com.kit.dbsync.core.config.property.GenerateProperty


internal fun readDiffIgnoreColumns(genConfig: ConfigMap): Set<String> {
    val list = GenerateProperty.DIFF_IGNORE_COLUMNS.readValue(genConfig)

    return list?.asSequence()
        ?.map { it.lowercase() }
        ?.toSet()
        ?: emptySet()
}
