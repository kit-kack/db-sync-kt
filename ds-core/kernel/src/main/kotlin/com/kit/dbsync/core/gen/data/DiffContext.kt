// Created by kitkack on 2026/7/16.
package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.config.rule.TableRuleSupplier
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlType

class DiffContext(
    val tableRuleSupplier: TableRuleSupplier,
    var queryBuilder: SqlLambdaWithEnv? = null,
    var passFilter: ((TableRow) -> Boolean)? = null,
    var compareFunction: ((devRow: TableRow, testRow: TableRow) -> Boolean)? = null,
    var primaryKeys: List<String>? = null,
    var groupKeys: List<String>? = null,
    var ignoreColumns: List<String>? = null,
    var isConvertToInsertForUpdateSt: Boolean = false,
) {
    val genMap: MutableMap<SqlType<*>, (Any?) -> String> = mutableMapOf()
}