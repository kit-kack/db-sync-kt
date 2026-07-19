// Created by kitkack on 2026/7/19.
package com.kit.dbsync.core.config.property

import kotlin.reflect.KClass

class MetaProperty<T : Any> private constructor(key: String, clazz: KClass<T>) :
    AbstractProperty<T>(key, clazz) {
    companion object {
        /**
         * 生成文件数量限制
         */
        val FILE_LIMIT = MetaProperty("file-limit", String::class)

        /**
         * 文件生成开头内容
         */
        val FILE_START_CONTENT = MetaProperty("file-start-content", String::class)
    }
}