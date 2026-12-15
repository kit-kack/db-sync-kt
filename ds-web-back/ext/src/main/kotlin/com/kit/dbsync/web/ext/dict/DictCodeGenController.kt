package com.kit.dbsync.web.ext.dict

import com.kit.dbsync.web.auth.UserVisit
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 字典生成模块：根据字典文本调用 AI 生成码值
 */
@RestController
@RequestMapping("/api/ai")
class DictCodeGenController(private val dictCodeGenService: DictCodeGenService) {

    @PostMapping("/dict-codes")
    @UserVisit
    fun generateDictCodes(@RequestBody request: DictCodesRequest): DictCodeGenResult {
        return DictCodeGenResult(dictCodeGenService.generateDictCodes(request.sceneId, request.dictList))
    }

    class DictCodesRequest(
        val sceneId: String? = null,
        val dictList: List<String> = emptyList(),
    )
}
