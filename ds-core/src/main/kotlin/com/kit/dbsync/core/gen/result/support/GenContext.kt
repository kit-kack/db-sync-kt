package com.kit.dbsync.core.gen.result.support

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.gen.result.KeywordHandleFunc
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.utils.LookupKey
import com.kit.dbsync.core.utils.asTrue

class GenContext(

    /**
     * 配置实例
     */
    val configFlyweight: ConfigFlyweight,
    /**
     * 表实体
     */
    val table: Table,
    /**
     * 如果配置了包含schema，将会包含schema
     */
    val transformedTableName: String,

    /**
     *  工具方法：判断是否是关键字，如果是则进行转义
     */
    val transformIfIsKeyword: KeywordHandleFunc,

    /**
     * 工具方法：需要统一调用该方法来处理关键字，保证全局SQL输出样式一致
     * 请传入小写格式参数
     */
    val style: KeywordHandleFunc
){

    /**
     * 是否使用显式转换
     */
    val isUseExplicitConvert by lazy  {
        this.configFlyweight.genConfig["use-explicit-convert"].asTrue()
    }
}


class GenParams(
    /**
     * 变动项
     */
    private val changedItem: Any?,
){
    @Suppress("UNCHECKED_CAST")
    fun <T> getChangedItem(@Suppress("unused") sqlType: SqlType<LookupKey<T>>): T{
        return changedItem as T
    }
}




