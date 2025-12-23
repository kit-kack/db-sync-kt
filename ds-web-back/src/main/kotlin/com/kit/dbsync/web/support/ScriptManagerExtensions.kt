// Created by kitkack on 2025/12/23.
package com.kit.dbsync.web.support

import com.kit.dbsync.dsl.script.ScriptManager

/**
 * 生成唯一id
 */
fun ScriptManager.genUniqueId(sceneId: String,domain: String? = null,lookup: String? = null): String{
    return "${sceneId}:${if(domain != null) "$domain:" else ""}${if(lookup != null) "$lookup:" else ""}"
}