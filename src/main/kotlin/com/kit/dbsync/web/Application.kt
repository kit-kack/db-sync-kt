package com.kit.dbsync.web

import com.kit.dbsync.core.CORE_PACKAGE
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.CommandLineRunner
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.stereotype.Component


internal const val WEB_PACKAGE = "com.kit.dbsync.web"

@SpringBootApplication(scanBasePackages = [CORE_PACKAGE,WEB_PACKAGE])
@EnableScheduling
class Application

@Component
class MyCommandRunner: CommandLineRunner {
    @Value($$"${server.port:8080}")
    private lateinit var port: String
    override fun run(vararg args: String?) {
        println("""
            ---------------------------------------------------------
             Application is running !
                 View:       http://localhost:$port/index.html
                 H2 Console: http://localhost:$port/h2-console
            ---------------------------------------------------------
        """.trimIndent())
    }
}


fun main(args: Array<String>){
    // check application-local.yaml
    Thread.currentThread().contextClassLoader.getResource("application-local.yaml") ?: throw IllegalArgumentException("请提供application-local.yaml来配置管理员访问界面")
    runApplication<Application>(*args){
        // 指定profile
        setAdditionalProfiles("core","web","local")
    }
}