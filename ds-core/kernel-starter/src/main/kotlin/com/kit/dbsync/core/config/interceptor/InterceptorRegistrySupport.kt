package com.kit.dbsync.core.config.interceptor

import java.util.concurrent.ConcurrentHashMap

/**
 * 拦截器存储支持
 */
abstract class InterceptorRegistrySupport{
    /**
     * 拦截器map
     */
    private val interceptorMap = ConcurrentHashMap<String, Interceptor>()
    /**
     * 表对应的拦截器使用及参数
     */
    private val useInterceptorMap = ConcurrentHashMap<String, MutableList<InterceptorUsage>>()

    /**
     * 注册拦截器
     */
    fun registerInterceptor(interceptorName: String, interceptor: Interceptor) {
        interceptorMap[interceptorName.lowercase()] = interceptor
    }

    /**
     * 获取拦截器
     */
    fun getInterceptor(interceptorName: String): Interceptor? {
        return interceptorMap[interceptorName.lowercase()]
    }

    /**
     * 注册表对应的拦截器使用及其参数
     */
    fun registerInterceptorUsageList(lowercaseTableName: String,usageList: List<InterceptorUsage>){
        useInterceptorMap.computeIfAbsent(lowercaseTableName){ mutableListOf()}.addAll(usageList)
    }

    /**
     * 获取表对应的全部拦截器使用及其参数（其中拦截器可能不存在）
     */
    fun getInterceptorUsageList(lowercaseTableName: String):  List<InterceptorUsage>{
        return useInterceptorMap[lowercaseTableName] ?: emptyList()
    }
    /**
     * 获取表对应的有效拦截器使用及其参数
     */
    fun getValidUsedInterceptorList(lowercaseTableName: String): List<ValidInterceptorUsage>{
        return this.getInterceptorUsageList(lowercaseTableName)
            .mapNotNull {
                val interceptor = this.getInterceptor(it.interceptorName)
                if(interceptor != null){
                    ValidInterceptorUsage(interceptor,it.attrs,it.interceptorName)
                }else{
                    null
                }
            }
    }
}
