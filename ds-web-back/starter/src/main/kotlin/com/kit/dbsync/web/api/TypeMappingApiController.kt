package com.kit.dbsync.web.api

import com.kit.dbsync.core.model.type.TypeMappingHelper
import com.kit.dbsync.web.auth.UserVisit
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 类型映射相关接口
 */
@RestController
@RequestMapping("/api/type-mapping")
@CrossOrigin(origins = ["*"])
class TypeMappingApiController {

    /**
     * 获取内置类型映射（已展开 @extend@），结构：源方言 -> 目标方言 -> 源类型 -> 目标类型模板
     */
    @UserVisit
    @GetMapping("/builtin")
    fun builtin(): Map<String, Map<String, Map<String, String>>> {
        val result = LinkedHashMap<String, MutableMap<String, MutableMap<String, String>>>()
        for (source in DIALECTS) {
            for (target in DIALECTS) {
                val raw = TypeMappingHelper.loadRawTypeMapping("$source/$target.yml")
                val types = LinkedHashMap<String, String>()
                raw.forEach { (type, template) ->
                    types[type.lowercase()] = template
                }
                result.getOrPut(source) { LinkedHashMap() }[target] = types
            }
        }
        return result
    }

    companion object {
        private val DIALECTS = listOf("mysql", "oracle", "postgresql", "kingbase", "oceanbase", "oceanbase_oracle", "sqlserver")
    }
}
