package com.kit.dbsync.core.gen.structure

import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex

/** 索引结构键：索引类型 + 列（或表达式）列表 */
internal data class IndexStructureKey(val typeKeyword: String, val columns: List<String>)

internal fun TableIndex.structureKey(ignoreCase: Boolean): IndexStructureKey {
    val columns = columnOrElList.map { column ->
        val text = column.buildStrWithoutQuote()
        if (ignoreCase) text.lowercase() else text
    }
    return IndexStructureKey(type.keyword, columns)
}

/**
 * 名称未命中的索引按结构 (类型, 列列表) 一对一二次匹配：两端自动生成且名字不同的索引视为同一索引，
 * 由调用方收集为 MODIFY_INDEX（各方言实现为先 drop 旧名再 create 新名，天然完成改名）。
 * 主键不参与；同键多对多时按出现顺序取前者，剩余保持未命中。
 */
internal fun matchIndexesByStructure(
    dev: List<TableIndex>,
    test: List<TableIndex>,
    ignoreCase: Boolean
): List<Pair<TableIndex, TableIndex>> {
    val pending = test
        .filter { !it.isType(IndexType.PRIMARY) }
        .groupBy { it.structureKey(ignoreCase) }
        .mapValues { (_, list) -> ArrayDeque(list) }
    val pairs = mutableListOf<Pair<TableIndex, TableIndex>>()
    for (devIndex in dev) {
        if (devIndex.isType(IndexType.PRIMARY)) continue
        val candidate = pending[devIndex.structureKey(ignoreCase)]?.removeFirstOrNull() ?: continue
        pairs.add(devIndex to candidate)
    }
    return pairs
}
