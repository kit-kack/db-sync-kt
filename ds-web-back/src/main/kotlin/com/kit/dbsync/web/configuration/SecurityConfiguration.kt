// Created by kitkack on 2025/12/8.
package com.kit.dbsync.web.configuration

import cn.dev33.satoken.annotation.SaCheckLogin
import cn.dev33.satoken.annotation.handler.SaAnnotationHandlerInterface
import cn.dev33.satoken.annotation.handler.SaCheckLoginHandler
import cn.dev33.satoken.exception.NotPermissionException
import cn.dev33.satoken.interceptor.SaInterceptor
import cn.dev33.satoken.jwt.StpLogicJwtForStateless
import cn.dev33.satoken.stp.StpLogic
import com.kit.dbsync.web.support.RoleChecker
import com.kit.dbsync.web.support.UserRole
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Component
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import java.lang.reflect.AnnotatedElement


@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class AdminVisit

@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class SuperAdminVisit

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@SaCheckLogin
annotation class UserVisit

@Configuration
class SecurityConfiguration : WebMvcConfigurer {
    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(SaInterceptor())
            .addPathPatterns("/api/**")
    }

    @Bean
    fun getStpLogicJwt(): StpLogic {
        return StpLogicJwtForStateless()
    }

    @Component
    class AdminVisitHandler : SaAnnotationHandlerInterface<AdminVisit> {
        override fun getHandlerAnnotationClass(): Class<AdminVisit> {
            return AdminVisit::class.java
        }

        override fun checkMethod(at: AdminVisit, element: AnnotatedElement) {
            SaCheckLoginHandler._checkMethod(null)
            check(RoleChecker.hasRoleForCurrentUser(UserRole.ADMIN)) {
                throw NotPermissionException("*")
            }
        }
    }


    @Component
    class SuperAdminVisitHandler : SaAnnotationHandlerInterface<SuperAdminVisit> {
        override fun getHandlerAnnotationClass(): Class<SuperAdminVisit> {
            return SuperAdminVisit::class.java
        }

        override fun checkMethod(at: SuperAdminVisit, element: AnnotatedElement) {
            SaCheckLoginHandler._checkMethod(null)
            check(RoleChecker.hasRoleForCurrentUser(UserRole.SUPER_ADMIN)) {
                throw NotPermissionException("*")
            }
        }
    }


    @Component
    class UserVisitHandler : SaAnnotationHandlerInterface<UserVisit> {
        override fun getHandlerAnnotationClass(): Class<UserVisit> {
            return UserVisit::class.java
        }

        override fun checkMethod(at: UserVisit, element: AnnotatedElement) {
            SaCheckLoginHandler._checkMethod(null)
            check(RoleChecker.hasRoleForCurrentUser(UserRole.USER)) {
                throw NotPermissionException("*")
            }
        }
    }
}


interface GeneralView

interface AdminView : GeneralView