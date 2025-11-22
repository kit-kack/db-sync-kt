package com.kit.dbsync.core.gen.storage

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.gen.storage.writer.FileWriterSqlStorage
import com.kit.dbsync.core.gen.storage.writer.MemoryWriterSqlStorage


/**
 * 当前上下文使用指定的[SqlStorage]
 * 如果[independent]将不会托管最后统一关闭，而是当前上下文直接关闭
 */
fun ConfigFlyweight.useSqlStorage(sqlStorage: SqlStorage,independent: Boolean = false,block: ()-> Unit){
    val origin = this.sqlStorageDeque.first()
    this.sqlStorageDeque.addFirst(sqlStorage)
    if(!sqlStorage.isInitTriggered){
        sqlStorage.init()
    }
    block()
    if(independent){
        if(!sqlStorage.isCloseTriggered){
            sqlStorage.close()
        }
        this.sqlStorageDeque.removeFirst()
        return
    }
    // 还原顶部
    this.sqlStorageDeque.addFirst(origin)
}

/**
 * 当前上下文使用指定的[SqlStorage]
 * 如果[independent]将不会托管最后统一关闭，而是当前上下文直接关闭
 */
fun SqlTemplate.useSqlStorage(sqlStorage: SqlStorage,independent: Boolean = false,block: ()-> Unit){
    this.configFlyweight.useSqlStorage(sqlStorage,independent,block)
}


/**
 * 当前上下文使用指定的[SqlStorage]
 * 如果[independent]将不会托管最后统一关闭，而是当前上下文直接关闭
 */
fun SqlTemplate.useFileSqlStorage(independent: Boolean = false,block: ()-> Unit): SqlStorage{
    val sqlStorage = FileWriterSqlStorage(this.configFlyweight)
    this.configFlyweight.useSqlStorage(sqlStorage,independent,block)
    return sqlStorage
}


/**
 * 当前上下文使用指定的[SqlStorage]
 * 如果[independent]将不会托管最后统一关闭，而是当前上下文直接关闭
 */
fun SqlTemplate.useMemorySqlStorage(independent: Boolean = false,block: ()-> Unit): SqlStorage{
    val sqlStorage = MemoryWriterSqlStorage(this.configFlyweight)
    this.configFlyweight.useSqlStorage(sqlStorage,independent,block)
    return sqlStorage
}
