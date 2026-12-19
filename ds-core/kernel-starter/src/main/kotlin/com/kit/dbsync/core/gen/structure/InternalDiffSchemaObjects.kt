package com.kit.dbsync.core.gen.structure

import com.kit.dbsync.core.action.SqlChannel
import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.property.StructureDiffItem
import com.kit.dbsync.core.diff.ObjectDiff
import com.kit.dbsync.core.diff.diffRecorderOrNull
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.event.SchemaObjectSyncEvent
import com.kit.dbsync.core.model.TableTrigger
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.LookupKey
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException

/** 等待全部异步任务结束；把 CompletionException 解包成根因，保持与其它路径一致的异常类型 */
private fun joinAll(vararg futures: CompletableFuture<*>) {
    try {
        // Kotlin 的 CompletableFuture 映射表未包含 Java 9 的 all(...)，这里用等价的 allOf
        CompletableFuture.allOf(*futures).join()
    } catch (e: CompletionException) {
        throw (e.cause as? RuntimeException ?: RuntimeException(e.cause ?: e))
    }
}

/**
 * schema 对象语句的收集入口：各对象的 SqlType 参数类型互不相同，这里统一按 SqlType<*> + Any? 传递，
 * SqlChannel 的泛型参数在编译期只用于约束 params，运行时与直接调用等价。
 */
@Suppress("UNCHECKED_CAST")
private fun SqlChannel.collectObject(sqlType: SqlType<*>, params: Any?) {
    this.collect(sqlType as SqlType<LookupKey<Any?>>, params)
}

/**
 * 触发器对比：作为 schema 级对象处理，经 @trigger 命名空间的 SqlChannel 收集
 * （阶段 50，晚于表、函数与存储过程）。
 * 两端按「表名 + 触发器名」配对；表名忽略大小写，触发器名按 columnNameIgnoreCase 决定是否忽略大小写。
 * @param advancedAction 用于获取 @trigger 命名空间的 SqlChannel
 * @param tableNames 参与对比的开发端表名；为 null 时取全部有触发器的开发端表（手工 diffSchemaObjects 路径）
 * @param basicEnabled generate.structure-diff-items 是否含 BASIC；不含时目标端缺表的触发器不生成（该表不会被创建）
 */
internal fun diffTriggers(
    advancedAction: AdvancedAction,
    tableNames: Collection<String>?,
    basicEnabled: Boolean
) {
    val configFlyweight = advancedAction.configFlyweight
    val sqlTemplate = configFlyweight.sqlTemplate
    val recorder = configFlyweight.diffRecorderOrNull()
    // 两端各 1 次全量查询，在异步任务内完成按表名分组；主线程只等全部结束，不做跨阶段缓存
    val devFuture = CompletableFuture.supplyAsync(
        { sqlTemplate.viewTriggers(Env.DEV).groupBy { it.tableName.lowercase() } },
        configFlyweight.executor
    )
    val testFuture = CompletableFuture.supplyAsync(
        { sqlTemplate.viewTriggers(Env.TEST).groupBy { it.tableName.lowercase() } },
        configFlyweight.executor
    )
    joinAll(devFuture, testFuture)
    val devCache = devFuture.join()
    val testCache = testFuture.join()
    val sqlChannel = advancedAction.objectSqlChannel(StructureExecutionOrder.TRIGGER_NAMESPACE)
    val ignoreCase = configFlyweight.columnNameIgnoreCase
    val keyOf: (TableTrigger) -> String = { if (ignoreCase) it.triggerName.lowercase() else it.triggerName }
    val tableKeyList = (tableNames?.map { it.lowercase() } ?: devCache.keys.toList()).distinct().sorted()
    var added = 0
    var modified = 0
    var removed = 0
    var skippedTableCount = 0
    for (tableKey in tableKeyList) {
        val devTriggers = devCache[tableKey].orEmpty()
        if (devTriggers.isEmpty()) {
            continue
        }
        // 目标端表不存在且本次不会建表时，新增触发器无从附着，整表跳过
        // 表任务阶段已按表查过两端元数据（DatasourceHolder 的 lowerTableCache / notFoundTableCache），这里命中的是缓存，不产生新查询
        if (!basicEnabled && sqlTemplate.viewTable(Env.TEST, tableKey) == null) {
            skippedTableCount++
            devTriggers.forEach { devTrigger ->
                recorder?.recordObject(
                    ObjectDiff(
                        kind = "trigger",
                        name = devTrigger.triggerName,
                        tableName = tableKey,
                        change = "skipped",
                        dev = devTrigger.source,
                        policy = "targetTableMissingBasicDisabled",
                    )
                )
            }
            continue
        }
        val testMap = testCache[tableKey].orEmpty().associateByTo(mutableMapOf(), keyOf)
        for (devTrigger in devTriggers) {
            val testTrigger = testMap.remove(keyOf(devTrigger))
            if (testTrigger == null) {
                sqlChannel.collectObject(SqlType.ADD_TRIGGER, devTrigger)
                added++
                recorder?.recordObject(
                    ObjectDiff(
                        kind = "trigger",
                        name = devTrigger.triggerName,
                        tableName = tableKey,
                        change = "added",
                        dev = devTrigger.source,
                    )
                )
            } else {
                val reasons = devTrigger.diffWith(testTrigger)
                if (reasons.isNotEmpty()) {
                    sqlChannel.collectObject(SqlType.MODIFY_TRIGGER, devTrigger to testTrigger)
                    modified++
                    recorder?.recordObject(
                        ObjectDiff(
                            kind = "trigger",
                            name = devTrigger.triggerName,
                            tableName = tableKey,
                            change = "modified",
                            dev = devTrigger.source,
                            test = testTrigger.source,
                            reasons = reasons,
                        )
                    )
                }
            }
        }
        for (testTrigger in testMap.values) {
            if (configFlyweight.structureDiffDrop) {
                sqlChannel.collectObject(SqlType.DROP_TRIGGER, testTrigger)
                removed++
                recorder?.recordObject(
                    ObjectDiff(
                        kind = "trigger",
                        name = testTrigger.triggerName,
                        tableName = tableKey,
                        change = "removed",
                        test = testTrigger.source,
                    )
                )
            } else {
                recorder?.recordObject(
                    ObjectDiff(
                        kind = "trigger",
                        name = testTrigger.triggerName,
                        tableName = tableKey,
                        change = "skipped",
                        test = testTrigger.source,
                        policy = "structure-diff-drop=false",
                    )
                )
            }
        }
    }
    val skippedNote =
        if (skippedTableCount > 0) "（另有 $skippedTableCount 张表在目标端不存在且未开启 basic，未生成）" else ""
    configFlyweight.triggerEvent(LogEvent("结构对象对比：触发器 新增 $added / 修改 $modified / 删除 $removed$skippedNote"))
}

/**
 * 本次参与对比的 schema 对象类型数量（触发器 / 函数 / 存储过程 / 视图 / 序列），用于上报对象进度总数
 */
internal fun schemaObjectKindCount(diffItems: Set<StructureDiffItem>): Int {
    var count = 0
    if (StructureDiffItem.TRIGGER in diffItems) count++
    if (StructureDiffItem.FUNCTION in diffItems) count++
    if (StructureDiffItem.PROCEDURE in diffItems) count++
    if (StructureDiffItem.VIEW in diffItems) count++
    if (StructureDiffItem.SEQUENCE in diffItems) count++
    return count
}

/**
 * schema 级对象（函数 / 存储过程 / 视图 / 序列 / 触发器）的一次性对比，在表任务全部结束后单线程执行
 * @param tableNames 参与触发器对比的开发端表名（同步流程传入本次结构对比的表清单）；为 null 时对比全部
 */
internal fun internalDiffSchemaObjects(
    advancedAction: AdvancedAction,
    diffItems: Set<StructureDiffItem>,
    tableNames: Collection<String>? = null
) {
    val configFlyweight = advancedAction.configFlyweight
    // 手工路径（diffSchemaObjects）没有算过表序，先确保 attrs 中有执行顺序，合并阶段才能按阶段输出
    StructureExecutionOrder.ensureComputed(configFlyweight)
    val sqlTemplate = configFlyweight.sqlTemplate
    // 对象进度：每类对象开始时上报已完成数，结束时 +1，供前端展示“表数+对象数”的结构进度
    val totalKinds = schemaObjectKindCount(diffItems)
    var doneKinds = 0
    fun runKind(kindName: String, block: () -> Unit) {
        configFlyweight.triggerEvent(SchemaObjectSyncEvent(kindName, true, doneKinds, totalKinds))
        try {
            block()
        } finally {
            doneKinds++
            configFlyweight.triggerEvent(SchemaObjectSyncEvent(kindName, false, doneKinds, totalKinds))
        }
    }
    if (StructureDiffItem.TRIGGER in diffItems) {
        runKind("触发器") {
            diffTriggers(advancedAction, tableNames, StructureDiffItem.BASIC in diffItems)
        }
    }
    if (StructureDiffItem.FUNCTION in diffItems) {
        runKind("函数") {
            diffKindWithLoading(
                advancedAction, "函数", "function", StructureExecutionOrder.FUNCTION_NAMESPACE,
                { sqlTemplate.viewFunctions(Env.DEV) }, { sqlTemplate.viewFunctions(Env.TEST) },
                { it.name }, { a, b -> a.diffWith(b) },
                { it.source },
                SqlType.ADD_FUNCTION, SqlType.MODIFY_FUNCTION, SqlType.DROP_FUNCTION
            )
        }
    }
    if (StructureDiffItem.PROCEDURE in diffItems) {
        runKind("存储过程") {
            diffKindWithLoading(
                advancedAction, "存储过程", "procedure", StructureExecutionOrder.PROCEDURE_NAMESPACE,
                { sqlTemplate.viewProcedures(Env.DEV) }, { sqlTemplate.viewProcedures(Env.TEST) },
                { it.name }, { a, b -> a.diffWith(b) },
                { it.source },
                SqlType.ADD_PROCEDURE, SqlType.MODIFY_PROCEDURE, SqlType.DROP_PROCEDURE
            )
        }
    }
    if (StructureDiffItem.VIEW in diffItems) {
        runKind("视图") {
            diffKindWithLoading(
                advancedAction, "视图", "view", StructureExecutionOrder.VIEW_NAMESPACE,
                { sqlTemplate.viewViews(Env.DEV) }, { sqlTemplate.viewViews(Env.TEST) },
                { it.name }, { a, b -> a.diffWith(b) },
                { it.source },
                SqlType.ADD_VIEW, SqlType.MODIFY_VIEW, SqlType.DROP_VIEW
            )
        }
    }
    if (StructureDiffItem.SEQUENCE in diffItems) {
        runKind("序列") {
            diffKindWithLoading(
                advancedAction, "序列", "sequence", StructureExecutionOrder.SEQUENCE_NAMESPACE,
                { sqlTemplate.viewSequences(Env.DEV) }, { sqlTemplate.viewSequences(Env.TEST) },
                { it.name }, { a, b -> a.diffWith(b) },
                { it.source },
                SqlType.ADD_SEQUENCE, SqlType.MODIFY_SEQUENCE, SqlType.DROP_SEQUENCE
            )
        }
    }
}

private fun <T : Any> diffKindWithLoading(
    advancedAction: AdvancedAction,
    title: String,
    kind: String,
    namespace: String,
    devLoader: () -> List<T>,
    testLoader: () -> List<T>,
    nameOf: (T) -> String,
    diffWith: (T, T) -> List<String>,
    sourceOf: (T) -> String?,
    addType: SqlType<*>,
    modifyType: SqlType<*>,
    dropType: SqlType<*>
) {
    val configFlyweight = advancedAction.configFlyweight
    val devFuture = CompletableFuture.supplyAsync(devLoader, configFlyweight.executor)
    val testFuture = CompletableFuture.supplyAsync(testLoader, configFlyweight.executor)
    joinAll(devFuture, testFuture)
    diffLists(
        advancedAction.objectSqlChannel(namespace),
        configFlyweight, title, kind, devFuture.join(), testFuture.join(),
        nameOf, diffWith, sourceOf, addType, modifyType, dropType
    )
}

/**
 * 通用对比：dev 有 test 无 → add；两端都有且有差异 → modify；仅 test 有 → 在 structure-diff-drop 开启时 drop，否则跳过并计数
 */
private fun <T : Any> diffLists(
    sqlChannel: SqlChannel,
    configFlyweight: ConfigFlyweight,
    title: String,
    kind: String,
    devList: List<T>,
    testList: List<T>,
    nameOf: (T) -> String,
    diffWith: (T, T) -> List<String>,
    sourceOf: (T) -> String?,
    addType: SqlType<*>,
    modifyType: SqlType<*>,
    dropType: SqlType<*>
) {
    val recorder = configFlyweight.diffRecorderOrNull()
    val testMap = testList.associateBy(nameOf)
    val usedTarget = Collections.newSetFromMap(IdentityHashMap<T, Boolean>())
    var added = 0
    var modified = 0
    var removed = 0
    var skippedRemoval = 0
    for (devObject in devList) {
        val testObject = testMap[nameOf(devObject)]
        if (testObject == null) {
            sqlChannel.collectObject(addType, devObject)
            added++
            recorder?.recordObject(
                ObjectDiff(kind = kind, name = nameOf(devObject), change = "added", dev = sourceOf(devObject))
            )
        } else {
            usedTarget.add(testObject)
            val reasons = diffWith(devObject, testObject)
            if (reasons.isNotEmpty()) {
                sqlChannel.collectObject(modifyType, devObject to testObject)
                modified++
                recorder?.recordObject(
                    ObjectDiff(
                        kind = kind,
                        name = nameOf(devObject),
                        change = "modified",
                        dev = sourceOf(devObject),
                        test = sourceOf(testObject),
                        reasons = reasons,
                    )
                )
            }
        }
    }
    for (testObject in testList) {
        if (usedTarget.contains(testObject)) continue
        if (configFlyweight.structureDiffDrop) {
            sqlChannel.collectObject(dropType, testObject)
            removed++
            recorder?.recordObject(
                ObjectDiff(kind = kind, name = nameOf(testObject), change = "removed", test = sourceOf(testObject))
            )
        } else {
            skippedRemoval++
            recorder?.recordObject(
                ObjectDiff(
                    kind = kind,
                    name = nameOf(testObject),
                    change = "skipped",
                    test = sourceOf(testObject),
                    policy = "structure-diff-drop=false",
                )
            )
        }
    }
    val skippedNote =
        if (skippedRemoval > 0) "（另有 $skippedRemoval 个仅目标端存在，未开启 structure-diff-drop 未生成）" else ""
    configFlyweight.triggerEvent(LogEvent("结构对象对比：$title 新增 $added / 修改 $modified / 删除 $removed$skippedNote"))
}
