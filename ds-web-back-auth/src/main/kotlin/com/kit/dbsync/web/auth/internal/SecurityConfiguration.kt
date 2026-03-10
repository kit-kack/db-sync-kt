package com.kit.dbsync.web.auth.internal


import cn.dev33.satoken.annotation.handler.SaAnnotationHandlerInterface
import cn.dev33.satoken.annotation.handler.SaCheckLoginHandler
import cn.dev33.satoken.exception.NotPermissionException
import cn.dev33.satoken.interceptor.SaInterceptor
import cn.dev33.satoken.jwt.StpLogicJwtForStateless
import cn.dev33.satoken.stp.StpLogic
import com.kit.dbsync.web.auth.*
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Component
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import java.lang.reflect.AnnotatedElement


@Configuration
internal class SecurityConfiguration : WebMvcConfigurer {
    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(SaInterceptor())
            .addPathPatterns("/api/**")
    }

    @Bean
    fun getStpLogicJwt(): StpLogic {
        return StpLogicJwtForStateless()
    }

    @Component
    class AdminVisitHandler(private val securityService: SecurityService) : SaAnnotationHandlerInterface<AdminVisit> {
        override fun getHandlerAnnotationClass(): Class<AdminVisit> {
            return AdminVisit::class.java
        }

        override fun checkMethod(at: AdminVisit, element: AnnotatedElement) {
            SaCheckLoginHandler._checkMethod(null)
            check(this.securityService.hasRoleForCurrentUser(UserRole.ADMIN)) {
                throw NotPermissionException("*")
            }
        }
    }


    @Component
    class SuperAdminVisitHandler(private val securityService: SecurityService) :
        SaAnnotationHandlerInterface<SuperAdminVisit> {
        override fun getHandlerAnnotationClass(): Class<SuperAdminVisit> {
            return SuperAdminVisit::class.java
        }

        override fun checkMethod(at: SuperAdminVisit, element: AnnotatedElement) {
            SaCheckLoginHandler._checkMethod(null)
            check(this.securityService.hasRoleForCurrentUser(UserRole.SUPER_ADMIN)) {
                throw NotPermissionException("*")
            }
        }
    }


    @Component
    class UserVisitHandler(private val securityService: SecurityService) : SaAnnotationHandlerInterface<UserVisit> {
        override fun getHandlerAnnotationClass(): Class<UserVisit> {
            return UserVisit::class.java
        }

        override fun checkMethod(at: UserVisit, element: AnnotatedElement) {
            SaCheckLoginHandler._checkMethod(null)
            check(this.securityService.hasRoleForCurrentUser(UserRole.USER)) {
                throw NotPermissionException("*")
            }
        }
    }
}