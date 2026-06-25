// Created by kitkack on 2026/6/25.
package com.kit.dbsync.core.config

enum class IdentifierStoreMode {
    UPPERCASE,
    LOWERCASE,
    ORIGINAL;


    fun convert(identifier: String): String {
        return when (this) {
            UPPERCASE -> identifier.uppercase()
            LOWERCASE -> identifier.lowercase()
            ORIGINAL -> identifier
        }
    }
}