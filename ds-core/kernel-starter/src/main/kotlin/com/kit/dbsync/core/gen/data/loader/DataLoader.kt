// Created by kitkack on 2026/9/10.
package com.kit.dbsync.core.gen.data.loader

import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.TableRow

interface DataLoader {

    fun withOrder(columns: List<String>): DataLoader

    fun withFilter(column: Set<String>, row: Row): DataLoader



    fun count(): Long

    fun fetch(): Iterator<TableRow>

}


object EmptyDataLoader : DataLoader{

    override fun withOrder(columns: List<String>) = this

    override fun withFilter(column: Set<String>, row: Row) = this

    override fun count() = 0L

    override fun fetch() = emptyList<TableRow>().iterator()
}