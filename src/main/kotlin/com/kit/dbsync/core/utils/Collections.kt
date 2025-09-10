package com.kit.dbsync.core.utils



/**
 * 如果列表不为空，则执行函数
 */
inline  fun <T> Collection<T>?.ifNotEmpty(func: (list: Collection<T>) -> Unit){
    if(!this.isNullOrEmpty()){
        func(this)
    }
}