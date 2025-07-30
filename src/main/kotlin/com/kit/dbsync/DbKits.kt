// Created by kitkack on 2025/7/5.
package com.kit.dbsync

import com.kit.dbsync.config.SqlTemplate
import com.kit.dbsync.config.createConfigFlyweight

fun interface RunSqlCommand {
    @Throws(Exception::class)
    fun execute(sqlTemplate: SqlTemplate)
}

object DbKits {

    fun execute(profile: String = "default", command: RunSqlCommand) {
        createConfigFlyweight(profile).execute(command)
    }
}