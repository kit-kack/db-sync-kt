package com.kit.dbsync.core.gen.result.support

import com.kit.dbsync.core.model.Row

/**
 * 如果几行数据有(keys.size -1)个字段是相同的，那么就归为一组
 * 其中只有一个字段的时候，全体归为一组
 */
fun groupify(rowList: Collection<Row>, keys: List<String>): List<GroupifyItem> {
    if (keys.size == 1) {
        return listOf(GroupifyItem(rowList, emptyList()))
    }
    val groupifyItemList = combinationsDP(keys, keys.size - 1)
    if (groupifyItemList.isEmpty()) {
        return listOf(GroupifyItem(rowList, null))
    }


    val groupifyMap = mutableMapOf<String, MutableSet<Row>>()
    val groupifyKeysMap = mutableMapOf<String, List<String>>()
    rowList.forEach { row ->
        groupifyItemList.forEach { items ->
            val key = items.joinToString("_") {
                "${it}${Char.MAX_VALUE}${row[it].toString()}"
            }
            groupifyMap.computeIfAbsent(key) {
                mutableSetOf()
            }.add(row)
            groupifyKeysMap[key] = items
        }
    }

    // 先寻找数量最多的集合
    val groupList = mutableListOf<GroupifyItem>()
    findMaxCountGroupItem(groupifyMap, groupifyKeysMap, groupList)

    return groupList

}

/**
 * 遍历移除掉已分组元素
 */
private fun traverseRemoveItems(groupifyMap: MutableMap<String, MutableSet<Row>>, items: Collection<Row>) {
    val iterator = groupifyMap.iterator()
    val itemSet = items.toSet()
    while (iterator.hasNext()) {
        val entry = iterator.next()
        val set = entry.value
        set.removeAll(itemSet)
        if (set.isEmpty()) {
            iterator.remove()
        }
    }
}

/**
 * 递归遍历查找分组下行数量最大的一条，找到后全局移除该分组下的所有元素，直到分组下行数量为1或没有时结束
 * 其中最终分组下行数据为1的数据全部合为一组（没有共同项）
 */
private fun findMaxCountGroupItem(
    groupifyMap: MutableMap<String, MutableSet<Row>>,
    groupifyKeyMap: Map<String, List<String>>,
    groupList: MutableList<GroupifyItem>
) {
    if (groupifyMap.isEmpty()) {
        return
    }
    val maxCountEntry = groupifyMap.entries.maxBy { it.value.size }
    if (maxCountEntry.value.size <= 1) {
        val remainingRows = groupifyMap.values.flatten().toSet()
        groupList.add(GroupifyItem(remainingRows, null))
        return
    }
    val commonKeys = groupifyKeyMap[maxCountEntry.key]
    val newGroupifyItem = GroupifyItem(mutableListOf<Row>().also {
        it.addAll(maxCountEntry.value)
    }, commonKeys)
    groupList.add(newGroupifyItem)
    traverseRemoveItems(groupifyMap, newGroupifyItem.tableRowList)
    // 继续递归
    findMaxCountGroupItem(groupifyMap, groupifyKeyMap, groupList)
}

/**
 * DP算法获取组合
 */
fun <T> combinationsDP(list: List<T>, k: Int): List<List<T>> {
    if (k < 0 || k > list.size) return emptyList()
    // dp[i][k]: 前 i 个元素中选 k 个的组合
    val dp = Array(list.size + 1) { Array(k + 1) { mutableListOf<List<T>>() } }
    // 选 0 个元素的组合只有一个：空组合
    for (i in 0..list.size) dp[i][0].add(emptyList())

    for (i in 1..list.size) {
        val x = list[i - 1]
        for (kk in 1..k) {
            // 不选当前元素
            dp[i][kk].addAll(dp[i - 1][kk])
            // 选当前元素：在 dp[i-1][kk-1] 的每个组合后追加 x
            for (combo in dp[i - 1][kk - 1]) {
                dp[i][kk].add(combo + x)
            }
        }
    }
    return dp[list.size][k]
}

/**
 * 分组
 * @param tableRowList 数据行
 * @param commonKeys 如果为不为空（keys.size -1个或0个）表示有共同项（剩下的一个为差异项，后续使用in进行拼接sql），为null表示没有共同项
 */
class GroupifyItem(val tableRowList: Collection<Row>, val commonKeys: List<String>?)