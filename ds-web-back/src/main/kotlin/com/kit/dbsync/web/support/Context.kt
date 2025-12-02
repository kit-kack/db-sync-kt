// Created by kitkack on 2025/12/2.
package com.kit.dbsync.web.support

import org.springframework.beans.factory.getBean
import org.springframework.context.ApplicationContext
import org.springframework.stereotype.Service

@Service
class Context(
    val applicationContext: ApplicationContext
) {
    companion object {
        lateinit var applicationContext: ApplicationContext

        inline fun <reified T : Any> bean() = applicationContext.getBean<T>()
    }
    init {
        Context.applicationContext = applicationContext
    }
}