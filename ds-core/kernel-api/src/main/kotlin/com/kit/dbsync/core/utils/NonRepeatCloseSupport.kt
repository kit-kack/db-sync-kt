// Created by kitkack on 2026/9/13.
package com.kit.dbsync.core.utils

import java.io.Closeable

abstract class NonRepeatCloseSupport : Closeable {
    @Volatile
    private var closed = false

    /**
     * 非重复调用doClose
     */
    override fun close() {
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

    /**
     * 核心关闭操作
     */
    protected open fun doClose() {}
}