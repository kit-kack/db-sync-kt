import com.github.jengelman.gradle.plugins.shadow.transformers.AppendingTransformer
import com.kit.kitool.web.resource.embed.WebResourceEmbedExtension

buildscript {
    dependencies {
        classpath(fileTree("plugins"))
    }
}
apply(plugin = "com.kit.kitool.web-resource-embed")
plugins {
    id("com.gradleup.shadow")
    application
}


dependencies {
    api(project(":ds-core"))
    implementation("com.h2database:h2")
    implementation("org.springframework.boot:spring-boot-starter-aop")
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-cache")

    developmentOnly("org.springframework.boot:spring-boot-devtools")
    implementation("com.mybatis-flex:mybatis-flex-spring-boot3-starter:1.11.4")
    implementation("com.mybatis-flex:mybatis-flex-kotlin-extensions:1.1.3")


    api(project(":ds-web-back-auth"))
    // nanoid
    implementation("com.aventrix.jnanoid:jnanoid:2.0.0")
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
    // disabled = true
}