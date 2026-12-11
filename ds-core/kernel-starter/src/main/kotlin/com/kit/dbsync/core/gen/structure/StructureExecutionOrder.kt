package com.kit.dbsync.core.gen.structure

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.utils.Lookup
import java.util.*

/** 拓扑排序结果：[order] 为执行顺序，[cyclic] 为处于环上、只能按名称追加的节点 */
internal data class TopoSortResult(val order: List<String>, val cyclic: List<String>)

/**
 * Kahn 拓扑排序：[edges] 为 (父 → 子)，父先子后；入度为 0 的节点按名称字典序出队，保证结果稳定；
 * 存在环时不抛异常，环上的节点按名称字典序追加到末尾并在 [TopoSortResult.cyclic] 中返回。
 */
internal fun topoSort(vertices: Set<String>, edges: Set<Pair<String, String>>): TopoSortResult {
    val inDegree = vertices.associateWith { 0 }.toMutableMap()
    val successors = vertices.associateWith { mutableListOf<String>() }.toMutableMap()
    for ((parent, child) in edges) {
        if (parent != child && parent in inDegree && child in inDegree) {
            successors.getValue(parent).add(child)
            inDegree[child] = inDegree.getValue(child) + 1
        }
    }
    val queue = TreeSet<String>()
    inDegree.forEach { (v, d) -> if (d == 0) queue.add(v) }
    val order = mutableListOf<String>()
    var v = queue.pollFirst()
    while (v != null) {
        order.add(v)
        for (w in successors.getValue(v)) {
            val d = inDegree.getValue(w) - 1
            inDegree[w] = d
            if (d == 0) queue.add(w)
        }
        v = queue.pollFirst()
    }
    val cyclic = vertices.filter { it !in order }.sorted()
    return TopoSortResult(order + cyclic, cyclic)
}

/**
 * DDL 输出顺序：第一阶段序 [phaseOf]，再阶段内顺序 [orderOf]（表名取拓扑序下标），最后按名称。
 * 对象 namespace 与阶段一一对应：@sequence / @view / @function / @procedure / @trigger；
 * 表 namespace 仍为表名；无 namespace 的语句归 @db-sync-public@，排在全部表之后、视图之前。
 */
class StructureExecutionOrder(val tableOrder: Map<String, Int>) {

    fun phaseOf(namespace: String): Int {
        return OBJECT_NAMESPACE_PHASE[namespace]
            ?: if (namespace.startsWith("@")) PHASE_PUBLIC else PHASE_TABLE
    }

    fun orderOf(namespace: String): Int {
        return if (phaseOf(namespace) == PHASE_TABLE) tableOrder[namespace] ?: Int.MAX_VALUE else 0
    }

    fun comparator(): Comparator<String> = compareBy({ phaseOf(it) }, { orderOf(it) }, { it })

    companion object {
        const val PHASE_SEQUENCE = 0
        const val PHASE_TABLE = 1

        /** 公共 / 其他非对象 namespace：排在全部表之后、视图之前 */
        const val PHASE_PUBLIC = 15
        const val PHASE_VIEW = 20
        const val PHASE_FUNCTION = 30
        const val PHASE_PROCEDURE = 40
        const val PHASE_TRIGGER = 50

        /** 无 namespace 语句的默认分组名（见 WriterSqlStorage.writeRawSql） */
        const val PUBLIC_NAMESPACE = "@db-sync-public@"
        const val SEQUENCE_NAMESPACE = "@sequence"
        const val VIEW_NAMESPACE = "@view"
        const val FUNCTION_NAMESPACE = "@function"
        const val PROCEDURE_NAMESPACE = "@procedure"
        const val TRIGGER_NAMESPACE = "@trigger"

        /** 对象 namespace 的中文标题，用于合并文件时的分组注释 */
        val NAMESPACE_TITLE: Map<String, String> = linkedMapOf(
            SEQUENCE_NAMESPACE to "序列",
            VIEW_NAMESPACE to "视图",
            FUNCTION_NAMESPACE to "函数",
            PROCEDURE_NAMESPACE to "存储过程",
            TRIGGER_NAMESPACE to "触发器",
            PUBLIC_NAMESPACE to "通用语句",
        )

        private val OBJECT_NAMESPACE_PHASE: Map<String, Int> = mapOf(
            SEQUENCE_NAMESPACE to PHASE_SEQUENCE,
            VIEW_NAMESPACE to PHASE_VIEW,
            FUNCTION_NAMESPACE to PHASE_FUNCTION,
            PROCEDURE_NAMESPACE to PHASE_PROCEDURE,
            TRIGGER_NAMESPACE to PHASE_TRIGGER,
            PUBLIC_NAMESPACE to PHASE_PUBLIC,
        )

        /** 写入 configFlyweight.attrs 的 key */
        @JvmField
        val ATTR: Lookup<ConfigFlyweight, StructureExecutionOrder> = Lookup("结构DDL执行顺序")


        /**
         * 以 [tableNames] 中 dev 侧存在的表为顶点、dev 表外键的引用关系为边计算建表顺序，并写入 [configFlyweight].attrs
         */
        fun compute(configFlyweight: ConfigFlyweight, tableNames: Collection<String>): StructureExecutionOrder {
            val devTables = tableNames.mapNotNull { configFlyweight.sqlTemplate.viewTable(Env.DEV, it) }
                .distinctBy { it.tableName }
            val lowerNameMap = devTables.associate { it.tableName.lowercase() to it.tableName }
            val edges = mutableSetOf<Pair<String, String>>()
            for (table in devTables) {
                for (fk in table.foreignKeyList) {
                    val parent = lowerNameMap[fk.referencedTableName.lowercase()] ?: continue
                    edges.add(parent to table.tableName)
                }
            }
            val result = topoSort(devTables.map { it.tableName }.toSet(), edges)
            if (result.cyclic.isNotEmpty()) {
                configFlyweight.triggerEvent(LogEvent("外键依赖存在环：${result.cyclic.joinToString(", ")}，相关表按名称排序输出"))
            }
            val order = StructureExecutionOrder(result.order.withIndex().associate { it.value to it.index })
            configFlyweight.attrs[ATTR] = order
            return order
        }

        /**
         * 保证 attrs 中存在执行顺序：手工路径（diffSchemaObjects / diffTableStructure）没有表清单，
         * 未计算时以空的表序写入，这样对象命名空间仍按阶段序输出。
         * 用 computeIfAbsent 而非「先读后写」：原子且不会覆盖并发写入的真实拓扑序
         */
        fun ensureComputed(configFlyweight: ConfigFlyweight) {
            configFlyweight.attrs.computeIfAbsent(ATTR) { StructureExecutionOrder(emptyMap()) }
        }


        /**
         * 未计算拓扑序时的回退比较器：字符串字典序，等价于改造前 TreeMap 的行为
         */
        val FALLBACK_COMPARATOR: Comparator<String> = Comparator.naturalOrder()

        /**
         * 读取 [configFlyweight].attrs 中的顺序；取不到时返回 [FALLBACK_COMPARATOR]
         */
        fun comparatorFor(configFlyweight: ConfigFlyweight): Comparator<String> {
            val order = configFlyweight.attrs[ATTR] ?: return FALLBACK_COMPARATOR
            return order.comparator()
        }
    }
}
