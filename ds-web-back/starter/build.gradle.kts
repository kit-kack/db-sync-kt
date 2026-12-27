import com.github.jengelman.gradle.plugins.shadow.transformers.AppendingTransformer
import com.kit.kitool.web.resource.embed.WebResourceEmbedExtension

plugins {
    id("com.gradleup.shadow")
    application
    alias(kit.plugins.kitool.web.resource.embed)
}
apply(plugin = "io.spring.dependency-management")

dependencies {
    api(project(":ds-core:ds-sync-kernel-starter"))
    runtimeOnly(kit.kingbase8)
    runtimeOnly(kit.oceanbase.client)
    runtimeOnly(kit.mssql.jdbc)
    runtimeOnly("com.mysql:mysql-connector-j")
    runtimeOnly("com.oracle.database.jdbc:ojdbc11")
    runtimeOnly("org.postgresql:postgresql")
    api(project(":ds-core:ds-sync-ext-script"))
    implementation("com.h2database:h2")
    implementation("org.springframework.boot:spring-boot-starter-aop")
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-cache")

    implementation(kit.mybatis.flex.spring.boot3.starter)
    implementation(kit.mybatis.flex.kotlin.extensions)
    api(platform(kit.spring.ai.bom))
    api(kit.spring.ai.openai)
    api(kit.spring.ai.client.chat)
    api(kit.spring.ai.starter.mcp.server.webmvc)
    // Spring AI 2.1 的 Jackson 3 结构化输出与 MCP SDK 使用 Jackson 2 注解，需覆盖 Spring Boot 3.5 默认管理的 2.19.4
    api(kit.jackson.annotations)


    api(project(":ds-web-back:ds-sync-auth"))
}

// Spring Boot BOM 默认将 coroutines 管理为 1.8.1，与项目在 versions.toml 中声明的版本保持一致
configure<io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension> {
    dependencies {
        val coroutinesVersion = kit.versions.kotlin.coroutines.get()
        dependency("org.jetbrains.kotlinx:kotlinx-coroutines-core:$coroutinesVersion")
        dependency("org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:$coroutinesVersion")
        dependency("org.jetbrains.kotlinx:kotlinx-coroutines-jdk8:$coroutinesVersion")
    }
}

application {
    mainClass = "com.kit.dbsync.web.ApplicationKt"
}


tasks.shadowJar {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    mergeServiceFiles()
    val appendMergeResources = arrayOf(
        "META-INF/spring.handlers",
        "META-INF/spring.factories",
        "META-INF/spring.schemas",
        "META-INF/spring/aot.factories",
        "META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports"
    )

    appendMergeResources.forEach { res ->
        transform<AppendingTransformer> {
            resource = res
        }
    }

    // 排除 application-local配置文件
    exclude("**/application-local.yml")
    exclude("**/application-local.yaml")
    exclude("**/application-local.properties")
}

configure<WebResourceEmbedExtension> {
    sourceDir = rootProject.file("ds-web-app")
//     disabled = true
}
tasks.shadowJar {
    isZip64 = true
}
