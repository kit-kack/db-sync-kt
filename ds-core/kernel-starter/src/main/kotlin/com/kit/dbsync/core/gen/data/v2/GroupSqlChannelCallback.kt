// Created by kitkack on 2026/9/8.
package com.kit.dbsync.core.gen.data.v2

import com.kit.dbsync.core.action.SqlChannel
import com.kit.dbsync.core.action.SqlChannelCallback
import com.kit.dbsync.core.gen.data.loader.DataLoader
import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.paramCast
import org.mapdb.DBMaker
import org.mapdb.Serializer
import java.io.Closeable

class GroupSqlChannelCallback(private val groupColumns: Set<String>,
                              dataCount: Long,
                              private val devDataLoader: DataLoader
): SqlChannelCallback, Closeable {
    private val supportGroupRule = groupColumns.isNotEmpty()


    override fun doCollect(
        sqlChannel: SqlChannel,
        sqlType: SqlType<*>,
        params: Any?
    ): Boolean {
        if(supportGroupRule){
            when(sqlType){
                SqlType.INSERT -> {
                    handleGroup( sqlChannel,sqlType.paramCast(params))
                }
//                SqlType.INSERT_LIST -> {
//                    sqlType.paramCast(params).forEach {
//                        handleGroup(sqlChannel,it)
//                    }
//                }
                SqlType.INSERT_WITH_DELETE -> {
                    handleGroup( sqlChannel,sqlType.paramCast(params).first)
                }
                SqlType.DELETE -> {
                    handleGroup( sqlChannel,sqlType.paramCast(params).first)
                }
                else -> return true
            }
            return false
        }
        return true
    }




    private val db = if(dataCount > 10000)  DBMaker.tempFileDB().fileChannelEnable().make() else DBMaker.memoryDB().make()
    private val map = db.hashSet("xxxx", Serializer.STRING).create()


    override fun close(){
        this.db.close()
    }



    private fun handleGroup(sqlChannel: SqlChannel,row: TableRow){
        val groupDataKey = this.generateGroupDataKey(row)
        val first =  map.add(groupDataKey)
        if(!first){
            return
        }
        // 生成删除分组数据
        sqlChannel.collect(SqlType.DELETE, row to groupColumns)
        // 生成组内insert语句
        devDataLoader.withFilter(groupColumns,row)
            .use { groupDataLoader ->
                groupDataLoader.fetch().forEach {
                    sqlChannel.collect(SqlType.INSERT, it)
                }
            }

    }


    /**
     * 生成分组key
     */
    private fun generateGroupDataKey(row: Row): String {
        return groupColumns.joinToString(separator = "||") {
            "[${it}=${row[it]}]"
        }
    }
}