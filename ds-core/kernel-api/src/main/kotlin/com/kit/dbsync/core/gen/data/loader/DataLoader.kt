// Created by kitkack on 2026/9/10.
package com.kit.dbsync.core.gen.data.loader

import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.TableRow
import java.io.Closeable
import java.util.concurrent.CopyOnWriteArrayList

abstract class DataLoader : Closeable {
    protected val subDataLoaderList = CopyOnWriteArrayList<DataLoader>()

    fun withOrder(columns: Collection<String>): DataLoader{
        return doWithOrder(columns).also {
            subDataLoaderList.add(it)
        }
    }

    protected abstract fun doWithOrder(columns: Collection<String>): DataLoader

    fun withFilter(columns: Collection<String>, row: Row): DataLoader{
        return doWithFilter(columns,row).also {
            subDataLoaderList.add(it)
        }
    }

    protected abstract fun doWithFilter(columns: Collection<String>, row: Row): DataLoader

    abstract fun count(): Long

    abstract fun fetch(): Iterator<TableRow>


    @Volatile
    private var closed = false

    override fun close() {
        // 先进行children close
        subDataLoaderList.forEach {
            it.close()
        }

        // 再进行自身close
        if(closed){
            return
        }
        synchronized(this){
            if(closed){
                return
            }
            closed = true
            this.doClose()
        }
    }

    protected open fun doClose() {}
}


object EmptyDataLoader : DataLoader(){

    override fun doWithOrder(columns: Collection<String>) = this

    override fun doWithFilter(columns: Collection<String>, row: Row) = this

    override fun count() = 0L

    override fun fetch() = emptyList<TableRow>().iterator()
}