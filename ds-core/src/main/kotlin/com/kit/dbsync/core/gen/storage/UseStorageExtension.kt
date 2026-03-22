@file:Suppress("unused")

package com.kit.dbsync.core.gen.storage

import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.action.AdvancedActionImpl
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.gen.core.SqlResultOutputHelper
import com.kit.dbsync.core.gen.storage.writer.FileWriterSqlStorage
import com.kit.dbsync.core.gen.storage.writer.MemoryWriterSqlStorage
import java.util.function.Consumer


/**
 * 当前上下文使用指定的[SqlStorage]
 * 如果[manualClose]将不会自动关闭，需要调用方手动关闭
 */
@JvmOverloads
fun ConfigFlyweight.useSqlStorage(
    sqlStorage: SqlStorage,
    manualClose: Boolean = false,
    block: AdvancedActionBlock
) {
    this.sqlStorageDeque.addFirst(sqlStorage)
    if (!sqlStorage.isInitTriggered) {
        sqlStorage.init()
    }
    doAdvancedAction(this, block)

    if (!manualClose) {
        if (!sqlStorage.isCloseTriggered) {
            sqlStorage.close()
        }
        return
    }
    // 还原顶部
    this.sqlStorageDeque.removeFirst()
}

/**
 * `Java适配方法`
 *
 * 当前上下文使用指定的[SqlStorage]
 * 如果[manualClose]将不会自动关闭，需要调用方手动关闭
 */
@JvmOverloads
fun ConfigFlyweight.useSqlStorage(
    sqlStorage: SqlStorage,
    manualClose: Boolean = false,
    block: AdvancedActionBlockJava
) {
    this.sqlStorageDeque.addFirst(sqlStorage)
    if (!sqlStorage.isInitTriggered) {
        sqlStorage.init()
    }
    doAdvancedAction(this, block)

    if (!manualClose) {
        if (!sqlStorage.isCloseTriggered) {
            sqlStorage.close()
        }
        return
    }
    // 还原顶部
    this.sqlStorageDeque.removeFirst()
}

/**
 * 当前上下文使用指定的[SqlStorage]
 * 如果[manualClose]将不会自动关闭，需要调用方手动关闭
 */
@JvmOverloads
fun SqlTemplate.useSqlStorage(sqlStorage: SqlStorage, manualClose: Boolean = false, block: AdvancedActionBlock) {
    this.configFlyweight.useSqlStorage(sqlStorage, manualClose, block)
}

/**
 * `Java适配方法`
 *
 * 当前上下文使用指定的[SqlStorage]
 * 如果[manualClose]将不会自动关闭，需要调用方手动关闭
 */
@JvmOverloads
fun SqlTemplate.useSqlStorage(sqlStorage: SqlStorage, manualClose: Boolean = false, block: Consumer<AdvancedAction>) {
    this.configFlyweight.useSqlStorage(sqlStorage, manualClose, block)
}


/**
 * 当前上下文使用指定的[SqlStorage]
 * 如果[manualClose]将不会自动关闭，需要调用方手动关闭
 */
@JvmOverloads
fun SqlTemplate.useFileSqlStorage(
    initialCommentBlockFn: InitialCommentBlockFn? = null,
    targetDirname: String? = null,
    manualClose: Boolean = false,
    block: AdvancedActionBlock
): SqlStorage {
    val sqlStorage = FileWriterSqlStorage(this.configFlyweight, targetDirname, initialCommentBlockFn)
    this.configFlyweight.useSqlStorage(sqlStorage, manualClose, block)
    return sqlStorage
}

/**
 * `Java适配方法`
 *
 * 当前上下文使用指定的[SqlStorage]
 * 如果[manualClose]将不会自动关闭，需要调用方手动关闭
 */
@JvmOverloads
fun SqlTemplate.useFileSqlStorage(
    initialCommentBlockFn: InitialCommentBlockFn? = null,
    targetDirname: String? = null,
    manualClose: Boolean = false,
    block: AdvancedActionBlockJava
): SqlStorage {
    val sqlStorage = FileWriterSqlStorage(this.configFlyweight, targetDirname, initialCommentBlockFn)
    this.configFlyweight.useSqlStorage(sqlStorage, manualClose, block)
    return sqlStorage
}


/**
 * 当前上下文使用指定的[SqlStorage]
 * 如果[manualClose]将不会自动关闭，需要调用方手动关闭
 */
@JvmOverloads
fun SqlTemplate.useMemorySqlStorage(
    initialCommentBlockFn: InitialCommentBlockFn? = null,
    manualClose: Boolean = false,
    block: AdvancedActionBlock
): SqlStorage {
    val sqlStorage = MemoryWriterSqlStorage(this.configFlyweight, initialCommentBlockFn)
    this.configFlyweight.useSqlStorage(sqlStorage, manualClose, block)
    return sqlStorage
}


/**
 * `Java适配方法`
 *
 * 当前上下文使用指定的[SqlStorage]
 * 如果[manualClose]将不会自动关闭，需要调用方手动关闭
 */
@JvmOverloads
fun SqlTemplate.useMemorySqlStorage(
    initialCommentBlockFn: InitialCommentBlockFn? = null,
    manualClose: Boolean = false,
    block: AdvancedActionBlockJava
): SqlStorage {
    val sqlStorage = MemoryWriterSqlStorage(this.configFlyweight, initialCommentBlockFn)
    this.configFlyweight.useSqlStorage(sqlStorage, manualClose, block)
    return sqlStorage
}


/**
 * 当前上下文使用指定的[SqlStorage]
 * 如果[manualClose]将不会自动关闭，需要调用方手动关闭
 */
@JvmOverloads
@Suppress("unused")
fun SqlTemplate.useDelegateSqlStorage(
    vararg sqlStorageList: SqlStorage,
    manualClose: Boolean = false,
    block: AdvancedActionBlock
): SqlStorage {
    val sqlStorage = DelegateSqlStorage(sqlStorageList.toList())
    this.configFlyweight.useSqlStorage(sqlStorage, manualClose, block)
    return sqlStorage
}


/**
 * `Java适配方法`
 *
 * 当前上下文使用指定的[SqlStorage]
 * 如果[manualClose]将不会自动关闭，需要调用方手动关闭
 */
@JvmOverloads
@Suppress("unused")
fun SqlTemplate.useDelegateSqlStorage(
    vararg sqlStorageList: SqlStorage,
    manualClose: Boolean = false,
    block: AdvancedActionBlockJava
): SqlStorage {
    val sqlStorage = DelegateSqlStorage(sqlStorageList.toList())
    this.configFlyweight.useSqlStorage(sqlStorage, manualClose, block)
    return sqlStorage
}


private typealias AdvancedActionBlock = AdvancedAction.() -> Unit
private typealias AdvancedActionBlockJava = Consumer<AdvancedAction>


private fun doAdvancedAction(configFlyweight: ConfigFlyweight, block: AdvancedActionBlockJava) {
    val sqlResultOutputHelper = SqlResultOutputHelper(configFlyweight)
    val advancedAction = AdvancedActionImpl(configFlyweight, sqlResultOutputHelper)
    block.accept(advancedAction)
    // clean up
    sqlResultOutputHelper.finalOutputFilter()
}