// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.config

import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.gen.core.SqlResultOutputHelper
import com.kit.dbsync.dsl.DbSyncDsl

@DbSyncDsl
class AdvancedAction internal constructor(
    val configFlyweight: ConfigFlyweight,
    private val sqlResultOutputHelper: SqlResultOutputHelper
) {


    fun chain(tableName: String): Chain {
        return Chain(this.sqlResultOutputHelper, tableName.lowercase())
    }

}

typealias AdvancedActionBlock = AdvancedAction.()-> Unit

internal fun doAdvancedAction(configFlyweight: ConfigFlyweight, block: AdvancedActionBlock){
    val sqlResultOutputHelper = SqlResultOutputHelper(configFlyweight)
    val advancedAction = AdvancedAction(configFlyweight,sqlResultOutputHelper)
    block(advancedAction)
    // clean up
    sqlResultOutputHelper.finalOutputFilter()
}