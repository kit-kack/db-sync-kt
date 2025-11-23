package com.kit.dbsync.core.gen.core

import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.StatementType
import com.kit.dbsync.core.utils.LookupKey

/**
 * 链式收集数据类
 */
class Chain internal constructor(private val sqlResultOutputHelper: SqlResultOutputHelper, private val lowercaseTableName: String){
    private val toDealDataList = mutableListOf<Pair<SqlType<*>, Any?>>()

    /**
     * 有参数的收集数据
     */
    fun <P> collect(sqlType: SqlType<LookupKey<P>>, params: P): Chain{
        if(sqlType.statementType === StatementType.DML){
            if(params is Collection<*> && params.isEmpty()){
                // 跳过添加
                return this
            }
        }
        toDealDataList.add(sqlType to params)
        return this
    }

    /**
     * 无参数的sql生成
     */
    fun collect(sqlType: SqlType<Unit>): Chain{
        toDealDataList.add(sqlType to null)
        return this
    }


    fun deal(){
        this.sqlResultOutputHelper.deal(lowercaseTableName,toDealDataList)
    }
}