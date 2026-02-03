import com.github.jengelman.gradle.plugins.shadow.transformers.AppendingTransformer
import com.kit.kitool.web.resource.embed.WebResourceEmbedExtension

buildscript {
    dependencies {
        classpath(fileTree("plugins"))
    }
}
apply(plugin = "com.kit.kitool.web-resource-embed")
plugins {
    kotlin("jvm") version "2.1.20"
    kotlin("plugin.spring") version "2.1.20"
    id("org.springframework.boot") version "3.5.4"
    id("io.spring.dependency-management") version "1.1.7"
    id("com.gradleup.shadow") version "9.3.0"
    application
}


group = "com.kit"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenLocal()
    maven{
        url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
    }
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



    implementation("org.jetbrains.kotlin:kotlin-scripting-jsr223:2.1.20")
    implementation("org.jetbrains.kotlin:kotlin-scripting-jvm:2.1.20")
    implementation("org.jetbrains.kotlin:kotlin-scripting-jvm-host:2.1.20")
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:2.1.20")
    implementation("org.jetbrains.kotlin:kotlin-scripting-compiler-embeddable:2.1.20")


    implementation("cn.dev33:sa-token-spring-boot3-starter:1.44.0")
    implementation("cn.dev33:sa-token-jwt:1.44.0")
    // nanoid
    implementation("com.aventrix.jnanoid:jnanoid:2.0.0")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict","-Xmulti-dollar-interpolation")
    }
}

application{
    mainClass = "com.kit.dbsync.web.ApplicationKt"
}
tasks.shadowJar{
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
}

tasks.withType<Test> {
    useJUnitPlatform()
}

configure<WebResourceEmbedExtension>{
    sourceDir = rootProject.file("ds-web-app")
    // disabled = true
}