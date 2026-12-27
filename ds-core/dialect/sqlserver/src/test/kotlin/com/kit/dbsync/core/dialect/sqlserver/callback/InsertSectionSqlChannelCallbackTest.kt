package com.kit.dbsync.core.dialect.sqlserver.callback

import com.kit.dbsync.core.action.SqlChannelCallbackChain
import com.kit.dbsync.core.result.SqlType
import kotlin.test.Test
import kotlin.test.assertEquals

class InsertSectionSqlChannelCallbackTest {

    private class RecordingChain : SqlChannelCallbackChain {
        val events = mutableListOf<String>()

        override fun doCollect(sqlType: SqlType<*>, params: Any?) {
            events.add(sqlType.sqlKey)
        }
    }

    @Test
    fun `insert prefix and suffix sql types are emitted only once per channel`() {
        // 临时文件名即 sqlKey，文件合并时需要能按 sqlKey 识别这两个类型
        assertEquals(SqlType.INSERT_PREFIX, SqlType.lookup("0300_insert_prefix"))
        assertEquals(SqlType.INSERT_SUFFIX, SqlType.lookup("0320_insert_suffix"))

        val chain = RecordingChain()
        val callback = InsertSectionSqlChannelCallback()

        callback.doCollect(chain, SqlType.INSERT, null)
        callback.doCollect(chain, SqlType.INSERT, null)
        callback.doCollect(chain, SqlType.InternalSqlTypes.INSERT_GROUP, null)

        assertEquals(
            listOf(
                "0300_insert_prefix",
                "0320_insert_suffix",
                "0310_insert",
                "0310_insert",
                "0310_insert",
            ),
            chain.events
        )
    }

    @Test
    fun `non insert statements do not trigger prefix and suffix`() {
        val chain = RecordingChain()
        val callback = InsertSectionSqlChannelCallback()

        callback.doCollect(chain, SqlType.DELETE, null)
        callback.doCollect(chain, SqlType.UPDATE_ALL, null)

        assertEquals(listOf("0100_delete", "0200_update_all"), chain.events)
    }
}
