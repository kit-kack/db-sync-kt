//// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.gen.data.v2
//
//import com.kit.dbsync.core.action.DiffContext
//import com.kit.dbsync.core.config.rule.impl.GroupRule
//import com.kit.dbsync.core.config.rule.impl.RelationRule
//import com.kit.dbsync.core.gen.core.Chain
//import com.kit.dbsync.core.model.Table
//import com.kit.dbsync.core.model.TableRow
//import com.kit.dbsync.core.result.SqlType
//import com.kit.dbsync.core.utils.ifNotEmpty
//import java.util.function.Consumer
//
//
///**
// * 处理变动的分组数据
// */
//internal fun handleGroupDataOverride_v2(
//    diffContext: DiffContext,
//    toInsertMap: MutableMap<String, TableRow>,
//    toDeleteList: MutableList<TableRow>,
//    toUpdateList: MutableList<TableRow>,
//    devTable: Table,
//    devTableRowMap: Map<String, TableRow>,
//    chain: Chain
//) {
//    if (toInsertMap.isEmpty() && toDeleteList.isEmpty()) {
//        return
//    }
//    // 查询所有可用规则
//    val (isTreeTable, groupElMap) = resolveGroupRule(diffContext)
//    if (groupElMap.isEmpty()) {
//        return
//    }
//
//    val changedDataGroup = mutableMapOf<String, Pair<List<Pair<String, Any?>>, String?>>()
//    // 树结构数据: 下面示例，只会生成 (id = p3)(不成分组)  (p_id = p3)(分组)
//    // p1:
//    //   p2: ...
//    //   p3(new):
//    //     p4(new)
//    //     p5(new)
//    //     p6
//    // lmTreeMap: parent.lookupKey -> (child.mappingKey)
//    // quickLookupMap: self.mappingKey -> self.lookupKey
//    val parentRelationMap = mutableListOf<Pair<String, Any?>>()
//    val nowLmTreeMap: LMTreeMap = mutableMapOf()
//    val lmKeyToGroupKeysMap = mutableMapOf<String, MutableSet<String>>()
//
//
//    val doFillGroupData = Consumer<TableRow> { item ->
//        val groupElements = mutableListOf<Pair<String, Any?>>()
//        if (isTreeTable) {
//            parentRelationMap.clear()
//        }
//        groupElMap.forEach { (lowerColumn, spec) ->
//            if (spec === PLACEHOLDER) {
//                groupElements.add(lowerColumn to item[lowerColumn])
//            } else if (spec is SelfColumn) {
//                groupElements.add(lowerColumn to item[lowerColumn])
//                if (isTreeTable) {
//                    parentRelationMap.add(spec.columnName to item[lowerColumn])
//                }
//            } else {
//                groupElements.add(lowerColumn to spec)
//            }
//        }
//        val lookupKey = generateLookupKey(groupElements)
//        if (isTreeTable) {
//            val parentLookupKey = generateLookupKey(parentRelationMap)
//            nowLmTreeMap.computeIfAbsent(parentLookupKey) {
//                mutableSetOf()
//            }.add(item.mappingKey)
//            lmKeyToGroupKeysMap.computeIfAbsent(parentLookupKey) {
//                mutableSetOf()
//            }.add(lookupKey)
//        }
//        if (!changedDataGroup.containsKey(lookupKey)) {
//            changedDataGroup[lookupKey] = groupElements to null
//        }
//    }
//
//    toInsertMap.values.forEach { item ->
//        doFillGroupData.accept(item)
//    }
//
//    toDeleteList.forEach { item ->
//        doFillGroupData.accept(item)
//    }
//
//    if (isTreeTable) {
//        // 分析
//        val (allLmTreeMap, quickLookupMap) = buildTree(devTableRowMap, groupElMap)
//        nowLmTreeMap.entries.forEach {
//            if (!canRemainGroup(it, allLmTreeMap, quickLookupMap)) {
//                // 删除组
//                lmKeyToGroupKeysMap[it.key]?.forEach { groupKey ->
//                    changedDataGroup.remove(groupKey)
//                }
//            }
//        }
//    }
//
//    val changedDataGroupList = changedDataGroup.values
//    val toInsertInGroupMap = mutableMapOf<String, TableRow>()
//    // 遍历处理,将对应组的数据添加到toInsertMap中
//    devTableRowMap.forEach { (lookupKey, devRow) ->
//        // 判断是否属于某个组
//        val isInGroup = changedDataGroupList.any {
//            isInGroup(devRow, it.first)
//        }
//        // 需要注意的是devRowMap不存在待删除的数据，因为待删除的数据为最终剩余的testRowMap中的数据
//        if (isInGroup) {
//            toInsertMap.remove(lookupKey)
//            toInsertInGroupMap[lookupKey] = devRow
//        }
//    }
//
//    // 只要testRow在某个组中，就可以不重复生成delete语句
//    toDeleteList.removeIf { testRow ->
//        changedDataGroupList.any {
//            isInGroup(testRow, it.first)
//        }
//    }
//    toUpdateList.removeIf { testRow ->
//        val row = testRow.sourceTableRow ?: testRow
//        changedDataGroupList.any {
//            isInGroup(row, it.first)
//        }
//    }
//
//
//    // 将changedDataGroupList转换为List<Row>
//    val groupDeleteTableRowList = changedDataGroupList.map {
//        TableRow(devTable).apply {
//            putAll(it.first)
//        }
//    }.groupBy {
//        it.keys.joinToString("@")
//    }
//
//    // 生成删除分组数据
//    groupDeleteTableRowList.values.forEach {
//        chain.collect(SqlType.BATCH_DELETE_GROUP, it to it.first().keys)
//    }
//    // 生成组内insert语句
//    toInsertInGroupMap.values.ifNotEmpty {
//        chain.collect(SqlType.BATCH_INSERT_WITHOUT_DELETE, it)
//    }
//}
//
//private fun isInGroup(tableRow: TableRow, groupElements: List<Pair<String, Any?>>): Boolean {
//    groupElements.forEach { (column, value) ->
//        if (tableRow[column] != value) {
//            return false
//        }
//    }
//    return true
//}
//// parent.lookupKey -> (child.mappingKey)
//typealias LMTreeMap = MutableMap<String, MutableSet<String>>
//typealias LMTreeItem = MutableMap.MutableEntry<String, MutableSet<String>>
//// self.mappingKey -> self.lookupKey
//typealias QuickLookupMap = MutableMap<String, String>
//
//
//private fun canRemainGroup(nowItem: LMTreeItem, allLmTreeMap: LMTreeMap, quickLookupMap: QuickLookupMap): Boolean {
//    // 这种情况下为 toDelete数据（不存于dev环境）,允许保留组
//    val allChildMappingKeys = allLmTreeMap[nowItem.key] ?: return true
//    val nowChildMappingKeys = nowItem.value
//    // 遍历所有子项,判断是否缺失
//    // p1:
//    //   p2: ...
//    //   p3(changed):
//    //     p4(new)
//    //     p5(new)
//    //     p6
//    // 缺失是指未发生变动，如上面p2未变动，则p1组不应该保留
//    // 上面p6未变动，但是为叶子节点，则p3组可以保留
//    for (allChildMappingKey in allChildMappingKeys) {
//        if (!nowChildMappingKeys.contains(allChildMappingKey)) {
//            // 当前组中不存在该子项，需要判断该子项是否为叶子节点
//            val childLookupKey = quickLookupMap[allChildMappingKey]
//            if (childLookupKey != null) {
//                val childItem = allLmTreeMap[childLookupKey]
//                if (!childItem.isNullOrEmpty()) {
//                    // 并非叶子节点，不保留该组
//                    return false
//                }
//            }
//        }
//    }
//    // 子项都存在或者 未变动的子项都为叶子节点（后续insert可以生成出来）
//    return true
//}
//
//private fun buildTree(
//    devTableRowMap: Map<String, TableRow>,
//    groupElMap: ColumnGroupElementMap
//): Pair<LMTreeMap, QuickLookupMap> {
//    val lmTreeMap: LMTreeMap = mutableMapOf()
//    val quickLookupMap: QuickLookupMap = mutableMapOf()
//
//    val specList = groupElMap.entries.mapNotNull { (lowerColumn, spec) ->
//        if (spec is SelfColumn) {
//            lowerColumn to spec.columnName
//        } else {
//            null
//        }
//    }
//
//    devTableRowMap.values.forEach { item ->
//        val parentRelationMap = mutableListOf<Pair<String, Any?>>()
//        val selfRelationMap = mutableListOf<Pair<String, Any?>>()
//        specList.forEach { (lowerColumn, spec) ->
//            parentRelationMap.add(spec to item[lowerColumn])
//            selfRelationMap.add(spec to item[spec])
//        }
//        val parentLookupKey = generateLookupKey(parentRelationMap)
//        val selfLookupKey = generateLookupKey(selfRelationMap)
//
//        lmTreeMap.computeIfAbsent(parentLookupKey) {
//            mutableSetOf()
//        }.add(item.mappingKey)
//
//        quickLookupMap[item.mappingKey] = selfLookupKey
//    }
//
//    return lmTreeMap to quickLookupMap
//
//}
//
///**
// * 生成分组key
// */
//private fun generateLookupKey(groupElements: List<Pair<String, Any?>>): String {
//    return groupElements.joinToString(separator = "||") {
//        "[${it.first}=${it.second}]"
//    }
//}
//
//
//private val PLACEHOLDER = object {}
//typealias ColumnGroupElementMap = Map<String, Any?>  // column -> value or <placeholder>
//
//private class SelfColumn(val columnName: String)
//
///**
// * 获取所有分组规则
// */
//private fun resolveGroupRule(
//    diffContext: DiffContext
//): Pair<Boolean, ColumnGroupElementMap> {
//    // 查询所有规则
//    val groupRuleList = diffContext.tableRuleSupplier.supplyRules(GroupRule::class)
//    val relationRuleList = diffContext.tableRuleSupplier.supplyRules(RelationRule::class)
//    val rules = groupRuleList + relationRuleList
//    if (rules.isEmpty()) {
//        return false to emptyMap()
//    }
//    check(rules.size == 1) {
//        "一张表同时只能有一个GroupRule或RelationRule,且二者不能同时存在"
//    }
//    val rule = rules.first()
//    val map = mutableMapOf<String, Any?>()
//    var isTreeTableRule = false
//    when (rule) {
//        is GroupRule -> {
//            rule.lowercaseColumns.forEach {
//                map[it] = PLACEHOLDER
//            }
//        }
//
//        is RelationRule -> {
//            isTreeTableRule = rule.lowerTargetTableName == rule.lowerTableName
//            rule.lowerColumnRelationMap.entries.forEach { (lowerColumnName, tableColumnRela) ->
//                // 无关联字段时为关联值
//                map[lowerColumnName] = when (tableColumnRela.lowerLinkColumn != null) {
//                    false -> tableColumnRela.linkValue
//                    isTreeTableRule -> SelfColumn(tableColumnRela.lowerLinkColumn!!)
//                    else -> PLACEHOLDER
//                }
//            }
//        }
//    }
//    return isTreeTableRule to map
//}