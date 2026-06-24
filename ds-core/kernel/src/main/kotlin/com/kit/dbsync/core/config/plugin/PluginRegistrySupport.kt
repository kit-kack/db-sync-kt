package com.kit.dbsync.core.config.plugin

import java.util.concurrent.ConcurrentHashMap

abstract class PluginRegistrySupport {
    val pluginMap = ConcurrentHashMap<String, Plugin>()

    fun registerPlugin(tableName: String, plugin: Plugin) {
        pluginMap[tableName.lowercase()] = plugin
    }

    fun getPlugin(tableName: String): Plugin? {
        return pluginMap[tableName.lowercase()]
    }
}