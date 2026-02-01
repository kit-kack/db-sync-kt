// Created by kitkack on 2026/1/30.
package com.kit.dbsync.web.model

import com.fasterxml.jackson.annotation.JsonAnyGetter
import com.fasterxml.jackson.annotation.JsonIgnore
import com.kit.dbsync.core.utils.AttrHolder
import com.mybatisflex.annotation.Column

abstract class AbstractAttrs<T> {
    @Column(ignore = true)
    @JsonIgnore
    val attrs = AttrHolder<T>()

    @JsonAnyGetter
    fun getAttrsMap(): Map<String, Any?> {
        return attrs.attrs
    }
}