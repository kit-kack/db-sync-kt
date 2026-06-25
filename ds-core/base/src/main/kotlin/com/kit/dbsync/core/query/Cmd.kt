// Created by kitkack on 2026/6/21.
package com.kit.dbsync.core.query

interface Cmd<R> {
    fun execute(): R
}

const val SCHEMA_PARAM = "schema"
const val TABLE_PARAM = "table"
const val TABLE_LIST_PARAM = "tableList"