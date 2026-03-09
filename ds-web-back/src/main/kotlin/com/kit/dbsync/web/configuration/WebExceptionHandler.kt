// Created by kitkack on 2025/12/14.
package com.kit.dbsync.web.configuration

import cn.dev33.satoken.exception.NotLoginException
import cn.dev33.satoken.exception.SaTokenException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class WebExceptionHandler {

    @ExceptionHandler(Exception::class)
    fun handleException(e: Exception): ResponseEntity<String> {
        if (e is NotLoginException) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("登录失效")
        }
        if (e is SaTokenException) {
            return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(e.message)
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.message)
    }
}