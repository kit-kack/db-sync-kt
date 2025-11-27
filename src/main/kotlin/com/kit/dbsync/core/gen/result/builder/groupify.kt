package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.model.Row

fun groupify(rowList: Collection<Row>, keys: List<String>): List<GroupifyItem>{
    if(keys.size == 1){
        return listOf(GroupifyItem(rowList, null, keys.first()))
    }
    val groupifyItemList = combinationsRangeDP(keys, 2..<keys.size)
    if(groupifyItemList.isEmpty()){
        return listOf(GroupifyItem(rowList, null, null))
    }

    val groupifyMap = mutableMapOf<String, MutableSet<Row>>()
    rowList.forEach { row ->
        groupifyItemList.forEach { items ->
            val key = items.joinToString("_") {
                row[it].toString()
            }
            groupifyMap.computeIfAbsent(key){
                mutableSetOf()
            }.add(row)
        }
    }
   return emptyList()


}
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

fun <T> combinationsRangeDP(list: List<T>, range: IntRange): List<List<T>> {
    return range.flatMap { k -> combinationsDP(list, k) }
}

class GroupifyItem(val rowList: Collection<Row>,val commonValue: List<Pair<String, Any?>>?, val remainKey: String?)
