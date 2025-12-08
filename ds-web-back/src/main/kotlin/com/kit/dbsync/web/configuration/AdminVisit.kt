// Created by kitkack on 2025/12/8.
package com.kit.dbsync.web.configuration

import com.kit.dbsync.web.support.AdminSessionHolder
import org.aspectj.lang.ProceedingJoinPoint
import org.aspectj.lang.annotation.Around
import org.aspectj.lang.annotation.Aspect

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class AdminVisit

@Aspect
class AdminVisitAspect(
    private val adminSessionHolder: AdminSessionHolder
) {
    @Around("@annotation(com.kit.dbsync.web.configuration.AdminVisit)")
    fun adminVisit(point: ProceedingJoinPoint){
        check(adminSessionHolder.isAdminVisit()){
            "无权限访问"
        }
        point.proceed()
    }
}





interface GeneralView

interface AdminView : GeneralView