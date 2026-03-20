package com.kit.dbsync.web

import com.kit.dbsync.core.CORE_PACKAGE
import org.mybatis.spring.annotation.MapperScan
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.CommandLineRunner
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.cache.annotation.EnableCaching
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.stereotype.Component


internal const val WEB_PACKAGE = "com.kit.dbsync.web"

@SpringBootApplication(scanBasePackages = [CORE_PACKAGE, WEB_PACKAGE])
@EnableScheduling
@EnableCaching
@MapperScan("com.kit.dbsync.web.model")
class Application

@Component
class MyCommandRunner : CommandLineRunner {
    @Value($$"${server.port:8080}")
    private lateinit var port: String
    override fun run(vararg args: String?) {
        println(
            """
            ---------------------------------------------------------
             Application is running !
                 View:       http://localhost:$port
            ---------------------------------------------------------
        """.trimIndent()
        )
    }
}


fun main(args: Array<String>) {
    runApplication<Application>(*args) {
        // 指定profile
        setAdditionalProfiles("core", "web", "local")
    }
}