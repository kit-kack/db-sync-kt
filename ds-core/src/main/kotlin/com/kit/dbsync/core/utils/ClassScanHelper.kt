package com.kit.dbsync.core.utils


import com.kit.kitool.common.StringUtils
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.core.type.filter.AssignableTypeFilter
import kotlin.reflect.KClass

annotation class Search(val names: Array<String>)


object ClassScanHelper {

    fun <T> scan(
        parentClass: Class<*>,
        backPackage: String,
        convert: (target: KClass<*>) -> T
    ): Pair<MutableMap<String, T>, MutableList<T>> {
        val lookupMap = mutableMapOf<String, T>()
        val list = mutableListOf<T>()
        // 扫描所有rule实现类
        val scanner = ClassPathScanningCandidateComponentProvider(false)
        scanner.addIncludeFilter(AssignableTypeFilter(parentClass))
        val components = scanner.findCandidateComponents(backPackage)

        for (beanDefinition in components) {
            val targetClass = Class.forName(beanDefinition.beanClassName!!).kotlin


            // 转换实例
            val instance = convert(targetClass)
            list.add(instance)

            // 获取@Search注解
            val search = targetClass.annotations.firstOrNull { it is Search } as? Search

            search?.names?.forEach {
                lookupMap[it] = instance
                // 转小写
                lookupMap[it.lowercase()] = instance
                // 转下划线
                lookupMap[StringUtils.toLowerUnderlineCase(it)] = instance
                // 转短横线
                lookupMap[StringUtils.toLowerStrikeThroughCase(it)] = instance
            }

        }
        return Pair(lookupMap, list)
    }
}