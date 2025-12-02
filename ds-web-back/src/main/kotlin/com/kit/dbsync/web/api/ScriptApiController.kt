// Created by kitkack on 2025/11/30.
package com.kit.dbsync.web.api

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/script")
class ScriptApiController {

    @GetMapping("/query")
    fun query(sceneId: String,sql: String){

    }
}