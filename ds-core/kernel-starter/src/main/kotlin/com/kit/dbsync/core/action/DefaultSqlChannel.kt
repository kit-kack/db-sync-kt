// Created by kitkack on 2026/9/8.
package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.ConfigFlyweightImpl
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlResult
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.paramCast
import com.kit.dbsync.core.utils.LookupKey
import com.kit.dbsync.core.utils.NonRepeatCloseSupport
import java.io.Closeable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet


internal class DefaultSqlChannel(
    lowercaseTableName: String,
    configFlyweight: ConfigFlyweightImpl,
    customGenMap: CustomGenMap?,
    outputGroupSupport: Boolean
): SqlChannel, NonRepeatCloseSupport() {


    val callbackList = CopyOnWriteArraySet<SqlChannelCallback>()

    private val sqlGenerator = configFlyweight.createSqlGenerator(lowercaseTableName)

    private val directSqlChannel = DirectSqlChannel(
        lowercaseTableName, configFlyweight, customGenMap, outputGroupSupport, sqlGenerator)

    /**
     * 方言按当前表动态提供的 SqlChannel 回调（如 SQL Server 的 INSERT 段落开关）。
     * 构建回调链时追加在引擎回调之后，确保能够观察到 GroupSqlChannelCallback 在下游生成的 INSERT 语句。
     */
    private val dialectCallbacks = sqlGenerator.dialectInstance.sqlChannelCallbacks(sqlGenerator)

    /**
     * 有参数的收集数据
     */
    override fun <P> collect(
        sqlType: SqlType<LookupKey<P>>,
        params: P
    ) {
        buildCallbackChain().doCollect(sqlType, params)
    }

    /**
     * 无参数的sql生成
     */
    override fun collect(sqlType: SqlType<Unit>) {
        buildCallbackChain().doCollect(sqlType, null)
    }

    private fun buildCallbackChain(): CallbackChainSqlChannel {
        val callbacks = callbackList.toList() + dialectCallbacks
        return CallbackChainSqlChannel(callbacks, directSqlChannel, 0)
    }


    /**
     * 核心关闭操作
     */
    override fun doClose() {
        callbackList.forEach {
            if(it is Closeable){
                it.close()
            }
        }
        callbackList.clear()
        directSqlChannel.close()
    }

    private class CallbackChainSqlChannel(
        private val callbackList: List<SqlChannelCallback>,
        private val directSqlChannel: DirectSqlChannel,
        private val nowCallbackIndex: Int
    ): SqlChannelCallbackChain{

        override fun doCollect(sqlType: SqlType<*>, params: Any?) {
            if(nowCallbackIndex >= callbackList.size){
                // 后续没有callback了，直接调用directSqlChannel
                directSqlChannel.doCollect(sqlType, params)
                return
            }
            val callback = callbackList[nowCallbackIndex]
            val nextChain = CallbackChainSqlChannel(callbackList, directSqlChannel, nowCallbackIndex + 1)
            callback.doCollect(nextChain,sqlType, params)
        }

    }


    private class DirectSqlChannel(
        private val lowercaseTableName: String,
        private val configFlyweight: ConfigFlyweightImpl,
        private val customGenMap: CustomGenMap?,
        private val outputGroupSupport: Boolean,
        private val sqlGenerator: SqlGenerator
    ): SqlChannel, SqlChannelCallbackChain, NonRepeatCloseSupport(){
        private val groupCollectMap = ConcurrentHashMap<SqlType<*>, ConcurrentHashMap<Collection<String>,MutableList<TableRow>>>()

        /**
         * 有参数的收集数据
         */
        override fun <P> collect(
            sqlType: SqlType<LookupKey<P>>,
            params: P
        ) {
            doCollect(sqlType, params)
        }

        /**
         * 无参数的sql生成
         */
        override fun collect(sqlType: SqlType<Unit>) {
            doCollect(sqlType, null)
        }



        override fun doCollect(sqlType: SqlType<*>, params: Any?){
            val customGen = customGenMap?.get(sqlType)
            if (customGen != null) {
                val sql = customGen.invoke(sqlGenerator,params)
                if (sql.isNotBlank()) {
                    this.writeSqlResult(SqlResult(sqlType, sql))
                }
            } else {
                doFinalCollect(sqlType, params)
            }
        }


        private fun doFinalCollect(sqlType: SqlType<*>, params: Any?){
            if(outputGroupSupport){
                when(sqlType){
                    SqlType.DELETE -> {
                        val (tableRow,keys) = sqlType.paramCast(params)
                        doFill(SqlType.InternalSqlTypes.DELETE_GROUP, keys, row = tableRow)
                        return
                    }
                    SqlType.UPDATE_DIFF -> {
                        val (tableRow,keys) = sqlType.paramCast(params)
                        doFill(SqlType.InternalSqlTypes.UPDATE_DIFF_GROUP, keys, row = tableRow)
                        return
                    }
                    SqlType.UPDATE_ALL -> {
                        val (tableRow,keys) = sqlType.paramCast(params)
                        doFill(SqlType.InternalSqlTypes.UPDATE_ALL_GROUP, keys, row = tableRow)
                        return
                    }
                    SqlType.InternalSqlTypes.DELETE_GROUP,
                    SqlType.InternalSqlTypes.UPDATE_DIFF_GROUP,
                    SqlType.InternalSqlTypes.UPDATE_ALL_GROUP -> {
                        val (tableRowList,keys) = sqlType.paramCast(params)
                        doFill(sqlType, keys, rowList = tableRowList)
                        return
                    }
                }
            }
            // direct gen
            sqlGenerator.unsafeGenSql(sqlType, params)
                .ifValid {
                    this.writeSqlResult(it)
                }
        }

        private fun doFill(sqlType: SqlType<*>, keys: Collection<String>, row: TableRow? = null,rowList: Collection<TableRow>? = null){
            val sqlMap = groupCollectMap.getOrPut(sqlType) {
                ConcurrentHashMap()
            }
            val list = sqlMap.getOrPut(keys){ mutableListOf()}
            row?.let {
                list.add(it)
            }
            rowList?.let {
                list.addAll(it)
            }
        }

        override fun doClose() {
            for ((sqlType, map) in groupCollectMap) {
                for ((keys, list) in map) {
                    sqlGenerator.unsafeGenSql(sqlType,list to keys)
                        .ifValid {
                            this.writeSqlResult(it)
                        }
                }

            }
            groupCollectMap.clear()
        }

        /**
         * 写入SQL结果
         */
        private fun writeSqlResult(result: SqlResult) {
            configFlyweight.sqlStorageDeque.forEach {
                it.writeRawSql(result,lowercaseTableName)
            }
        }

    }
}
